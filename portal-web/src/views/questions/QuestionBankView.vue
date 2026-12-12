<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import {
  getPortalQuestionDetail,
  getPortalQuestions,
  getPortalStages,
  getPortalSubjects
} from '@/api/study'
import type {
  PortalQuestionDetail,
  PortalQuestionListItem,
  PortalStage,
  PortalSubject
} from '@/types/api'
import { usePracticeStore } from '@/store/practice'
import { useUserStore } from '@/store/user'

const router = useRouter()
const route = useRoute()
const user = useUserStore()
const practiceStore = usePracticeStore()
const studentId = computed(() => user.studentId)

watch(
  studentId,
  (id) => practiceStore.loadCompletedStages(id),
  { immediate: true }
)

const subjects = ref<PortalSubject[]>([])
const subjectsLoading = ref(true)
const subjectsError = ref(false)
const selectedSubjectId = ref<number | null>(null)

const stages = ref<PortalStage[]>([])
const stagesLoading = ref(false)
const stagesError = ref(false)
const view = ref<'stages' | 'questions'>('stages')
const selectedStage = ref<PortalStage | null>(null)

const filters = reactive({ type: 0, difficulty: 0, keyword: '' })
const questions = ref<PortalQuestionListItem[]>([])
const questionsLoading = ref(false)
const questionsError = ref(false)
const page = ref(1)
const pageSize = 10
const total = ref(0)

const detailVisible = ref(false)
const detailLoading = ref(false)
const detailError = ref(false)
const detail = ref<PortalQuestionDetail | null>(null)
const detailFallback = ref<PortalQuestionListItem | null>(null)

const TYPE_OPTIONS = [
  { value: 0, label: '全部' },
  { value: 1, label: '单选' },
  { value: 2, label: '多选' },
  { value: 3, label: '判断' },
  { value: 4, label: '简答' }
]

const DIFFICULTY_OPTIONS = [
  { value: 0, label: '全部' },
  { value: 1, label: '简单' },
  { value: 2, label: '中等' },
  { value: 3, label: '困难' }
]

const TYPE_LABELS: Record<number, string> = { 1: '单选', 2: '多选', 3: '判断', 4: '简答' }
const DIFFICULTY_LABELS: Record<number, string> = { 1: '简单', 2: '中等', 3: '困难' }

const selectedSubject = computed(
  () => subjects.value.find((item) => item.id === selectedSubjectId.value) ?? null
)

const currentDetail = computed(() => {
  if (!detail.value) return null
  return detail.value
})

const detailCorrectKeys = computed(() => {
  const data = detail.value
  if (!data || !user.isLoggedIn || (data.type !== 1 && data.type !== 2)) return new Set<string>()
  return new Set(
    (data.answer ?? '')
      .split(',')
      .map((key) => key.trim())
      .filter(Boolean)
  )
})

const detailVisibleForGuest = computed(() => !user.isLoggedIn)

onMounted(() => {
  void loadSubjects()
})

async function loadSubjects(): Promise<void> {
  subjectsLoading.value = true
  subjectsError.value = false
  try {
    subjects.value = await getPortalSubjects()
    if (subjects.value.length === 0) {
      selectedSubjectId.value = null
      stages.value = []
      return
    }
    if (!subjects.value.some((item) => item.id === selectedSubjectId.value)) {
      selectedSubjectId.value = subjects.value[0].id
    }
    await loadStages()
  } catch {
    subjectsError.value = true
  } finally {
    subjectsLoading.value = false
  }
}

async function loadStages(): Promise<void> {
  if (selectedSubjectId.value === null) {
    stages.value = []
    return
  }
  stagesLoading.value = true
  stagesError.value = false
  try {
    stages.value = await getPortalStages(selectedSubjectId.value)
  } catch {
    stagesError.value = true
    stages.value = []
  } finally {
    stagesLoading.value = false
  }
}

async function selectSubject(subject: PortalSubject): Promise<void> {
  if (subject.id === selectedSubjectId.value) return
  selectedSubjectId.value = subject.id
  view.value = 'stages'
  selectedStage.value = null
  resetFilters()
  await loadStages()
}

function openStage(stage: PortalStage): void {
  selectedStage.value = stage
  view.value = 'questions'
  resetFilters()
  page.value = 1
  void loadQuestions()
}

function backToStages(): void {
  view.value = 'stages'
  selectedStage.value = null
  questions.value = []
  total.value = 0
}

function resetFilters(): void {
  filters.type = 0
  filters.difficulty = 0
  filters.keyword = ''
}

async function loadQuestions(): Promise<void> {
  if (selectedSubjectId.value === null || !selectedStage.value) return
  questionsLoading.value = true
  questionsError.value = false
  try {
    const result = await getPortalQuestions({
      subjectId: selectedSubjectId.value,
      stageId: selectedStage.value.id,
      type: filters.type || undefined,
      difficulty: filters.difficulty || undefined,
      keyword: filters.keyword.trim() || undefined,
      page: page.value,
      pageSize
    })
    questions.value = result.list
    total.value = result.total
    if (result.list.length === 0 && page.value > 1) {
      page.value = 1
      await loadQuestions()
    }
  } catch {
    questionsError.value = true
    questions.value = []
    total.value = 0
  } finally {
    questionsLoading.value = false
  }
}

function applyFilters(): void {
  page.value = 1
  void loadQuestions()
}

function setType(value: number): void {
  filters.type = value
  applyFilters()
}

function setDifficulty(value: number): void {
  filters.difficulty = value
  applyFilters()
}

function changePage(next: number): void {
  if (next === page.value) return
  page.value = next
  void loadQuestions()
}

function startStagePractice(stage: PortalStage): void {
  void router.push({
    name: 'practice',
    query: {
      source: 'stage',
      subjectId: String(selectedSubjectId.value ?? ''),
      stageId: String(stage.id)
    }
  })
}

function startQuestionPractice(questionId: number): void {
  void router.push({ name: 'practice', query: { source: 'question', questionId: String(questionId) } })
}

function openDetail(item: PortalQuestionListItem): void {
  detailFallback.value = item
  detail.value = null
  detailError.value = false
  detailVisible.value = true
  detailLoading.value = true
  void (async () => {
    try {
      detail.value = await getPortalQuestionDetail(item.id)
    } catch {
      detailError.value = true
    } finally {
      detailLoading.value = false
    }
  })()
}

function practiceFromDetail(): void {
  const id = detail.value?.id ?? detailFallback.value?.id
  if (!id) return
  detailVisible.value = false
  startQuestionPractice(id)
}

function goLogin(): void {
  detailVisible.value = false
  void router.push({ name: 'login', query: { redirect: route.fullPath } })
}

function tagsOf(tags: string | null): string[] {
  if (!tags) return []
  return tags
    .split(/[,，、;；]/)
    .map((tag) => tag.trim())
    .filter(Boolean)
    .slice(0, 4)
}

function typeLabel(type: number): string {
  return TYPE_LABELS[type] ?? '题目'
}

function difficultyLabel(difficulty: number): string {
  return DIFFICULTY_LABELS[difficulty] ?? '—'
}

function questionNumber(index: number): number {
  return (page.value - 1) * pageSize + index + 1
}
</script>

<template>
  <section class="page-hero">
    <div class="container">
      <div class="eyebrow">QUESTION BANK</div>
      <h1>题库中心</h1>
      <p>按「学科 → 阶段 → 题目」逐层浏览练习，支持题型、难度筛选与即时解析</p>
    </div>
  </section>

  <section class="page-body">
    <div class="container">
      <div v-if="subjectsLoading" class="bank-state card">
        <span class="bank-spinner" aria-hidden="true" />
        <p>正在加载题库…</p>
      </div>

      <div v-else-if="subjectsError" class="bank-state card">
        <span class="state-emoji">😵</span>
        <h3>题库加载失败</h3>
        <p>请检查网络后重试</p>
        <button class="btn btn-primary btn-sm" type="button" @click="loadSubjects">重新加载</button>
      </div>

      <div v-else-if="subjects.length === 0" class="bank-state card">
        <span class="state-emoji">📚</span>
        <h3>题库正在建设中</h3>
        <p>题目正在录入中，敬请期待</p>
      </div>

      <div v-else class="qb-layout">
        <aside class="qb-side card">
          <div class="qb-side-title">全部学科</div>
          <div class="qb-subjects">
            <button
              v-for="subject in subjects"
              :key="subject.id"
              type="button"
              class="qb-subject"
              :class="{ active: subject.id === selectedSubjectId }"
              @click="selectSubject(subject)"
            >
              <span class="qb-subject-icon" :style="{ background: subject.themeColor || '#eef2ff' }">
                {{ subject.icon }}
              </span>
              <span class="qb-subject-name">{{ subject.name }}</span>
              <span class="qb-subject-count">{{ subject.stageCount }}</span>
            </button>
          </div>
        </aside>

        <main class="qb-main">
          <template v-if="view === 'stages'">
            <div v-if="selectedSubject" class="qb-subject-head card">
              <span
                class="qb-subject-head-icon"
                :style="{ background: selectedSubject.themeColor || '#eef2ff' }"
              >
                {{ selectedSubject.icon }}
              </span>
              <div class="qb-subject-head-body">
                <h2>{{ selectedSubject.name }}</h2>
                <p>{{ selectedSubject.description || '系统梳理核心知识点，按阶段逐题突破' }}</p>
              </div>
              <div class="qb-subject-head-stat">
                <b>{{ selectedSubject.stageCount }}</b>
                <span>个学习阶段</span>
              </div>
            </div>

            <div v-if="stagesLoading" class="bank-state card small-state">
              <span class="bank-spinner" aria-hidden="true" />
              <p>正在加载阶段…</p>
            </div>

            <div v-else-if="stagesError" class="bank-state card small-state">
              <p>阶段加载失败</p>
              <button class="btn btn-ghost btn-sm" type="button" @click="loadStages">重试</button>
            </div>

            <div v-else-if="stages.length === 0" class="bank-state card">
              <span class="state-emoji">📂</span>
              <h3>该学科暂无阶段</h3>
              <p>题目正在录入中，敬请期待</p>
            </div>

            <div v-else class="qb-stage-list">
              <article v-for="stage in stages" :key="stage.id" class="qb-stage card">
                <span class="qb-stage-icon">{{ stage.icon || '📁' }}</span>
                <div class="qb-stage-body">
                  <h3>{{ stage.name }}</h3>
                  <div class="qb-stage-meta">
                    <span><AppIcon name="book" :size="13" /> 共 {{ stage.questionCount }} 题</span>
                    <span
                      v-if="stage.questionCount > 0 && practiceStore.stageCompleted(stage.id)"
                      class="qb-stage-done"
                    >
                      <AppIcon name="checkCircle" :size="12" /> 已完成
                    </span>
                  </div>
                </div>
                <div class="qb-stage-actions">
                  <button class="btn btn-ghost btn-sm" type="button" @click="openStage(stage)">
                    查看题目
                  </button>
                  <button
                    class="btn btn-primary btn-sm"
                    type="button"
                    :disabled="stage.questionCount === 0"
                    :title="stage.questionCount === 0 ? '该阶段暂无题目' : ''"
                    @click="startStagePractice(stage)"
                  >
                    <AppIcon name="play" :size="12" />
                    {{
                      stage.questionCount > 0 && practiceStore.stageCompleted(stage.id)
                        ? '重新练习'
                        : '开始练习'
                    }}
                  </button>
                </div>
              </article>
            </div>
          </template>

          <template v-else>
            <div class="qb-crumbs">
              <button class="btn btn-ghost btn-sm" type="button" @click="backToStages">
                <AppIcon name="arrowLeft" :size="14" /> 返回阶段列表
              </button>
              <div class="qb-crumb-text">
                <span>{{ selectedSubject?.name }}</span>
                <b>/</b>
                <span>{{ selectedStage?.name }}</span>
              </div>
            </div>

            <div class="qb-toolbar card">
              <div class="qb-filter-group">
                <span class="qb-filter-label">题型</span>
                <button
                  v-for="option in TYPE_OPTIONS"
                  :key="option.value"
                  type="button"
                  class="qb-chip"
                  :class="{ active: filters.type === option.value }"
                  @click="setType(option.value)"
                >
                  {{ option.label }}
                </button>
              </div>
              <div class="qb-filter-group">
                <span class="qb-filter-label">难度</span>
                <button
                  v-for="option in DIFFICULTY_OPTIONS"
                  :key="option.value"
                  type="button"
                  class="qb-chip"
                  :class="{ active: filters.difficulty === option.value }"
                  @click="setDifficulty(option.value)"
                >
                  {{ option.label }}
                </button>
              </div>
              <div class="qb-search">
                <input
                  v-model="filters.keyword"
                  class="input"
                  type="search"
                  placeholder="搜索题干或标签"
                  maxlength="100"
                  @keyup.enter="applyFilters"
                />
                <button class="btn btn-primary btn-sm" type="button" @click="applyFilters">搜索</button>
              </div>
            </div>

            <div v-if="questionsLoading" class="bank-state card small-state">
              <span class="bank-spinner" aria-hidden="true" />
              <p>正在加载题目…</p>
            </div>

            <div v-else-if="questionsError" class="bank-state card small-state">
              <p>题目加载失败</p>
              <button class="btn btn-ghost btn-sm" type="button" @click="loadQuestions">重试</button>
            </div>

            <div v-else-if="questions.length === 0" class="bank-state card">
              <span class="state-emoji">🔍</span>
              <h3>该阶段暂无题目</h3>
              <p>题目正在录入中，或尝试调整筛选条件</p>
            </div>

            <template v-else>
              <div class="qb-question-list">
                <article
                  v-for="(question, index) in questions"
                  :key="question.id"
                  class="qb-question card"
                >
                  <div class="qb-question-head">
                    <span class="qb-index">第 {{ questionNumber(index) }} 题</span>
                    <span class="qb-badge" :class="`type-${question.type}`">
                      {{ typeLabel(question.type) }}
                    </span>
                    <span class="qb-badge" :class="`diff-${question.difficulty}`">
                      {{ difficultyLabel(question.difficulty) }}
                    </span>
                  </div>
                  <p class="qb-question-content">{{ question.content }}</p>
                  <div class="qb-question-meta">
                    <span><AppIcon name="book" :size="13" /> {{ question.stageName }}</span>
                    <span><AppIcon name="users" :size="13" /> {{ question.doneCount }} 人做过</span>
                    <span>
                      <AppIcon name="target" :size="13" /> 正确率 {{ question.accuracyRate }}%
                    </span>
                  </div>
                  <div class="qb-question-foot">
                    <div class="qb-tags">
                      <span v-for="tag in tagsOf(question.tags)" :key="tag" class="qb-tag">
                        {{ tag }}
                      </span>
                    </div>
                    <div class="qb-question-actions">
                      <button class="btn btn-ghost btn-sm" type="button" @click="openDetail(question)">
                        <AppIcon name="eye" :size="13" /> 查看解析
                      </button>
                      <button
                        class="btn btn-primary btn-sm"
                        type="button"
                        @click="startQuestionPractice(question.id)"
                      >
                        <AppIcon name="play" :size="12" /> 开始练习
                      </button>
                    </div>
                  </div>
                </article>
              </div>

              <div v-if="total > pageSize" class="qb-pagination">
                <el-pagination
                  background
                  layout="prev, pager, next"
                  :current-page="page"
                  :page-size="pageSize"
                  :total="total"
                  @current-change="changePage"
                />
              </div>
            </template>
          </template>
        </main>
      </div>
    </div>
  </section>

  <el-dialog
    v-model="detailVisible"
    title="题目解析"
    width="680px"
    append-to-body
    class="qb-dialog"
  >
    <div v-if="detailLoading" class="bank-state small-state">
      <span class="bank-spinner" aria-hidden="true" />
      <p>正在加载解析…</p>
    </div>
    <div v-else-if="detailError" class="bank-state small-state">
      <span class="state-emoji">😵</span>
      <p>解析加载失败，请稍后重试</p>
    </div>
    <template v-else-if="currentDetail">
      <div class="qb-detail-head">
        <span class="qb-badge" :class="`type-${currentDetail.type}`">
          {{ typeLabel(currentDetail.type) }}
        </span>
        <span class="qb-badge" :class="`diff-${currentDetail.difficulty}`">
          {{ difficultyLabel(currentDetail.difficulty) }}
        </span>
        <span class="qb-detail-crumb">
          {{ currentDetail.subjectName }} / {{ currentDetail.stageName }}
        </span>
      </div>
      <p class="qb-detail-content">{{ currentDetail.content }}</p>

      <div v-if="currentDetail.options.length" class="qb-detail-options">
        <div
          v-for="option in currentDetail.options"
          :key="option.key"
          class="qb-detail-option"
          :class="{ correct: detailCorrectKeys.has(option.key) }"
        >
          <span class="qb-option-key">{{ option.key }}</span>
          <span class="qb-option-text">{{ option.text }}</span>
          <AppIcon
            v-if="detailCorrectKeys.has(option.key)"
            name="checkCircle"
            :size="16"
            class="qb-option-check"
          />
        </div>
      </div>

      <div v-if="detailVisibleForGuest" class="qb-login-tip">
        <AppIcon name="lock" :size="16" />
        <div>
          <b>登录后查看答案与解析</b>
          <p>登录学员可查看正确答案、完整解析，并将错题自动收入错题本。</p>
        </div>
        <button class="btn btn-primary btn-sm" type="button" @click="goLogin">去登录</button>
      </div>

      <template v-else>
        <div class="qb-answer-card">
          <div class="qb-answer-line">
            <b>正确答案</b>
            <span>{{ currentDetail.answer || '—' }}</span>
          </div>
          <div v-if="currentDetail.analysis" class="qb-analysis">
            <b>解析</b>
            <p>{{ currentDetail.analysis }}</p>
          </div>
          <div v-if="currentDetail.inWrongBook" class="qb-wrong-tip">
            <AppIcon name="alert" :size="14" /> 已收入你的错题本
          </div>
        </div>
      </template>
    </template>

    <template #footer>
      <button class="btn btn-ghost" type="button" @click="detailVisible = false">关闭</button>
      <button class="btn btn-primary" type="button" @click="practiceFromDetail">
        <AppIcon name="play" :size="13" /> 练这一题
      </button>
    </template>
  </el-dialog>
</template>

<style scoped>
.bank-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 54px 24px;
  text-align: center;
  color: var(--text-3);
}

.bank-state h3 {
  margin: 4px 0 0;
  font-size: 17px;
  color: var(--ink);
}

.bank-state p {
  margin: 0;
  font-size: 13px;
}

.bank-state.small-state {
  padding: 34px 20px;
}

.state-emoji {
  font-size: 34px;
  line-height: 1;
}

.bank-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 2.5px solid var(--primary-100);
  border-top-color: var(--primary);
  animation: bank-spin 0.8s linear infinite;
}

@keyframes bank-spin {
  to {
    transform: rotate(360deg);
  }
}

.qb-layout {
  display: grid;
  grid-template-columns: 248px minmax(0, 1fr);
  gap: 20px;
  align-items: start;
}

.qb-side {
  position: sticky;
  top: calc(var(--nav-h) + 18px);
  padding: 16px 12px;
}

.qb-side-title {
  padding: 4px 10px 10px;
  font-size: 12px;
  font-weight: 700;
  letter-spacing: 1px;
  color: var(--text-3);
}

.qb-subjects {
  display: flex;
  flex-direction: column;
  gap: 4px;
  max-height: calc(100vh - 190px);
  overflow-y: auto;
}

.qb-subject {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 9px 10px;
  border: 1px solid transparent;
  border-radius: 10px;
  background: transparent;
  color: var(--text-2);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: background 0.18s var(--ease), border-color 0.18s var(--ease), color 0.18s var(--ease);
}

.qb-subject:hover {
  background: var(--bg);
  color: var(--ink);
}

.qb-subject.active {
  background: var(--primary-soft);
  border-color: var(--primary-200);
  color: var(--primary);
}

.qb-subject-icon {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  flex: none;
  border-radius: 9px;
  font-size: 16px;
}

.qb-subject-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 600;
}

.qb-subject-count {
  min-width: 22px;
  padding: 1px 6px;
  border-radius: 999px;
  background: var(--bg-2);
  color: var(--text-3);
  font-size: 11px;
  text-align: center;
}

.qb-subject.active .qb-subject-count {
  background: var(--primary-100);
  color: var(--primary);
}

.qb-main {
  min-width: 0;
}

.qb-subject-head {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 22px 24px;
}

.qb-subject-head-icon {
  display: grid;
  place-items: center;
  width: 56px;
  height: 56px;
  flex: none;
  border-radius: 16px;
  font-size: 28px;
}

.qb-subject-head-body {
  flex: 1;
  min-width: 0;
}

.qb-subject-head-body h2 {
  margin: 0;
  font-size: 21px;
  font-weight: 800;
  color: var(--ink);
}

.qb-subject-head-body p {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--text-3);
}

.qb-subject-head-stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 10px 18px;
  border-radius: 12px;
  background: var(--bg);
}

.qb-subject-head-stat b {
  font-size: 22px;
  color: var(--primary);
  line-height: 1.2;
}

.qb-subject-head-stat span {
  font-size: 11px;
  color: var(--text-3);
}

.qb-stage-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 16px;
}

.qb-stage {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 18px 20px;
  transition: transform 0.18s var(--ease), box-shadow 0.18s var(--ease);
}

.qb-stage:hover {
  transform: translateY(-1px);
  box-shadow: var(--shadow-sm);
}

.qb-stage-icon {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  flex: none;
  border-radius: 12px;
  background: var(--bg);
  font-size: 22px;
}

.qb-stage-body {
  flex: 1;
  min-width: 0;
}

.qb-stage-body h3 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--ink);
}

.qb-stage-meta {
  display: flex;
  gap: 14px;
  margin-top: 4px;
  font-size: 12px;
  color: var(--text-3);
}

.qb-stage-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.qb-stage-done {
  padding: 1px 8px;
  border-radius: 999px;
  background: var(--success-soft);
  color: #059669;
  font-weight: 600;
}

.qb-stage-actions {
  display: flex;
  gap: 8px;
  flex: none;
}

.qb-crumbs {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 14px;
}

.qb-crumb-text {
  display: flex;
  gap: 8px;
  font-size: 13px;
  color: var(--text-3);
}

.qb-crumb-text b {
  color: var(--line);
  font-weight: 400;
}

.qb-toolbar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 18px;
  padding: 14px 18px;
  margin-bottom: 14px;
}

.qb-filter-group {
  display: flex;
  align-items: center;
  gap: 6px;
}

.qb-filter-label {
  margin-right: 2px;
  font-size: 12px;
  color: var(--text-3);
  white-space: nowrap;
}

.qb-chip {
  height: 28px;
  padding: 0 12px;
  border: 1px solid var(--line);
  border-radius: 999px;
  background: #fff;
  color: var(--text-2);
  font: inherit;
  font-size: 12px;
  cursor: pointer;
  transition: all 0.16s var(--ease);
}

.qb-chip:hover {
  border-color: var(--primary-200);
  color: var(--primary);
}

.qb-chip.active {
  border-color: var(--primary);
  background: var(--primary-soft);
  color: var(--primary);
  font-weight: 600;
}

.qb-search {
  display: flex;
  gap: 8px;
  margin-left: auto;
  min-width: 250px;
}

.qb-search .input {
  height: 34px;
  flex: 1;
}

.qb-question-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.qb-question {
  padding: 18px 20px;
  transition: box-shadow 0.18s var(--ease);
}

.qb-question:hover {
  box-shadow: var(--shadow-sm);
}

.qb-question-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.qb-index {
  font-size: 12px;
  font-weight: 700;
  color: var(--text-3);
}

.qb-badge {
  display: inline-flex;
  align-items: center;
  height: 22px;
  padding: 0 8px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 600;
}

.qb-badge.type-1 {
  background: #eef2ff;
  color: #4f46e5;
}

.qb-badge.type-2 {
  background: #ecfeff;
  color: #0891b2;
}

.qb-badge.type-3 {
  background: #ecfdf5;
  color: #059669;
}

.qb-badge.type-4 {
  background: #fff7ed;
  color: #ea580c;
}

.qb-badge.diff-1 {
  background: #f0fdf4;
  color: #16a34a;
}

.qb-badge.diff-2 {
  background: #fffbeb;
  color: #d97706;
}

.qb-badge.diff-3 {
  background: #fef2f2;
  color: #dc2626;
}

.qb-question-content {
  margin: 10px 0 12px;
  font-size: 14.5px;
  line-height: 1.75;
  color: var(--text);
}

.qb-question-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  font-size: 12px;
  color: var(--text-3);
}

.qb-question-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.qb-question-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 14px;
  padding-top: 13px;
  border-top: 1px dashed var(--line-2);
}

.qb-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.qb-tag {
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--bg);
  color: var(--text-3);
  font-size: 11px;
}

.qb-question-actions {
  display: flex;
  gap: 8px;
  flex: none;
}

.qb-pagination {
  display: flex;
  justify-content: center;
  margin-top: 22px;
}

.qb-detail-head {
  display: flex;
  align-items: center;
  gap: 8px;
}

.qb-detail-crumb {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-3);
}

.qb-detail-content {
  margin: 14px 0;
  font-size: 15px;
  line-height: 1.8;
  color: var(--ink);
  white-space: pre-wrap;
}

.qb-detail-options {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.qb-detail-option {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 11px 13px;
  border: 1px solid var(--line);
  border-radius: 10px;
  background: #fff;
}

.qb-detail-option.correct {
  border-color: #10b981;
  background: var(--success-soft);
}

.qb-option-key {
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  flex: none;
  border-radius: 6px;
  background: var(--bg);
  color: var(--text-2);
  font-size: 12px;
  font-weight: 700;
}

.qb-detail-option.correct .qb-option-key {
  background: var(--success);
  color: #fff;
}

.qb-option-text {
  flex: 1;
  font-size: 13.5px;
  line-height: 1.65;
}

.qb-option-check {
  color: var(--success);
  flex: none;
  margin-top: 2px;
}

.qb-login-tip {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 18px;
  padding: 14px 16px;
  border: 1px dashed var(--primary-200);
  border-radius: 12px;
  background: var(--primary-soft);
  color: var(--text-2);
}

.qb-login-tip > div {
  flex: 1;
}

.qb-login-tip b {
  display: block;
  font-size: 13px;
  color: var(--ink);
}

.qb-login-tip p {
  margin: 2px 0 0;
  font-size: 12px;
  color: var(--text-3);
}

.qb-answer-card {
  margin-top: 18px;
  padding: 16px 18px;
  border-radius: 12px;
  background: var(--bg);
}

.qb-answer-line {
  display: flex;
  gap: 10px;
  font-size: 13.5px;
}

.qb-answer-line b {
  flex: none;
  color: var(--text-2);
}

.qb-answer-line span {
  color: var(--success);
  font-weight: 700;
}

.qb-analysis {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--line);
  font-size: 13px;
  color: var(--text-2);
}

.qb-analysis p {
  margin: 6px 0 0;
  line-height: 1.75;
  white-space: pre-wrap;
  color: var(--text);
}

.qb-wrong-tip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  margin-top: 12px;
  font-size: 12px;
  color: #d97706;
}

@media (max-width: 900px) {
  .qb-layout {
    grid-template-columns: 1fr;
  }

  .qb-side {
    position: static;
  }

  .qb-subjects {
    flex-direction: row;
    flex-wrap: wrap;
    max-height: none;
  }

  .qb-subject {
    width: auto;
    flex: 0 0 auto;
  }

  .qb-search {
    margin-left: 0;
    width: 100%;
  }
}

@media (max-width: 640px) {
  .qb-subject-head {
    padding: 18px;
  }

  .qb-subject-head-stat {
    display: none;
  }

  .qb-stage {
    flex-wrap: wrap;
    padding: 16px;
  }

  .qb-stage-body {
    flex-basis: calc(100% - 60px);
  }

  .qb-stage-actions {
    width: 100%;
    justify-content: flex-end;
  }

  .qb-question-head {
    flex-wrap: wrap;
  }

  .qb-question-foot {
    flex-direction: column;
    align-items: flex-start;
  }

  .qb-question-actions {
    width: 100%;
    justify-content: flex-end;
  }
}
</style>
