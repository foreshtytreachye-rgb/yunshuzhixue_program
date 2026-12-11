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

/**
 * 写入双令牌。
 * remember 缺省时沿用当前存储位置（静默续期不改变「记住我」的选择）。
 */
export function setTokens(tokens: TokenPair, remember?: boolean): void {
  if (remember !== undefined) {
    clearTokens()
    const storage = remember ? localStorage : sessionStorage
    storage.setItem(REMEMBER_KEY, remember ? '1' : '0')
    storage.setItem(ACCESS_KEY, tokens.accessToken)
    storage.setItem(REFRESH_KEY, tokens.refreshToken)
    return
  }
  const storage = preferredStorage()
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
