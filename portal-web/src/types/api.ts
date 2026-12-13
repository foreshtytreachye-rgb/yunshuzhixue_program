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

/** 学员端路线摘要（P-R01 学科节点内的路线 Tab） */
export interface PortalRouteSummary {
  id: number
  name: string
  targetEducation: string | null
  description: string | null
  courseCount: number
  completedCourseCount: number
  progress: number
  lastCompletedAt: string | null
}

/** 学员端学科节点（P-R01，含 routeCount=0 的学科） */
export interface PortalRouteSubjectNode {
  subjectId: number
  subjectName: string
  subjectIcon: string
  routeCount: number
  courseCount: number
  completedCourseCount: number
  progress: number
  routes: PortalRouteSummary[]
}

/** 学员端路线课程（P-R02，按 sortOrder 升序） */
export interface PortalRouteCourse {
  routeCourseId: number
  courseId: number
  name: string
  bvid: string | null
  durationMinutes: number
  source: number
  coverUrl: string | null
  completed: boolean
  sortOrder: number
}

/** 学员端路线详情（P-R02） */
export interface PortalRouteDetail {
  id: number
  name: string
  subjectId: number
  targetEducation: string | null
  description: string | null
  courses: PortalRouteCourse[]
}

/** 学员端路线最新进度（P-R03 响应） */
export interface PortalRouteProgress {
  courseCount: number
  completedCourseCount: number
  progress: number
}

/** 题库学科（P-B01，D4-27） */
export interface PortalSubject {
  id: number
  name: string
  description: string | null
  icon: string
  themeColor: string | null
  stageCount: number
  sortOrder: number | null
}

/** 题库阶段（P-B02，D4-27） */
export interface PortalStage {
  id: number
  name: string
  icon: string | null
  questionCount: number
  sortOrder: number | null
}

/** 题目选项 */
export interface PortalQuestionOption {
  key: string
  text: string
}

/** 题库题目卡片（P-B03） */
export interface PortalQuestionListItem {
  id: number
  type: number
  difficulty: number
  content: string
  subjectName: string
  stageName: string
  tags: string | null
  doneCount: number
  accuracyRate: number
}

/** 题库题目详情（P-B04，未登录不返回 answer/analysis） */
export interface PortalQuestionDetail {
  id: number
  type: number
  difficulty: number
  content: string
  subjectId: number
  subjectName: string
  stageId: number
  stageName: string
  tags: string | null
  options: PortalQuestionOption[]
  answer: string | null
  analysis: string | null
  inWrongBook: boolean
}

/** 刷题题卡（P-P01，不含答案与解析） */
export interface PortalPracticeQuestion {
  id: number
  type: number
  difficulty: number
  content: string
  options: PortalQuestionOption[]
  subjectName: string
  stageName: string
  tags: string | null
}

/** 开始练习入参（P-P01） */
export interface PortalPracticeStartRequest {
  source: 'question' | 'subject' | 'wrong_redo'
  questionId?: number
  subjectId?: number
  stageId?: number
  type?: number
  difficulty?: number
  count?: number
  mode?: number
  practiceId?: string
}

/** 开始练习响应（P-P01） */
export interface PortalPracticeStartResponse {
  practiceId: string | null
  title: string
  questions: PortalPracticeQuestion[]
}

/** 简答批改明细（P-P02） */
export interface PortalPracticeAiFeedback {
  score: number
  feedback: string
  keyPoints: string[]
  reference: string | null
}

/** 单题判分结果（P-P02） */
export interface PortalPracticeResult {
  questionId: number
  type: number
  isCorrect: boolean
  score: number
  answer: string | null
  analysis: string | null
  aiFeedback: PortalPracticeAiFeedback | null
  degraded: boolean
}

/** 提交作答响应（P-P02） */
export interface PortalPracticeSubmitResponse {
  results: PortalPracticeResult[]
}

/** 高频错题 Top3（P-W01，D4-28 增补 id） */
export interface PortalWrongBookTopItem {
  id: number
  questionId: number
  content: string
  errorCount: number
}

/** 错题统计（P-W01） */
export interface PortalWrongBookStats {
  total: number
  toReviewCount: number
  masteredCount: number
  masteryRate: number
  top3: PortalWrongBookTopItem[]
}

/** 错题列表项（P-W02，D4-28 增补学科/阶段/难度） */
export interface PortalWrongBookListItem {
  id: number
  questionId: number
  type: number | null
  difficulty: number | null
  content: string
  subjectId: number | null
  subjectName: string | null
  stageId: number | null
  stageName: string | null
  options: PortalQuestionOption[]
  correctAnswer: string | null
  userAnswer: string | null
  analysis: string | null
  errorCount: number
  correctedCount: number
  status: number
  lastWrongAt: string | null
}

/** 错题列表筛选（P-W02） */
export interface PortalWrongBookQuery {
  status?: number
  type?: number
  days?: number
  subjectId?: number
  sort?: 'recent' | 'count'
  page?: number
  pageSize?: number
}

/** AI 面试方向（P-I01） */
export interface PortalInterviewSubject {
  subjectId: number
  subjectName: string
}

/** AI 面试配置（P-I01） */
export interface PortalInterviewConfig {
  subjects: PortalInterviewSubject[]
  difficulties: number[]
  questionCountOptions: number[]
  defaultCount: number
  remainingCount: number
  timeoutMinutes: number
}

/** 发起面试响应（P-I02）：开场白 + 主问题总数，题目在对话中逐轮下发 */
export interface PortalInterviewStartResponse {
  sessionId: string
  opening: string
  questionCount: number
}

/** 一轮对话入参（P-I03） */
export interface PortalInterviewAnswerRequest {
  studentAnswer: string
  durationSeconds?: number | null
}

/** 下一轮问题（追问或主问题） */
export interface PortalInterviewTurnQuestion {
  type: 'follow_up' | 'main'
  order: number | null
  questionId: number | null
  content: string
  source: string | null
}

/** SSE next 事件（P-I03） */
export interface PortalInterviewTurnResponse {
  action: 'follow_up' | 'main' | 'closing'
  reply: string
  question: PortalInterviewTurnQuestion | null
  answeredMain: number
  questionCount: number
  completed: boolean
  degraded: boolean
}

/** 完整对话单轮（P-I05 回放） */
export interface PortalInterviewTranscriptTurn {
  role: 'ai' | 'user'
  type: string
  content: string
  mainOrder: number | null
  questionId: number | null
  source: string | null
  durationSeconds: number | null
  time: string | null
}

/** 结束面试响应（P-I04） */
export interface PortalInterviewFinishResponse {
  reportId: number
  overallScore: number
}

/** 报告六维能力 */
export interface PortalInterviewDimension {
  key: string
  name: string
  score: number
}

export interface PortalInterviewStrength {
  name: string
  text: string
}

export interface PortalInterviewWeakness {
  name: string
  problem: string
  advice: string
}

export interface PortalInterviewImproveCard {
  icon: string
  title: string
  text: string
}

export interface PortalInterviewQuestionReview {
  order: number
  questionText: string
  studentAnswer: string | null
  score: number
  feedback: string | null
}

/** 面试报告详情（P-I05） */
export interface PortalInterviewReport {
  reportId: number
  recordId: number
  subjectId: number | null
  subjectName: string | null
  difficulty: number
  questionCount: number
  overallScore: number
  totalDuration: number | null
  completedAt: string | null
  trendDelta: number | null
  dimensions: PortalInterviewDimension[]
  strengths: PortalInterviewStrength[]
  weaknesses: PortalInterviewWeakness[]
  suggestions: string[]
  improveCards: PortalInterviewImproveCard[]
  questionReviews: PortalInterviewQuestionReview[]
  transcript: PortalInterviewTranscriptTurn[]
  aiCoverage: number
  degraded: boolean
}

/** 面试记录项（P-I07） */
export interface PortalInterviewRecordItem {
  recordId: number
  reportId: number | null
  subjectId: number | null
  subjectName: string | null
  difficulty: number
  questionCount: number
  overallScore: number | null
  totalDuration: number | null
  completedAt: string | null
  hasReport: boolean
}

/** 面试统计（P-I08） */
export interface PortalInterviewStats {
  interviewTotal: number
  avgScore: number
  maxScore: number
  totalDuration: number
}
