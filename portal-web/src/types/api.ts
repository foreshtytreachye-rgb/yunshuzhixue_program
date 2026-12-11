/** 统一响应结构（04 §2.3） */
export interface ApiResponse<T> {
  code: number
  message: string
  data: T
  fieldErrors: FieldErrorItem[] | null
  fileErrors: FileErrorItem[] | null
}

export interface FieldErrorItem {
  field: string
  reason: string
}

export interface FileErrorItem {
  row: number
  field: string
  reason: string
}

/** 统一分页结构（04 §2.4） */
export interface PageResult<T> {
  list: T[]
  total: number
  page: number
  pageSize: number
}

/** 学员端站点配置（P-S01 / D4-23） */
export interface PortalSiteSettings {
  siteName: string | null
  siteDescription: string | null
  logoUrl: string | null
  defaultAvatar: string | null
}

/** 学员端个人资料（P-M01） */
export interface PortalProfile {
  id: number
  nickname: string
  mobile: string
  email: string | null
  gender: number
  preferredSubjectId: number | null
  avatar: string | null
  guideFinished: boolean
  stats: {
    practiceCount: number
    interviewCount: number
    wrongQuestionCount: number
  }
  study: {
    totalDays: number
    accuracyRate: number
  }
}

/** 学员端修改资料（P-M02） */
export interface PortalProfileUpdateRequest {
  nickname?: string
  email?: string
  gender?: number
  preferredSubjectId?: number
  avatar?: string
}

/** 学员端首页平台数据（P-H01） */
export interface PortalPlatformStats {
  studentCount: number
  questionCount: number
  interviewCount: number
  goodRate: number
}

/** 学员端热门阶段（P-H02） */
export interface PortalHotStage {
  stageId: number
  subjectId: number
  subjectName: string
  stageName: string
  questionCount: number
}

/** 学员端学习概览（P-H03，仅登录用户） */
export interface PortalLearningOverview {
  learningStats: {
    consecutiveDays: number
    accuracyRate: number
    totalPracticeCount: number
  }
  weekTrend: Array<{ date: string; count: number }>
  todayCount: number
  guideFinished: boolean
}
