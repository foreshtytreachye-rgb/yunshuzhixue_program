<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import * as echarts from 'echarts'
import AppIcon from '@/components/AppIcon.vue'
import { getInterviewReport } from '@/api/interview'
import { useInterviewStore } from '@/store/interview'
import type {
  PortalInterviewQuestionReview,
  PortalInterviewReport,
  PortalInterviewTranscriptTurn
} from '@/types/api'

const route = useRoute()
const router = useRouter()
const interviewStore = useInterviewStore()

const report = ref<PortalInterviewReport | null>(null)
const loading = ref(true)
const loadError = ref(false)
const replayVisible = ref(false)
const againLoading = ref(false)
const ringRef = ref<HTMLElement | null>(null)
const radarRef = ref<HTMLElement | null>(null)
let ringChart: echarts.ECharts | null = null
let radarChart: echarts.ECharts | null = null

const DIMENSION_KEYS = new Set([
  'knowledge',
  'logic',
  'project',
  'problem_solving',
  'communication',
  'learning_potential'
])

const answeredCount = computed(
  () => report.value?.questionReviews.filter((item) => item.studentAnswer).length ?? 0
)
const accuracy = computed(() => Math.round((report.value?.overallScore ?? 0) * 10))
const trend = computed(() => {
  const delta = report.value?.trendDelta
  if (delta === null || delta === undefined) return null
  if (delta > 0.05) return { dir: 'up', label: `相比上次 +${delta.toFixed(1)}` }
  if (delta < -0.05) return { dir: 'down', label: `相比上次 ${delta.toFixed(1)}` }
  return { dir: 'flat', label: '与上次持平' }
})

onMounted(() => {
  window.addEventListener('resize', resizeCharts)
  void loadReport()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeCharts)
  ringChart?.dispose()
  radarChart?.dispose()
})

async function loadReport(): Promise<void> {
  const reportId = Number(route.params.id)
  if (!Number.isInteger(reportId) || reportId <= 0) {
    loadError.value = true
    loading.value = false
    return
  }
  loading.value = true
  loadError.value = false
  try {
    report.value = await getInterviewReport(reportId)
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
  if (report.value) {
    await nextTick()
    renderCharts()
  }
}

function renderCharts(): void {
  if (!report.value) return
  renderRing()
  renderRadar()
}

function renderRing(): void {
  if (!ringRef.value || !report.value) return
  ringChart?.dispose()
  ringChart = echarts.init(ringRef.value)
  const score = Math.max(0, Math.min(10, report.value.overallScore))
  const color = scoreColor(score)
  ringChart.setOption({
    series: [
      {
        type: 'pie',
        radius: ['72%', '88%'],
        startAngle: 90,
        silent: true,
        label: { show: false },
        data: [
          { value: score * 10, itemStyle: { color } },
          { value: 100 - score * 10, itemStyle: { color: '#e2e8f0' } }
        ]
      }
    ],
    graphic: [
      {
        type: 'text',
        left: 'center',
        top: '38%',
        style: {
          text: score.toFixed(1),
          fontSize: 32,
          fontWeight: 800,
          fill: '#ffffff',
          textAlign: 'center'
        }
      },
      {
        type: 'text',
        left: 'center',
        top: '61%',
        style: {
          text: '综合评分 / 10',
          fontSize: 10,
          fill: '#cbd5e1',
          textAlign: 'center'
        }
      }
    ]
  })
}

function renderRadar(): void {
  if (!radarRef.value || !report.value) return
  radarChart?.dispose()
  radarChart = echarts.init(radarRef.value)
  const dimensions = report.value.dimensions.filter((item) => DIMENSION_KEYS.has(item.key))
  radarChart.setOption({
    radar: {
      center: ['50%', '54%'],
      radius: '66%',
      splitNumber: 5,
      indicator: dimensions.map((item) => ({ name: item.name, max: 10 })),
      axisName: { color: '#475569', fontSize: 11 },
      splitArea: { areaStyle: { color: ['#f8fafc', '#ffffff'] } },
      splitLine: { lineStyle: { color: '#e2e8f0' } },
      axisLine: { lineStyle: { color: '#e2e8f0' } }
    },
    series: [
      {
        type: 'radar',
        symbol: 'circle',
        symbolSize: 5,
        data: [
          {
            name: '能力维度',
            value: dimensions.map((item) => item.score),
            areaStyle: { color: 'rgba(79, 70, 229, 0.18)' },
            lineStyle: { color: '#4f46e5', width: 2 },
            itemStyle: { color: '#4f46e5' }
          }
        ]
      }
    ]
  })
}

function resizeCharts(): void {
  ringChart?.resize()
  radarChart?.resize()
}

function scoreColor(score: number): string {
  if (score >= 8) return '#10b981'
  if (score >= 6) return '#f59e0b'
  return '#ef4444'
}

function reviewOf(order: number | null): PortalInterviewQuestionReview | null {
  if (order === null || !report.value) return null
  return report.value.questionReviews.find((item) => item.order === order) ?? null
}

function reviewScore(order: number | null): string {
  const review = reviewOf(order)
  return review ? review.score.toFixed(1) : '—'
}

function reviewFeedback(order: number | null): string {
  return reviewOf(order)?.feedback ?? ''
}

function reviewColor(order: number | null): string {
  return scoreColor(reviewOf(order)?.score ?? 0)
}

function transcriptLabel(turn: PortalInterviewTranscriptTurn): string {
  let label = turn.role === 'ai' ? 'AI 面试官' : '我'
  if (turn.type === 'intro') {
    label += turn.role === 'ai' ? ' · 开场' : ' · 自我介绍'
  } else if (turn.type === 'follow_up') {
    label += turn.role === 'ai' ? ' · 追问' : ' · 追问回答'
  } else if (turn.type === 'main' && turn.mainOrder) {
    label += turn.role === 'ai' ? ` · 第 ${turn.mainOrder} 题` : ` · 第 ${turn.mainOrder} 题回答`
  } else if (turn.type === 'closing') {
    label += ' · 结束语'
  }
  if (turn.time) label += ` · ${turn.time}`
  return label
}

function scoreClass(score: number): string {
  if (score >= 8) return 's8'
  if (score >= 6) return 's6'
  return 's0'
}

function difficultyLabel(difficulty: number): string {
  return difficulty === 1 ? '简单' : difficulty === 3 ? '困难' : '中等'
}

function formatDuration(seconds: number | null): string {
  const value = Math.max(0, seconds ?? 0)
  const hours = Math.floor(value / 3600)
  const minutes = Math.floor((value % 3600) / 60)
  const rest = value % 60
  if (hours > 0) {
    return `${hours} 小时 ${minutes} 分钟`
  }
  if (minutes > 0) {
    return `${minutes} 分 ${rest} 秒`
  }
  return `${rest} 秒`
}

function displayDate(value: string | null): string {
  return value ? value.slice(0, 16) : '—'
}

function goRecords(): void {
  void router.push('/interview/records')
}

function openReplay(): void {
  replayVisible.value = true
}

async function again(): Promise<void> {
  if (!report.value || againLoading.value) return
  if (!report.value.subjectId) {
    ElMessage.warning('缺少面试方向信息，请前往配置页重新开始')
    return
  }
  try {
    await ElMessageBox.confirm(
      '再来一次会立即创建一场新面试，并消耗 1 次今日 AI 面试配额。',
      '再来一次？',
      { confirmButtonText: '开始面试', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  againLoading.value = true
  try {
    await interviewStore.start({
      subjectId: report.value.subjectId,
      subjectName: report.value.subjectName || 'AI 面试',
      difficulty: report.value.difficulty,
      count: report.value.questionCount,
      timeoutMinutes: 5
    })
    await router.push('/interview/session')
  } catch {
    // 全局拦截器已提示（配额/题库不足）
  } finally {
    againLoading.value = false
  }
}
</script>

<template>
  <section class="page-body report-page">
    <div class="container">
      <div v-if="loading" class="report-state card">
        <span class="report-spinner" aria-hidden="true" />
        <p>正在加载面试报告…</p>
      </div>

      <div v-else-if="loadError" class="report-state card">
        <span class="report-emoji">😵</span>
        <h3>报告加载失败</h3>
        <p>报告不存在或网络异常，请稍后重试</p>
        <div class="report-state-actions">
          <button class="btn btn-ghost btn-sm" type="button" @click="goRecords">返回记录</button>
          <button class="btn btn-primary btn-sm" type="button" @click="loadReport">重新加载</button>
        </div>
      </div>

      <template v-else-if="report">
        <div v-if="report.degraded" class="report-degraded">
          <AppIcon name="info" :size="15" />
          AI 服务未配置或暂不可用，本次报告由规则引擎生成，评分与建议仅供参考。
        </div>

        <div class="report-head card">
          <div class="report-head-main">
            <div class="eyebrow">AI INTERVIEW REPORT</div>
            <h1>{{ report.subjectName || 'AI 面试' }} · 面试报告</h1>
            <div class="report-meta">
              <span><AppIcon name="target" :size="13" /> {{ difficultyLabel(report.difficulty) }}难度</span>
              <span><AppIcon name="calendar" :size="13" /> {{ displayDate(report.completedAt) }}</span>
              <span><AppIcon name="list" :size="13" /> {{ report.questionCount }} 题 · 完成 {{ answeredCount }} 题</span>
              <span><AppIcon name="clock" :size="13" /> 用时 {{ formatDuration(report.totalDuration) }}</span>
              <span v-if="trend" class="report-trend" :class="trend.dir">
                <AppIcon :name="trend.dir === 'up' ? 'arrowUp' : trend.dir === 'down' ? 'arrowDown' : 'minus'" :size="12" />
                {{ trend.label }}
              </span>
            </div>
          </div>
          <div class="report-score-wrap">
            <div ref="ringRef" class="report-ring" />
            <div class="report-score-detail">
              <div><span>回答准确度</span><b>{{ accuracy }}%</b></div>
              <div><span>面试时长</span><b>{{ formatDuration(report.totalDuration) }}</b></div>
              <div><span>答题数量</span><b>{{ answeredCount }} / {{ report.questionCount }}</b></div>
            </div>
          </div>
        </div>

        <div class="report-grid">
          <div class="report-main">
            <div class="card report-card">
              <div class="report-card-head">
                <span><AppIcon name="chart" :size="17" /> 能力分析</span>
                <small>共 6 个维度</small>
              </div>
              <div class="report-ability-wrap">
                <div ref="radarRef" class="report-radar" />
                <div class="report-ability-grid">
                  <div
                    v-for="dimension in report.dimensions"
                    :key="dimension.key"
                    class="report-ability"
                    :class="scoreClass(dimension.score)"
                  >
                    <div class="report-ability-top">
                      <span>{{ dimension.name }}</span>
                      <b :style="{ color: scoreColor(dimension.score) }">{{ dimension.score.toFixed(1) }}</b>
                    </div>
                    <div class="report-ability-bar">
                      <i :style="{ width: `${dimension.score * 10}%`, background: scoreColor(dimension.score) }" />
                    </div>
                  </div>
                </div>
              </div>
            </div>

            <div class="card report-card">
              <div class="report-card-head">
                <span><AppIcon name="award" :size="17" /> 优点与待提升</span>
              </div>
              <div class="report-pros-cons">
                <div class="report-pc-block good">
                  <h5><AppIcon name="checkCircle" :size="14" /> 你的优点</h5>
                  <ul>
                    <li v-for="item in report.strengths" :key="item.name">
                      <b>{{ item.name }}：</b>{{ item.text }}
                    </li>
                  </ul>
                </div>
                <div class="report-pc-block improve">
                  <h5><AppIcon name="arrowUp" :size="14" /> 待提升</h5>
                  <ul>
                    <li v-for="item in report.weaknesses" :key="`${item.name}-${item.problem}`">
                      <b>{{ item.name }}：</b>{{ item.problem }}
                      <span>建议：{{ item.advice }}</span>
                    </li>
                  </ul>
                </div>
              </div>
            </div>

            <div class="card report-card">
              <div class="report-card-head">
                <span><AppIcon name="sparkles" :size="17" /> 改进建议</span>
              </div>
              <div class="report-suggestions">
                <div v-for="(suggestion, index) in report.suggestions" :key="index">
                  <span>{{ index + 1 }}</span>
                  <p>{{ suggestion }}</p>
                </div>
              </div>
            </div>
          </div>

          <aside class="report-side">
            <div class="card report-card">
              <div class="report-card-head">
                <span><AppIcon name="file" :size="17" /> 面试数据</span>
              </div>
              <div class="report-data-list">
                <div><span>技术方向</span><b>{{ report.subjectName || '—' }}</b></div>
                <div><span>面试难度</span><b>{{ difficultyLabel(report.difficulty) }}</b></div>
                <div><span>题目数量</span><b>{{ report.questionCount }} 题</b></div>
                <div><span>答题数量</span><b>{{ answeredCount }} / {{ report.questionCount }}</b></div>
                <div><span>综合评分</span><b :style="{ color: scoreColor(report.overallScore) }">{{ report.overallScore.toFixed(1) }} / 10</b></div>
                <div><span>面试用时</span><b>{{ formatDuration(report.totalDuration) }}</b></div>
                <div><span>AI 补题占比</span><b>{{ report.aiCoverage }}%</b></div>
              </div>
              <div class="report-data-tip">
                <AppIcon name="info" :size="12" /> 报告基于本次作答内容生成，分数越高代表该维度表现越稳定。
              </div>
            </div>

            <div class="card report-card">
              <div class="report-card-head">
                <span><AppIcon name="zap" :size="17" /> 能力提升建议</span>
              </div>
              <div class="report-improve-list">
                <div v-for="card in report.improveCards" :key="card.title" class="report-improve-card">
                  <span class="report-improve-icon"><AppIcon :name="card.icon || 'sparkles'" :size="16" /></span>
                  <div>
                    <b>{{ card.title }}</b>
                    <p>{{ card.text }}</p>
                  </div>
                </div>
              </div>
            </div>

            <div class="card report-card">
              <div class="report-card-head">
                <span><AppIcon name="settings" :size="17" /> 操作</span>
              </div>
              <div class="report-actions">
                <button class="btn btn-ghost btn-block" type="button" @click="goRecords">
                  <AppIcon name="clock" :size="15" /> 查看历史记录
                </button>
                <button class="btn btn-ghost btn-block" type="button" @click="openReplay">
                  <AppIcon name="play" :size="15" /> 查看面试回放
                </button>
                <button class="btn btn-primary btn-block" type="button" :disabled="againLoading" @click="again">
                  <AppIcon name="refresh" :size="15" /> {{ againLoading ? '正在创建…' : '再来一次' }}
                </button>
              </div>
            </div>
          </aside>
        </div>
      </template>
    </div>

    <el-dialog v-model="replayVisible" title="面试回放" width="720px" append-to-body>
      <div v-if="report" class="report-replay">
        <div class="report-replay-head">
          {{ report.subjectName || 'AI 面试' }} · {{ difficultyLabel(report.difficulty) }} ·
          {{ displayDate(report.completedAt) }}
        </div>
        <div v-if="report.transcript.length" class="report-transcript">
          <div
            v-for="(turn, index) in report.transcript"
            :key="`${index}-${turn.time}`"
            class="report-transcript-row"
            :class="turn.role"
          >
            <div class="report-transcript-name">{{ transcriptLabel(turn) }}</div>
            <div class="report-transcript-bubble">{{ turn.content }}</div>
            <div
              v-if="turn.role === 'ai' && turn.type === 'main' && reviewOf(turn.mainOrder)"
              class="report-transcript-score"
            >
              <b :style="{ color: reviewColor(turn.mainOrder) }">{{ reviewScore(turn.mainOrder) }}</b>
              <span>/ 10</span>
              <p>{{ reviewFeedback(turn.mainOrder) }}</p>
            </div>
          </div>
        </div>
        <div v-else class="report-replay-list">
          <div v-for="item in report.questionReviews" :key="item.order" class="report-replay-item">
            <div class="report-replay-title">
              <span class="report-replay-no">第 {{ item.order }} 题</span>
              <span class="report-replay-score" :style="{ color: scoreColor(item.score) }">{{ item.score.toFixed(1) }} / 10</span>
            </div>
            <p class="report-replay-question">{{ item.questionText }}</p>
            <div class="report-replay-answer">
              <b>你的回答</b>
              <span>{{ item.studentAnswer || '未作答' }}</span>
            </div>
            <div v-if="item.feedback" class="report-replay-feedback">
              <b>反馈</b>
              <span>{{ item.feedback }}</span>
            </div>
          </div>
        </div>
      </div>
      <template #footer>
        <button class="btn btn-ghost" type="button" @click="replayVisible = false">关闭</button>
      </template>
    </el-dialog>
  </section>
</template>

<style scoped>
.report-page {
  padding-top: 26px;
}

.report-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 54px 24px;
  text-align: center;
  color: var(--text-3);
}

.report-state h3 {
  margin: 4px 0 0;
  font-size: 17px;
  color: var(--ink);
}

.report-state p {
  margin: 0;
  font-size: 13px;
}

.report-emoji {
  font-size: 34px;
}

.report-state-actions {
  display: flex;
  gap: 8px;
  margin-top: 6px;
}

.report-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 2.5px solid var(--primary-100);
  border-top-color: var(--primary);
  animation: report-spin 0.8s linear infinite;
}

@keyframes report-spin {
  to {
    transform: rotate(360deg);
  }
}

.report-degraded {
  display: flex;
  align-items: center;
  gap: 7px;
  margin-bottom: 14px;
  padding: 10px 14px;
  border: 1px dashed #fcd34d;
  border-radius: 10px;
  background: #fffbeb;
  color: #b45309;
  font-size: 12px;
}

.report-head {
  display: flex;
  align-items: center;
  gap: 22px;
  padding: 26px 30px;
  background: linear-gradient(120deg, #1e1b4b, #312e81 58%, #0e7490);
  color: #e2e8f0;
}

.report-head-main {
  flex: 1;
  min-width: 0;
}

.report-head .eyebrow {
  color: #a5b4fc;
}

.report-head h1 {
  margin: 6px 0 12px;
  font-size: 25px;
  font-weight: 800;
  letter-spacing: -0.4px;
  color: #fff;
}

.report-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  font-size: 12px;
  color: #cbd5e1;
}

.report-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.report-trend {
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 600;
}

.report-trend.up {
  background: rgba(16, 185, 129, 0.16);
  color: #6ee7b7;
}

.report-trend.down {
  background: rgba(239, 68, 68, 0.16);
  color: #fca5a5;
}

.report-trend.flat {
  background: rgba(245, 158, 11, 0.16);
  color: #fcd34d;
}

.report-score-wrap {
  display: flex;
  align-items: center;
  gap: 18px;
  flex: none;
}

.report-ring {
  width: 148px;
  height: 148px;
}

.report-score-detail {
  display: flex;
  flex-direction: column;
  gap: 9px;
  min-width: 116px;
}

.report-score-detail > div {
  display: flex;
  flex-direction: column;
  gap: 1px;
}

.report-score-detail span {
  font-size: 10.5px;
  color: #94a3b8;
}

.report-score-detail b {
  font-size: 13px;
  color: #fff;
}

.report-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 330px;
  gap: 16px;
  margin-top: 16px;
  align-items: start;
}

.report-main,
.report-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.report-card {
  padding: 20px 22px;
}

.report-card-head {
  display: flex;
  align-items: center;
  gap: 7px;
  padding-bottom: 12px;
  border-bottom: 1px dashed var(--line);
  font-size: 14px;
  font-weight: 700;
  color: var(--ink);
}

.report-card-head small {
  margin-left: auto;
  font-size: 11px;
  font-weight: 500;
  color: var(--text-3);
}

.report-ability-wrap {
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: 12px;
  align-items: center;
  padding-top: 10px;
}

.report-radar {
  width: 280px;
  height: 250px;
}

.report-ability-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px 16px;
}

.report-ability-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  color: var(--text-2);
}

.report-ability-top b {
  font-size: 13px;
}

.report-ability-bar {
  height: 6px;
  margin-top: 5px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--bg-2);
}

.report-ability-bar i {
  display: block;
  height: 100%;
  border-radius: inherit;
}

.report-pros-cons {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 14px;
  padding-top: 14px;
}

.report-pc-block {
  padding: 14px;
  border-radius: 11px;
}

.report-pc-block.good {
  background: var(--success-soft);
}

.report-pc-block.improve {
  background: var(--warning-soft);
}

.report-pc-block h5 {
  display: flex;
  align-items: center;
  gap: 5px;
  margin: 0 0 8px;
  font-size: 12.5px;
  color: #047857;
}

.report-pc-block.improve h5 {
  color: #b45309;
}

.report-pc-block ul {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.report-pc-block li {
  font-size: 12px;
  line-height: 1.7;
  color: var(--text);
}

.report-pc-block li b {
  color: var(--ink);
}

.report-pc-block li span {
  display: block;
  margin-top: 2px;
  color: var(--text-2);
}

.report-suggestions {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: 14px;
}

.report-suggestions > div {
  display: flex;
  gap: 9px;
  padding: 10px 12px;
  border-radius: 9px;
  background: var(--bg);
}

.report-suggestions span {
  display: grid;
  place-items: center;
  width: 20px;
  height: 20px;
  flex: none;
  border-radius: 6px;
  background: var(--primary-soft);
  color: var(--primary);
  font-size: 10px;
  font-weight: 700;
}

.report-suggestions p {
  margin: 0;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--text);
}

.report-data-list {
  display: flex;
  flex-direction: column;
  gap: 9px;
  padding-top: 12px;
}

.report-data-list > div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: 12px;
  color: var(--text-3);
}

.report-data-list b {
  max-width: 190px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--text);
  text-align: right;
}

.report-data-tip {
  display: flex;
  align-items: flex-start;
  gap: 5px;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed var(--line);
  font-size: 11px;
  line-height: 1.6;
  color: var(--text-3);
}

.report-improve-list {
  display: flex;
  flex-direction: column;
  gap: 9px;
  padding-top: 12px;
}

.report-improve-card {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 11px 12px;
  border-radius: 9px;
  background: var(--bg);
}

.report-improve-icon {
  display: grid;
  place-items: center;
  width: 30px;
  height: 30px;
  flex: none;
  border-radius: 8px;
  background: #fff;
  color: var(--primary);
}

.report-improve-card b {
  display: block;
  font-size: 12px;
  color: var(--ink);
}

.report-improve-card p {
  margin: 3px 0 0;
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--text-3);
}

.report-actions {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-top: 12px;
}

.report-transcript {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 58vh;
  overflow-y: auto;
  padding-right: 4px;
}

.report-transcript-row {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}

.report-transcript-row.user {
  align-items: flex-end;
}

.report-transcript-name {
  margin-bottom: 4px;
  font-size: 11px;
  color: var(--text-3);
}

.report-transcript-bubble {
  max-width: 88%;
  padding: 10px 13px;
  border: 1px solid var(--line-2);
  border-radius: 10px;
  border-top-left-radius: 3px;
  background: #fff;
  font-size: 12.5px;
  line-height: 1.7;
  white-space: pre-wrap;
  word-break: break-word;
}

.report-transcript-row.user .report-transcript-bubble {
  border-color: var(--primary);
  border-top-left-radius: 10px;
  border-top-right-radius: 3px;
  background: var(--primary);
  color: #fff;
}

.report-transcript-score {
  margin-top: 5px;
  padding: 7px 10px;
  border-radius: 8px;
  background: var(--bg);
  font-size: 11px;
  color: var(--text-3);
}

.report-transcript-score b {
  font-size: 14px;
}

.report-transcript-score p {
  margin: 3px 0 0;
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--text-2);
}

.report-replay-head {
  margin-bottom: 12px;
  font-size: 12px;
  color: var(--text-3);
}

.report-replay-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
  max-height: 58vh;
  overflow-y: auto;
  padding-right: 4px;
}

.report-replay-item {
  padding: 13px 14px;
  border: 1px solid var(--line-2);
  border-radius: 10px;
  background: #fff;
}

.report-replay-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
}

.report-replay-no {
  font-size: 12px;
  font-weight: 700;
  color: var(--primary);
}

.report-replay-score {
  font-size: 12px;
  font-weight: 700;
}

.report-replay-question {
  margin: 7px 0;
  font-size: 13px;
  line-height: 1.7;
  color: var(--ink);
}

.report-replay-answer,
.report-replay-feedback {
  display: flex;
  gap: 8px;
  margin-top: 5px;
  font-size: 12px;
  line-height: 1.7;
  color: var(--text-2);
}

.report-replay-answer b,
.report-replay-feedback b {
  flex: none;
  color: var(--text-3);
  font-weight: 500;
}

.report-replay-answer span {
  white-space: pre-wrap;
  color: var(--text);
}

.report-replay-feedback span {
  color: var(--text-3);
}

@media (max-width: 1100px) {
  .report-grid {
    grid-template-columns: 1fr;
  }

  .report-head {
    flex-direction: column;
    align-items: flex-start;
  }

  .report-score-wrap {
    width: 100%;
    justify-content: center;
  }
}

@media (max-width: 820px) {
  .report-ability-wrap {
    grid-template-columns: 1fr;
  }

  .report-radar {
    width: 100%;
    height: 240px;
  }

  .report-pros-cons {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .report-head {
    padding: 20px;
  }

  .report-head h1 {
    font-size: 21px;
  }

  .report-score-wrap {
    flex-direction: column;
    gap: 8px;
  }

  .report-score-detail {
    flex-direction: row;
    flex-wrap: wrap;
    gap: 12px;
  }

  .report-ability-grid {
    grid-template-columns: 1fr;
  }

  .report-card {
    padding: 16px;
  }
}
</style>
