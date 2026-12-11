import { downloadFile, http } from './request'
import type { PageResult } from '@/types/api'

/** A-U01 学员列表行 */
export interface StudentItem {
  id: number
  nickname: string
  avatar: string | null
  mobile: string
  createdAt: string
  lastLoginAt: string | null
  status: number
  studyDays: number
  practiceCount: number
  interviewCount: number
}

export interface StudentQuery {
  keyword?: string
  status?: number
  page: number
  pageSize: number
}

/** A-U06 学员详情 + 学习统计 */
export interface StudentDetail {
  id: number
  nickname: string
  avatar: string | null
  mobile: string
  email: string | null
  gender: number
  createdAt: string
  lastLoginAt: string | null
  status: number
  studyDays: number
  courseCount: number
  practiceCount: number
  accuracyRate: number
  interviewCount: number
}

/** A-U07 学员面试记录 */
export interface StudentInterviewItem {
  id: number
  completedAt: string
  subjectName: string | null
  difficulty: number
  questionCount: number
  overallScore: number | null
}

export function fetchStudents(query: StudentQuery): Promise<PageResult<StudentItem>> {
  const params: Record<string, unknown> = { page: query.page, pageSize: query.pageSize }
  if (query.keyword) params.keyword = query.keyword
  if (query.status !== undefined) params.status = query.status
  return http.get<PageResult<StudentItem>>('/students', params)
}

export function fetchStudentDetail(id: number): Promise<StudentDetail> {
  return http.get<StudentDetail>(`/students/${id}/detail`)
}

export function fetchStudentInterviews(
  id: number,
  page: number,
  pageSize = 5
): Promise<PageResult<StudentInterviewItem>> {
  return http.get<PageResult<StudentInterviewItem>>(`/students/${id}/interviews`, { page, pageSize })
}

export function updateStudentStatus(id: number, status: number): Promise<void> {
  return http.put<void>(`/students/${id}/status`, { status })
}

export function batchUpdateStudentStatus(ids: number[], status: number): Promise<void> {
  return http.put<void>('/students/batch-status', { ids, status })
}

export function deleteStudent(id: number): Promise<void> {
  return http.delete<void>(`/students/${id}`)
}

export function batchDeleteStudents(ids: number[]): Promise<void> {
  return http.delete<void>('/students/batch', undefined, { ids })
}

/** A-U08 导出学员列表 Excel */
export async function exportStudents(query: Omit<StudentQuery, 'page' | 'pageSize'>): Promise<void> {
  const params: Record<string, unknown> = {}
  if (query.keyword) params.keyword = query.keyword
  if (query.status !== undefined) params.status = query.status
  const { blob, filename } = await downloadFile('/students/export', params)
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  URL.revokeObjectURL(url)
}
