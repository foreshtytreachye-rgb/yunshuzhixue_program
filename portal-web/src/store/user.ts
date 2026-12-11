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
    studyDays: (state) => state.profile?.study.totalDays ?? 0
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
