const ACCESS_KEY = 'yszx_portal_access_token'
const REFRESH_KEY = 'yszx_portal_refresh_token'
const REMEMBER_KEY = 'yszx_portal_remember'

export interface TokenPair {
  accessToken: string
  refreshToken: string
  accessExpiresIn: number
  refreshExpiresIn: number
}

function preferredStorage(): Storage {
  // 记住我：勾选落 localStorage，未勾选落 sessionStorage（D4-23）
  if (localStorage.getItem(REMEMBER_KEY) === '1') return localStorage
  if (sessionStorage.getItem(REMEMBER_KEY) === '0') return sessionStorage
  return localStorage
}

export function setTokens(tokens: TokenPair, remember = true): void {
  clearTokens()
  const storage = remember ? localStorage : sessionStorage
  storage.setItem(REMEMBER_KEY, remember ? '1' : '0')
  storage.setItem(ACCESS_KEY, tokens.accessToken)
  storage.setItem(REFRESH_KEY, tokens.refreshToken)
}

export function getAccessToken(): string | null {
  return preferredStorage().getItem(ACCESS_KEY)
}

export function getRefreshToken(): string | null {
  return preferredStorage().getItem(REFRESH_KEY)
}

export function clearTokens(): void {
  for (const storage of [localStorage, sessionStorage]) {
    storage.removeItem(ACCESS_KEY)
    storage.removeItem(REFRESH_KEY)
    storage.removeItem(REMEMBER_KEY)
  }
}

export function hasToken(): boolean {
  return Boolean(getAccessToken())
}
