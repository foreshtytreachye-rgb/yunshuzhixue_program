import { http } from './request'
import type {
  PortalRouteDetail,
  PortalRouteProgress,
  PortalRouteSubjectNode
} from '@/types/api'

/** P-R01 学科与路线列表（按学科分组，含无路线的学科）。 */
export function getPortalRoutes(): Promise<PortalRouteSubjectNode[]> {
  return http.get<PortalRouteSubjectNode[]>('/routes')
}

/** P-R02 路线详情（课程按学习顺序返回）。 */
export function getPortalRouteDetail(routeId: number): Promise<PortalRouteDetail> {
  return http.get<PortalRouteDetail>(`/routes/${routeId}`)
}

/** P-R03 标记课程完成（幂等，仅标记不可取消）。 */
export function completeRouteCourse(
  routeCourseId: number,
  courseId: number
): Promise<PortalRouteProgress> {
  return http.post<PortalRouteProgress>(`/route-courses/${routeCourseId}/complete`, { courseId })
}
