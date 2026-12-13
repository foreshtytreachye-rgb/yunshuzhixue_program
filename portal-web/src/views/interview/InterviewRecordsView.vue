<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppIcon from '@/components/AppIcon.vue'
import { getInterviewRecords, getInterviewStats } from '@/api/interview'
import { useInterviewStore } from '@/store/interview'
import type { PortalInterviewRecordItem, PortalInterviewStats } from '@/types/api'

const router = useRouter()
const interviewStore = useInterviewStore()

const stats = ref<PortalInterviewStats | null>(null)
const statsLoading = ref(true)
const statsError = ref(false)
const list = ref<PortalInterviewRecordItem[]>([])
const total = ref(0)
const listLoading = ref(false)
const listError = ref(false)
const page = ref(1)
const pageSize = 5
const againLoadingId = ref<number | null>(null)

const totalMinutes = computed(() =>
  Math.round((stats.value?.totalDuration ?? 0) / 60)
)

onMounted(() => {
  void loadStats()
  void loadList()
})

async function loadStats(): Promise<void> {
  statsLoading.value = true
  statsError.value = false
  try {
    stats.value = await getInterviewStats()
  } catch {
    statsError.value = true
  } finally {
    statsLoading.value = false
  }
}

async function loadList(): Promise<void> {
  listLoading.value = true
  listError.value = false
  try {
    const result = await getInterviewRecords(page.value, pageSize)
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

function changePage(next: number): void {
  if (next === page.value) return
  page.value = next
  void loadList()
}

function viewReport(record: PortalInterviewRecordItem): void {
  if (!record.reportId) {
    ElMessage.warning('该场面试暂无报告')
    return
  }
  void router.push(`/interview/report/${record.reportId}`)
}

async function again(record: PortalInterviewRecordItem): Promise<void> {
  if (againLoadingId.value !== null) return
  if (!record.subjectId) {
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
  againLoadingId.value = record.recordId
  try {
    await interviewStore.start({
      subjectId: record.subjectId,
      subjectName: record.subjectName || 'AI 面试',
      difficulty: record.difficulty,
      count: record.questionCount,
      timeoutMinutes: 5
    })
    await router.push('/interview/session')
  } catch {
    // 全局拦截器已提示（配额/题库不足）
  } finally {
    againLoadingId.value = null
  }
}

function goConfig(): void {
  void router.push('/interview')
}

function scoreColor(score: number | null): string {
  if (score === null) return '#cbd5e1'
  if (score >= 8) return '#10b981'
  if (score >= 6) return '#f59e0b'
  return '#ef4444'
}

function ringStyle(score: number | null): Record<string, string> {
  const value = Math.max(0, Math.min(10, score ?? 0))
  return {
    background: `conic-gradient(${scoreColor(score)} ${value * 10}%, #eef1f6 0)`
  }
}

function difficultyLabel(difficulty: number): string {
  return difficulty === 1 ? '简单' : difficulty === 3 ? '困难' : '中等'
}

function formatDuration(seconds: number | null): string {
  const value = Math.max(0, seconds ?? 0)
  const hours = Math.floor(value / 3600)
  const minutes = Math.floor((value % 3600) / 60)
  const rest = value % 60
  if (hours > 0) return `${hours} 小时 ${minutes} 分钟`
  if (minutes > 0) return `${minutes} 分 ${rest} 秒`
  return `${rest} 秒`
}

function displayDate(value: string | null): string {
  return value ? value.slice(0, 16) : '—'
}
</script>

<template>
  <section class="page-hero">
    <div class="container">
      <div class="eyebrow">INTERVIEW RECORDS</div>
      <h1>面试记录</h1>
      <p>回看每一次面试的表现，复盘评分与能力变化，让下一次准备更有针对性</p>
    </div>
  </section>

  <section class="page-body">
    <div class="container">
      <div v-if="statsLoading" class="ivr-state card">
        <span class="ivr-spinner" aria-hidden="true" />
        <p>正在加载面试统计…</p>
      </div>

      <div v-else-if="statsError" class="ivr-state card">
        <span class="ivr-emoji">😵</span>
        <h3>面试统计加载失败</h3>
        <p>请检查网络后重试</p>
        <button class="btn btn-primary btn-sm" type="button" @click="loadStats">重新加载</button>
      </div>

      <template v-else>
        <div v-if="stats" class="ivr-stats">
          <div class="ivr-stat card">
            <span class="ivr-stat-icon primary"><AppIcon name="mic" :size="19" /></span>
            <div>
              <div class="ivr-stat-value">{{ stats.interviewTotal }}<small>次</small></div>
              <div class="ivr-stat-label">面试总次数</div>
            </div>
          </div>
          <div class="ivr-stat card">
            <span class="ivr-stat-icon info"><AppIcon name="target" :size="19" /></span>
            <div>
              <div class="ivr-stat-value">{{ (stats.avgScore ?? 0).toFixed(1) }}</div>
              <div class="ivr-stat-label">平均分数</div>
            </div>
          </div>
          <div class="ivr-stat card">
            <span class="ivr-stat-icon success"><AppIcon name="award" :size="19" /></span>
            <div>
              <div class="ivr-stat-value">{{ (stats.maxScore ?? 0).toFixed(1) }}</div>
              <div class="ivr-stat-label">最高分数</div>
            </div>
          </div>
          <div class="ivr-stat card">
            <span class="ivr-stat-icon warning"><AppIcon name="clock" :size="19" /></span>
            <div>
              <div class="ivr-stat-value">{{ totalMinutes }}<small>分钟</small></div>
              <div class="ivr-stat-label">累计面试时长</div>
            </div>
          </div>
        </div>

        <div v-if="listLoading" class="ivr-state card small">
          <span class="ivr-spinner" aria-hidden="true" />
          <p>正在加载面试记录…</p>
        </div>

        <div v-else-if="listError" class="ivr-state card small">
          <p>面试记录加载失败</p>
          <button class="btn btn-ghost btn-sm" type="button" @click="loadList">重试</button>
        </div>

        <div v-else-if="list.length === 0" class="ivr-state card">
          <span class="ivr-emoji">🎙️</span>
          <h3>还没有面试记录</h3>
          <p>完成第一场 AI 面试后，报告会保存在这里</p>
          <button class="btn btn-primary btn-sm" type="button" @click="goConfig">开始 AI 面试</button>
        </div>

        <template v-else>
          <div class="ivr-list">
            <article v-for="record in list" :key="record.recordId" class="ivr-item card">
              <div class="ivr-ring" :style="ringStyle(record.overallScore)">
                <span :style="{ color: scoreColor(record.overallScore) }">
                  {{ record.overallScore === null ? '—' : record.overallScore.toFixed(1) }}
                </span>
              </div>
              <div class="ivr-main">
                <h4>{{ record.subjectName || 'AI 面试' }}</h4>
                <div class="ivr-meta">
                  <span><AppIcon name="target" :size="12" /> {{ difficultyLabel(record.difficulty) }}难度</span>
                  <span><AppIcon name="clock" :size="12" /> {{ formatDuration(record.totalDuration) }}</span>
                  <span><AppIcon name="list" :size="12" /> {{ record.questionCount }} 题</span>
                  <span><AppIcon name="calendar" :size="12" /> {{ displayDate(record.completedAt) }}</span>
                </div>
              </div>
              <div class="ivr-actions">
                <button
                  class="btn btn-ghost btn-sm"
                  type="button"
                  :disabled="!record.hasReport"
                  @click="viewReport(record)"
                >
                  查看报告
                </button>
                <button
                  class="btn btn-sm ivr-again"
                  type="button"
                  :disabled="againLoadingId !== null"
                  @click="again(record)"
                >
                  <AppIcon name="refresh" :size="12" />
                  {{ againLoadingId === record.recordId ? '创建中…' : '再来一次' }}
                </button>
              </div>
            </article>
          </div>

          <div v-if="total > pageSize" class="ivr-pagination">
            <el-pagination
              background
              layout="prev, pager, next"
              :current-page="page"
              :page-size="pageSize"
              :total="total"
              @current-change="changePage"
            />
          </div>
          <div class="ivr-total">共 {{ total }} 条记录</div>
        </template>
      </template>
    </div>
  </section>
</template>

<style scoped>
.ivr-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 54px 24px;
  text-align: center;
  color: var(--text-3);
}

.ivr-state.small {
  padding: 30px 20px;
}

.ivr-state h3 {
  margin: 4px 0 0;
  font-size: 17px;
  color: var(--ink);
}

.ivr-state p {
  margin: 0;
  font-size: 13px;
}

.ivr-emoji {
  font-size: 34px;
}

.ivr-spinner {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  border: 2.5px solid var(--primary-100);
  border-top-color: var(--primary);
  animation: ivr-spin 0.8s linear infinite;
}

@keyframes ivr-spin {
  to {
    transform: rotate(360deg);
  }
}

.ivr-stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
  margin-bottom: 16px;
}

.ivr-stat {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 20px;
}

.ivr-stat-icon {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  flex: none;
  border-radius: 12px;
}

.ivr-stat-icon.primary {
  background: var(--primary-soft);
  color: var(--primary);
}

.ivr-stat-icon.info {
  background: var(--info-soft);
  color: var(--info);
}

.ivr-stat-icon.success {
  background: var(--success-soft);
  color: var(--success);
}

.ivr-stat-icon.warning {
  background: var(--warning-soft);
  color: var(--warning);
}

.ivr-stat-value {
  font-size: 25px;
  font-weight: 800;
  line-height: 1.2;
  color: var(--ink);
}

.ivr-stat-value small {
  margin-left: 3px;
  font-size: 12px;
  font-weight: 600;
  color: var(--text-3);
}

.ivr-stat-label {
  font-size: 12px;
  color: var(--text-3);
}

.ivr-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.ivr-item {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 18px 20px;
  transition: box-shadow 0.18s var(--ease);
}

.ivr-item:hover {
  box-shadow: var(--shadow-sm);
}

.ivr-ring {
  display: grid;
  place-items: center;
  width: 58px;
  height: 58px;
  flex: none;
  border-radius: 50%;
}

.ivr-ring span {
  display: grid;
  place-items: center;
  width: 46px;
  height: 46px;
  border-radius: 50%;
  background: #fff;
  font-size: 14px;
  font-weight: 800;
}

.ivr-main {
  flex: 1;
  min-width: 0;
}

.ivr-main h4 {
  margin: 0;
  font-size: 15px;
  font-weight: 700;
  color: var(--ink);
}

.ivr-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 14px;
  margin-top: 5px;
  font-size: 12px;
  color: var(--text-3);
}

.ivr-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.ivr-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex: none;
}

.ivr-again {
  border: 1px solid var(--primary-100);
  background: var(--primary-soft);
  color: var(--primary);
}

.ivr-again:hover {
  background: var(--primary-100);
}

.ivr-pagination {
  display: flex;
  justify-content: center;
  margin-top: 22px;
}

.ivr-total {
  margin-top: 10px;
  text-align: center;
  font-size: 12px;
  color: var(--text-3);
}

@media (max-width: 960px) {
  .ivr-stats {
    grid-template-columns: repeat(2, 1fr);
  }

  .ivr-item {
    flex-wrap: wrap;
  }

  .ivr-actions {
    width: 100%;
    justify-content: flex-end;
  }
}

@media (max-width: 640px) {
  .ivr-stats {
    grid-template-columns: 1fr;
  }

  .ivr-item {
    padding: 16px;
  }
}
</style>
