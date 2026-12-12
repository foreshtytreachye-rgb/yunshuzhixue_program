import { defineStore } from 'pinia'
import {
  loginWithPassword as loginPasswordRequest,
  loginWithSms as loginSmsRequest,
  logout as logoutRequest,
  register as registerRequest,
  type PasswordLoginRequest,
  type RegisterRequest,
  type SmsLoginRequest
} from '@/api/auth'
import { getProfile } from '@/api/profile'
import type { PortalProfile } from '@/types/api'
import {
  clearTokens,
  getAccessToken,
  getRefreshToken,
  setTokens,
  type TokenPair
} from '@/utils/token'

/** 从访问令牌解析学员 id（sub），用于资料尚未加载时的本地标记归属。 */
function studentIdFromToken(token: string | null): number {
  if (!token) return 0
  try {
    const part = token.split('.')[1]
    if (!part) return 0
    const normalized = part.replace(/-/g, '+').replace(/_/g, '/')
    const padded = normalized.padEnd(Math.ceil(normalized.length / 4) * 4, '=')
    const payload = JSON.parse(atob(padded)) as { sub?: unknown }
    const id = Number(payload.sub)
    return Number.isInteger(id) && id > 0 ? id : 0
  } catch {
    return 0
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({
    accessToken: getAccessToken(),
    refreshToken: getRefreshToken(),
    profile: null as PortalProfile | null,
    profileLoaded: false
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.accessToken),
    displayName: (state) => state.profile?.nickname?.trim() || '学员',
    avatarUrl: (state) => state.profile?.avatar || '',
    studyDays: (state) => state.profile?.study.totalDays ?? 0,
    studentId: (state) => state.profile?.id ?? studentIdFromToken(state.accessToken)
  },
  actions: {
    applyTokens(tokens: TokenPair, remember?: boolean): void {
      setTokens(tokens, remember)
      this.accessToken = tokens.accessToken
      this.refreshToken = tokens.refreshToken
    },
    async loginWithPassword(payload: PasswordLoginRequest, remember: boolean): Promise<void> {
      const tokens = await loginPasswordRequest(payload)
      this.applyTokens(tokens, remember)
      await this.loadProfileAfterAuth()
    },
    async loginWithSms(payload: SmsLoginRequest, remember: boolean): Promise<void> {
      const tokens = await loginSmsRequest(payload)
      this.applyTokens(tokens, remember)
      await this.loadProfileAfterAuth()
    },
    /** 注册成功即登录；未提供「记住我」入口，默认落 localStorage。 */
    async register(payload: RegisterRequest): Promise<void> {
      const tokens = await registerRequest(payload)
      this.applyTokens(tokens, true)
      await this.loadProfileAfterAuth()
    },
    async loadProfile(): Promise<void> {
      if (!this.accessToken) return
      this.profile = await getProfile()
      this.profileLoaded = true
    },
    /** 登录/注册已成功后，资料加载失败不阻塞跳转；401 由请求拦截器统一处理。 */
    async loadProfileAfterAuth(): Promise<void> {
      try {
        await this.loadProfile()
      } catch {
        // 稍后进入个人中心或刷新页面时会重新加载
      }
    },
    async logout(): Promise<void> {
      try {
        await logoutRequest()
      } catch {
        // 令牌已失效时仍完成本地登出
      } finally {
        clearTokens()
        this.accessToken = null
        this.refreshToken = null
        this.profile = null
        this.profileLoaded = false
      }
    }
  }
})
