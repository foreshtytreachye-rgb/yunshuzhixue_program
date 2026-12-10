import axios, { type AxiosError, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiResponse, FieldErrorItem } from '@/types/api'
import { clearTokens, getAccessToken } from '@/utils/token'

declare module 'axios' {
  export interface AxiosRequestConfig {
    /** 静默模式：不弹出全局错误提示（用于可选配置类请求） */
    silent?: boolean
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

const instance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api/portal/v1',
  timeout: 15000
})

instance.interceptors.request.use((config) => {
  const token = getAccessToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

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
  (error: AxiosError<ApiResponse<unknown>>) => {
    const status = error.response?.status
    const body = error.response?.data
    if (status === 401) {
      clearTokens()
      if (!window.location.pathname.startsWith('/login')) {
        window.location.assign('/login')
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
  post<T>(url: string, data?: unknown): Promise<T> {
    return request<T>({ method: 'POST', url, data })
  },
  put<T>(url: string, data?: unknown): Promise<T> {
    return request<T>({ method: 'PUT', url, data })
  },
  delete<T>(url: string, params?: Record<string, unknown>): Promise<T> {
    return request<T>({ method: 'DELETE', url, params })
  }
}
