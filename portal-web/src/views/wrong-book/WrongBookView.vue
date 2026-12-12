<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppIcon from '@/components/AppIcon.vue'
import { ApiError } from '@/api/request'
import {
  getPortalQuestionDetail,
  getPortalSubjects,
  getWrongBookList,
  getWrongBookStats,
  markWrongQuestionMastered,
  redoWrongQuestions,
  removeWrongQuestion,
  startPortalPractice,
  submitPortalPractice
} from '@/api/study'
import type {
  PortalPracticeQuestion,
  PortalQuestionOption,
  PortalSubject,
  PortalWrongBookListItem,
  PortalWrongBookStats,
  PortalWrongBookTopItem
} from '@/types/api'

interface RedoAnswer {
  selected: string[]
  submitted: boolean
  correct: boolean
  answer: string | null
  analysis: string | null
  submitting: boolean
  detailLoading: boolean
}

interface RedoMeta {
  id: number
  errorCount: number
  correctedCount: number | null
}

type RedoSource = { type: 'ids'; ids: number[] } | { type: 'all' }

const router = useRouter()

const STATUS_OPTIONS = [
  { value: 0, label: '全部' },
  { value: 1, label: '待复习' },
  { value: 2, label: '已掌握' }
]
const TIME_OPTIONS = [
  { value: 0, label: '全部时间' },
  { value: 7, label: '近 7 天' },
  { value: 30, label: '近 30 天' }
]
const SORT_OPTIONS = [
  { value: 'recent', label: '按最近答错' },
  { value: 'count', label: '按错误次数' }
]
const TYPE_LABELS: Record<number, string> = { 1: '单选', 2: '多选', 3: '判断', 4: '简答' }
const DIFFICULTY_LABELS: Record<number, string> = { 1: '简单', 2: '中等', 3: '困难' }
const PAGE_SIZE = 10
const MAX_REDO = 50

const stats = ref<PortalWrongBookStats | null>(null)
const statsLoading = ref(true)
const statsError = ref(false)
const list = ref<PortalWrongBookListItem[]>([])
const listLoading = ref(false)
const listError = ref(false)
const total = ref(0)
const subjects = ref<PortalSubject[]>([])
const filters = reactive({
  status: 0,
  subjectId: 0,
  days: 0,
  sort: 'recent' as 'recent' | 'count'
})
const page = ref(1)
const selectedIds = ref<Set<number>>(new Set())
const actionLoadingIds = ref<Set<number>>(new Set())
const batchLoading = ref(false)

const mode = ref<'browse' | 'redo'>('browse')
const redoLoading = ref(false)
const redoError = ref(false)
const redoEmpty = ref(false)
const redoFinished = ref(false)
const redoQuestions = ref<PortalPracticeQuestion[]>([])
const redoPracticeId = ref('')
const redoIndex = ref(0)
const redoAnswers = ref<Record<number, RedoAnswer>>({})
const redoMeta = ref<Record<number, RedoMeta>>({})
const redoSource = ref<RedoSource | null>(null)
const redoDetailCache = ref<Record<number, { answer: string | null; analysis: string | null }>>({})
const redoCorrectCount = ref(0)
let redoRequestSeq = 0

const selectedCount = computed(() => selectedIds.value.size)
const selectedItems = computed(() => list.value.filter((item) => selectedIds.value.has(item.id)))
const hasFilters = computed(
  () => filters.status !== 0 || filters.subjectId !== 0 || filters.days !== 0
)

const currentRedoQuestion = computed<PortalPracticeQuestion | null>(
  () => redoQuestions.value[redoIndex.value] ?? null
)
const currentRedoAnswer = computed<RedoAnswer | null>(() => {
  const question = currentRedoQuestion.value
  if (!question) return null
  return redoAnswers.value[question.id] ?? null
})
const currentRedoMeta = computed<RedoMeta | null>(() => {
  const question = currentRedoQuestion.value
  if (!question) return null
  return redoMeta.value[question.id] ?? null
})
const redoOptions = computed<PortalQuestionOption[]>(() => {
  const question = currentRedoQuestion.value
  if (!question) return []
  if (question.type === 3) {
    return [
      { key: '正确', text: '正确' },
      { key: '错误', text: '错误' }
    ]
  }
  return question.options
})
const redoNoOptions = computed(() => {
  const question = currentRedoQuestion.value
  if (!question) return false
  return question.type === 4 || (question.type !== 3 && question.options.length === 0)
})
const redoCorrectKeys = computed(() => {
  const answer = currentRedoAnswer.value?.answer
  const question = currentRedoQuestion.value
  if (!answer || !question) return new Set<string>()
  if (question.type === 1 || question.type === 2) {
    return new Set(choiceKeys(answer))
  }
  return new Set([answer])
})
const redoProgress = computed(() =>
  redoQuestions.value.length === 0
    ? 0
    : Math.round(((redoIndex.value + 1) / redoQuestions.value.length) * 100)
)
const redoAnswerText = computed(() => {
  const answer = currentRedoAnswer.value
  const question = currentRedoQuestion.value
  if (!answer || !question) return '未作答'
  if (question.type === 4) return '自行复习'
  return answer.selected.length > 0 ? answer.selected.join('、') : '未作答'
})
const redoCorrectText = computed(() => {
  const answer = currentRedoAnswer.value
  const question = currentRedoQuestion.value
  if (!answer?.answer) return '—'
  if (question && (question.type === 1 || question.type === 2)) {
    return choiceKeys(answer.answer).join('、')
  }
  return answer.answer
})

onMounted(() => {
  void loadStats()
  void loadSubjects()
  void loadList()
})

/* ---------------- 数据加载 ---------------- */

async function loadStats(): Promise<void> {
  statsLoading.value = true
  statsError.value = false
  try {
    stats.value = await getWrongBookStats()
  } catch {
    statsError.value = true
  } finally {
    statsLoading.value = false
  }
}

async function loadSubjects(): Promise<void> {
  try {
    subjects.value = await getPortalSubjects()
  } catch {
    subjects.value = []
  }
}

async function loadList(): Promise<void> {
  listLoading.value = true
  listError.value = false
  try {
    const result = await getWrongBookList({
      status: filters.status || undefined,
      days: filters.days || undefined,
      subjectId: filters.subjectId || undefined,
      sort: filters.sort,
      page: page.value,
      pageSize: PAGE_SIZE
    })
    list.value = result.list
    total.value = result.total
    if (result.list.length === 0 && page.value > 1) {
      page.value = 1
      await loadList()
    }
  } catch {
    listError.value = true
    list.value = []
    total.value = 0
  } finally {
    listLoading.value = false
  }
}

async function refreshStatsAndList(): Promise<void> {
  await Promise.all([loadStats(), loadList()])
}

function applyFilters(): void {
  page.value = 1
  clearSelection()
  void loadList()
}

function setStatus(status: number): void {
  filters.status = status
  applyFilters()
}

function changePage(next: number): void {
  if (next === page.value) return
  page.value = next
  clearSelection()
  void loadList()
}

function goBank(): void {
  void router.push('/bank')
}

/* ---------------- 选择与批量 ---------------- */

function toggleSelect(id: number): void {
  const next = new Set(selectedIds.value)
  if (next.has(id)) next.delete(id)
  else next.add(id)
  selectedIds.value = next
}

function isSelected(id: number): boolean {
  return selectedIds.value.has(id)
}

function clearSelection(): void {
  selectedIds.value = new Set()
}

function setActionLoading(id: number, loading: boolean): void {
  const next = new Set(actionLoadingIds.value)
  if (loading) next.add(id)
  else next.delete(id)
  actionLoadingIds.value = next
}

async function markMastered(item: PortalWrongBookListItem): Promise<void> {
  if (item.status === 2 || actionLoadingIds.value.has(item.id)) return
  try {
    await ElMessageBox.confirm(
      '标记后该题将不再出现在待复习列表中，但仍保留在错题本内。',
      '标记为已掌握？',
      { confirmButtonText: '标记已掌握', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  setActionLoading(item.id, true)
  try {
    await markWrongQuestionMastered(item.id)
    ElMessage.success('已标记为已掌握')
    if (selectedIds.value.has(item.id)) {
      const next = new Set(selectedIds.value)
      next.delete(item.id)
      selectedIds.value = next
    }
    await refreshStatsAndList()
  } catch {
    // 全局拦截器已提示
  } finally {
    setActionLoading(item.id, false)
  }
}

async function removeItem(item: PortalWrongBookListItem): Promise<void> {
  if (actionLoadingIds.value.has(item.id)) return
  try {
    await ElMessageBox.confirm(
      '移除后将不再出现在你的错题本中，此操作不可撤销。',
      '移除这道错题？',
      { confirmButtonText: '移除错题', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  setActionLoading(item.id, true)
  try {
    await removeWrongQuestion(item.id)
    ElMessage.success('已从错题本移除')
    if (selectedIds.value.has(item.id)) {
      const next = new Set(selectedIds.value)
      next.delete(item.id)
      selectedIds.value = next
    }
    await refreshStatsAndList()
  } catch {
    // 全局拦截器已提示
  } finally {
    setActionLoading(item.id, false)
  }
}

async function batchMastered(): Promise<void> {
  if (batchLoading.value) return
  const pending = selectedItems.value.filter((item) => item.status === 1)
  if (pending.length === 0) {
    ElMessage.warning('所选错题均已掌握')
    return
  }
  try {
    await ElMessageBox.confirm(
      `标记后这 ${pending.length} 道题将移入「已掌握」，不再出现在待复习列表。`,
      `批量标记 ${pending.length} 道错题为已掌握？`,
      { confirmButtonText: '批量标记', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  batchLoading.value = true
  try {
    const results = await Promise.allSettled(
      pending.map((item) => markWrongQuestionMastered(item.id, true))
    )
    const failed = results.filter((result) => result.status === 'rejected').length
    const succeeded = pending.length - failed
    if (failed > 0) {
      ElMessage.warning(`已标记 ${succeeded} 道，${failed} 道处理失败`)
    } else {
      ElMessage.success(`已批量标记 ${succeeded} 道错题为已掌握`)
    }
    clearSelection()
    await refreshStatsAndList()
  } finally {
    batchLoading.value = false
  }
}

async function batchRemove(): Promise<void> {
  if (batchLoading.value || selectedCount.value === 0) return
  const ids = Array.from(selectedIds.value)
  try {
    await ElMessageBox.confirm(
      `移除后这 ${ids.length} 道题将不再出现在错题本中，操作不可撤销。`,
      `批量移除 ${ids.length} 道错题？`,
      { confirmButtonText: '批量移除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  batchLoading.value = true
  try {
    const results = await Promise.allSettled(
      ids.map((id) => removeWrongQuestion(id, true))
    )
    const failed = results.filter((result) => result.status === 'rejected').length
    const succeeded = ids.length - failed
    if (failed > 0) {
      ElMessage.warning(`已移除 ${succeeded} 道，${failed} 道处理失败`)
    } else {
      ElMessage.success(`已批量移除 ${succeeded} 道错题`)
    }
    clearSelection()
    await refreshStatsAndList()
  } finally {
    batchLoading.value = false
  }
}

/* ---------------- 重做 ---------------- */

function redoOne(item: PortalWrongBookListItem): void {
  void startRedo({ type: 'ids', ids: [item.id] }, [item])
}

function redoTop(item: PortalWrongBookTopItem): void {
  void startRedo({ type: 'ids', ids: [item.id] }, [item])
}

function redoAll(): void {
  if (!stats.value || stats.value.toReviewCount === 0) {
    ElMessage.info('没有待复习的错题')
    return
  }
  if (stats.value.toReviewCount > MAX_REDO) {
    ElMessage.info('待复习错题超过 50 道，本轮最多重做 50 道')
  }
  void startRedo({ type: 'all' })
}

async function startRedo(
  source: RedoSource,
  metaItems: Array<PortalWrongBookListItem | PortalWrongBookTopItem> = []
): Promise<void> {
  if (redoLoading.value) return
  const seq = ++redoRequestSeq
  mode.value = 'redo'
  redoLoading.value = true
  redoError.value = false
  redoEmpty.value = false
  redoFinished.value = false
  redoQuestions.value = []
  redoSource.value = source
  try {
    const response =
      source.type === 'all'
        ? await startPortalPractice({
            source: 'wrong_redo',
            count: MAX_REDO,
            mode: 1,
            practiceId: newId()
          })
        : await redoWrongQuestions(source.ids)
    if (seq !== redoRequestSeq) return
    if (!response.questions.length) {
      redoEmpty.value = true
      return
    }
    initRedo(response, source, metaItems)
  } catch (error) {
    if (seq !== redoRequestSeq) return
    if (error instanceof ApiError && error.code === 20009) {
      redoEmpty.value = true
    } else {
      redoError.value = true
    }
  } finally {
    if (seq === redoRequestSeq) redoLoading.value = false
  }
}

function initRedo(
  response: { practiceId: string | null; questions: PortalPracticeQuestion[] },
  source: RedoSource,
  metaItems: Array<PortalWrongBookListItem | PortalWrongBookTopItem>
): void {
  redoPracticeId.value = response.practiceId || newId()
  redoQuestions.value = response.questions
  redoIndex.value = 0
  redoCorrectCount.value = 0
  const answers: Record<number, RedoAnswer> = {}
  for (const question of response.questions) {
    answers[question.id] = blankRedoAnswer()
  }
  redoAnswers.value = answers

  const meta: Record<number, RedoMeta> = {}
  for (const item of metaItems) {
    if (!item.questionId) continue
    meta[item.questionId] = {
      id: item.id,
      errorCount: item.errorCount,
      correctedCount: 'correctedCount' in item ? item.correctedCount : null
    }
  }
  redoMeta.value = meta
  redoSource.value = source
  mode.value = 'redo'
  void ensureRedoDetail(response.questions[0])
}

function resetRedo(): void {
  redoRequestSeq += 1
  mode.value = 'browse'
  redoLoading.value = false
  redoError.value = false
  redoEmpty.value = false
  redoFinished.value = false
  redoQuestions.value = []
  redoPracticeId.value = ''
  redoIndex.value = 0
  redoAnswers.value = {}
  redoMeta.value = {}
  redoSource.value = null
  redoCorrectCount.value = 0
}

async function exitRedo(): Promise<void> {
  if (!redoFinished.value) {
    try {
      await ElMessageBox.confirm(
        '本次未完成的重做进度将不会保留。',
        '退出错题重做？',
        { confirmButtonText: '退出练习', cancelButtonText: '继续重做', type: 'warning' }
      )
    } catch {
      return
    }
  }
  resetRedo()
  await refreshStatsAndList()
}

function finishRedo(): void {
  redoFinished.value = true
  void refreshStatsAndList()
}

function redoPrev(): void {
  if (redoIndex.value === 0) return
  redoIndex.value -= 1
  void ensureRedoDetail(currentRedoQuestion.value)
  scrollRedoTop()
}

function redoNext(): void {
  if (redoIndex.value >= redoQuestions.value.length - 1) {
    finishRedo()
    return
  }
  redoIndex.value += 1
  void ensureRedoDetail(currentRedoQuestion.value)
  scrollRedoTop()
}

function redoAgain(): void {
  const source = redoSource.value
  if (!source) return
  if (source.type === 'all') {
    void startRedo({ type: 'all' })
    return
  }
  const metaItems = list.value.filter((item) => source.ids.includes(item.id))
  void startRedo(source, metaItems)
}

function scrollRedoTop(): void {
  document.querySelector('.wb-redo-scroll')?.scrollTo({ top: 0 })
}

function blankRedoAnswer(): RedoAnswer {
  return {
    selected: [],
    submitted: false,
    correct: false,
    answer: null,
    analysis: null,
    submitting: false,
    detailLoading: false
  }
}

async function ensureRedoDetail(question: PortalPracticeQuestion | null): Promise<void> {
  if (!question) return
  if (!isNoOptions(question)) return
  const answer = redoAnswers.value[question.id]
  if (!answer || answer.detailLoading) return
  const cached = redoDetailCache.value[question.id]
  if (cached) {
    answer.answer = cached.answer
    answer.analysis = cached.analysis
    return
  }
  answer.detailLoading = true
  try {
    const detail = await getPortalQuestionDetail(question.id)
    answer.answer = detail.answer
    answer.analysis = detail.analysis
    redoDetailCache.value = {
      ...redoDetailCache.value,
      [question.id]: { answer: detail.answer, analysis: detail.analysis }
    }
  } catch {
    // 全局拦截器已提示
  } finally {
    answer.detailLoading = false
  }
}

function isNoOptions(question: PortalPracticeQuestion): boolean {
  return question.type === 4 || (question.type !== 3 && question.options.length === 0)
}

function chooseRedoOption(key: string): void {
  const question = currentRedoQuestion.value
  const answer = currentRedoAnswer.value
  if (!question || !answer || answer.submitted || answer.submitting) return
  if (question.type === 2) {
    const index = answer.selected.indexOf(key)
    if (index >= 0) answer.selected.splice(index, 1)
    else answer.selected.push(key)
    return
  }
  answer.selected = [key]
  void submitRedo(key)
}

function submitRedoMultiple(): void {
  const answer = currentRedoAnswer.value
  if (!answer || answer.selected.length === 0) {
    ElMessage.warning('请至少选择一个选项')
    return
  }
  void submitRedo(answer.selected.slice().sort().join(','))
}

async function submitRedo(answerText: string): Promise<void> {
  const question = currentRedoQuestion.value
  const answer = currentRedoAnswer.value
  if (!question || !answer || answer.submitted || answer.submitting || !redoPracticeId.value) return
  answer.submitting = true
  try {
    const response = await submitPortalPractice(
      redoPracticeId.value,
      [{ questionId: question.id, answer: answerText }],
      1
    )
    const result = response.results[0]
    if (!result) return
    answer.submitted = true
    answer.correct = result.isCorrect
    answer.answer = result.answer
    answer.analysis = result.analysis
    if (result.isCorrect) redoCorrectCount.value += 1
    updateMeta(question, result.isCorrect)
  } catch {
    // 全局拦截器已提示
  } finally {
    answer.submitting = false
  }
}

function updateMeta(question: PortalPracticeQuestion, correct: boolean): void {
  const meta = redoMeta.value[question.id]
  if (!meta) {
    if (correct) ElMessage.success('回答正确')
    else ElMessage.error('回答错误，看看解析再试一次')
    return
  }
  if (correct) {
    if (meta.correctedCount !== null) {
      meta.correctedCount = Math.min(3, meta.correctedCount + 1)
      if (meta.correctedCount >= 3) {
        ElMessage.success('回答正确，已累计纠正 3 次，自动标记为已掌握')
      } else {
        ElMessage.success(`回答正确，已纠正 ${meta.correctedCount}/3 次`)
      }
    } else {
      ElMessage.success('回答正确')
    }
  } else {
    if (meta.correctedCount !== null) meta.correctedCount = 0
    ElMessage.error('回答错误，看看解析再试一次')
  }
}

function redoOptionClass(key: string): string {
  const answer = currentRedoAnswer.value
  if (!answer) return ''
  const classes: string[] = []
  if (!answer.submitted && answer.selected.includes(key)) classes.push('is-selected')
  if (answer.submitted) {
    classes.push('is-locked')
    if (redoCorrectKeys.value.has(key)) classes.push('is-correct')
    else if (answer.selected.includes(key)) classes.push('is-wrong')
  }
  return classes.join(' ')
}

/* ---------------- 展示工具 ---------------- */

function errorLevel(count: number): { label: string; cls: string } {
  if (count >= 3) return { label: '高频易错', cls: 'danger' }
  if (count === 2) return { label: '多次错误', cls: 'warning' }
  return { label: '偶尔错误', cls: 'info' }
}

function choiceKeys(raw: string): string[] {
  const letters = raw.toUpperCase().match(/[A-F]/g) ?? []
  return Array.from(new Set(letters)).sort()
}

function userAnswerText(item: PortalWrongBookListItem): string {
  if (!item.userAnswer) return '未作答'
  if (item.type === 1 || item.type === 2) {
    const keys = choiceKeys(item.userAnswer)
    return keys.length ? keys.join('、') : item.userAnswer
  }
  if (item.type === 4) return truncate(item.userAnswer, 80)
  return item.userAnswer
}

function correctAnswerText(item: PortalWrongBookListItem): string {
  if (!item.correctAnswer) return '—'
  if (item.type === 4) return '参考要点见解析'
  if (item.type === 1 || item.type === 2) {
    const keys = choiceKeys(item.correctAnswer)
    return keys.length ? keys.join('、') : item.correctAnswer
  }
  return item.correctAnswer
}

function truncate(text: string, max: number): string {
  return text.length > max ? `${text.slice(0, max)}…` : text
}

function formatDate(value: string | null): string {
  return value ? value.slice(0, 10) : '—'
}

function typeLabel(type: number | null): string {
  return type === null ? '题目' : TYPE_LABELS[type] ?? '题目'
}

function difficultyLabel(difficulty: number | null): string {
  return difficulty === null ? '—' : DIFFICULTY_LABELS[difficulty] ?? '—'
}

function newId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`
}
</script>

<template>
  <section class="page-hero">
    <div class="container">
      <template v-if="mode === 'browse'">
        <div class="eyebrow">MY MISTAKES</div>
        <h1>错题本</h1>
        <p>把错题，变成下一次的得分 · 每答对一次纠正进度 +1，连续答对 3 次自动标记为已掌握</p>
      </template>
      <div v-else class="wb-redo-hero">
        <div>
          <div class="eyebrow">错题重做</div>
          <h1>把这道题，真正弄懂</h1>
        </div>
        <button class="btn btn-ghost btn-sm" type="button" @click="exitRedo">
          <AppIcon name="chevronLeft" :size="14" /> 退出练习
        </button>
      </div>
    </div>
  </section>

  <section
    class="page-body"
    :class="{ 'wb-bulk-space': mode === 'browse' && selectedCount > 0 }"
  >
    <div class="container">
      <template v-if="mode === 'browse'">
        <div v-if="statsLoading && !stats" class="wb-state card">
          <span class="wb-spinner" aria-hidden="true" />
          <p>正在加载错题本…</p>
        </div>

        <div v-else-if="statsError && !stats" class="wb-state card">
          <span class="wb-state-emoji">😵</span>
          <h3>错题本加载失败</h3>
          <p>请检查网络后重试</p>
          <button class="btn btn-primary btn-sm" type="button" @click="loadStats">重新加载</button>
        </div>

        <template v-else-if="stats">
          <div class="wb-stats">
            <div class="wb-stat card">
              <span class="wb-stat-icon primary"><AppIcon name="book" :size="19" /></span>
              <div>
                <div class="wb-stat-value">{{ stats.total }}<small>道</small></div>
                <div class="wb-stat-label">错题总数</div>
              </div>
            </div>
            <div class="wb-stat card">
              <span class="wb-stat-icon warning"><AppIcon name="clock" :size="19" /></span>
              <div>
                <div class="wb-stat-value">{{ stats.toReviewCount }}<small>道</small></div>
                <div class="wb-stat-label">待复习</div>
              </div>
            </div>
            <div class="wb-stat card">
              <span class="wb-stat-icon success"><AppIcon name="checkCircle" :size="19" /></span>
              <div>
                <div class="wb-stat-value">{{ stats.masteredCount }}<small>道</small></div>
                <div class="wb-stat-label">已掌握</div>
              </div>
            </div>
            <div class="wb-stat card">
              <span class="wb-stat-icon info"><AppIcon name="target" :size="19" /></span>
              <div>
                <div class="wb-stat-value">{{ stats.masteryRate }}<small>%</small></div>
                <div class="wb-stat-label">掌握率</div>
              </div>
            </div>
          </div>

          <div v-if="stats.top3.length" class="wb-top3">
            <div class="wb-top3-head">
              <span class="wb-top3-title"><AppIcon name="fire" :size="16" /> 高频错题 Top 3</span>
              <span class="wb-top3-sub">按错误次数排序</span>
              <button class="wb-top3-btn" type="button" @click="redoAll">
                <AppIcon name="refresh" :size="13" />
                重做全部待复习（{{ stats.toReviewCount }}）
              </button>
            </div>
            <div class="wb-top3-grid">
              <button
                v-for="(item, index) in stats.top3"
                :key="item.id"
                class="wb-top3-card"
                type="button"
                @click="redoTop(item)"
              >
                <span class="wb-rank">{{ index + 1 }}</span>
                <p>{{ item.content }}</p>
                <span class="wb-top3-foot">
                  错误 {{ item.errorCount }} 次
                  <span>去重做 <AppIcon name="arrowRight" :size="11" /></span>
                </span>
              </button>
            </div>
          </div>

          <div class="wb-filter card">
            <div class="wb-status-tabs">
              <button
                v-for="option in STATUS_OPTIONS"
                :key="option.value"
                type="button"
                class="wb-status-tab"
                :class="{ active: filters.status === option.value }"
                @click="setStatus(option.value)"
              >
                {{ option.label }}
              </button>
            </div>
            <select v-model.number="filters.subjectId" class="wb-select" @change="applyFilters">
              <option :value="0">全部分类</option>
              <option v-for="subject in subjects" :key="subject.id" :value="subject.id">
                {{ subject.name }}
              </option>
            </select>
            <select v-model.number="filters.days" class="wb-select" @change="applyFilters">
              <option v-for="option in TIME_OPTIONS" :key="option.value" :value="option.value">
                {{ option.label }}
              </option>
            </select>
            <select v-model="filters.sort" class="wb-select" @change="applyFilters">
              <option v-for="option in SORT_OPTIONS" :key="option.value" :value="option.value">
                {{ option.label }}
              </option>
            </select>
            <span class="wb-filter-count">共 {{ total }} 道错题</span>
          </div>

          <div v-if="listLoading" class="wb-state card small">
            <span class="wb-spinner" aria-hidden="true" />
            <p>正在加载错题…</p>
          </div>

          <div v-else-if="listError" class="wb-state card small">
            <p>错题列表加载失败</p>
            <button class="btn btn-ghost btn-sm" type="button" @click="loadList">重试</button>
          </div>

          <div v-else-if="list.length === 0" class="wb-state card">
            <span class="wb-state-emoji">📚</span>
            <h3>暂无错题</h3>
            <p>{{ hasFilters ? '试试调整筛选条件，或继续去题库练习' : '保持练习，错题会自动收录到这里' }}</p>
            <button class="btn btn-primary btn-sm" type="button" @click="goBank">去题库练习</button>
          </div>

          <template v-else>
            <div class="wb-list">
              <article
                v-for="item in list"
                :key="item.id"
                class="wb-card card"
                :class="{ mastered: item.status === 2 }"
              >
                <div class="wb-card-check">
                  <button
                    class="wb-check"
                    :class="{ checked: isSelected(item.id) }"
                    type="button"
                    :aria-pressed="isSelected(item.id)"
                    :aria-label="`选择第 ${item.id} 道错题`"
                    @click="toggleSelect(item.id)"
                  >
                    <AppIcon v-if="isSelected(item.id)" name="check" :size="11" />
                  </button>
                </div>

                <div class="wb-card-body">
                  <div class="wb-card-badges">
                    <span v-if="item.status === 2" class="wb-badge success">
                      <AppIcon name="check" :size="11" /> 已掌握
                    </span>
                    <span v-else class="wb-badge" :class="errorLevel(item.errorCount).cls">
                      {{ errorLevel(item.errorCount).label }}
                    </span>
                    <span class="wb-badge outline">{{ typeLabel(item.type) }}</span>
                    <span v-if="item.difficulty" class="wb-badge" :class="`diff-${item.difficulty}`">
                      {{ difficultyLabel(item.difficulty) }}
                    </span>
                  </div>

                  <p class="wb-stem">{{ item.content }}</p>

                  <div class="wb-meta">
                    <span>
                      <AppIcon name="layers" :size="12" />
                      {{ item.subjectName || '未知学科' }}
                      <template v-if="item.stageName"> · {{ item.stageName }}</template>
                    </span>
                    <span><AppIcon name="calendar" :size="12" /> 最近答错 {{ formatDate(item.lastWrongAt) }}</span>
                    <span><AppIcon name="refresh" :size="12" /> 错误 {{ item.errorCount }} 次</span>
                  </div>

                  <div class="wb-answers">
                    <div class="wb-answer">
                      <b>你的答案</b>
                      <span class="wrong">{{ userAnswerText(item) }}</span>
                    </div>
                    <div class="wb-answer">
                      <b>正确答案</b>
                      <span class="right">{{ correctAnswerText(item) }}</span>
                    </div>
                  </div>

                  <div class="wb-progress">
                    <span>纠正进度 {{ item.correctedCount }}/3 次</span>
                    <span class="wb-dots">
                      <i v-for="n in 3" :key="n" :class="{ on: n <= item.correctedCount }" />
                    </span>
                    <span v-if="item.status === 2" class="wb-mastered-text">已掌握</span>
                  </div>
                </div>

                <div class="wb-card-actions">
                  <button
                    class="btn btn-primary btn-sm"
                    type="button"
                    :disabled="actionLoadingIds.has(item.id)"
                    @click="redoOne(item)"
                  >
                    <AppIcon name="play" :size="12" /> 重新做题
                  </button>
                  <button
                    v-if="item.status === 1"
                    class="btn btn-sm wb-master-btn"
                    type="button"
                    :disabled="actionLoadingIds.has(item.id)"
                    @click="markMastered(item)"
                  >
                    <AppIcon name="check" :size="12" /> 标记已掌握
                  </button>
                  <button
                    class="btn btn-icon wb-trash"
                    type="button"
                    title="移除错题"
                    :disabled="actionLoadingIds.has(item.id)"
                    @click="removeItem(item)"
                  >
                    <AppIcon name="trash" :size="15" />
                  </button>
                </div>
              </article>
            </div>

            <div v-if="total > PAGE_SIZE" class="wb-pagination">
              <el-pagination
                background
                layout="prev, pager, next"
                :current-page="page"
                :page-size="PAGE_SIZE"
                :total="total"
                @current-change="changePage"
              />
            </div>
          </template>
        </template>
      </template>

      <template v-else>
        <div v-if="redoLoading" class="wb-state card">
          <span class="wb-spinner" aria-hidden="true" />
          <p>正在准备错题重做…</p>
        </div>

        <div v-else-if="redoError" class="wb-state card">
          <span class="wb-state-emoji">😵</span>
          <h3>重做加载失败</h3>
          <p>请稍后重试，或先返回错题本浏览</p>
          <button class="btn btn-ghost btn-sm" type="button" @click="exitRedo">返回浏览</button>
        </div>

        <div v-else-if="redoEmpty" class="wb-state card">
          <span class="wb-state-emoji">🎉</span>
          <h3>没有待复习的错题</h3>
          <p>当前没有可重做的错题，先去题库继续练习吧</p>
          <button class="btn btn-primary btn-sm" type="button" @click="exitRedo">返回浏览</button>
        </div>

        <div v-else-if="redoFinished" class="wb-finish card">
          <span class="wb-finish-icon"><AppIcon name="checkCircle" :size="36" /></span>
          <h2>本轮错题重做完成</h2>
          <p>
            共重做 {{ redoQuestions.length }} 道题，其中答对 {{ redoCorrectCount }} 道；答对的题目已累计纠正次数，
            达到 3 次的题目已自动标记为已掌握。
          </p>
          <div class="wb-finish-actions">
            <button class="btn btn-ghost" type="button" @click="exitRedo">返回错题本</button>
            <button class="btn btn-primary" type="button" @click="redoAgain">
              <AppIcon name="refresh" :size="14" /> 再练一轮
            </button>
          </div>
        </div>

        <template v-else-if="currentRedoQuestion && currentRedoAnswer">
          <div class="wb-redo-progress">
            <span>第 {{ redoIndex + 1 }} / {{ redoQuestions.length }} 题</span>
            <div class="wb-progress-bar"><span :style="{ width: `${redoProgress}%` }" /></div>
            <span class="wb-progress-value">{{ redoProgress }}%</span>
          </div>

          <div class="wb-redo-card card">
            <div class="wb-redo-scroll">
              <div class="wb-redo-head">
                <span class="wb-badge" :class="`type-${currentRedoQuestion.type}`">
                  {{ typeLabel(currentRedoQuestion.type) }}
                </span>
                <span class="wb-badge" :class="`diff-${currentRedoQuestion.difficulty}`">
                  {{ difficultyLabel(currentRedoQuestion.difficulty) }}
                </span>
                <span class="wb-redo-crumb">
                  {{ currentRedoQuestion.subjectName }} · {{ currentRedoQuestion.stageName }}
                </span>
                <span v-if="currentRedoMeta" class="wb-redo-meta">
                  错误 {{ currentRedoMeta.errorCount }} 次
                  <template v-if="currentRedoMeta.correctedCount !== null">
                    · 已纠正 {{ currentRedoMeta.correctedCount }}/3
                  </template>
                </span>
                <span v-else class="wb-redo-meta">答对 3 次自动掌握</span>
              </div>

              <p class="wb-redo-stem">{{ currentRedoQuestion.content }}</p>

              <div v-if="redoNoOptions" class="wb-no-option">
                <span class="wb-no-option-icon"><AppIcon name="info" :size="17" /></span>
                <div>
                  <b>此题暂无可选的答题选项，请自行复习。</b>
                  <p v-if="currentRedoAnswer.detailLoading">正在加载参考答案…</p>
                  <p v-else>
                    <span>正确答案：</span>{{ currentRedoAnswer.answer || '—' }}
                  </p>
                  <p v-if="currentRedoAnswer.analysis" class="wb-no-option-analysis">
                    解析：{{ currentRedoAnswer.analysis }}
                  </p>
                </div>
              </div>

              <template v-else>
                <div class="wb-redo-options">
                  <button
                    v-for="option in redoOptions"
                    :key="option.key"
                    type="button"
                    class="wb-redo-option"
                    :class="redoOptionClass(option.key)"
                    @click="chooseRedoOption(option.key)"
                  >
                    <span class="wb-option-key">{{ option.key }}</span>
                    <span class="wb-option-text">{{ option.text }}</span>
                    <span
                      v-if="currentRedoAnswer.submitted && redoCorrectKeys.has(option.key)"
                      class="wb-option-tag"
                    >
                      正确答案
                    </span>
                    <AppIcon
                      v-if="currentRedoAnswer.submitted && redoCorrectKeys.has(option.key)"
                      name="check"
                      :size="16"
                      class="wb-option-icon"
                    />
                    <AppIcon
                      v-else-if="currentRedoAnswer.selected.includes(option.key)"
                      :name="currentRedoAnswer.submitted ? 'x' : 'check'"
                      :size="16"
                      class="wb-option-icon"
                    />
                  </button>
                </div>

                <div v-if="currentRedoQuestion.type === 2 && !currentRedoAnswer.submitted" class="wb-redo-submit">
                  <p><AppIcon name="info" :size="13" /> 多选题：选择完成后点击「提交答案」</p>
                  <button
                    class="btn btn-primary"
                    type="button"
                    :disabled="currentRedoAnswer.selected.length === 0 || currentRedoAnswer.submitting"
                    @click="submitRedoMultiple"
                  >
                    <AppIcon name="check" :size="14" /> 提交答案
                  </button>
                </div>
                <div v-else class="wb-redo-submit">
                  <p>
                    <AppIcon name="info" :size="13" />
                    {{ currentRedoAnswer.submitted ? '本题已作答，不可修改' : '选择后立即判分' }}
                  </p>
                </div>
              </template>

              <div v-if="currentRedoAnswer.submitted" class="wb-analysis">
                <div class="wb-analysis-head">
                  <span><AppIcon name="sparkles" :size="14" /> 答案解析</span>
                  <span class="wb-result-badge" :class="currentRedoAnswer.correct ? 'ok' : 'no'">
                    {{ currentRedoAnswer.correct ? '回答正确' : '回答错误' }}
                  </span>
                </div>
                <div class="wb-analysis-body">
                  <div class="wb-analysis-line">
                    <b>你的答案</b>
                    <span :class="currentRedoAnswer.correct ? 'right' : 'wrong'">{{ redoAnswerText }}</span>
                  </div>
                  <div class="wb-analysis-line">
                    <b>正确答案</b>
                    <span class="right">{{ redoCorrectText }}</span>
                  </div>
                  <div v-if="currentRedoAnswer.analysis" class="wb-analysis-text">
                    <b>解析：</b>{{ currentRedoAnswer.analysis }}
                  </div>
                  <div
                    v-if="
                      currentRedoAnswer.correct &&
                      currentRedoMeta &&
                      currentRedoMeta.correctedCount !== null
                    "
                    class="wb-correction-tip"
                  >
                    <AppIcon name="checkCircle" :size="14" />
                    本题已纠正 {{ currentRedoMeta?.correctedCount }}/3 次
                    <template v-if="(currentRedoMeta?.correctedCount ?? 0) >= 3">，已自动标记为已掌握</template>
                  </div>
                </div>
              </div>
            </div>

            <div class="wb-redo-foot">
              <button
                class="btn btn-ghost"
                type="button"
                :disabled="redoIndex === 0"
                @click="redoPrev"
              >
                <AppIcon name="arrowLeft" :size="15" /> 上一题
              </button>
              <button class="btn btn-primary" type="button" @click="redoNext">
                {{ redoIndex >= redoQuestions.length - 1 ? '完成' : '下一题' }}
                <AppIcon name="arrowRight" :size="15" />
              </button>
            </div>
          </div>
        </template>
      </template>
    </div>
  </section>

  <div v-if="mode === 'browse' && selectedCount > 0" class="wb-bulk">
    <span class="wb-bulk-info">已选择 <b>{{ selectedCount }}</b> 项</span>
    <div class="wb-bulk-actions">
      <button class="btn btn-sm wb-bulk-master" type="button" :disabled="batchLoading" @click="batchMastered">
        <AppIcon name="check" :size="13" /> 批量标记已掌握
      </button>
      <button class="btn btn-sm wb-bulk-remove" type="button" :disabled="batchLoading" @click="batchRemove">
        <AppIcon name="trash" :size="13" /> 批量移除
      </button>
      <button class="btn btn-ghost btn-sm" type="button" :disabled="batchLoading" @click="clearSelection">
        取消选择
      </button>
    </div>
  </div>
</template>

<style scoped>
.wb-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 54px 24px;
  text-align: center;
  color: var(--text-3);
}

.wb-state.small {
  padding: 30px 20px;
}

.wb-state h3 {
  margin: 4px 0 0;
  font-size: 17px;
  color: var(--ink);
}

.wb-state p {
  margin: 0;
  font-size: 13px;
}

.wb-state-emoji {
  font-size: 34px;
  line-height: 1;
}

.wb-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 2.5px solid var(--primary-100);
  border-top-color: var(--primary);
  animation: wb-spin 0.8s linear infinite;
}

@keyframes wb-spin {
  to {
    transform: rotate(360deg);
  }
}

.wb-stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
}

.wb-stat {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 20px;
}

.wb-stat-icon {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  flex: none;
  border-radius: 12px;
}

.wb-stat-icon.primary {
  background: var(--primary-soft);
  color: var(--primary);
}

.wb-stat-icon.warning {
  background: var(--warning-soft);
  color: var(--warning);
}

.wb-stat-icon.success {
  background: var(--success-soft);
  color: var(--success);
}

.wb-stat-icon.info {
  background: var(--info-soft);
  color: var(--info);
}

.wb-stat-value {
  font-size: 25px;
  font-weight: 800;
  line-height: 1.2;
  color: var(--ink);
}

.wb-stat-value small {
  margin-left: 3px;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-3);
}

.wb-stat-label {
  font-size: 12px;
  color: var(--text-3);
}

.wb-top3 {
  margin-top: 16px;
  padding: 20px 22px;
  border-radius: 16px;
  color: #e2e8f0;
  background: radial-gradient(500px 240px at 88% 0%, rgba(239, 68, 68, 0.2), transparent 62%),
    linear-gradient(120deg, #1e1b4b, #312e81 58%, #0e7490);
  box-shadow: var(--shadow-sm);
}

.wb-top3-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.wb-top3-title {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 15px;
  font-weight: 700;
  color: #fff;
}

.wb-top3-sub {
  font-size: 11px;
  color: #94a3b8;
}

.wb-top3-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-left: auto;
  height: 30px;
  padding: 0 12px;
  border: 1px solid rgba(255, 255, 255, 0.18);
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.1);
  color: #e2e8f0;
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}

.wb-top3-btn:hover {
  background: rgba(255, 255, 255, 0.16);
}

.wb-top3-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
  margin-top: 16px;
}

.wb-top3-card {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 14px;
  border: 1px solid rgba(255, 255, 255, 0.12);
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.07);
  color: inherit;
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.16s var(--ease);
}

.wb-top3-card:hover {
  background: rgba(255, 255, 255, 0.13);
}

.wb-rank {
  display: inline-grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border-radius: 7px;
  background: rgba(255, 255, 255, 0.14);
  font-size: 11px;
  font-weight: 700;
}

.wb-top3-card p {
  display: -webkit-box;
  overflow: hidden;
  margin: 0;
  font-size: 13px;
  line-height: 1.6;
  color: #f8fafc;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.wb-top3-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  margin-top: auto;
  font-size: 11px;
  color: #94a3b8;
}

.wb-top3-foot span {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  color: #c7d2fe;
}

.wb-filter {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
  padding: 14px 18px;
}

.wb-status-tabs {
  display: inline-flex;
  padding: 3px;
  border-radius: 9px;
  background: var(--bg);
}

.wb-status-tab {
  height: 30px;
  padding: 0 14px;
  border: 0;
  border-radius: 7px;
  background: transparent;
  color: var(--text-3);
  font: inherit;
  font-size: 12.5px;
  cursor: pointer;
}

.wb-status-tab.active {
  background: #fff;
  color: var(--primary);
  font-weight: 600;
  box-shadow: var(--shadow-xs);
}

.wb-select {
  height: 34px;
  padding: 0 28px 0 10px;
  border: 1px solid var(--line);
  border-radius: 8px;
  background: #fff;
  color: var(--text-2);
  font: inherit;
  font-size: 12.5px;
  cursor: pointer;
}

.wb-select:focus {
  outline: none;
  border-color: var(--primary);
  box-shadow: var(--ring);
}

.wb-filter-count {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-3);
}

.wb-bulk-space {
  padding-bottom: 120px;
}

.wb-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  margin-top: 16px;
}

.wb-card {
  display: flex;
  gap: 14px;
  padding: 18px 20px;
  transition: box-shadow 0.18s var(--ease);
}

.wb-card:hover {
  box-shadow: var(--shadow-sm);
}

.wb-card.mastered {
  background: #fbfcfe;
}

.wb-card.mastered .wb-stem {
  color: var(--text-2);
}

.wb-card-check {
  flex: none;
  padding-top: 2px;
}

.wb-check {
  display: grid;
  place-items: center;
  width: 18px;
  height: 18px;
  padding: 0;
  border: 1.5px solid var(--line);
  border-radius: 5px;
  background: #fff;
  color: #fff;
  cursor: pointer;
  transition: all 0.15s var(--ease);
}

.wb-check:hover {
  border-color: var(--primary);
}

.wb-check.checked {
  border-color: var(--primary);
  background: var(--primary);
}

.wb-card-body {
  flex: 1;
  min-width: 0;
}

.wb-card-badges {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
}

.wb-badge {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
}

.wb-badge.danger {
  background: var(--danger-soft);
  color: #dc2626;
}

.wb-badge.warning {
  background: var(--warning-soft);
  color: #d97706;
}

.wb-badge.info {
  background: var(--info-soft);
  color: var(--info);
}

.wb-badge.success {
  background: var(--success-soft);
  color: #059669;
}

.wb-badge.outline {
  border: 1px solid var(--line);
  background: #fff;
  color: var(--text-3);
}

.wb-badge.type-1 {
  background: #eef2ff;
  color: #4f46e5;
}

.wb-badge.type-2 {
  background: #ecfeff;
  color: #0891b2;
}

.wb-badge.type-3 {
  background: #ecfdf5;
  color: #059669;
}

.wb-badge.type-4 {
  background: #fff7ed;
  color: #ea580c;
}

.wb-badge.diff-1 {
  background: #f0fdf4;
  color: #16a34a;
}

.wb-badge.diff-2 {
  background: #fffbeb;
  color: #d97706;
}

.wb-badge.diff-3 {
  background: #fef2f2;
  color: #dc2626;
}

.wb-stem {
  margin: 9px 0 10px;
  font-size: 14.5px;
  line-height: 1.7;
  color: var(--ink);
}

.wb-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 15px;
  font-size: 12px;
  color: var(--text-3);
}

.wb-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.wb-answers {
  display: flex;
  flex-wrap: wrap;
  gap: 22px;
  margin-top: 11px;
  padding: 10px 12px;
  border-radius: 9px;
  background: var(--bg);
}

.wb-answer {
  display: flex;
  gap: 8px;
  min-width: 0;
  font-size: 12.5px;
}

.wb-answer b {
  flex: none;
  color: var(--text-3);
  font-weight: 500;
}

.wb-answer .wrong {
  color: var(--danger);
  word-break: break-word;
}

.wb-answer .right {
  color: var(--success);
  font-weight: 600;
  word-break: break-word;
}

.wb-progress {
  display: flex;
  align-items: center;
  gap: 9px;
  margin-top: 10px;
  font-size: 12px;
  color: var(--text-3);
}

.wb-dots {
  display: inline-flex;
  gap: 3px;
}

.wb-dots i {
  width: 14px;
  height: 5px;
  border-radius: 3px;
  background: var(--line);
}

.wb-dots i.on {
  background: var(--success);
}

.wb-mastered-text {
  color: #059669;
  font-weight: 600;
}

.wb-card-actions {
  display: flex;
  flex-direction: column;
  align-items: stretch;
  gap: 7px;
  flex: none;
  width: 116px;
}

.wb-master-btn {
  border: 1px solid var(--success-soft);
  background: var(--success-soft);
  color: #059669;
}

.wb-master-btn:hover {
  border-color: #a7f3d0;
  background: #d1fae5;
}

.wb-trash {
  align-self: flex-end;
  color: var(--text-3);
}

.wb-trash:hover {
  color: var(--danger);
  background: var(--danger-soft);
}

.wb-pagination {
  display: flex;
  justify-content: center;
  margin-top: 22px;
}

.wb-bulk {
  position: fixed;
  bottom: 22px;
  left: 50%;
  z-index: 120;
  display: flex;
  align-items: center;
  gap: 22px;
  padding: 12px 18px;
  border: 1px solid var(--line);
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.96);
  box-shadow: 0 12px 36px rgba(15, 23, 42, 0.16);
  backdrop-filter: blur(12px);
  transform: translateX(-50%);
}

.wb-bulk-info {
  font-size: 13px;
  color: var(--text-2);
  white-space: nowrap;
}

.wb-bulk-info b {
  color: var(--primary);
}

.wb-bulk-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.wb-bulk-master {
  background: var(--success);
  color: #fff;
}

.wb-bulk-master:hover {
  background: #059669;
}

.wb-bulk-remove {
  background: var(--danger-soft);
  color: #dc2626;
}

.wb-bulk-remove:hover {
  background: #fee2e2;
}

.wb-redo-hero {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
}

.wb-redo-progress {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
  font-size: 12px;
  color: var(--text-3);
}

.wb-progress-bar {
  flex: 1;
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--bg-2);
}

.wb-progress-bar span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, var(--primary), #7c3aed);
  transition: width 0.2s var(--ease);
}

.wb-progress-value {
  font-weight: 600;
  color: var(--primary);
}

.wb-redo-card {
  overflow: hidden;
}

.wb-redo-scroll {
  max-height: 62vh;
  overflow-y: auto;
  padding: 24px 28px;
}

.wb-redo-head {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.wb-redo-crumb {
  font-size: 12px;
  color: var(--text-3);
}

.wb-redo-meta {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-3);
}

.wb-redo-stem {
  margin: 16px 0 20px;
  font-size: 18px;
  font-weight: 600;
  line-height: 1.75;
  color: var(--ink);
  white-space: pre-wrap;
}

.wb-redo-options {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.wb-redo-option {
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

.wb-redo-option:hover:not(.is-locked) {
  border-color: var(--primary-200);
  background: #fbfbff;
}

.wb-redo-option.is-selected {
  border-color: var(--primary);
  background: var(--primary-soft);
}

.wb-redo-option.is-correct {
  border-color: #10b981;
  background: var(--success-soft);
}

.wb-redo-option.is-wrong {
  border-color: #ef4444;
  background: var(--danger-soft);
}

.wb-redo-option.is-locked {
  cursor: default;
}

.wb-option-key {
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

.wb-redo-option.is-selected .wb-option-key {
  background: var(--primary);
  color: #fff;
}

.wb-redo-option.is-correct .wb-option-key {
  background: #10b981;
  color: #fff;
}

.wb-redo-option.is-wrong .wb-option-key {
  background: #ef4444;
  color: #fff;
}

.wb-option-text {
  flex: 1;
  padding-top: 2px;
  font-size: 14px;
  line-height: 1.7;
}

.wb-option-tag {
  flex: none;
  margin-top: 3px;
  padding: 2px 7px;
  border-radius: 5px;
  background: #10b981;
  color: #fff;
  font-size: 10px;
}

.wb-option-icon {
  flex: none;
  margin-top: 5px;
  color: var(--text-3);
}

.wb-redo-option.is-correct .wb-option-icon {
  color: #10b981;
}

.wb-redo-option.is-wrong .wb-option-icon {
  color: #ef4444;
}

.wb-redo-submit {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-top: 12px;
}

.wb-redo-submit p {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin: 0;
  font-size: 12px;
  color: var(--text-3);
}

.wb-no-option {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 16px;
  border: 1px dashed var(--primary-200);
  border-radius: 12px;
  background: var(--primary-soft);
  color: var(--text-2);
}

.wb-no-option-icon {
  display: grid;
  place-items: center;
  flex: none;
  color: var(--primary);
}

.wb-no-option b {
  display: block;
  font-size: 13px;
  color: var(--ink);
}

.wb-no-option p {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.75;
  color: var(--text);
  white-space: pre-wrap;
}

.wb-no-option p span {
  color: var(--success);
  font-weight: 600;
}

.wb-no-option-analysis {
  padding-top: 8px;
  border-top: 1px dashed var(--line);
  color: var(--text-2) !important;
}

.wb-analysis {
  margin-top: 18px;
  padding: 16px 18px;
  border: 1px solid var(--line-2);
  border-radius: 12px;
  background: #fff;
}

.wb-analysis-head {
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

.wb-analysis-head > span:first-child {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.wb-result-badge {
  padding: 2px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}

.wb-result-badge.ok {
  background: var(--success-soft);
  color: #059669;
}

.wb-result-badge.no {
  background: var(--danger-soft);
  color: #dc2626;
}

.wb-analysis-body {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: 12px;
}

.wb-analysis-line {
  display: flex;
  gap: 10px;
  font-size: 13px;
}

.wb-analysis-line b {
  flex: none;
  color: var(--text-3);
  font-weight: 500;
}

.wb-analysis-line .right {
  color: #059669;
  font-weight: 600;
}

.wb-analysis-line .wrong {
  color: #dc2626;
}

.wb-analysis-text {
  padding-top: 8px;
  border-top: 1px dashed var(--line-2);
  font-size: 13px;
  line-height: 1.8;
  color: var(--text);
  white-space: pre-wrap;
}

.wb-analysis-text b {
  color: var(--text-2);
}

.wb-correction-tip {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 4px;
  padding: 8px 10px;
  border-radius: 8px;
  background: var(--success-soft);
  color: #047857;
  font-size: 12px;
}

.wb-redo-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 28px;
  border-top: 1px solid var(--line);
  background: #fff;
}

.wb-finish {
  padding: 52px 30px;
  text-align: center;
}

.wb-finish-icon {
  display: grid;
  place-items: center;
  width: 72px;
  height: 72px;
  margin: 0 auto 20px;
  border-radius: 50%;
  background: var(--success-soft);
  color: var(--success);
}

.wb-finish h2 {
  margin: 0;
  font-size: 24px;
  font-weight: 800;
  color: var(--ink);
}

.wb-finish p {
  margin: 8px auto 0;
  max-width: 540px;
  font-size: 13px;
  line-height: 1.75;
  color: var(--text-3);
}

.wb-finish-actions {
  display: flex;
  justify-content: center;
  gap: 10px;
  margin-top: 24px;
}

@media (max-width: 960px) {
  .wb-stats {
    grid-template-columns: repeat(2, 1fr);
  }

  .wb-top3-grid {
    grid-template-columns: 1fr;
  }

  .wb-card {
    flex-wrap: wrap;
  }

  .wb-card-actions {
    flex-direction: row;
    width: 100%;
    justify-content: flex-end;
  }
}

@media (max-width: 640px) {
  .wb-stats {
    grid-template-columns: 1fr;
  }

  .wb-filter {
    gap: 8px;
  }

  .wb-filter-count {
    margin-left: 0;
    width: 100%;
  }

  .wb-card {
    padding: 16px;
  }

  .wb-card-check {
    padding-top: 1px;
  }

  .wb-answers {
    flex-direction: column;
    gap: 8px;
  }

  .wb-bulk-space {
    padding-bottom: 170px;
  }

  .wb-bulk {
    right: 12px;
    bottom: 12px;
    left: 12px;
    flex-direction: column;
    gap: 10px;
    transform: none;
  }

  .wb-bulk-actions {
    width: 100%;
    justify-content: flex-end;
    flex-wrap: wrap;
  }

  .wb-redo-scroll {
    padding: 18px;
  }

  .wb-redo-foot {
    padding: 12px 18px;
  }

  .wb-redo-hero {
    flex-direction: column;
    align-items: flex-start;
  }

  .wb-redo-meta {
    margin-left: 0;
    width: 100%;
  }
}
</style>
