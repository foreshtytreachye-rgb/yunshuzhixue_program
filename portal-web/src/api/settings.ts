import { http } from './request'
import type { PortalSiteSettings } from '@/types/api'

/** P-S01 站点配置（公开接口，D4-23）。 */
export function getPortalSettings(): Promise<PortalSiteSettings> {
  // 后端接口未就绪时静默失败，页面使用内置品牌兜底
  return http.get<PortalSiteSettings>('/settings', undefined, { silent: true })
}
