import type { PortalHotStage, PortalLearningOverview, PortalPlatformStats } from '@/types/api'

/**
 * 首页 mock 数据。
 * P-H01 / P-H02 / P-H03 接口就绪后，仅替换为本目录外的真实请求，页面结构不变。
 */

/** P-H01 平台数据 */
export const mockPlatformStats: PortalPlatformStats = {
  studentCount: 12860,
  questionCount: 3680,
  interviewCount: 36420,
  goodRate: 98.6
}

/** P-H02 热门阶段 */
export const mockHotStages: PortalHotStage[] = [
  {
    subjectId: 1,
    subjectName: 'AI应用与智能体开发',
    stageId: 1,
    stageName: 'RAG 与知识库',
    questionCount: 24
  },
  {
    subjectId: 2,
    subjectName: 'AI大模型开发',
    stageId: 2,
    stageName: '大模型基础',
    questionCount: 18
  },
  {
    subjectId: 3,
    subjectName: 'AI具身智能机器人开发',
    stageId: 3,
    stageName: '运动控制',
    questionCount: 16
  },
  {
    subjectId: 7,
    subjectName: 'AI视觉设计',
    stageId: 7,
    stageName: 'AIGC 设计',
    questionCount: 12
  }
]

/** 热门阶段卡片的学科图标与主题色（仅前端展示，P-H02 响应不含该字段） */
export const subjectPresentation: Record<number, { icon: string; color: string }> = {
  1: { icon: '🤖', color: '#6366f1' },
  2: { icon: '🧠', color: '#8b5cf6' },
  3: { icon: '🦾', color: '#0ea5e9' },
  7: { icon: '🎨', color: '#ec4899' }
}

const WEEK_COUNTS = [12, 18, 9, 24, 16, 21, 18]

function formatDate(date: Date): string {
  const year = date.getFullYear()
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${year}-${month}-${day}`
}

/** 构造「今天往前 7 天」的趋势数据，保证最后一项为今天 */
function buildWeekTrend(): Array<{ date: string; count: number }> {
  const trend: Array<{ date: string; count: number }> = []
  for (let offset = 6; offset >= 0; offset -= 1) {
    const date = new Date()
    date.setDate(date.getDate() - offset)
    trend.push({ date: formatDate(date), count: WEEK_COUNTS[6 - offset] })
  }
  return trend
}

/** P-H03 学习概览 */
export const mockLearningOverview: PortalLearningOverview = {
  learningStats: {
    consecutiveDays: 12,
    accuracyRate: 86.4,
    totalPracticeCount: 328
  },
  weekTrend: buildWeekTrend(),
  todayCount: WEEK_COUNTS[WEEK_COUNTS.length - 1],
  guideFinished: false
}

/** 新手引导可选技术方向（与需求 §3.8.1 的 8 个方向一致） */
export interface GuideDirection {
  id: number
  name: string
  icon: string
}

export const guideDirections: GuideDirection[] = [
  { id: 1, name: 'AI应用与智能体开发', icon: '🤖' },
  { id: 2, name: 'AI大模型开发', icon: '🧠' },
  { id: 3, name: 'AI具身智能机器人开发', icon: '🦾' },
  { id: 4, name: 'AI嵌入式_机器人开发', icon: '🔌' },
  { id: 5, name: 'AI测试', icon: '🧪' },
  { id: 6, name: 'AI运维', icon: '🛠️' },
  { id: 7, name: 'AI视觉设计', icon: '🎨' },
  { id: 8, name: 'AI视频与短剧创作', icon: '🎬' }
]
