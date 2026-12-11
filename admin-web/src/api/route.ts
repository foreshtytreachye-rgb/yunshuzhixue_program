import { http } from './request'

/** A-R01 卡片课程预览 */
export interface RouteCoursePreview {
  courseId: number
  name: string
  bvid: string | null
  durationMinutes: number
}

/** A-R01 路线卡片 */
export interface RouteCard {
  id: number
  name: string
  icon: string | null
  subjectId: number
  subjectName: string
  targetEducation: string | null
  description: string | null
  status: number
  statusLabel: string
  courseCount: number
  totalDurationMinutes: number
  coursePreview: RouteCoursePreview[]
}

/** A-R06 详情课程行 */
export interface RouteCourseDetail {
  courseId: number
  name: string
  bvid: string | null
  durationMinutes: number
  sortOrder: number
}

/** A-R06 路线详情 */
export interface RouteDetail extends RouteCard {
  courses: RouteCourseDetail[]
}

/** A-R02 / A-R03 保存入参 */
export interface RoutePayload {
  name: string
  subjectId: number
  targetEducation?: string | null
  icon?: string | null
  description?: string | null
  status?: number
}

/** A-R10 学科字典 */
export interface RouteSubjectOption {
  id: number
  name: string
}

/** A-R12 学科课程选项 */
export interface RouteCourseOption {
  courseId: number
  name: string
  bvid: string | null
  durationMinutes: number
}

export interface RouteCourseOptions {
  subjectId: number
  subjectName: string
  courses: RouteCourseOption[]
}

/** A-R11 候选课程 */
export interface RouteCourseCandidate {
  courseId: number
  name: string
  bvid: string | null
  durationMinutes: number
  added: boolean
}

export interface RouteCandidateGroup {
  subjectId: number | null
  subjectName: string
  mainSubject: boolean
  courses: RouteCourseCandidate[]
}

export interface RouteCandidates {
  routeId: number
  groups: RouteCandidateGroup[]
}

export interface RouteCourseAddResult {
  addedCount: number
  skippedCount: number
}

export function fetchRoutes(): Promise<RouteCard[]> {
  return http.get<RouteCard[]>('/routes')
}

export function fetchRouteSubjects(): Promise<RouteSubjectOption[]> {
  return http.get<RouteSubjectOption[]>('/routes/subject-options')
}

export function fetchRouteCourseOptions(subjectId: number, keyword?: string): Promise<RouteCourseOptions> {
  return http.get<RouteCourseOptions>('/routes/course-options', { subjectId, keyword })
}

export function createRoute(payload: RoutePayload): Promise<RouteCard> {
  return http.post<RouteCard>('/routes', payload)
}

export function updateRoute(id: number, payload: RoutePayload): Promise<void> {
  return http.put<void>(`/routes/${id}`, payload)
}

export function updateRouteStatus(id: number, status: number): Promise<void> {
  return http.put<void>(`/routes/${id}/status`, { status })
}

export function deleteRoute(id: number): Promise<void> {
  return http.delete<void>(`/routes/${id}`)
}

export function fetchRouteDetail(id: number): Promise<RouteDetail> {
  return http.get<RouteDetail>(`/routes/${id}/detail`)
}

export function addRouteCourses(id: number, courseIds: number[]): Promise<RouteCourseAddResult> {
  return http.post<RouteCourseAddResult>(`/routes/${id}/courses`, { courseIds })
}

export function removeRouteCourse(id: number, courseId: number): Promise<void> {
  return http.delete<void>(`/routes/${id}/courses/${courseId}`)
}

export function sortRouteCourses(id: number, courseIds: number[]): Promise<void> {
  return http.put<void>(`/routes/${id}/courses/sort`, { courseIds })
}

export function fetchRouteCandidates(id: number, keyword?: string): Promise<RouteCandidates> {
  return http.get<RouteCandidates>(`/routes/${id}/course-candidates`, { keyword })
}
