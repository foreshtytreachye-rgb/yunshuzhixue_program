import { downloadFile, http } from './request'
import type { PageResult } from '@/types/api'

/** A-C01 学科项（含是否主学科） */
export interface CourseSubjectItem {
  id: number
  name: string
  primary: boolean
}

/** A-C01 统计卡 + 学科字典 */
export interface CourseStats {
  courseCount: number
  totalMinutes: number
  subjectCount: number
  subjects: Array<{ id: number; name: string }>
}

/** A-C02 课程列表项 */
export interface CourseItem {
  id: number
  name: string
  coverUrl: string | null
  durationMinutes: number
  source: number
  link: string | null
  bvid: string | null
  subjectId: number | null
  subjects: CourseSubjectItem[]
  createdAt: string
}

export interface CourseQuery {
  keyword?: string
  subjectId?: number
  source?: number
  page: number
  pageSize: number
}

/** A-C03 / A-C04 保存入参：subjectIds 有序，第一个为主学科；空数组或 [0] = 其他学科 */
export interface CoursePayload {
  name: string
  coverUrl?: string | null
  durationMinutes: number
  source: number
  link?: string | null
  bvid?: string | null
  subjectIds: number[]
}

export type CourseImportStatus = 'NEW' | 'UPDATE' | 'WARNING'

export interface CourseImportRow {
  row: number
  name: string
  durationMinutes: number
  subjectNames: string[]
  status: CourseImportStatus
  reason: string | null
}

export interface CourseImportWarning {
  row: number
  reason: string
}

/** A-C06 导入预览 */
export interface CourseImportPreview {
  fileName: string
  fileSize: number
  totalCount: number
  createCount: number
  updateCount: number
  warningCount: number
  warnings: CourseImportWarning[]
  rows: CourseImportRow[]
  referencedCourseCount: number
  referencedRouteCount: number
  previewToken: string
}

/** A-C07 导入结果 */
export interface CourseImportResult {
  createCount: number
  updateCount: number
  totalCount: number
}

export function fetchCourseStats(): Promise<CourseStats> {
  return http.get<CourseStats>('/courses/stats')
}

export function fetchCourses(query: CourseQuery): Promise<PageResult<CourseItem>> {
  const params: Record<string, unknown> = { page: query.page, pageSize: query.pageSize }
  if (query.keyword) params.keyword = query.keyword
  if (query.subjectId !== undefined) params.subjectId = query.subjectId
  if (query.source !== undefined) params.source = query.source
  return http.get<PageResult<CourseItem>>('/courses', params)
}

export function createCourse(payload: CoursePayload): Promise<CourseItem> {
  return http.post<CourseItem>('/courses', payload)
}

export function updateCourse(id: number, payload: CoursePayload): Promise<void> {
  return http.put<void>(`/courses/${id}`, payload)
}

export function deleteCourse(id: number): Promise<void> {
  return http.delete<void>(`/courses/${id}`)
}

export function previewCourseImport(file: File): Promise<CourseImportPreview> {
  const form = new FormData()
  form.append('file', file)
  return http.post<CourseImportPreview>('/courses/import/preview', form)
}

export function confirmCourseImport(previewToken: string): Promise<CourseImportResult> {
  return http.post<CourseImportResult>('/courses/import/confirm', { previewToken })
}

export async function downloadCourseTemplate(): Promise<void> {
  const { blob, filename } = await downloadFile('/courses/import/template')
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}
