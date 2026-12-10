import { http } from './request'
import type { AdminProfile } from '@/types/api'
import { getRefreshToken, type TokenPair } from '@/utils/token'

export interface AdminLoginRequest {
  account: string
  password: string
}

/** A-A01 后台登录（公开）。 */
export function login(payload: AdminLoginRequest): Promise<TokenPair> {
  return http.post<TokenPair>('/auth/login', payload)
}

/** A-A04 当前管理员信息（登录即可）。 */
export function getProfile(): Promise<AdminProfile> {
  return http.get<AdminProfile>('/auth/profile')
}

/** A-A03 登出：携带 X-Refresh-Token，后端将访问令牌加入黑名单。 */
export function logout(): Promise<void> {
  const refreshToken = getRefreshToken()
  return http.post<void>('/auth/logout', undefined, refreshToken
    ? { headers: { 'X-Refresh-Token': refreshToken } }
    : undefined)
}
