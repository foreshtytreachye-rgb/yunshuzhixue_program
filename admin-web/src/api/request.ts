import axios, { type AxiosError, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiResponse, FieldErrorItem, FileErrorItem } from '@/types/api'
import { clearTokens, getAccessToken, getRefreshToken, setTokens, type TokenPair } from '@/utils/token'
import { AUTH_BYPASS } from '@/config/auth'

declare module 'axios' {
  export interface AxiosRequestConfig {
    /** 静默模式：不弹出全局错误提示 */
    silent?: boolean
    /** 401 后已尝试过刷新令牌 */
    _retry?: boolean
  }
}

export class ApiError extends Error {
  constructor(
    public readonly code: number,
    message: string,
    public readonly fieldErrors: FieldErrorItem[] = [],
    public readonly fileErrors: FileErrorItem[] = []
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

const instance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api/admin/v1',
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

/** 使用刷新令牌换取新双令牌；并发 401 共享同一次刷新。 */
async function refreshSession(): Promise<boolean> {
  if (refreshPromise) return refreshPromise
  const refreshToken = getRefreshToken()
  if (!refreshToken) return false
  refreshPromise = (async () => {
    try {
      const base = import.meta.env.VITE_API_BASE || '/api/admin/v1'
      const response = await axios.post<ApiResponse<TokenPair>>(`${base}/auth/refresh`, null, {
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

instance.interceptors.response.use(
  (response) => {
    const body = response.data as ApiResponse<unknown>
    if (body.code !== 0) {
      if (!response.config.silent) {
        ElMessage.error(body.message)
      }
      return Promise.reject(new ApiError(body.code, body.message, body.fieldErrors ?? [], body.fileErrors ?? []))
    }
    return body.data as never
  },
  async (error: AxiosError<ApiResponse<unknown>>) => {
    const status = error.response?.status
    const body = error.response?.data
    const config = error.config

    // 访问令牌过期：静默刷新后重试一次（登录/刷新/登出入口本身不参与）
    const authEntry = Boolean(
      config?.url &&
      (config.url.includes('/auth/login') ||
        config.url.includes('/auth/refresh') ||
        config.url.includes('/auth/logout'))
    )
    if (status === 401 && config && !config._retry && !authEntry) {
      config._retry = true
      const refreshed = await refreshSession()
      if (refreshed) {
        return instance.request(config)
      }
    }

    if (status === 401 && !AUTH_BYPASS) {
      clearTokens()
      if (!window.location.pathname.startsWith('/admin/login')) {
        window.location.assign('/admin/login')
      }
    }
    const message = body?.message || error.message || '网络异常，请稍后重试'
    if (!error.config?.silent) {
      ElMessage.error(message)
    }
    return Promise.reject(new ApiError(body?.code ?? -1, message, body?.fieldErrors ?? [], body?.fileErrors ?? []))
  }
)

async function request<T>(config: AxiosRequestConfig): Promise<T> {
  return instance.request(config) as Promise<T>
}

export const http = {
  get<T>(url: string, params?: Record<string, unknown>): Promise<T> {
    return request<T>({ method: 'GET', url, params })
  },
  post<T>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T> {
    return request<T>({ ...config, method: 'POST', url, data })
  },
  put<T>(url: string, data?: unknown): Promise<T> {
    return request<T>({ method: 'PUT', url, data })
  },
  delete<T>(url: string, params?: Record<string, unknown>, data?: unknown): Promise<T> {
    return request<T>({ method: 'DELETE', url, params, data })
  }
}

export interface DownloadResult {
  blob: Blob
  filename: string
}

/** 导出类接口：携带 Authorization 以 blob 方式下载，不使用 URL 传 token。 */
export async function downloadFile(url: string, params?: Record<string, unknown>,
                                  config?: AxiosRequestConfig): Promise<DownloadResult> {
  const base = import.meta.env.VITE_API_BASE || '/api/admin/v1'
  const token = getAccessToken()
  const response = await axios.get(`${base}${url}`, {
    ...config,
    params,
    responseType: 'blob',
    headers: token ? { Authorization: `Bearer ${token}` } : {}
  })
  const disposition = String(response.headers['content-disposition'] || '')
  const star = /filename\*=UTF-8''([^;]+)/i.exec(disposition)
  const plain = /filename="?([^";]+)"?/i.exec(disposition)
  let filename = 'download'
  if (star?.[1]) {
    try {
      filename = decodeURIComponent(star[1])
    } catch {
      filename = star[1]
    }
  } else if (plain?.[1]) {
    filename = plain[1]
  }
  return { blob: response.data as Blob, filename }
}
