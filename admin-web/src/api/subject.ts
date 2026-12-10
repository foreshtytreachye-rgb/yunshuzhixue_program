import { http } from './request'

/** A-S01 统计卡 */
export interface SubjectStats {
  subjectCount: number
  hasStageSubjectCount: number
  stageCount: number
  questionCount: number
}

/** A-S02 阶段项（管理端返回全部未删除阶段） */
export interface StageItem {
  id: number
  name: string
  icon: string | null
  sortOrder: number
  status: number
  questionCount: number
}

/** A-S02 学科卡片 */
export interface SubjectItem {
  id: number
  name: string
  icon: string
  description: string
  themeColor: string
  sortOrder: number
  courseCount: number
  routeCount: number
  questionCount: number
  stages: StageItem[]
}

export interface SubjectPayload {
  name: string
  icon: string
  description: string
  themeColor: string
  sortOrder?: number
}

export interface StagePayload {
  name: string
  icon?: string
  sortOrder?: number
}

export type SortMove = 'up' | 'down'

export function fetchSubjectStats(): Promise<SubjectStats> {
  return http.get<SubjectStats>('/subjects/stats')
}

export function fetchSubjects(): Promise<SubjectItem[]> {
  return http.get<SubjectItem[]>('/subjects')
}

export function createSubject(payload: SubjectPayload): Promise<SubjectItem> {
  return http.post<SubjectItem>('/subjects', payload)
}

export function updateSubject(id: number, payload: SubjectPayload): Promise<void> {
  return http.put<void>(`/subjects/${id}`, payload)
}

export function moveSubject(id: number, move: SortMove): Promise<void> {
  return http.put<void>('/subjects/sort', { id, move })
}

export function deleteSubject(id: number): Promise<void> {
  return http.delete<void>(`/subjects/${id}`)
}

export function createStage(subjectId: number, payload: StagePayload): Promise<StageItem> {
  return http.post<StageItem>(`/subjects/${subjectId}/stages`, payload)
}

export function updateStage(subjectId: number, stageId: number, payload: StagePayload): Promise<void> {
  return http.put<void>(`/subjects/${subjectId}/stages/${stageId}`, payload)
}

export function moveStage(subjectId: number, stageId: number, move: SortMove): Promise<void> {
  return http.put<void>(`/subjects/${subjectId}/stages/sort`, { id: stageId, move })
}

export function updateStageStatus(subjectId: number, stageId: number, status: number): Promise<void> {
  return http.put<void>(`/subjects/${subjectId}/stages/${stageId}/status`, { status })
}

export function deleteStage(subjectId: number, stageId: number): Promise<void> {
  return http.delete<void>(`/subjects/${subjectId}/stages/${stageId}`)
}
