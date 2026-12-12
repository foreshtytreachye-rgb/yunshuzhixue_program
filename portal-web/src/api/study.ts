import { http } from './request'
import type {
  PageResult,
  PortalPracticeQuestion,
  PortalPracticeStartRequest,
  PortalPracticeStartResponse,
  PortalPracticeSubmitResponse,
  PortalQuestionDetail,
  PortalQuestionListItem,
  PortalStage,
  PortalSubject,
  PortalWrongBookListItem,
  PortalWrongBookQuery,
  PortalWrongBookStats
} from '@/types/api'

/** P-B01 学科列表（公开）。 */
export function getPortalSubjects(): Promise<PortalSubject[]> {
  return http.get<PortalSubject[]>('/subjects')
}

/** P-B02 阶段列表（公开，仅启用阶段）。 */
export function getPortalStages(subjectId: number): Promise<PortalStage[]> {
  return http.get<PortalStage[]>(`/subjects/${subjectId}/stages`)
}

export interface PortalQuestionQuery {
  subjectId?: number
  stageId?: number
  type?: number
  difficulty?: number
  keyword?: string
  page?: number
  pageSize?: number
}

/** P-B03 已上架题目分页（公开浏览，不含答案与解析）。 */
export function getPortalQuestions(
  query: PortalQuestionQuery
): Promise<PageResult<PortalQuestionListItem>> {
  return http.get<PageResult<PortalQuestionListItem>>('/questions', { ...query })
}

/** P-B04 题目详情：登录后额外返回答案与解析。 */
export function getPortalQuestionDetail(id: number): Promise<PortalQuestionDetail> {
  return http.get<PortalQuestionDetail>(`/questions/${id}`)
}

/** P-P01 开始练习：服务端组卷，只下发题卡。 */
export function startPortalPractice(
  payload: PortalPracticeStartRequest
): Promise<PortalPracticeStartResponse> {
  return http.post<PortalPracticeStartResponse>('/practice/start', payload)
}

/**
 * P-P02 提交作答：简答由服务端同步调用大模型批改，
 * 因此单独放宽超时，避免前端默认 15s 先于 AI 返回。
 */
export function submitPortalPractice(
  practiceId: string,
  answers: Array<{ questionId: number; answer: string; durationSeconds?: number }>,
  mode: number
): Promise<PortalPracticeSubmitResponse> {
  return http.post<PortalPracticeSubmitResponse>(
    `/practice/${encodeURIComponent(practiceId)}/submit`,
    { answers, mode },
    { timeout: 60000 }
  )
}

/** P-W01 错题统计（含 Top3）。 */
export function getWrongBookStats(): Promise<PortalWrongBookStats> {
  return http.get<PortalWrongBookStats>('/wrong-questions/stats')
}

/** P-W02 错题分页列表。 */
export function getWrongBookList(
  query: PortalWrongBookQuery
): Promise<PageResult<PortalWrongBookListItem>> {
  return http.get<PageResult<PortalWrongBookListItem>>('/wrong-questions', { ...query })
}

/** P-W03 勾选错题重做：响应与 P-P01 同构。 */
export function redoWrongQuestions(ids: number[]): Promise<PortalPracticeStartResponse> {
  return http.post<PortalPracticeStartResponse>('/wrong-questions/redo-start', { ids })
}

/** P-W04 标记已掌握（仅待复习项）；silent 用于批量操作避免逐条弹错。 */
export function markWrongQuestionMastered(id: number, silent = false): Promise<void> {
  return http.post<void>(`/wrong-questions/${id}/mastered`, undefined, { silent })
}

/** P-W05 移除错题（逻辑删除，不删除题目）；silent 用于批量操作避免逐条弹错。 */
export function removeWrongQuestion(id: number, silent = false): Promise<void> {
  return http.delete<void>(`/wrong-questions/${id}`, undefined, { silent })
}

export type { PortalPracticeQuestion }
