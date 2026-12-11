import { http } from './request'
import type { PortalProfile, PortalProfileUpdateRequest } from '@/types/api'

/** P-M01 个人资料与学习数据。 */
export function getProfile(): Promise<PortalProfile> {
  return http.get<PortalProfile>('/profile')
}

/** P-M02 修改资料。 */
export function updateProfile(payload: PortalProfileUpdateRequest): Promise<void> {
  return http.put<void>('/profile', payload)
}

/** P-M05 上传头像；服务端不裁剪，前端先裁剪为 200×200 JPEG。 */
export function uploadAvatar(file: File): Promise<{ url: string }> {
  const form = new FormData()
  form.append('file', file)
  return http.post<{ url: string }>('/files/avatar', form)
}
