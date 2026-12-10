import { defineStore } from 'pinia'
import { getProfile, login, logout as logoutRequest, type AdminLoginRequest } from '@/api/auth'
import type { AdminProfile } from '@/types/api'
import { clearTokens, getAccessToken, setTokens } from '@/utils/token'
import { usePermissionStore } from '@/store/permission'

export const useUserStore = defineStore('user', {
  state: () => ({
    accessToken: getAccessToken(),
    profile: null as AdminProfile | null
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.accessToken)
  },
  actions: {
    async login(credentials: AdminLoginRequest): Promise<void> {
      const tokens = await login(credentials)
      setTokens(tokens)
      this.accessToken = tokens.accessToken
      await this.loadProfile()
    },
    async loadProfile(): Promise<void> {
      const profile = await getProfile()
      this.profile = profile
      usePermissionStore().setProfile(profile)
    },
    async logout(): Promise<void> {
      try {
        await logoutRequest()
      } catch {
        // 令牌已失效时仍完成本地登出
      } finally {
        clearTokens()
        this.accessToken = null
        this.profile = null
        usePermissionStore().reset()
      }
    }
  }
})
