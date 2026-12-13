<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { ArrowRight, Management, Plus, Refresh, VideoPlay } from '@element-plus/icons-vue'
import AdminPage from '@/components/AdminPage.vue'
import StatCards from '@/components/StatCards.vue'
import {
  fetchDashboardOverview,
  fetchQuestionDistribution,
  fetchRecentActivities,
  fetchUserGrowth,
  type DashboardOverview,
  type QuestionDistribution,
  type RecentActivity,
  type UserGrowth,
  type UserGrowthRange
} from '@/api/stats'

const router = useRouter()

const loading = ref(false)
const updatedAt = ref('')
const overview = ref<DashboardOverview | null>(null)
const growthRange = ref<UserGrowthRange>(7)
const growth = ref<UserGrowth | null>(null)
const growthLoading = ref(false)
const distribution = ref<QuestionDistribution | null>(null)
const activities = ref<RecentActivity[]>([])

const growthChartRef = ref<HTMLElement | null>(null)
const distributionChartRef = ref<HTMLElement | null>(null)
let growthChart: echarts.ECharts | null = null
let distributionChart: echarts.ECharts | null = null
let growthRequestSeq = 0

const numberFormatter = new Intl.NumberFormat('zh-CN')

const statItems = computed(() => {
  const data = overview.value
  return [
    {
      label: '学科数量',
      value: data ? numberFormatter.format(data.subjectCount) : '—',
      hint: data ? `近 30 天 +${numberFormatter.format(data.subjectAddedLast30Days)}` : '近 30 天新增 —',
      tone: 'primary' as const
    },
    {
      label: '题目数量',
      value: data ? numberFormatter.format(data.questionCount) : '—',
      hint: data ? `本周新增 ${numberFormatter.format(data.questionAddedThisWeek)} 道` : '本周新增 —',
      tone: 'success' as const
    },
    {
      label: '注册用户',
      value: data ? numberFormatter.format(data.studentCount) : '—',
      hint: data ? `近 7 天 +${numberFormatter.format(data.studentAddedLast7Days)}` : '近 7 天新增 —',
      tone: 'warning' as const
    },
    {
      label: 'AI 面试次数',
      value: data ? numberFormatter.format(data.interviewCount) : '—',
      hint: data ? interviewHint(data.interviewGrowthRate) : '较上周 —',
      tone: 'danger' as const
    }
  ]
})

const growthTotal = computed(
  () => growth.value?.points.reduce((sum, point) => sum + point.count, 0) ?? 0
)

onMounted(() => {
  window.addEventListener('resize', resizeCharts)
  void loadAll()
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', resizeCharts)
  growthChart?.dispose()
  growthChart = null
  distributionChart?.dispose()
  distributionChart = null
})

watch(growthRange, () => {
  void loadGrowth()
})

async function loadAll(): Promise<void> {
  loading.value = true
  try {
    await Promise.all([loadOverview(), loadGrowth(), loadDistribution(), loadActivities()])
    updatedAt.value = formatNow()
  } finally {
    loading.value = false
  }
}

async function loadOverview(): Promise<void> {
  try {
    overview.value = await fetchDashboardOverview()
  } catch {
    overview.value = null
  }
}

async function loadGrowth(): Promise<void> {
  const seq = ++growthRequestSeq
  growthLoading.value = true
  try {
    const data = await fetchUserGrowth(growthRange.value)
    // 快速切换区间时丢弃过期响应
    if (seq !== growthRequestSeq) return
    growth.value = data
    await nextTick()
    renderGrowth()
  } catch {
    if (seq !== growthRequestSeq) return
    growth.value = null
    await nextTick()
    growthChart?.clear()
  } finally {
    if (seq === growthRequestSeq) {
      growthLoading.value = false
    }
  }
}

async function loadDistribution(): Promise<void> {
  try {
    distribution.value = await fetchQuestionDistribution()
    await nextTick()
    renderDistribution()
  } catch {
    distribution.value = null
    distributionChart?.clear()
  }
}

async function loadActivities(): Promise<void> {
  try {
    activities.value = (await fetchRecentActivities(1, 6)).list
  } catch {
    activities.value = []
  }
}

function renderGrowth(): void {
  if (!growthChartRef.value) return
  growthChart?.dispose()
  growthChart = echarts.init(growthChartRef.value)
  const points = growth.value?.points ?? []
  growthChart.setOption({
    tooltip: {
      trigger: 'axis',
      formatter: '{b}<br/>新增注册：{c} 人',
      backgroundColor: 'rgba(15, 23, 42, 0.92)',
      borderWidth: 0,
      textStyle: { color: '#f8fafc', fontSize: 12 }
    },
    grid: { left: 8, right: 18, top: 24, bottom: 6, containLabel: true },
    xAxis: {
      type: 'category',
      boundaryGap: false,
      data: points.map((point) => point.date.slice(5)),
      axisLine: { lineStyle: { color: '#e5e7eb' } },
      axisTick: { show: false },
      axisLabel: {
        color: '#94a3b8',
        fontSize: 11,
        interval: growthRange.value === 7 ? 0 : 'auto'
      }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#94a3b8', fontSize: 11 },
      splitLine: { lineStyle: { color: '#f1f5f9' } }
    },
    series: [
      {
        name: '新增注册',
        type: 'line',
        smooth: true,
        symbol: 'circle',
        symbolSize: 6,
        data: points.map((point) => point.count),
        lineStyle: { color: '#6366f1', width: 2.5 },
        itemStyle: { color: '#6366f1', borderColor: '#ffffff', borderWidth: 2 },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(99, 102, 241, 0.24)' },
            { offset: 1, color: 'rgba(99, 102, 241, 0)' }
          ])
        }
      }
    ]
  })
}

function renderDistribution(): void {
  const data = distribution.value
  if (!data || data.total <= 0 || !distributionChartRef.value) return
  distributionChart?.dispose()
  distributionChart = echarts.init(distributionChartRef.value)
  distributionChart.setOption({
    tooltip: {
      trigger: 'item',
      formatter: '{b}<br/>{c} 道（{d}%）',
      backgroundColor: 'rgba(15, 23, 42, 0.92)',
      borderWidth: 0,
      textStyle: { color: '#f8fafc', fontSize: 12 }
    },
    legend: {
      orient: 'vertical',
      right: 0,
      top: 'middle',
      type: 'scroll',
      itemWidth: 9,
      itemHeight: 9,
      itemGap: 9,
      textStyle: { color: '#64748b', fontSize: 11 },
      formatter: (name: string) => (name.length > 10 ? `${name.slice(0, 10)}…` : name)
    },
    series: [
      {
        name: '题目学科分布',
        type: 'pie',
        center: ['33%', '48%'],
        radius: ['42%', '64%'],
        avoidLabelOverlap: true,
        label: { show: false },
        labelLine: { show: false },
        itemStyle: { borderColor: '#ffffff', borderWidth: 2, borderRadius: 6 },
        data: data.items.map((item) => ({
          name: item.subjectName,
          value: item.questionCount,
          itemStyle: { color: item.themeColor || '#6366f1' }
        }))
      }
    ],
    graphic: [
      {
        type: 'text',
        left: '33%',
        top: '40%',
        style: {
          text: numberFormatter.format(data.total),
          fontSize: 24,
          fontWeight: 800,
          fill: '#1f2937',
          textAlign: 'center'
        }
      },
      {
        type: 'text',
        left: '33%',
        top: '52%',
        style: {
          text: '题目总数',
          fontSize: 11,
          fill: '#94a3b8',
          textAlign: 'center'
        }
      }
    ]
  })
}

function resizeCharts(): void {
  growthChart?.resize()
  distributionChart?.resize()
}

function interviewHint(rate: number | null): string {
  if (rate === null) return '较上周 —'
  return `较上周 ${rate >= 0 ? '+' : ''}${rate.toFixed(1)}%`
}

function formatNow(): string {
  const now = new Date()
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${pad(now.getMonth() + 1)}-${pad(now.getDate())} ${pad(now.getHours())}:${pad(now.getMinutes())}`
}

function formatActivityTime(value: string): string {
  return value && value.length >= 16 ? value.slice(5, 16) : value || '—'
}

function activityDetail(row: { targetType?: string; targetName?: string }): string {
  const parts = [row.targetType, row.targetName].filter((item) => item && item.trim())
  return parts.length > 0 ? parts.join(' · ') : '—'
}

function actionTagType(action: string): 'success' | 'warning' | 'danger' | 'info' {
  if (action === '删除') return 'danger'
  if (action === '禁用启用' || action === '修改') return 'warning'
  if (action === '新增') return 'success'
  return 'info'
}

function goRoutes(): void {
  void router.push('/content/routes')
}

function createRoute(): void {
  void router.push({ path: '/content/routes', query: { create: '1' } })
}

function goCourses(): void {
  void router.push('/content/courses')
}

function goLogs(): void {
  void router.push('/system/logs')
}
</script>

<template>
  <AdminPage title="数据看板" description="平台运营指标、增长趋势与最近活动。">
    <template #actions>
      <span v-if="updatedAt" class="dashboard-updated">数据更新于 {{ updatedAt }}</span>
      <el-button :icon="Refresh" :loading="loading" @click="loadAll">刷新数据</el-button>
    </template>

    <div v-loading="loading" class="dashboard-body">
      <StatCards :items="statItems" />

      <div class="dashboard-main">
        <el-card class="chart-card" shadow="never">
          <div class="chart-card-head">
            <div class="chart-title">
              <b>用户增长趋势</b>
              <span class="chart-sub">区间新增注册 +{{ numberFormatter.format(growthTotal) }}</span>
            </div>
            <el-radio-group v-model="growthRange" size="small">
              <el-radio-button :label="7">近 7 天</el-radio-button>
              <el-radio-button :label="30">近 30 天</el-radio-button>
              <el-radio-button :label="90">近 90 天</el-radio-button>
            </el-radio-group>
          </div>
          <div v-loading="growthLoading" class="chart-body">
            <div ref="growthChartRef" class="chart-canvas"></div>
            <div v-if="!growthLoading && (!growth || growth.points.length === 0)" class="chart-empty">
              暂无增长数据
            </div>
          </div>
        </el-card>

        <el-card class="chart-card" shadow="never">
          <div class="chart-card-head"><b>快捷操作</b></div>
          <div class="quick-list">
            <button v-permission="'route:view'" type="button" class="quick-item" @click="goRoutes">
              <span class="quick-icon"><el-icon><Management /></el-icon></span>
              <span class="quick-text">
                <b>管理学习路线</b>
                <span>编排课程与学习顺序</span>
              </span>
              <el-icon class="quick-arrow"><ArrowRight /></el-icon>
            </button>
            <button v-permission="'route:add'" type="button" class="quick-item" @click="createRoute">
              <span class="quick-icon"><el-icon><Plus /></el-icon></span>
              <span class="quick-text">
                <b>创建新路线</b>
                <span>从课程库挑选课程</span>
              </span>
              <el-icon class="quick-arrow"><ArrowRight /></el-icon>
            </button>
            <button v-permission="'course:view'" type="button" class="quick-item" @click="goCourses">
              <span class="quick-icon"><el-icon><VideoPlay /></el-icon></span>
              <span class="quick-text">
                <b>B站课程库</b>
                <span>维护课程与批量导入</span>
              </span>
              <el-icon class="quick-arrow"><ArrowRight /></el-icon>
            </button>
          </div>
        </el-card>
      </div>

      <div class="dashboard-secondary">
        <el-card class="chart-card" shadow="never">
          <div class="chart-card-head">
            <b>题目学科分布</b>
            <span class="chart-meta">共 {{ numberFormatter.format(distribution?.total ?? 0) }} 道</span>
          </div>
          <div class="chart-body">
            <div ref="distributionChartRef" class="chart-canvas"></div>
            <div v-if="!distribution || distribution.total === 0" class="chart-empty">
              暂无题目数据
            </div>
          </div>
        </el-card>

        <el-card class="chart-card" shadow="never">
          <div class="chart-card-head">
            <b>最近活动</b>
            <el-button
              v-permission="'system:log_view'"
              text
              type="primary"
              :icon="ArrowRight"
              @click="goLogs"
            >查看全部</el-button>
          </div>
          <el-table :data="activities" empty-text="暂无最近活动" size="small">
            <el-table-column prop="username" label="用户" width="96" show-overflow-tooltip />
            <el-table-column label="操作" width="92">
              <template #default="{ row }">
                <el-tag :type="actionTagType(row.action)" size="small" effect="light">
                  {{ row.action }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="详情" min-width="140" show-overflow-tooltip>
              <template #default="{ row }">{{ activityDetail(row) }}</template>
            </el-table-column>
            <el-table-column label="时间" width="104">
              <template #default="{ row }">{{ formatActivityTime(row.createdAt) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </div>
    </div>
  </AdminPage>
</template>

<style scoped>
.dashboard-updated {
  margin-right: 4px;
  color: var(--ys-text-3);
  font-size: 12px;
}

.dashboard-main {
  display: grid;
  grid-template-columns: minmax(0, 2fr) minmax(0, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}

.dashboard-secondary {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 16px;
}

.chart-card {
  border-radius: 12px;
}

.chart-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.chart-card-head b {
  font-size: 14px;
}

.chart-title {
  display: flex;
  align-items: baseline;
  gap: 10px;
  min-width: 0;
}

.chart-sub {
  color: var(--ys-text-3);
  font-size: 12px;
  white-space: nowrap;
}

.chart-meta {
  color: var(--ys-text-3);
  font-size: 12px;
}

.chart-body {
  position: relative;
}

.chart-canvas {
  width: 100%;
  height: 290px;
}

.chart-empty {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--ys-text-3);
  font-size: 13px;
  background: rgba(255, 255, 255, 0.92);
}

.quick-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.quick-item {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 14px;
  border: 1px solid #eef0f5;
  border-radius: 10px;
  background: #fafbfd;
  text-align: left;
  cursor: pointer;
  transition: border-color 0.18s ease, background 0.18s ease, transform 0.18s ease;
}

.quick-item:hover {
  border-color: #c7d2fe;
  background: #f5f7ff;
  transform: translateY(-1px);
}

.quick-icon {
  display: inline-flex;
  flex: none;
  width: 36px;
  height: 36px;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: #eef2ff;
  color: var(--ys-primary);
  font-size: 18px;
}

.quick-text {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 2px;
  min-width: 0;
}

.quick-text b {
  color: var(--ys-text);
  font-size: 13px;
}

.quick-text span {
  color: var(--ys-text-3);
  font-size: 12px;
}

.quick-arrow {
  flex: none;
  color: #cbd5e1;
}

@media (max-width: 1100px) {
  .dashboard-main,
  .dashboard-secondary {
    grid-template-columns: 1fr;
  }
}
</style>
