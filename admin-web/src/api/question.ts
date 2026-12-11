import { downloadFile, http } from './request'
import type { PageResult } from '@/types/api'

/** A-Q01 阶段字典 */
export interface QuestionStageOption {
  id: number
  name: string
}

export interface QuestionStageGroup {
  subjectId: number
  subjectName: string
  stages: QuestionStageOption[]
}

/** A-Q01 统计卡 + 阶段字典 */
export interface QuestionStats {
  total: number
  published: number
  pending: number
  single: number
  multiple: number
  judge: number
  shortAnswer: number
  stages: QuestionStageGroup[]
}

/** A-Q02 列表行 */
export interface QuestionRowItem {
  id: number
  content: string
  tags: string | null
  type: number
  difficulty: number
  status: number
  stageId: number
  stageName: string
  subjectId: number | null
  subjectName: string | null
  createdAt: string
}

export interface QuestionQuery {
  keyword?: string
  subjectId?: number
  stageId?: number
  type?: number
  difficulty?: number
  status?: number
  page: number
  pageSize: number
}

export interface QuestionOptionItem {
  key: string
  text: string
  correct: boolean
  sortOrder: number
}

/** A-Q03 详情 */
export interface QuestionDetail extends QuestionRowItem {
  options: QuestionOptionItem[]
  answer: string | null
  analysis: string | null
  rejectReason: string | null
  doneCount: number
  correctCount: number
  accuracyRate: number
}

export interface QuestionOptionInput {
  text: string
  correct: boolean
}

/** A-Q04 / A-Q05 保存入参 */
export interface QuestionPayload {
  stageId: number
  type: number
  difficulty: number
  content: string
  options: QuestionOptionInput[]
  answer?: string | null
  analysis?: string | null
  tags?: string | null
}

export interface QuestionBatchResult {
  updatedCount: number
  skippedCount: number
}

/** A-Q12 导入预览 */
export interface QuestionImportWarning {
  row: number
  reason: string
}

export interface QuestionImportPreview {
  fileName: string
  fileSize: number
  totalCount: number
  validCount: number
  warningCount: number
  warnings: QuestionImportWarning[]
  previewToken: string
}

export function fetchQuestionStats(): Promise<QuestionStats> {
  return http.get<QuestionStats>('/questions/stats')
}

export function fetchQuestions(query: QuestionQuery): Promise<PageResult<QuestionRowItem>> {
  const params: Record<string, unknown> = { page: query.page, pageSize: query.pageSize }
  if (query.keyword) params.keyword = query.keyword
  if (query.subjectId !== undefined) params.subjectId = query.subjectId
  if (query.stageId !== undefined) params.stageId = query.stageId
  if (query.type !== undefined) params.type = query.type
  if (query.difficulty !== undefined) params.difficulty = query.difficulty
  if (query.status !== undefined) params.status = query.status
  return http.get<PageResult<QuestionRowItem>>('/questions', params)
}

export function fetchQuestionDetail(id: number): Promise<QuestionDetail> {
  return http.get<QuestionDetail>(`/questions/${id}`)
}

export function createQuestion(payload: QuestionPayload): Promise<number> {
  return http.post<number>('/questions', payload)
}

export function updateQuestion(id: number, payload: QuestionPayload): Promise<void> {
  return http.put<void>(`/questions/${id}`, payload)
}

export function deleteQuestion(id: number): Promise<void> {
  return http.delete<void>(`/questions/${id}`)
}

export function auditQuestion(id: number, pass: boolean, rejectReason?: string): Promise<void> {
  return http.post<void>(`/questions/${id}/audit`, { pass, rejectReason })
}

export function changeQuestionStatus(id: number, action: 'on' | 'off'): Promise<void> {
  return http.post<void>(`/questions/${id}/status`, { action })
}

export function resubmitQuestion(id: number): Promise<void> {
  return http.post<void>(`/questions/${id}/resubmit`)
}

export function batchChangeQuestionStatus(ids: number[], action: 'on' | 'off'): Promise<QuestionBatchResult> {
  return http.post<QuestionBatchResult>('/questions/batch-status', { ids, action })
}

export function batchDeleteQuestions(ids: number[]): Promise<void> {
  return http.post<void>('/questions/batch-delete', { ids })
}

export function previewQuestionImport(file: File): Promise<QuestionImportPreview> {
  const form = new FormData()
  form.append('file', file)
  return http.post<QuestionImportPreview>('/questions/import/preview', form)
}

export function confirmQuestionImport(previewToken: string): Promise<{ totalCount: number }> {
  return http.post<{ totalCount: number }>('/questions/import/confirm', { previewToken })
}

export async function downloadQuestionTemplate(): Promise<void> {
  const { blob, filename } = await downloadFile('/questions/import/template')
  saveBlob(blob, filename)
}

export async function exportQuestions(query: Omit<QuestionQuery, 'page' | 'pageSize'>): Promise<void> {
  const params: Record<string, unknown> = {}
  if (query.keyword) params.keyword = query.keyword
  if (query.subjectId !== undefined) params.subjectId = query.subjectId
  if (query.stageId !== undefined) params.stageId = query.stageId
  if (query.type !== undefined) params.type = query.type
  if (query.difficulty !== undefined) params.difficulty = query.difficulty
  if (query.status !== undefined) params.status = query.status
  const { blob, filename } = await downloadFile('/questions/export', params)
  saveBlob(blob, filename)
}

function saveBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}
