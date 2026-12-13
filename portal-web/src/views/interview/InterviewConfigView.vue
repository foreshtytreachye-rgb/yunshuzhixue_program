<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppIcon from '@/components/AppIcon.vue'
import { getInterviewConfig } from '@/api/interview'
import { useInterviewStore } from '@/store/interview'
import type { PortalInterviewConfig } from '@/types/api'

const router = useRouter()
const interviewStore = useInterviewStore()

const config = ref<PortalInterviewConfig | null>(null)
const loading = ref(true)
const loadError = ref(false)
const starting = ref(false)
const selectedSubjectId = ref<number | null>(null)
const difficulty = ref(2)
const count = ref(10)
const resumeVisible = ref(false)
const resumeSnapshot = ref(interviewStore.load())

const DIFFICULTY_META = [
  { value: 1, label: '简单', sub: '基础面试', desc: '基础面试，适合初次体验或校招', color: '#10b981' },
  { value: 2, label: '中等', sub: '进阶面试', desc: '进阶面试，适合有项目经验的求职者', color: '#f59e0b' },
  { value: 3, label: '困难', sub: '高级面试', desc: '高级面试，适合资深工程师与架构方向', color: '#ef4444' }
]

const DIRECTION_META: Record<string, { icon: string; color: string }> = {
  AI应用与智能体开发: { icon: '🤖', color: '#eef2ff' },
  AI大模型开发: { icon: '🧠', color: '#f5f3ff' },
  AI具身智能机器人开发: { icon: '🦾', color: '#ecfeff' },
  AI嵌入式_机器人开发: { icon: '🔧', color: '#f0fdf4' },
  AI测试: { icon: '🧪', color: '#fff7ed' },
  AI运维: { icon: '🛠️', color: '#f8fafc' },
  AI视觉设计: { icon: '🎨', color: '#fdf2f8' },
  AI视频与短剧创作: { icon: '🎬', color: '#fef2f2' }
}

const subjects = computed(() => config.value?.subjects ?? [])
const selectedSubject = computed(
  () => subjects.value.find((subject) => subject.subjectId === selectedSubjectId.value) ?? null
)
const remaining = computed(() => config.value?.remainingCount ?? 0)
const used = computed(() => Math.max(0, 5 - remaining.value))
const timeoutMinutes = computed(() => config.value?.timeoutMinutes ?? 5)

onMounted(() => {
  if (resumeSnapshot.value) {
    resumeVisible.value = true
  }
  void loadConfig()
})

async function loadConfig(): Promise<void> {
  loading.value = true
  loadError.value = false
  try {
    config.value = await getInterviewConfig()
    if (config.value.subjects.length > 0) {
      if (!config.value.subjects.some((item) => item.subjectId === selectedSubjectId.value)) {
        selectedSubjectId.value = config.value.subjects[0].subjectId
      }
    }
    difficulty.value = 2
    count.value = config.value.defaultCount || 10
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

function selectSubject(subjectId: number): void {
  selectedSubjectId.value = subjectId
}

function selectDifficulty(value: number): void {
  difficulty.value = value
}

function closeResume(): void {
  resumeVisible.value = false
}

function continueResume(): void {
  resumeVisible.value = false
  void router.push('/interview/session')
}

async function restartResume(): Promise<void> {
  const saved = resumeSnapshot.value
  resumeVisible.value = false
  resumeSnapshot.value = null
  interviewStore.clear()
  if (!saved) return
  await beginInterview({
    subjectId: saved.subjectId,
    subjectName: saved.subjectName,
    difficulty: saved.difficulty,
    count: saved.count,
    timeoutMinutes: timeoutMinutes.value
  })
}

async function start(): Promise<void> {
  if (starting.value) return
  if (!selectedSubject.value) {
    ElMessage.warning('请选择面试方向')
    return
  }
  if (remaining.value <= 0) {
    ElMessage.warning('今日 AI 面试次数已用完，次日 0 点重置')
    return
  }
  if (resumeSnapshot.value) {
    try {
      await ElMessageBox.confirm(
        '检测到未完成的面试。开始新的面试会清空原有进度，并消耗 1 次今日配额。',
        '开始新的面试？',
        { confirmButtonText: '开始新面试', cancelButtonText: '取消', type: 'warning' }
      )
    } catch {
      return
    }
    resumeSnapshot.value = null
    interviewStore.clear()
  }
  await beginInterview({
    subjectId: selectedSubject.value.subjectId,
    subjectName: selectedSubject.value.subjectName,
    difficulty: difficulty.value,
    count: count.value,
    timeoutMinutes: timeoutMinutes.value
  })
}

async function beginInterview(selection: {
  subjectId: number
  subjectName: string
  difficulty: number
  count: number
  timeoutMinutes: number
}): Promise<void> {
  if (starting.value) return
  starting.value = true
  try {
    await interviewStore.start(selection)
    ElMessage.success('面试已开始')
    await router.push('/interview/session')
  } catch {
    await loadConfig()
  } finally {
    starting.value = false
  }
}

function goRecords(): void {
  void router.push('/interview/records')
}

function formatElapsed(seconds: number): string {
  const minutes = Math.floor(seconds / 60)
  const rest = seconds % 60
  return `${String(minutes).padStart(2, '0')}:${String(rest).padStart(2, '0')}`
}
</script>

<template>
  <section class="page-hero">
    <div class="container">
      <div class="eyebrow">AI INTERVIEW</div>
      <h1>AI 模拟面试</h1>
      <p>选择方向与难度，AI 面试官会逐题追问、实时评分，并在结束后生成完整能力报告</p>
    </div>
  </section>

  <section class="page-body">
    <div class="container">
      <div v-if="resumeSnapshot && !resumeVisible" class="iv-resume-banner">
        <div class="iv-resume-banner-main">
          <span class="iv-resume-banner-icon"><AppIcon name="mic" :size="16" /></span>
          <div>
            <b>检测到未完成的面试</b>
            <p>
              {{ resumeSnapshot.subjectName }} ·
              {{ resumeSnapshot.difficulty === 1 ? '简单' : resumeSnapshot.difficulty === 3 ? '困难' : '中等' }}难度 ·
              已完成 {{ resumeSnapshot.answeredMain }} / {{ resumeSnapshot.count }} 道主问题
            </p>
          </div>
        </div>
        <div class="iv-resume-banner-actions">
          <button class="btn btn-ghost btn-sm" type="button" @click="resumeVisible = true">查看</button>
          <button class="btn btn-primary btn-sm" type="button" @click="continueResume">
            继续面试
          </button>
        </div>
      </div>

      <div v-if="loading" class="iv-state card">
        <span class="iv-spinner" aria-hidden="true" />
        <p>正在加载面试配置…</p>
      </div>

      <div v-else-if="loadError" class="iv-state card">
        <span class="iv-state-emoji">😵</span>
        <h3>面试配置加载失败</h3>
        <p>请检查网络后重试</p>
        <button class="btn btn-primary btn-sm" type="button" @click="loadConfig">重新加载</button>
      </div>

      <div v-else-if="config" class="iv-config-grid">
        <div class="card iv-form-card">
          <div class="iv-step-title">
            <span class="n">1</span>
            <h4>选择技术方向</h4>
            <span class="opt">单选</span>
          </div>
          <div class="iv-direction-grid">
            <button
              v-for="subject in subjects"
              :key="subject.subjectId"
              type="button"
              class="iv-dir-option"
              :class="{ active: subject.subjectId === selectedSubjectId }"
              @click="selectSubject(subject.subjectId)"
            >
              <span
                class="iv-dir-icon"
                :style="{ background: DIRECTION_META[subject.subjectName]?.color || '#eef2ff' }"
              >
                {{ DIRECTION_META[subject.subjectName]?.icon || '📚' }}
              </span>
              <span class="iv-dir-name">{{ subject.subjectName }}</span>
              <span v-if="subject.subjectId === selectedSubjectId" class="iv-dir-check">
                <AppIcon name="check" :size="9" />
              </span>
            </button>
          </div>

          <div class="iv-step-title">
            <span class="n">2</span>
            <h4>选择面试难度</h4>
            <span class="opt">单选</span>
          </div>
          <div class="iv-difficulty-grid">
            <button
              v-for="item in DIFFICULTY_META"
              :key="item.value"
              type="button"
              class="iv-diff-option"
              :class="{ active: difficulty === item.value }"
              @click="selectDifficulty(item.value)"
            >
              <div class="iv-diff-top">
                <span class="iv-diff-dot" :style="{ background: item.color }" />
                <b>{{ item.label }}</b>
                <span>{{ item.sub }}</span>
              </div>
              <p>{{ item.desc }}</p>
            </button>
          </div>

          <div class="iv-step-title">
            <span class="n">3</span>
            <h4>面试设置</h4>
          </div>
          <div class="iv-config-row">
            <span class="iv-config-key"><AppIcon name="list" :size="15" /> 面试题目数量</span>
            <select v-model.number="count" class="iv-select">
              <option v-for="option in config.questionCountOptions" :key="option" :value="option">
                {{ option }} 题{{ option === config.defaultCount ? '（推荐）' : '' }}
              </option>
            </select>
          </div>
          <div class="iv-config-row">
            <span class="iv-config-key"><AppIcon name="clock" :size="15" /> 回答超时时间</span>
            <span class="iv-fixed-value">{{ timeoutMinutes }} 分钟（固定）</span>
          </div>
        </div>

        <aside class="iv-quota-card">
          <div class="iv-quota-head">
            <AppIcon name="sparkles" :size="16" /> 今日面试配额
          </div>
          <div class="iv-quota-dots">
            <i v-for="index in 5" :key="index" :class="{ used: index <= used }" />
          </div>
          <div class="iv-quota-text">
            剩余 <b>{{ remaining }}</b> / 5 次 ·
            {{ used > 0 ? `今日已用 ${used} 次` : '今日尚未使用' }}
          </div>
          <div class="iv-quota-tip">每日限额 5 次，次日 0 点重置。开始一场面试将消耗 1 次配额。</div>

          <div class="iv-summary">
            <div><span>技术方向</span><b>{{ selectedSubject?.subjectName || '—' }}</b></div>
            <div><span>面试难度</span><b>{{ DIFFICULTY_META.find((item) => item.value === difficulty)?.label }}</b></div>
            <div><span>题目数量</span><b>{{ count }} 题</b></div>
            <div><span>回答限时</span><b>每题 {{ timeoutMinutes }} 分钟</b></div>
          </div>

          <div class="iv-start-area">
            <button
              class="btn btn-primary btn-lg btn-block"
              type="button"
              :disabled="starting || remaining <= 0"
              @click="start"
            >
              <AppIcon name="mic" :size="17" />
              {{ remaining <= 0 ? '今日次数已用完' : starting ? '正在创建面试…' : '开始 AI 面试' }}
            </button>
            <div class="iv-start-hint">
              <AppIcon name="info" :size="12" /> 开始后请保持专注，可随时结束并生成报告
            </div>
            <button class="iv-records-link" type="button" @click="goRecords">
              <AppIcon name="clock" :size="13" /> 查看历史面试记录
            </button>
          </div>
        </aside>
      </div>
    </div>
  </section>

  <el-dialog
    v-model="resumeVisible"
    title="检测到未完成的面试"
    width="480px"
    append-to-body
    :close-on-click-modal="true"
    :close-on-press-escape="true"
    :show-close="true"
  >
    <div v-if="resumeSnapshot" class="iv-resume-card">
      <span class="iv-resume-icon"><AppIcon name="mic" :size="21" /></span>
      <div>
        <b>{{ resumeSnapshot.subjectName }} · {{ resumeSnapshot.difficulty === 1 ? '简单' : resumeSnapshot.difficulty === 3 ? '困难' : '中等' }}难度</b>
        <p>
          已完成 {{ resumeSnapshot.answeredMain }} / {{ resumeSnapshot.count }} 道主问题 · 用时
          {{ formatElapsed(resumeSnapshot.elapsed) }}
        </p>
      </div>
    </div>
    <div class="iv-resume-tip">
      <AppIcon name="info" :size="15" />
      <span>继续上次面试不会重复消耗今日配额；重新开始将清空当前进度并消耗 1 次配额。</span>
    </div>
    <template #footer>
      <button class="btn btn-ghost" type="button" @click="closeResume">稍后继续</button>
      <button class="btn btn-ghost" type="button" :disabled="starting" @click="restartResume">
        重新开始
      </button>
      <button class="btn btn-primary" type="button" @click="continueResume">
        <AppIcon name="play" :size="14" /> 继续面试
      </button>
    </template>
  </el-dialog>
</template>

<style scoped>
.iv-resume-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 14px;
  padding: 12px 16px;
  border: 1px solid var(--primary-100);
  border-radius: 11px;
  background: var(--primary-soft);
}

.iv-resume-banner-main {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.iv-resume-banner-icon {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  flex: none;
  border-radius: 9px;
  background: #fff;
  color: var(--primary);
}

.iv-resume-banner b {
  display: block;
  font-size: 12.5px;
  color: var(--ink);
}

.iv-resume-banner p {
  margin: 2px 0 0;
  font-size: 11.5px;
  color: var(--text-3);
}

.iv-resume-banner-actions {
  display: flex;
  gap: 8px;
  flex: none;
}

.iv-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 54px 24px;
  text-align: center;
  color: var(--text-3);
}

.iv-state h3 {
  margin: 4px 0 0;
  font-size: 17px;
  color: var(--ink);
}

.iv-state p {
  margin: 0;
  font-size: 13px;
}

.iv-state-emoji {
  font-size: 34px;
}

.iv-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 2.5px solid var(--primary-100);
  border-top-color: var(--primary);
  animation: iv-spin 0.8s linear infinite;
}

@keyframes iv-spin {
  to {
    transform: rotate(360deg);
  }
}

.iv-config-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 330px;
  gap: 20px;
  align-items: start;
}

.iv-form-card {
  padding: 24px 26px;
}

.iv-step-title {
  display: flex;
  align-items: center;
  gap: 9px;
  margin: 6px 0 14px;
}

.iv-step-title:not(:first-child) {
  margin-top: 26px;
}

.iv-step-title .n {
  display: grid;
  place-items: center;
  width: 22px;
  height: 22px;
  border-radius: 7px;
  background: var(--primary-soft);
  color: var(--primary);
  font-size: 11px;
  font-weight: 700;
}

.iv-step-title h4 {
  margin: 0;
  font-size: 15px;
  color: var(--ink);
}

.iv-step-title .opt {
  margin-left: auto;
  font-size: 11px;
  color: var(--text-3);
}

.iv-direction-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 9px;
}

.iv-dir-option {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 7px;
  padding: 13px 8px;
  border: 1.5px solid var(--line);
  border-radius: 12px;
  background: #fff;
  color: var(--text-2);
  font: inherit;
  cursor: pointer;
  transition: all 0.16s var(--ease);
}

.iv-dir-option:hover {
  border-color: var(--primary-200);
}

.iv-dir-option.active {
  border-color: var(--primary);
  background: var(--primary-soft);
  color: var(--primary);
}

.iv-dir-icon {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  border-radius: 9px;
  font-size: 17px;
}

.iv-dir-name {
  font-size: 12px;
  font-weight: 600;
  text-align: center;
  line-height: 1.4;
}

.iv-dir-check {
  position: absolute;
  top: 6px;
  right: 6px;
  display: grid;
  place-items: center;
  width: 15px;
  height: 15px;
  border-radius: 50%;
  background: var(--primary);
  color: #fff;
}

.iv-difficulty-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
}

.iv-diff-option {
  padding: 13px 14px;
  border: 1.5px solid var(--line);
  border-radius: 11px;
  background: #fff;
  color: var(--text);
  font: inherit;
  text-align: left;
  cursor: pointer;
  transition: all 0.16s var(--ease);
}

.iv-diff-option:hover {
  border-color: var(--primary-200);
}

.iv-diff-option.active {
  border-color: var(--primary);
  background: var(--primary-soft);
}

.iv-diff-top {
  display: flex;
  align-items: center;
  gap: 6px;
}

.iv-diff-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
}

.iv-diff-top b {
  font-size: 13px;
  color: var(--ink);
}

.iv-diff-top span:last-child {
  font-size: 10px;
  color: var(--text-3);
}

.iv-diff-option p {
  margin: 6px 0 0;
  font-size: 11px;
  line-height: 1.55;
  color: var(--text-3);
}

.iv-config-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 11px 0;
  border-top: 1px dashed var(--line-2);
}

.iv-config-key {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  font-size: 13px;
  color: var(--text-2);
}

.iv-fixed-value {
  font-size: 12.5px;
  color: var(--text-3);
}

.iv-select {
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

.iv-quota-card {
  position: sticky;
  top: calc(var(--nav-h) + 18px);
  padding: 22px;
  border-radius: 16px;
  background: radial-gradient(420px 220px at 90% 0%, rgba(79, 70, 229, 0.2), transparent 65%),
    linear-gradient(140deg, #1e1b4b, #312e81 60%, #0e7490);
  color: #e2e8f0;
  box-shadow: var(--shadow);
}

.iv-quota-head {
  display: flex;
  align-items: center;
  gap: 7px;
  font-size: 14px;
  font-weight: 700;
  color: #fff;
}

.iv-quota-dots {
  display: flex;
  gap: 6px;
  margin-top: 14px;
}

.iv-quota-dots i {
  width: 28px;
  height: 8px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.2);
}

.iv-quota-dots i.used {
  background: #818cf8;
}

.iv-quota-text {
  margin-top: 10px;
  font-size: 12.5px;
  color: #cbd5e1;
}

.iv-quota-text b {
  font-size: 18px;
  color: #fff;
}

.iv-quota-tip {
  margin-top: 8px;
  font-size: 11px;
  line-height: 1.6;
  color: #94a3b8;
}

.iv-summary {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 18px;
  padding-top: 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.12);
}

.iv-summary > div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  font-size: 12px;
  color: #94a3b8;
}

.iv-summary b {
  max-width: 190px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 12px;
  color: #f8fafc;
  text-align: right;
}

.iv-start-area {
  margin-top: 20px;
}

.iv-start-area .btn-primary {
  background: #6366f1;
}

.iv-start-area .btn-primary:hover {
  background: #818cf8;
}

.iv-start-hint {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  margin-top: 9px;
  font-size: 10.5px;
  color: #94a3b8;
}

.iv-records-link {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  margin: 12px auto 0;
  border: 0;
  background: transparent;
  color: #c7d2fe;
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}

.iv-records-link:hover {
  color: #fff;
}

.iv-resume-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 14px;
  border-radius: 12px;
  background: var(--bg);
}

.iv-resume-icon {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  flex: none;
  border-radius: 12px;
  background: #fff;
  color: var(--primary);
}

.iv-resume-card b {
  font-size: 14px;
  color: var(--ink);
}

.iv-resume-card p {
  margin: 3px 0 0;
  font-size: 12px;
  color: var(--text-3);
}

.iv-resume-tip {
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

@media (max-width: 1000px) {
  .iv-config-grid {
    grid-template-columns: 1fr;
  }

  .iv-quota-card {
    position: static;
  }
}

@media (max-width: 640px) {
  .iv-direction-grid {
    grid-template-columns: repeat(2, 1fr);
  }

  .iv-difficulty-grid {
    grid-template-columns: 1fr;
  }

  .iv-form-card {
    padding: 18px;
  }
}
</style>
