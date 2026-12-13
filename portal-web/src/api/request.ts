import axios, { type AxiosError, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiResponse, FieldErrorItem } from '@/types/api'
import {
  clearTokens,
  getAccessToken,
  getRefreshToken,
  setTokens,
  type TokenPair
} from '@/utils/token'

declare module 'axios' {
  export interface AxiosRequestConfig {
    /** 静默模式：不弹出全局错误提示（用于可选配置类请求） */
    silent?: boolean
    /** 401 后已尝试过刷新令牌 */
    _retry?: boolean
  }
}

export class ApiError extends Error {
  constructor(
    public readonly code: number,
    message: string,
    public readonly fieldErrors: FieldErrorItem[] = []
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

const BASE_URL = import.meta.env.VITE_API_BASE || '/api/portal/v1'

const instance = axios.create({
  baseURL: BASE_URL,
  timeout: 15000
})

instance.interceptors.request.use((config) => {
  const token = getAccessToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

let refreshPromise: Promise<boolean> | null = null

/** 使用刷新令牌换取新双令牌；并发 401 共享同一次刷新，且不改变「记住我」的存储位置。 */
export async function refreshSession(): Promise<boolean> {
  if (refreshPromise) return refreshPromise
  const refreshToken = getRefreshToken()
  if (!refreshToken) return false
  refreshPromise = (async () => {
    try {
      const response = await axios.post<ApiResponse<TokenPair>>(`${BASE_URL}/auth/refresh`, null, {
        headers: { 'X-Refresh-Token': refreshToken }
      })
      const body = response.data
      if (body.code !== 0 || !body.data) return false
      setTokens(body.data)
      return true
    } catch {
      return false
    } finally {
      refreshPromise = null
    }
  })()
  return refreshPromise
}

function isAuthEntry(url: string | undefined): boolean {
  if (!url) return false
  return [
    '/auth/login',
    '/auth/register',
    '/auth/refresh',
    '/auth/logout',
    '/auth/sms-code'
  ].some((path) => url.includes(path))
}

instance.interceptors.response.use(
  (response) => {
    const body = response.data as ApiResponse<unknown>
    if (body.code !== 0) {
      if (!response.config.silent) {
        ElMessage.error(body.message)
      }
      return Promise.reject(new ApiError(body.code, body.message, body.fieldErrors ?? []))
    }
    // 拆包后上层直接拿到 data
    return body.data as never
  },
  async (error: AxiosError<ApiResponse<unknown>>) => {
    const status = error.response?.status
    const body = error.response?.data
    const config = error.config

    // 访问令牌过期：静默刷新后重试一次（登录/注册/刷新/登出入口本身不参与）
    if (status === 401 && config && !config._retry && !isAuthEntry(config.url)) {
      config._retry = true
      const refreshed = await refreshSession()
      if (refreshed) {
        return instance.request(config)
      }
    }

    if (status === 401) {
      clearTokens()
      const path = window.location.pathname
      const isAuthPage = path.startsWith('/login') || path.startsWith('/register') || path.startsWith('/forgot')
      if (!isAuthPage) {
        const redirect = encodeURIComponent(`${window.location.pathname}${window.location.search}`)
        window.location.assign(`/login?redirect=${redirect}`)
      }
    }

    const message = body?.message || error.message || '网络异常，请稍后重试'
    if (!error.config?.silent) {
      ElMessage.error(message)
    }
    return Promise.reject(new ApiError(body?.code ?? -1, message, body?.fieldErrors ?? []))
  }
)

async function request<T>(config: AxiosRequestConfig): Promise<T> {
  return instance.request(config) as Promise<T>
}

export const http = {
  get<T>(url: string, params?: Record<string, unknown>, config?: AxiosRequestConfig): Promise<T> {
    return request<T>({ ...config, method: 'GET', url, params })
  },
  post<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return request<T>({ ...config, method: 'POST', url, data })
  },
  put<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return request<T>({ ...config, method: 'PUT', url, data })
  },
  delete<T>(url: string, params?: Record<string, unknown>, config?: AxiosRequestConfig): Promise<T> {
    return request<T>({ ...config, method: 'DELETE', url, params })
  }
}
