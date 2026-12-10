import { defineStore } from 'pinia'
import { clearTokens, getAccessToken, getRefreshToken, setTokens, type TokenPair } from '@/utils/token'

export const useUserStore = defineStore('user', {
  state: () => ({
    accessToken: getAccessToken(),
    refreshToken: getRefreshToken()
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.accessToken)
  },
  actions: {
    setSession(tokens: TokenPair, remember = true): void {
      setTokens(tokens, remember)
      this.accessToken = tokens.accessToken
      this.refreshToken = tokens.refreshToken
    },
    logout(): void {
      clearTokens()
      this.accessToken = null
      this.refreshToken = null
    }
  }
})
