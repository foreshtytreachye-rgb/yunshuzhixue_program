import { downloadFile, http } from './request'
import type { PageResult } from '@/types/api'

/** A-I01 列表行 */
export interface InterviewQuestionRowItem {
  id: number
  content: string
  subjectId: number
  subjectName: string
  difficulty: number
  topic: string | null
  tags: string | null
  sourceType: number
  sourceDocName: string | null
  sourceSeq: number | null
  status: number
  createdAt: string
}

/** A-I02 详情 */
export interface InterviewQuestionDetail extends InterviewQuestionRowItem {
  referenceAnswer: string | null
  updatedAt: string
}

export interface InterviewQuestionQuery {
  keyword?: string
  subjectId?: number
  topic?: string
  unclassified?: boolean
  difficulty?: number
  page: number
  pageSize: number
}

/** A-I03 / A-I04 保存入参（全量覆盖） */
export interface InterviewQuestionPayload {
  subjectId: number
  content: string
  referenceAnswer?: string | null
  topic?: string | null
  difficulty: number
  tags?: string | null
}

/** A-I07 导入学科汇总 */
export interface InterviewImportSubjectCount {
  subjectId: number
  subjectName: string
  count: number
}

export interface InterviewImportWarning {
  row: number
  reason: string
}

export interface InterviewImportRowPreview {
  row: number
  subjectName: string
  content: string
  topic: string | null
  difficulty: number
  tags: string | null
}

/** A-I07 导入预览 */
export interface InterviewImportPreview {
  fileName: string
  fileSize: number
  totalCount: number
  subjectSummary: InterviewImportSubjectCount[]
  warningCount: number
  warnings: InterviewImportWarning[]
  rows: InterviewImportRowPreview[]
  previewToken: string
}

export function fetchInterviewQuestions(
  query: InterviewQuestionQuery
): Promise<PageResult<InterviewQuestionRowItem>> {
  const params: Record<string, unknown> = { page: query.page, pageSize: query.pageSize }
  if (query.keyword) params.keyword = query.keyword
  if (query.subjectId !== undefined) params.subjectId = query.subjectId
  if (query.topic) params.topic = query.topic
  if (query.unclassified) params.unclassified = true
  if (query.difficulty !== undefined) params.difficulty = query.difficulty
  return http.get<PageResult<InterviewQuestionRowItem>>('/interview-questions', params)
}

export function fetchInterviewQuestionDetail(id: number): Promise<InterviewQuestionDetail> {
  return http.get<InterviewQuestionDetail>(`/interview-questions/${id}`)
}

export function createInterviewQuestion(payload: InterviewQuestionPayload): Promise<number> {
  return http.post<number>('/interview-questions', payload)
}

export function updateInterviewQuestion(
  id: number,
  payload: InterviewQuestionPayload
): Promise<void> {
  return http.put<void>(`/interview-questions/${id}`, payload)
}

export function deleteInterviewQuestion(id: number): Promise<void> {
  return http.delete<void>(`/interview-questions/${id}`)
}

/** A-I07 导入预览 */
export function previewInterviewImport(file: File): Promise<InterviewImportPreview> {
  const form = new FormData()
  form.append('file', file)
  return http.post<InterviewImportPreview>('/interview-questions/import/preview', form)
}

/** A-I08 导入确认 */
export function confirmInterviewImport(previewToken: string): Promise<{ totalCount: number }> {
  return http.post<{ totalCount: number }>('/interview-questions/import/confirm', { previewToken })
}

/** A-I15 导入模板 */
export async function downloadInterviewTemplate(): Promise<void> {
  const { blob, filename } = await downloadFile('/interview-questions/import/template')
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
