<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { storeToRefs } from 'pinia'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppIcon from '@/components/AppIcon.vue'
import {
  getPortalQuestionDetail,
  startPortalPractice,
  submitPortalPractice
} from '@/api/study'
import { usePracticeStore } from '@/store/practice'
import type { LocalAnswer, PracticeScope, PracticeSession } from '@/store/practice'
import { useUserStore } from '@/store/user'
import type {
  PortalPracticeQuestion,
  PortalPracticeResult,
  PortalPracticeStartRequest
} from '@/types/api'

type ModeTarget =
  | { type: 'new'; request: PortalPracticeStartRequest }
  | { type: 'restart'; questions: PortalPracticeQuestion[]; title: string; scope: PracticeScope | null }

const MODE_SEQUENTIAL = 1
const MODE_RANDOM = 2
const COUNT_OPTIONS = [10, 20, 30, 50]

const router = useRouter()
const route = useRoute()
const user = useUserStore()
const practiceStore = usePracticeStore()
const { session } = storeToRefs(practiceStore)
const studentId = computed(() => user.studentId)

const modeModalVisible = ref(false)
const modeTarget = ref<ModeTarget | null>(null)
const selectedCount = ref(50)
const modeSubmitting = ref(false)
const resumeVisible = ref(false)
const resumeSnapshot = ref<PracticeSession | null>(null)
const pendingRequest = ref<PortalPracticeStartRequest | null>(null)
const shortcutsVisible = ref(false)

let timer = 0
let questionStartedAt = Date.now()
let modeCommittedFlag = false

const currentQuestion = computed<PortalPracticeQuestion | null>(
  () => session.value?.questions[session.value.current] ?? null
)

const currentAnswer = computed<LocalAnswer | null>(() => {
  if (!session.value || !currentQuestion.value) return null
  return session.value.answers[currentQuestion.value.id] ?? null
})

const answeredCount = computed(() => {
  if (!session.value) return 0
  return session.value.questions.filter((question) => session.value?.answers[question.id]?.submitted)
    .length
})

const totalCount = computed(() => session.value?.questions.length ?? 0)

const progressPercent = computed(() =>
  totalCount.value === 0 ? 0 : Math.round((answeredCount.value / totalCount.value) * 100)
)

const currentOptions = computed(() => {
  const question = currentQuestion.value
  if (!question) return []
  if (question.type === 3) {
    return [
      { key: '正确', text: '正确' },
      { key: '错误', text: '错误' }
    ]
  }
  return question.options
})

const correctKeys = computed(() => {
  const answer = currentAnswer.value?.answer
  if (!answer || !currentQuestion.value) return new Set<string>()
  if (currentQuestion.value.type === 1 || currentQuestion.value.type === 2) {
    return new Set(
      answer
        .split(',')
        .map((key) => key.trim())
        .filter(Boolean)
    )
  }
  return new Set([answer])
})

const isLastQuestion = computed(
  () => !!session.value && session.value.current >= session.value.questions.length - 1
)

const passed = computed(() => (currentAnswer.value?.score ?? 0) >= 6)

const modeDialogTitle = computed(() => {
  const target = modeTarget.value
  if (!target) return '刷题练习'
  if (target.type === 'restart') return target.title
  if (target.request.source === 'question') return '单题练习'
  if (target.request.source === 'wrong_redo') return '错题重做'
  return session.value?.title || '刷题练习'
})

const modeDialogCount = computed(() => {
  const target = modeTarget.value
  if (!target) return '—'
  if (target.type === 'restart') return `${target.questions.length} 题`
  if (target.request.source === 'question') return '1 题'
  return `${selectedCount.value} 题`
})

const showCountSelector = computed(() => {
  const target = modeTarget.value
  return Boolean(target && target.type === 'new' && target.request.source !== 'question')
})

const resumeAnsweredCount = computed(() => {
  const snapshot = resumeSnapshot.value
  if (!snapshot) return 0
  return snapshot.questions.filter((question) => snapshot.answers[question.id]?.submitted).length
})

const TYPE_LABELS: Record<number, string> = { 1: '单选', 2: '多选', 3: '判断', 4: '简答' }
const DIFFICULTY_LABELS: Record<number, string> = { 1: '简单', 2: '中等', 3: '困难' }

onMounted(() => {
  document.addEventListener('keydown', onKeydown)
  boot()
})

onBeforeUnmount(() => {
  document.removeEventListener('keydown', onKeydown)
  stopTimer()
})

function boot(): void {
  const request = buildRequestFromQuery()
  const saved = practiceStore.load()
  if (saved) {
    pendingRequest.value = request
    resumeSnapshot.value = saved
    resumeVisible.value = true
    return
  }

  if (!request) {
    if (route.query.continue === '1') {
      ElMessage.info('暂无未完成的练习')
    } else {
      ElMessage.info('请先从题库选择要练习的题目')
    }
    void router.replace('/bank')
    return
  }

  const presetMode = presetModeFromQuery()
  if (presetMode !== null) {
    void beginPractice(request, presetMode)
    return
  }

  modeTarget.value = { type: 'new', request }
  selectedCount.value = normalizeCountSelection(request.count)
  modeCommittedFlag = false
  modeModalVisible.value = true
}

function normalizeCountSelection(count?: number): number {
  if (!count) return 50
  if (COUNT_OPTIONS.includes(count)) return count
  return Math.min(50, Math.max(1, count))
}

function buildRequestFromQuery(): PortalPracticeStartRequest | null {
  const source = queryString('source')
  const questionId = queryInt('questionId')
  const stageId = queryInt('stageId')
  const subjectId = queryInt('subjectId')

  if (source === 'question' && questionId) {
    return { source: 'question', questionId, count: 1 }
  }
  if (source === 'stage' && stageId) {
    return { source: 'subject', subjectId, stageId }
  }
  if (source === 'wrong_redo') {
    return { source: 'wrong_redo' }
  }
  const mode = queryString('mode')
  if (mode === 'random' || mode === 'sequence') {
    return { source: 'subject', count: queryInt('count') }
  }
  return null
}

function presetModeFromQuery(): number | null {
  const mode = queryString('mode')
  if (mode === 'random') return MODE_RANDOM
  if (mode === 'sequence') return MODE_SEQUENTIAL
  return null
}

function queryString(name: string): string | undefined {
  const value = route.query[name]
  return typeof value === 'string' ? value : undefined
}

function queryInt(name: string): number | undefined {
  const raw = queryString(name)
  if (!raw) return undefined
  const value = Number(raw)
  return Number.isInteger(value) && value > 0 ? value : undefined
}

function scopeOf(request: PortalPracticeStartRequest): PracticeScope | null {
  if (request.source === 'question' && request.questionId) {
    return { type: 'question', questionId: request.questionId }
  }
  if (request.source === 'wrong_redo') {
    return { type: 'wrong_redo' }
  }
  if (request.source === 'subject') {
    return request.stageId
      ? { type: 'stage', stageId: request.stageId, subjectId: request.subjectId }
      : { type: 'all' }
  }
  return null
}

/* ---------------- 开始 / 断点续练 ---------------- */

async function beginPractice(request: PortalPracticeStartRequest, mode: number): Promise<void> {
  modeSubmitting.value = true
  modeCommittedFlag = true
  try {
    const practiceId = newId()
    const response = await startPortalPractice({ ...request, mode, practiceId })
    if (!response.questions.length) {
      ElMessage.warning('暂无可练习的题目')
      void router.replace('/bank')
      return
    }
    practiceStore.init(
      response.practiceId || practiceId,
      response.title,
      mode,
      response.questions,
      scopeOf(request)
    )
    questionStartedAt = Date.now()
    startTimer()
    modeModalVisible.value = false
  } catch {
    modeModalVisible.value = false
    void router.replace('/bank')
  } finally {
    modeSubmitting.value = false
  }
}

function startNewWithMode(mode: number): void {
  const target = modeTarget.value
  if (!target || modeSubmitting.value) return
  if (target.type === 'new') {
    const request =
      target.request.source === 'question'
        ? target.request
        : { ...target.request, count: selectedCount.value }
    void beginPractice(request, mode)
    return
  }
  startRestartSession(target.questions, target.title, mode, target.scope)
}

function startRestartSession(
  questions: PortalPracticeQuestion[],
  title: string,
  mode: number,
  scope: PracticeScope | null
): void {
  const ordered = questions.slice()
  if (mode === MODE_RANDOM) {
    shuffle(ordered)
  }
  modeCommittedFlag = true
  practiceStore.init(newId(), title, mode, ordered, scope)
  questionStartedAt = Date.now()
  startTimer()
  modeModalVisible.value = false
}

function continueSaved(): void {
  resumeVisible.value = false
  pendingRequest.value = null
  questionStartedAt = Date.now()
  startTimer()
  ElMessage.success('已恢复上次的练习进度')
}

function restartSaved(): void {
  const saved = resumeSnapshot.value
  const request = pendingRequest.value
  resumeVisible.value = false
  stopTimer()
  pendingRequest.value = null
  practiceStore.clear()

  // 从题库带着新的阶段/单题选择进来：按当前选择重新组卷，而不是沿用旧题集
  if (request) {
    modeTarget.value = { type: 'new', request }
    selectedCount.value = normalizeCountSelection(request.count)
    modeCommittedFlag = false
    modeModalVisible.value = true
    return
  }

  if (!saved) {
    void router.replace('/bank')
    return
  }
  modeTarget.value = {
    type: 'restart',
    questions: saved.questions,
    title: saved.title,
    scope: saved.scope ?? null
  }
  modeCommittedFlag = false
  modeModalVisible.value = true
}

function handleModeClosed(): void {
  if (!modeCommittedFlag) {
    stopTimer()
    void router.replace('/bank')
  }
}

/* ---------------- 计时 ---------------- */

function startTimer(): void {
  stopTimer()
  timer = window.setInterval(() => {
    if (!session.value) return
    session.value.elapsed += 1
    if (session.value.elapsed % 10 === 0) practiceStore.persist()
  }, 1000)
}

function stopTimer(): void {
  if (timer) {
    window.clearInterval(timer)
    timer = 0
  }
}

function formatElapsed(seconds: number): string {
  const hours = Math.floor(seconds / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  const rest = seconds % 60
  return [hours, minutes, rest].map((part) => String(part).padStart(2, '0')).join(':')
}

/* ---------------- 作答 ---------------- */

function chooseOption(key: string): void {
  const question = currentQuestion.value
  const answer = currentAnswer.value
  if (!question || !answer || answer.submitted || answer.grading) {
    if (answer?.submitted) ElMessage.warning('本题已批改，不能修改答案')
    return
  }
  if (question.type === 2) {
    const index = answer.selected.indexOf(key)
    if (index >= 0) {
      answer.selected.splice(index, 1)
    } else {
      answer.selected.push(key)
    }
    practiceStore.persist()
    return
  }
  answer.selected = [key]
  practiceStore.persist()
  void submitAnswer(question, key)
}

function submitMultiple(): void {
  const question = currentQuestion.value
  const answer = currentAnswer.value
  if (!question || !answer || answer.submitted || answer.grading) return
  if (answer.selected.length === 0) {
    ElMessage.warning('请至少选择一个选项')
    return
  }
  void submitAnswer(question, answer.selected.slice().sort().join(','))
}

function submitShort(): void {
  const question = currentQuestion.value
  const answer = currentAnswer.value
  if (!question || !answer || answer.submitted || answer.grading) return
  const text = answer.shortText.trim()
  if (!text) {
    ElMessage.warning('请先输入你的回答')
    return
  }
  void submitAnswer(question, text)
}

async function submitAnswer(question: PortalPracticeQuestion, answerText: string): Promise<void> {
  const answer = session.value?.answers[question.id]
  if (!session.value || !answer || answer.submitted || answer.grading) return
  // 所有题型均加锁，避免快速重复点击产生重复作答记录；仅简答展示 AI 批改动画
  answer.grading = true
  practiceStore.persist()
  try {
    const response = await submitPortalPractice(
      session.value.practiceId,
      [
        {
          questionId: question.id,
          answer: answerText,
          durationSeconds: Math.max(0, Math.floor((Date.now() - questionStartedAt) / 1000))
        }
      ],
      session.value.mode
    )
    const result = response.results[0]
    if (result) {
      applyResult(answer, result)
      const completedNow = markCompletedIfAllAnswered()
      if (completedNow) {
        ElMessage.success('本轮练习已完成，已记录阶段完成')
      } else if (question.type === 4) {
        if (result.isCorrect) {
          ElMessage.success(`AI 批改完成：${result.score} / 10 分`)
        } else {
          ElMessage.warning(`AI 批改完成：${result.score} / 10 分`)
        }
      } else if (result.isCorrect) {
        ElMessage.success('回答正确')
      } else {
        ElMessage.error('回答错误，看看解析吧')
      }
    }
  } catch {
    // 全局拦截器已提示；恢复可作答状态
  } finally {
    answer.grading = false
    practiceStore.persist()
  }
}

function applyResult(answer: LocalAnswer, result: PortalPracticeResult): void {
  answer.submitted = true
  answer.correct = result.isCorrect
  answer.score = result.score
  answer.answer = result.answer
  answer.analysis = result.analysis
  answer.feedback = result.aiFeedback
  answer.degraded = result.degraded
  answer.showAnalysis = true
}

/* ---------------- 解析 ---------------- */

async function toggleAnalysis(): Promise<void> {
  const question = currentQuestion.value
  const answer = currentAnswer.value
  if (!question || !answer) return
  if (question.type === 4 && !answer.submitted) {
    ElMessage.warning('请先提交简答题答案，再查看解析')
    return
  }
  if (answer.revealing) return
  if (answer.submitted) {
    answer.showAnalysis = !answer.showAnalysis
    practiceStore.persist()
    return
  }
  if (answer.showAnalysis) {
    answer.showAnalysis = false
    practiceStore.persist()
    return
  }
  if (!answer.revealed && !answer.revealing) {
    answer.revealing = true
    try {
      const detail = await getPortalQuestionDetail(question.id)
      answer.answer = detail.answer
      answer.analysis = detail.analysis
      answer.revealed = true
    } catch {
      return
    } finally {
      answer.revealing = false
    }
  }
  answer.showAnalysis = true
  practiceStore.persist()
}

/* ---------------- 导航 ---------------- */

function blockedByShort(): boolean {
  const question = currentQuestion.value
  const answer = currentAnswer.value
  if (question && question.type === 4 && answer && !answer.submitted) {
    ElMessage.warning('当前简答题还未提交，请先提交答案')
    return true
  }
  return false
}

function goTo(index: number): void {
  if (!session.value || index < 0 || index >= session.value.questions.length) return
  session.value.current = index
  questionStartedAt = Date.now()
  practiceStore.persist()
  scrollTop()
}

function prevQuestion(): void {
  if (!session.value || session.value.current === 0) return
  goTo(session.value.current - 1)
}

function jumpTo(index: number): void {
  if (!session.value || index === session.value.current) return
  if (blockedByShort()) return
  goTo(index)
}

function nextQuestion(): void {
  if (!session.value) return
  if (blockedByShort()) return
  if (isLastQuestion.value) {
    void endPractice()
    return
  }
  goTo(session.value.current + 1)
}

function scrollTop(): void {
  document.querySelector('.practice-main-scroll')?.scrollTo({ top: 0 })
}

async function endPractice(): Promise<void> {
  if (!session.value) return
  const unansweredShort = session.value.questions.findIndex(
    (question) => question.type === 4 && !session.value?.answers[question.id]?.submitted
  )
  if (unansweredShort >= 0 && unansweredShort !== session.value.current) {
    session.value.current = unansweredShort
    questionStartedAt = Date.now()
    practiceStore.persist()
    scrollTop()
    ElMessage.warning('还有简答题未提交，已为你跳转到该题；再次点击结束练习可确认结束')
    return
  }
  const unanswered = totalCount.value - answeredCount.value
  const message =
    unanswered > 0
      ? `本次练习共 ${totalCount.value} 道题，还有 ${unanswered} 道题未完成。结束后将清除本地练习进度，已答内容不会保留。`
      : `本次练习共 ${totalCount.value} 道题，已全部完成。确定结束并返回题库吗？`
  try {
    await ElMessageBox.confirm(`${message} 本次用时 ${formatElapsed(session.value.elapsed)}。`, '结束本次练习？', {
      confirmButtonText: '结束练习',
      cancelButtonText: '继续练习',
      type: 'warning'
    })
  } catch {
    return
  }
  const fullyCompleted = unanswered === 0 && totalCount.value > 0
  stopTimer()
  markCompletedIfAllAnswered()
  practiceStore.clear()
  ElMessage.success(fullyCompleted ? '本次练习已完成' : '本次练习已结束')
  void router.push('/bank')
}

function backToBank(): void {
  markCompletedIfAllAnswered()
  practiceStore.persist()
  stopTimer()
  void router.push('/bank')
}

/** 全部题目均已提交时立即记录阶段完成，不依赖用户是否点了「结束练习」。 */
function markCompletedIfAllAnswered(): boolean {
  if (!session.value || totalCount.value === 0 || answeredCount.value < totalCount.value) {
    return false
  }
  const scope = session.value.scope
  if (scope?.type !== 'stage') {
    return false
  }
  practiceStore.markStageCompleted(studentId.value, scope.stageId)
  return true
}

/* ---------------- 键盘快捷键 ---------------- */

function onKeydown(event: KeyboardEvent): void {
  if (!session.value || resumeVisible.value || modeModalVisible.value || shortcutsVisible.value) return
  const target = event.target as HTMLElement | null
  const tag = (target?.tagName ?? '').toLowerCase()
  if (tag === 'input' || tag === 'textarea' || target?.isContentEditable) return

  if (event.key === 'ArrowLeft') {
    event.preventDefault()
    prevQuestion()
  } else if (event.key === 'ArrowRight') {
    event.preventDefault()
    nextQuestion()
  } else if (event.key === 'Enter') {
    event.preventDefault()
    const question = currentQuestion.value
    const answer = currentAnswer.value
    if (!question || !answer) return
    if (question.type === 4 && !answer.submitted) {
      document.querySelector<HTMLTextAreaElement>('#shortAnswerInput')?.focus()
    } else if (question.type === 2 && !answer.submitted) {
      submitMultiple()
    } else {
      nextQuestion()
    }
  } else if (event.key === '?') {
    event.preventDefault()
    shortcutsVisible.value = true
  }
}

/* ---------------- 工具 ---------------- */

function sheetClass(index: number): string {
  if (!session.value) return ''
  const question = session.value.questions[index]
  const answer = session.value.answers[question.id]
  const classes: string[] = []
  if (index === session.value.current) classes.push('is-current')
  if (answer?.submitted) {
    classes.push(answer.correct ? 'is-correct' : 'is-wrong')
  } else if ((answer?.selected.length ?? 0) > 0 || (answer?.shortText.length ?? 0) > 0) {
    classes.push('is-answered')
  }
  return classes.join(' ')
}

function optionState(key: string): string {
  const answer = currentAnswer.value
  if (!answer) return ''
  const classes: string[] = []
  if (!answer.submitted && answer.selected.includes(key)) classes.push('is-selected')
  if (answer.submitted) {
    classes.push('is-locked')
    if (correctKeys.value.has(key)) {
      classes.push('is-correct')
    } else if (answer.selected.includes(key)) {
      classes.push('is-wrong')
    }
  }
  return classes.join(' ')
}

function answerTextOf(answer: LocalAnswer | null, type: number): string {
  if (!answer) return '未作答'
  if (type === 4) return answer.shortText || '未作答'
  if (answer.selected.length === 0) return '未作答'
  return answer.selected.join('、')
}

function correctAnswerText(answer: LocalAnswer | null, type: number): string {
  if (!answer?.answer) return '—'
  if (type === 1 || type === 2) return answer.answer.split(',').join('、')
  return answer.answer
}

function typeLabel(type: number): string {
  return TYPE_LABELS[type] ?? '题目'
}

function difficultyLabel(difficulty: number): string {
  return DIFFICULTY_LABELS[difficulty] ?? '—'
}

function tagsOf(tags: string | null): string[] {
  if (!tags) return []
  return tags
    .split(/[,，、;；]/)
    .map((tag) => tag.trim())
    .filter(Boolean)
    .slice(0, 3)
}

function keyPointClass(point: string): string {
  if (point.startsWith('✓')) return 'hit'
  if (point.startsWith('✗')) return 'miss'
  return ''
}

function newId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`
}

function shuffle<T>(items: T[]): void {
  for (let index = items.length - 1; index > 0; index -= 1) {
    const swap = Math.floor(Math.random() * (index + 1))
    ;[items[index], items[swap]] = [items[swap], items[index]]
  }
}
</script>

<template>
  <div class="practice-shell">
    <header class="practice-top">
      <button class="practice-brand" type="button" @click="backToBank">
        <span class="practice-brand-mark"><AppIcon name="layers" :size="18" /></span>
        <span class="practice-brand-name">云枢<em>智学</em></span>
      </button>
      <div class="practice-top-title">
        <span>刷题练习</span>
        <b>{{ session?.title || '准备中' }}</b>
      </div>
      <div class="practice-top-actions">
        <span v-if="session" class="practice-mode-badge">
          {{ session.mode === MODE_RANDOM ? '随机练习' : '顺序练习' }}
        </span>
        <button class="btn btn-ghost btn-sm" type="button" @click="shortcutsVisible = true">
          <AppIcon name="code" :size="14" /> 快捷键 <span class="kbd">?</span>
        </button>
        <button class="btn btn-ghost btn-sm" type="button" @click="backToBank">
          <AppIcon name="arrowLeft" :size="14" /> 返回题库
        </button>
      </div>
    </header>

    <div v-if="session" class="practice-body">
      <aside class="practice-side">
        <div class="practice-side-card">
          <button class="practice-back-link" type="button" @click="backToBank">
            <AppIcon name="chevronLeft" :size="15" /> 返回题库
          </button>
          <div class="practice-side-head">
            <span>{{ session.title }}</span>
            <small>{{ answeredCount }}/{{ totalCount }} 已答</small>
          </div>
          <div class="practice-progress">
            <div class="practice-progress-bar">
              <span :style="{ width: `${progressPercent}%` }" />
            </div>
            <span class="practice-progress-text">{{ session.current + 1 }} / {{ totalCount }}</span>
          </div>
          <div class="practice-clock">
            <span><AppIcon name="clock" :size="14" /> 本次用时</span>
            <b>{{ formatElapsed(session.elapsed) }}</b>
          </div>
        </div>

        <div class="practice-side-card">
          <div class="practice-side-head">
            <span>答题卡</span>
            <small>{{ totalCount }} 题</small>
          </div>
          <div class="practice-sheet">
            <button
              v-for="(question, index) in session.questions"
              :key="question.id"
              type="button"
              class="practice-sheet-btn"
              :class="sheetClass(index)"
              :title="`第 ${index + 1} 题`"
              @click="jumpTo(index)"
            >
              {{ index + 1 }}
            </button>
          </div>
          <div class="practice-legend">
            <span><i class="legend-current" />当前</span>
            <span><i class="legend-correct" />正确</span>
            <span><i class="legend-wrong" />错误</span>
            <span><i class="legend-idle" />未作答</span>
          </div>
        </div>

        <div class="practice-side-card">
          <div class="practice-side-head"><span>操作</span></div>
          <button class="btn btn-danger-soft btn-block" type="button" @click="endPractice">
            <AppIcon name="flag" :size="15" /> 结束练习
          </button>
          <p class="practice-side-tip">
            <AppIcon name="info" :size="12" /> 进度已自动保存在本地，可随时退出。
          </p>
        </div>
      </aside>

      <main v-if="currentQuestion && currentAnswer" class="practice-main">
        <div class="practice-main-scroll">
          <div class="practice-question-head">
            <span class="practice-badge" :class="`type-${currentQuestion.type}`">
              {{ typeLabel(currentQuestion.type) }}
            </span>
            <span class="practice-badge" :class="`diff-${currentQuestion.difficulty}`">
              {{ difficultyLabel(currentQuestion.difficulty) }}
            </span>
            <span class="practice-crumb">
              {{ currentQuestion.subjectName }} · {{ currentQuestion.stageName }}
            </span>
            <span class="practice-index">第 {{ session.current + 1 }} / {{ totalCount }} 题</span>
          </div>

          <div class="practice-stem">
            {{ currentQuestion.content }}
            <span v-for="tag in tagsOf(currentQuestion.tags)" :key="tag" class="practice-topic-tag">
              {{ tag }}
            </span>
          </div>

          <div v-if="currentQuestion.type === 4" class="practice-short">
            <div v-if="currentAnswer.grading" class="practice-grading">
              <span class="practice-grading-orb" aria-hidden="true" />
              <b>AI 正在批改你的答案…</b>
              <p>正在分析回答结构、匹配关键点并生成评分</p>
              <div class="practice-grading-steps">
                <span class="on">分析回答</span><i>·</i><span>匹配关键点</span><i>·</i>
                <span>生成评分</span>
              </div>
            </div>
            <template v-else-if="currentAnswer.submitted">
              <textarea class="practice-textarea" readonly :value="currentAnswer.shortText" />
              <div class="practice-short-meta">
                <span>已提交 · AI 已评分</span>
                <span>{{ currentAnswer.shortText.length }} 字</span>
              </div>
            </template>
            <template v-else>
              <textarea
                id="shortAnswerInput"
                v-model="currentAnswer.shortText"
                class="practice-textarea"
                placeholder="请写下你的回答，尽量覆盖关键点与具体做法…"
                @input="practiceStore.persist()"
              />
              <div class="practice-short-meta">
                <span>AI 将按关键点覆盖度评分（满分 10 分，≥6 分通过）</span>
                <span>{{ currentAnswer.shortText.length }} 字</span>
              </div>
              <div class="practice-submit-row">
                <button class="btn btn-primary" type="button" @click="submitShort">
                  <AppIcon name="sparkles" :size="14" /> 提交答案
                </button>
              </div>
            </template>
          </div>

          <div v-else class="practice-options">
            <button
              v-for="option in currentOptions"
              :key="option.key"
              type="button"
              class="practice-option"
              :class="optionState(option.key)"
              @click="chooseOption(option.key)"
            >
              <span class="practice-option-key">{{ option.key }}</span>
              <span class="practice-option-text">{{ option.text }}</span>
              <span v-if="correctKeys.has(option.key) && currentAnswer.submitted" class="practice-option-tag">
                正确答案
              </span>
              <AppIcon
                v-if="correctKeys.has(option.key) && currentAnswer.submitted"
                name="check"
                :size="16"
                class="practice-option-icon"
              />
              <AppIcon
                v-else-if="currentAnswer.selected.includes(option.key)"
                :name="currentAnswer.submitted ? 'x' : 'check'"
                :size="16"
                class="practice-option-icon"
              />
            </button>
            <div v-if="currentQuestion.type === 2 && !currentAnswer.submitted" class="practice-multi">
              <p><AppIcon name="info" :size="13" /> 多选题：可选择多个选项，选择完成后点击「提交答案」</p>
              <button
                class="btn btn-primary"
                type="button"
                :disabled="currentAnswer.selected.length === 0"
                @click="submitMultiple"
              >
                <AppIcon name="check" :size="14" /> 提交答案
              </button>
            </div>
            <div v-else class="practice-multi">
              <p>
                <AppIcon name="info" :size="13" />
                {{ currentAnswer.submitted ? '本题已作答，不可修改' : '选择后立即判分' }}
              </p>
            </div>
          </div>

          <div
            v-if="currentQuestion.type === 4 && currentAnswer.grading"
            class="practice-analysis-placeholder"
          />

          <template v-else-if="currentAnswer.showAnalysis">
            <div v-if="currentQuestion.type === 4 && currentAnswer.submitted" class="practice-score-card">
              <div class="practice-score-head">
                <span class="practice-score-num" :class="{ fail: !passed }">
                  {{ currentAnswer.score }}<small>/10</small>
                </span>
                <div class="practice-score-info">
                  <b>AI 评分结果</b>
                  <span>{{ passed ? '本题通过（≥6 分）' : '未通过（<6 分），建议复盘后重做' }}</span>
                </div>
                <span class="practice-score-tag" :class="passed ? 'pass' : 'fail'">
                  {{ passed ? '已通过' : '未通过' }}
                </span>
              </div>
              <div class="practice-score-sec">
                <h5><AppIcon name="message" :size="13" /> 评语</h5>
                <p>{{ currentAnswer.feedback?.feedback || '暂无评语' }}</p>
              </div>
              <div class="practice-score-sec">
                <h5><AppIcon name="checkCircle" :size="13" /> 关键点</h5>
                <ul class="practice-key-points">
                  <li
                    v-for="point in currentAnswer.feedback?.keyPoints || []"
                    :key="point"
                    :class="keyPointClass(point)"
                  >
                    <AppIcon name="check" :size="14" />
                    <span>{{ point }}</span>
                  </li>
                </ul>
              </div>
              <div class="practice-score-sec">
                <h5><AppIcon name="book" :size="13" /> 参考答案</h5>
                <p class="practice-reference">
                  {{ currentAnswer.feedback?.reference || currentAnswer.answer || '—' }}
                </p>
              </div>
              <div v-if="currentAnswer.degraded" class="practice-degraded">
                <AppIcon name="alert" :size="14" />
                AI 批改暂不可用，当前为关键词参考评分，建议人工复核。
              </div>
            </div>

            <div class="practice-analysis-card">
              <div class="practice-analysis-head">
                <span><AppIcon name="sparkles" :size="14" /> 答案解析</span>
                <span
                  class="practice-result-badge"
                  :class="
                    currentAnswer.submitted
                      ? currentAnswer.correct
                        ? 'ok'
                        : 'no'
                      : 'skip'
                  "
                >
                  {{ currentAnswer.submitted ? (currentAnswer.correct ? '回答正确' : '回答错误') : '未作答' }}
                </span>
              </div>
              <div class="practice-analysis-body">
                <div class="practice-answer-line">
                  <b>你的答案</b>
                  <span>{{ answerTextOf(currentAnswer, currentQuestion.type) }}</span>
                </div>
                <div class="practice-answer-line">
                  <b>正确答案</b>
                  <span class="answer-value">
                    {{ correctAnswerText(currentAnswer, currentQuestion.type) }}
                  </span>
                </div>
                <div v-if="currentAnswer.analysis" class="practice-explanation">
                  <b>解析：</b>{{ currentAnswer.analysis }}
                </div>
              </div>
            </div>
          </template>
        </div>

        <footer class="practice-foot">
          <button
            class="btn btn-ghost"
            type="button"
            :disabled="session.current === 0"
            @click="prevQuestion"
          >
            <AppIcon name="arrowLeft" :size="15" /> 上一题
          </button>
          <div class="practice-foot-mid">
            <button
              v-if="!currentAnswer.submitted"
              class="btn btn-ghost"
              type="button"
              @click="toggleAnalysis"
            >
              <AppIcon name="eye" :size="15" />
              {{ currentAnswer.showAnalysis ? '收起解析' : '查看解析' }}
            </button>
            <span v-else class="practice-foot-done">
              <AppIcon name="checkCircle" :size="15" /> 解析已展开
            </span>
          </div>
          <button class="btn btn-primary" type="button" @click="nextQuestion">
            {{ isLastQuestion ? '完成' : '下一题' }} <AppIcon name="arrowRight" :size="15" />
          </button>
        </footer>
      </main>
    </div>

    <div v-else class="practice-empty">
      <span class="practice-empty-emoji">📚</span>
      <p>正在打开练习…</p>
    </div>

    <el-dialog
      v-model="modeModalVisible"
      title="选择练习模式"
      width="460px"
      append-to-body
      :close-on-click-modal="false"
      :show-close="true"
      @closed="handleModeClosed"
    >
      <p class="practice-dialog-desc">本次练习：{{ modeDialogTitle }} · {{ modeDialogCount }}</p>
      <div v-if="showCountSelector" class="practice-count">
        <div class="practice-count-head">
          <span>题目数量</span>
          <small>候选不足时按实际数量出卷</small>
        </div>
        <div class="practice-count-options">
          <button
            v-for="count in COUNT_OPTIONS"
            :key="count"
            type="button"
            class="practice-count-btn"
            :class="{ active: selectedCount === count }"
            :disabled="modeSubmitting"
            @click="selectedCount = count"
          >
            {{ count }} 题
          </button>
        </div>
      </div>
      <div class="practice-mode-list">
        <button
          class="practice-mode-option"
          type="button"
          :disabled="modeSubmitting"
          @click="startNewWithMode(MODE_SEQUENTIAL)"
        >
          <span class="practice-mode-icon"><AppIcon name="list" :size="20" /></span>
          <span class="practice-mode-text">
            <b>顺序练习</b>
            <p>按题库原有顺序逐题作答，适合系统学习</p>
          </span>
          <AppIcon name="chevronRight" :size="17" />
        </button>
        <button
          class="practice-mode-option"
          type="button"
          :disabled="modeSubmitting"
          @click="startNewWithMode(MODE_RANDOM)"
        >
          <span class="practice-mode-icon random"><AppIcon name="zap" :size="20" /></span>
          <span class="practice-mode-text">
            <b>随机练习</b>
            <p>打乱题目顺序，适合快速检验掌握程度</p>
          </span>
          <AppIcon name="chevronRight" :size="17" />
        </button>
      </div>
      <div class="practice-tip">
        <AppIcon name="info" :size="15" />
        <span>练习进度会自动保存，中途退出后再次进入可以选择继续。</span>
      </div>
      <template #footer>
        <button class="btn btn-ghost" type="button" @click="modeModalVisible = false">
          取消，返回题库
        </button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="resumeVisible"
      title="检测到未完成的练习"
      width="480px"
      append-to-body
      :close-on-click-modal="false"
      :close-on-press-escape="false"
      :show-close="false"
    >
      <p class="practice-dialog-desc">我们保留了你的答题进度与用时</p>
      <div v-if="resumeSnapshot" class="practice-resume-card">
        <span class="practice-resume-icon"><AppIcon name="book" :size="21" /></span>
        <div>
          <b>{{ resumeSnapshot.title }}</b>
          <p>
            {{ resumeSnapshot.mode === MODE_RANDOM ? '随机练习' : '顺序练习' }} · 已完成
            {{ resumeAnsweredCount }} / {{ resumeSnapshot.questions.length }} 题 · 用时
            {{ formatElapsed(resumeSnapshot.elapsed) }}
          </p>
        </div>
      </div>
      <div class="practice-tip">
        <AppIcon name="info" :size="15" />
        <span>选择「重新开始」将清空本次练习的进度与作答记录。</span>
      </div>
      <template #footer>
        <button class="btn btn-ghost" type="button" @click="restartSaved">重新开始</button>
        <button class="btn btn-primary" type="button" @click="continueSaved">
          <AppIcon name="play" :size="14" /> 继续练习
        </button>
      </template>
    </el-dialog>

    <el-dialog v-model="shortcutsVisible" title="快捷键" width="380px" append-to-body>
      <div class="practice-shortcuts">
        <div><span>上一题</span><span class="kbd">←</span></div>
        <div><span>下一题</span><span class="kbd">→</span></div>
        <div><span>提交答案 / 下一题</span><span class="kbd">Enter</span></div>
        <div><span>显示快捷键面板</span><span class="kbd">?</span></div>
      </div>
      <div class="practice-tip">
        <AppIcon name="info" :size="15" />
        <span>在输入框中输入时，方向键与回车不会触发快捷键。</span>
      </div>
      <template #footer>
        <button class="btn btn-ghost" type="button" @click="shortcutsVisible = false">知道了</button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.practice-shell {
  display: flex;
  flex-direction: column;
  height: 100vh;
  overflow: hidden;
  background: var(--bg);
}

.practice-top {
  display: flex;
  align-items: center;
  gap: 18px;
  height: 64px;
  flex: none;
  padding: 0 22px;
  background: #fff;
  border-bottom: 1px solid var(--line);
  z-index: 10;
}

.practice-brand {
  display: inline-flex;
  align-items: center;
  gap: 9px;
  border: none;
  background: transparent;
  font: inherit;
  cursor: pointer;
}

.practice-brand-mark {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 10px;
  background: var(--primary);
  color: #fff;
}

.practice-brand-name {
  font-size: 16px;
  font-weight: 800;
  color: var(--ink);
}

.practice-brand-name em {
  color: var(--primary);
  font-style: normal;
}

.practice-top-title {
  display: flex;
  align-items: baseline;
  gap: 8px;
  min-width: 0;
  font-size: 13px;
  color: var(--text-3);
}

.practice-top-title b {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 14px;
  color: var(--ink);
}

.practice-top-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.practice-mode-badge {
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--primary-soft);
  color: var(--primary);
  font-size: 12px;
  font-weight: 600;
}

.practice-body {
  display: grid;
  grid-template-columns: 288px minmax(0, 1fr);
  flex: 1;
  min-height: 0;
}

.practice-side {
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow-y: auto;
  padding: 16px;
  border-right: 1px solid var(--line);
  background: #fbfcfe;
}

.practice-side-card {
  padding: 14px;
  border: 1px solid var(--line-2);
  border-radius: 14px;
  background: #fff;
  box-shadow: var(--shadow-xs);
}

.practice-back-link {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  margin-bottom: 6px;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--text-3);
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}

.practice-back-link:hover {
  color: var(--primary);
}

.practice-side-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 13.5px;
  font-weight: 700;
  color: var(--ink);
}

.practice-side-head small {
  font-size: 11px;
  font-weight: 500;
  color: var(--text-3);
}

.practice-progress {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
}

.practice-progress-bar {
  flex: 1;
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--bg-2);
}

.practice-progress-bar span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, var(--primary), #7c3aed);
  transition: width 0.2s var(--ease);
}

.practice-progress-text {
  font-size: 12px;
  font-weight: 600;
  color: var(--text-3);
  white-space: nowrap;
}

.practice-clock {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg);
}

.practice-clock span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--text-3);
}

.practice-clock b {
  font-family: var(--mono);
  font-size: 14px;
  color: var(--ink);
}

.practice-sheet {
  display: grid;
  grid-template-columns: repeat(6, 1fr);
  gap: 6px;
  margin-top: 12px;
}

.practice-sheet-btn {
  height: 30px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #fff;
  color: var(--text-2);
  font: inherit;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.15s var(--ease);
}

.practice-sheet-btn:hover {
  border-color: var(--primary-200);
  color: var(--primary);
}

.practice-sheet-btn.is-answered {
  border-color: var(--primary-200);
  background: var(--primary-soft);
  color: var(--primary);
}

.practice-sheet-btn.is-current {
  border-color: var(--primary);
  background: var(--primary);
  color: #fff;
}

.practice-sheet-btn.is-correct {
  border-color: #10b981;
  background: #10b981;
  color: #fff;
}

.practice-sheet-btn.is-wrong {
  border-color: #ef4444;
  background: #ef4444;
  color: #fff;
}

.practice-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 12px;
  font-size: 11px;
  color: var(--text-3);
}

.practice-legend span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.practice-legend i {
  display: inline-block;
  width: 9px;
  height: 9px;
  border-radius: 3px;
  border: 1px solid var(--line);
  background: #fff;
}

.practice-legend .legend-current {
  border-color: var(--primary);
  background: var(--primary);
}

.practice-legend .legend-correct {
  border-color: #10b981;
  background: #10b981;
}

.practice-legend .legend-wrong {
  border-color: #ef4444;
  background: #ef4444;
}

.practice-side-tip {
  display: flex;
  align-items: flex-start;
  gap: 4px;
  margin: 10px 0 0;
  font-size: 11px;
  color: var(--text-3);
  line-height: 1.5;
}

.practice-main {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.practice-main-scroll {
  flex: 1;
  overflow-y: auto;
  padding: 26px 34px 20px;
}

.practice-question-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.practice-badge {
  display: inline-flex;
  align-items: center;
  height: 23px;
  padding: 0 9px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
}

.practice-badge.type-1 {
  background: #eef2ff;
  color: #4f46e5;
}

.practice-badge.type-2 {
  background: #ecfeff;
  color: #0891b2;
}

.practice-badge.type-3 {
  background: #ecfdf5;
  color: #059669;
}

.practice-badge.type-4 {
  background: #fff7ed;
  color: #ea580c;
}

.practice-badge.diff-1 {
  background: #f0fdf4;
  color: #16a34a;
}

.practice-badge.diff-2 {
  background: #fffbeb;
  color: #d97706;
}

.practice-badge.diff-3 {
  background: #fef2f2;
  color: #dc2626;
}

.practice-crumb {
  font-size: 12px;
  color: var(--text-3);
}

.practice-index {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-3);
}

.practice-stem {
  margin: 18px 0 22px;
  font-size: 19px;
  font-weight: 600;
  line-height: 1.7;
  color: var(--ink);
  white-space: pre-wrap;
}

.practice-topic-tag {
  display: inline-block;
  margin-left: 8px;
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--bg);
  color: var(--text-3);
  font-size: 11px;
  font-weight: 500;
  vertical-align: middle;
}

.practice-options {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.practice-option {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  width: 100%;
  padding: 14px 16px;
  border: 1.5px solid var(--line);
  border-radius: 12px;
  background: #fff;
  color: var(--text);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: all 0.16s var(--ease);
}

.practice-option:hover:not(.is-locked) {
  border-color: var(--primary-200);
  background: #fbfbff;
}

.practice-option.is-selected {
  border-color: var(--primary);
  background: var(--primary-soft);
}

.practice-option.is-correct {
  border-color: #10b981;
  background: var(--success-soft);
}

.practice-option.is-wrong {
  border-color: #ef4444;
  background: var(--danger-soft);
}

.practice-option.is-locked {
  cursor: default;
}

.practice-option-key {
  display: grid;
  place-items: center;
  width: 26px;
  height: 26px;
  flex: none;
  border-radius: 7px;
  background: var(--bg);
  color: var(--text-2);
  font-size: 12px;
  font-weight: 700;
}

.practice-option.is-selected .practice-option-key {
  background: var(--primary);
  color: #fff;
}

.practice-option.is-correct .practice-option-key {
  background: #10b981;
  color: #fff;
}

.practice-option.is-wrong .practice-option-key {
  background: #ef4444;
  color: #fff;
}

.practice-option-text {
  flex: 1;
  font-size: 14px;
  line-height: 1.7;
  padding-top: 2px;
}

.practice-option-tag {
  flex: none;
  padding: 2px 7px;
  border-radius: 5px;
  background: #10b981;
  color: #fff;
  font-size: 10px;
  margin-top: 3px;
}

.practice-option-icon {
  flex: none;
  margin-top: 5px;
  color: var(--text-3);
}

.practice-option.is-correct .practice-option-icon {
  color: #10b981;
}

.practice-option.is-wrong .practice-option-icon {
  color: #ef4444;
}

.practice-multi {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-top: 4px;
}

.practice-multi p {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin: 0;
  font-size: 12px;
  color: var(--text-3);
}

.practice-short {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.practice-textarea {
  width: 100%;
  min-height: 190px;
  padding: 14px 16px;
  border: 1.5px solid var(--line);
  border-radius: 12px;
  background: #fff;
  color: var(--text);
  font: inherit;
  font-size: 14px;
  line-height: 1.75;
  resize: vertical;
}

.practice-textarea:focus {
  outline: none;
  border-color: var(--primary);
  box-shadow: var(--ring);
}

.practice-textarea[readonly] {
  background: #fafbfd;
  color: var(--text-2);
}

.practice-short-meta {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  font-size: 12px;
  color: var(--text-3);
}

.practice-submit-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 4px;
}

.practice-grading {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 46px 20px;
  border: 1px dashed var(--primary-200);
  border-radius: 16px;
  background: linear-gradient(180deg, #fbfbff, #f6f7ff);
  text-align: center;
}

.practice-grading-orb {
  width: 52px;
  height: 52px;
  margin-bottom: 8px;
  border-radius: 50%;
  background: conic-gradient(from 0deg, var(--primary), #06b6d4, var(--primary));
  animation: practice-spin 1.1s linear infinite;
  box-shadow: 0 0 0 8px rgba(79, 70, 229, 0.08);
}

.practice-grading b {
  font-size: 15px;
  color: var(--ink);
}

.practice-grading p {
  margin: 0;
  font-size: 12px;
  color: var(--text-3);
}

.practice-grading-steps {
  display: flex;
  align-items: center;
  gap: 7px;
  margin-top: 8px;
  font-size: 11px;
  color: var(--text-3);
}

.practice-grading-steps .on {
  color: var(--primary);
  font-weight: 600;
}

.practice-grading-steps i {
  font-style: normal;
  color: var(--line);
}

@keyframes practice-spin {
  to {
    transform: rotate(360deg);
  }
}

.practice-analysis-placeholder {
  height: 8px;
}

.practice-score-card {
  margin-top: 22px;
  padding: 18px 20px;
  border: 1px solid var(--line-2);
  border-radius: 16px;
  background: #fff;
  box-shadow: var(--shadow-xs);
}

.practice-score-head {
  display: flex;
  align-items: center;
  gap: 14px;
  padding-bottom: 14px;
  border-bottom: 1px dashed var(--line);
}

.practice-score-num {
  font-size: 34px;
  font-weight: 800;
  line-height: 1;
  color: #10b981;
}

.practice-score-num.fail {
  color: #ef4444;
}

.practice-score-num small {
  font-size: 14px;
  font-weight: 600;
  color: var(--text-3);
}

.practice-score-info {
  flex: 1;
}

.practice-score-info b {
  display: block;
  font-size: 14px;
  color: var(--ink);
}

.practice-score-info span {
  font-size: 12px;
  color: var(--text-3);
}

.practice-score-tag {
  padding: 3px 10px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}

.practice-score-tag.pass {
  background: var(--success-soft);
  color: #059669;
}

.practice-score-tag.fail {
  background: var(--danger-soft);
  color: #dc2626;
}

.practice-score-sec {
  margin-top: 14px;
}

.practice-score-sec h5 {
  display: flex;
  align-items: center;
  gap: 5px;
  margin: 0 0 6px;
  font-size: 12px;
  color: var(--text-2);
}

.practice-score-sec p {
  margin: 0;
  font-size: 13px;
  line-height: 1.75;
  color: var(--text);
}

.practice-key-points {
  display: flex;
  flex-direction: column;
  gap: 7px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.practice-key-points li {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  font-size: 13px;
  color: var(--text);
}

.practice-key-points li svg {
  flex: none;
  margin-top: 4px;
  color: var(--text-3);
}

.practice-key-points li.hit svg,
.practice-key-points li.hit {
  color: #059669;
}

.practice-key-points li.miss svg,
.practice-key-points li.miss {
  color: #dc2626;
}

.practice-reference {
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--bg);
  white-space: pre-wrap;
}

.practice-degraded {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-top: 12px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #fffbeb;
  color: #b45309;
  font-size: 12px;
}

.practice-analysis-card {
  margin-top: 16px;
  padding: 16px 20px;
  border: 1px solid var(--line-2);
  border-radius: 16px;
  background: #fff;
  box-shadow: var(--shadow-xs);
}

.practice-analysis-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding-bottom: 10px;
  border-bottom: 1px dashed var(--line);
  font-size: 13px;
  font-weight: 700;
  color: var(--ink);
}

.practice-analysis-head > span:first-child {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.practice-result-badge {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}

.practice-result-badge.ok {
  background: var(--success-soft);
  color: #059669;
}

.practice-result-badge.no {
  background: var(--danger-soft);
  color: #dc2626;
}

.practice-result-badge.skip {
  background: var(--bg-2);
  color: var(--text-3);
}

.practice-analysis-body {
  display: flex;
  flex-direction: column;
  gap: 9px;
  padding-top: 12px;
}

.practice-answer-line {
  display: flex;
  gap: 10px;
  font-size: 13px;
}

.practice-answer-line b {
  flex: none;
  color: var(--text-3);
  font-weight: 500;
}

.practice-answer-line span {
  color: var(--text);
}

.practice-answer-line .answer-value {
  color: #059669;
  font-weight: 600;
}

.practice-explanation {
  margin-top: 2px;
  padding-top: 10px;
  border-top: 1px dashed var(--line-2);
  font-size: 13px;
  line-height: 1.8;
  color: var(--text);
  white-space: pre-wrap;
}

.practice-explanation b {
  color: var(--text-2);
}

.practice-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex: none;
  padding: 14px 34px;
  border-top: 1px solid var(--line);
  background: #fff;
}

.practice-foot-mid {
  display: flex;
  align-items: center;
  justify-content: center;
}

.practice-foot-done {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 12px;
  color: var(--text-3);
}

.practice-empty {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: var(--text-3);
}

.practice-empty-emoji {
  font-size: 40px;
}

.practice-dialog-desc {
  margin: 0 0 14px;
  font-size: 13px;
  color: var(--text-3);
}

.practice-count {
  margin-bottom: 14px;
  padding: 12px 14px;
  border-radius: 12px;
  background: var(--bg);
}

.practice-count-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 9px;
}

.practice-count-head span {
  font-size: 13px;
  font-weight: 600;
  color: var(--text);
}

.practice-count-head small {
  font-size: 11px;
  color: var(--text-3);
}

.practice-count-options {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.practice-count-btn {
  min-width: 64px;
  height: 32px;
  padding: 0 14px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #fff;
  color: var(--text-2);
  font: inherit;
  font-size: 12.5px;
  cursor: pointer;
  transition: all 0.16s var(--ease);
}

.practice-count-btn:hover:not(:disabled) {
  border-color: var(--primary-200);
  color: var(--primary);
}

.practice-count-btn.active {
  border-color: var(--primary);
  background: var(--primary-soft);
  color: var(--primary);
  font-weight: 600;
}

.practice-count-btn:disabled {
  opacity: 0.6;
  cursor: not-allowed;
}

.practice-mode-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.practice-mode-option {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 14px;
  border: 1.5px solid var(--line);
  border-radius: 12px;
  background: #fff;
  color: var(--text);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: all 0.16s var(--ease);
}

.practice-mode-option:hover:not(:disabled) {
  border-color: var(--primary);
  background: var(--primary-soft);
}

.practice-mode-option:disabled {
  opacity: 0.6;
  cursor: wait;
}

.practice-mode-icon {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  flex: none;
  border-radius: 11px;
  background: var(--primary-soft);
  color: var(--primary);
}

.practice-mode-icon.random {
  background: #ecfeff;
  color: #0891b2;
}

.practice-mode-text {
  flex: 1;
}

.practice-mode-text b {
  display: block;
  font-size: 14px;
  color: var(--ink);
}

.practice-mode-text p {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--text-3);
}

.practice-tip {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  margin-top: 14px;
  padding: 10px 12px;
  border-radius: 9px;
  background: var(--bg);
  color: var(--text-3);
  font-size: 12px;
  line-height: 1.6;
}

.practice-resume-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border-radius: 12px;
  background: var(--bg);
}

.practice-resume-icon {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  flex: none;
  border-radius: 12px;
  background: #fff;
  color: var(--primary);
}

.practice-resume-card b {
  font-size: 14px;
  color: var(--ink);
}

.practice-resume-card p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--text-3);
}

.practice-shortcuts {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.practice-shortcuts > div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 9px 2px;
  border-bottom: 1px dashed var(--line-2);
  font-size: 13px;
  color: var(--text-2);
}

.practice-shortcuts > div:last-child {
  border-bottom: none;
}

.kbd {
  display: inline-grid;
  place-items: center;
  min-width: 24px;
  height: 22px;
  padding: 0 6px;
  border: 1px solid var(--line);
  border-bottom-width: 2px;
  border-radius: 5px;
  background: #fff;
  color: var(--text-2);
  font-family: var(--mono);
  font-size: 11px;
}

@media (max-width: 960px) {
  .practice-body {
    grid-template-columns: 1fr;
    overflow-y: auto;
  }

  .practice-side {
    order: 2;
    border-right: none;
    border-top: 1px solid var(--line);
  }

  .practice-main {
    order: 1;
    min-height: 64vh;
  }

  .practice-main-scroll {
    padding: 20px;
  }

  .practice-foot {
    padding: 12px 20px;
  }
}

@media (max-width: 640px) {
  .practice-top {
    flex-wrap: wrap;
    height: auto;
    gap: 10px;
    padding: 10px 16px;
  }

  .practice-top-title {
    display: none;
  }

  .practice-top-actions {
    margin-left: auto;
  }

  .practice-top-actions .btn {
    padding: 0 8px;
  }

  .practice-stem {
    font-size: 17px;
  }

  .practice-sheet {
    grid-template-columns: repeat(8, 1fr);
  }

  .practice-multi {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
