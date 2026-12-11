import { http } from './request'
import { getRefreshToken, type TokenPair } from '@/utils/token'

export type SmsCodeType = 'register' | 'login' | 'reset'

export interface SmsCodeRequest {
  mobile: string
  type: SmsCodeType
}

export interface SmsCodeResponse {
  expireSeconds: number
  devCode: string | null
}

export interface RegisterRequest {
  mobile: string
  code: string
  password: string
}

export interface PasswordLoginRequest {
  account: string
  password: string
}

export interface SmsLoginRequest {
  mobile: string
  code: string
}

/** P-A01 发送短信验证码（公开）。 */
export function sendSmsCode(payload: SmsCodeRequest): Promise<SmsCodeResponse> {
  return http.post<SmsCodeResponse>('/auth/sms-code', payload)
}

/** P-A02 学员注册（公开），成功直接返回双令牌。 */
export function register(payload: RegisterRequest): Promise<TokenPair> {
  return http.post<TokenPair>('/auth/register', payload)
}

/** P-A03 账号密码登录（公开）。 */
export function loginWithPassword(payload: PasswordLoginRequest): Promise<TokenPair> {
  return http.post<TokenPair>('/auth/login/password', payload)
}

/** P-A04 手机验证码登录（公开）。 */
export function loginWithSms(payload: SmsLoginRequest): Promise<TokenPair> {
  return http.post<TokenPair>('/auth/login/sms', payload)
}

/** P-A08 退出：携带 X-Refresh-Token，后端将访问令牌加入黑名单。 */
export function logout(): Promise<void> {
  const refreshToken = getRefreshToken()
  return http.post<void>('/auth/logout', undefined, refreshToken
    ? { headers: { 'X-Refresh-Token': refreshToken } }
    : undefined)
}
