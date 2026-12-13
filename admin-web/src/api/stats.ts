import { http } from './request'
import type { PageResult } from '@/types/api'

/** A-D01 数据看板统计卡。 */
export interface DashboardOverview {
  subjectCount: number
  subjectAddedLast30Days: number
  questionCount: number
  questionAddedThisWeek: number
  studentCount: number
  studentAddedLast7Days: number
  interviewCount: number
  /** 近 7 天环比（百分数）；上一周期无数据时为 null。 */
  interviewGrowthRate: number | null
}

export type UserGrowthRange = 7 | 30 | 90

export interface UserGrowthPoint {
  date: string
  count: number
}

/** A-D02 用户增长趋势（日粒度）。 */
export interface UserGrowth {
  range: UserGrowthRange
  points: UserGrowthPoint[]
}

export interface QuestionDistributionItem {
  subjectId: number
  subjectName: string
  themeColor: string
  questionCount: number
}

/** A-D03 题目学科分布。 */
export interface QuestionDistribution {
  total: number
  items: QuestionDistributionItem[]
}

/** A-D04 最近活动行。 */
export interface RecentActivity {
  id: number
  username: string
  action: string
  targetType: string
  targetName: string
  createdAt: string
}

export function fetchDashboardOverview(): Promise<DashboardOverview> {
  return http.get<DashboardOverview>('/dashboard/overview')
}

export function fetchUserGrowth(range: UserGrowthRange): Promise<UserGrowth> {
  return http.get<UserGrowth>('/dashboard/user-growth', { range })
}

export function fetchQuestionDistribution(): Promise<QuestionDistribution> {
  return http.get<QuestionDistribution>('/dashboard/question-distribution')
}

export function fetchRecentActivities(
  page = 1,
  pageSize = 6
): Promise<PageResult<RecentActivity>> {
  return http.get<PageResult<RecentActivity>>('/dashboard/recent-activities', { page, pageSize })
}
