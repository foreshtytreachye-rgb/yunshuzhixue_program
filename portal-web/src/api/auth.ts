import { http } from './request'
import type { TokenPair } from '@/utils/token'

export interface PasswordLoginRequest {
  mobile: string
  password: string
}

/** P-A03 账号密码登录（公开）。 */
export function loginWithPassword(payload: PasswordLoginRequest): Promise<TokenPair> {
  return http.post<TokenPair>('/auth/login/password', payload)
}
