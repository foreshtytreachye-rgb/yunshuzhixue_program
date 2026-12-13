import { http, ApiError, refreshSession } from './request'
import { getAccessToken } from '@/utils/token'
import type {
  PageResult,
  PortalInterviewAnswerRequest,
  PortalInterviewConfig,
  PortalInterviewFinishResponse,
  PortalInterviewRecordItem,
  PortalInterviewReport,
  PortalInterviewStartResponse,
  PortalInterviewStats,
  PortalInterviewTurnResponse
} from '@/types/api'

const BASE_URL = import.meta.env.VITE_API_BASE || '/api/portal/v1'

/** P-I01 面试配置（8 个固定方向、题量选项、今日剩余配额）。 */
export function getInterviewConfig(): Promise<PortalInterviewConfig> {
  return http.get<PortalInterviewConfig>('/interview/config')
}

/** P-I02 发起面试（消耗 1 次配额）。 */
export function startInterview(payload: {
  subjectId: number
  difficulty: number
  count: number
}): Promise<PortalInterviewStartResponse> {
  // 开始面试会构建题池（题库不足时 AI 一次补题），放宽超时
  return http.post<PortalInterviewStartResponse>('/interview/sessions', payload, {
    timeout: 120000
  })
}

/** P-I04 结束面试：服务端使用会话中的完整对话批量评分并生成报告。 */
export function finishInterview(sessionId: string): Promise<PortalInterviewFinishResponse> {
  return http.post<PortalInterviewFinishResponse>(
    `/interview/sessions/${encodeURIComponent(sessionId)}/finish`,
    undefined,
    { timeout: 180000 }
  )
}

/** P-I05 报告详情。 */
export function getInterviewReport(reportId: number): Promise<PortalInterviewReport> {
  return http.get<PortalInterviewReport>(`/interview/reports/${reportId}`)
}

/** P-I06 重新生成报告。 */
export function regenerateInterviewReport(reportId: number): Promise<PortalInterviewReport> {
  return http.post<PortalInterviewReport>(
    `/interview/reports/${reportId}/regenerate`,
    undefined,
    { timeout: 120000 }
  )
}

/** P-I07 面试记录分页。 */
export function getInterviewRecords(
  page: number,
  pageSize: number
): Promise<PageResult<PortalInterviewRecordItem>> {
  return http.get<PageResult<PortalInterviewRecordItem>>('/interview/records', { page, pageSize })
}

/** P-I08 面试统计。 */
export function getInterviewStats(): Promise<PortalInterviewStats> {
  return http.get<PortalInterviewStats>('/interview/records/stats')
}

export interface InterviewSseHandlers {
  onStatus?: (phase: string) => void
  onToken?: (delta: string) => void
  onNext?: (next: PortalInterviewTurnResponse) => void
}

/**
 * P-I03 逐题评分 SSE。
 * fetch + ReadableStream 消费 text/event-stream；401 时静默刷新令牌并重试一次。
 */
export async function streamInterviewAnswer(
  sessionId: string,
  payload: PortalInterviewAnswerRequest,
  handlers: InterviewSseHandlers = {}
): Promise<void> {
  const url = `${BASE_URL}/interview/sessions/${encodeURIComponent(sessionId)}/answers`

  const request = (): Promise<Response> =>
    fetch(url, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${getAccessToken() ?? ''}`,
        'Content-Type': 'application/json',
        Accept: 'text/event-stream'
      },
      body: JSON.stringify(payload)
    })

  let response = await request()
  if (response.status === 401) {
    const refreshed = await refreshSession()
    if (refreshed) {
      response = await request()
    }
  }
  if (!response.ok) {
    const body = (await response.json().catch(() => null)) as
      | { code?: number; message?: string }
      | null
    throw new ApiError(body?.code ?? -1, body?.message ?? '面试评分失败，请稍后重试')
  }
  if (!response.body) {
    throw new ApiError(-1, '当前浏览器不支持流式响应')
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  const handleFrame = (frame: string): void => {
    const parsed = parseFrame(frame)
    if (!parsed) return
    const { event, data } = parsed
    if (event === 'status') {
      const phase = typeof data.phase === 'string' ? data.phase : ''
      handlers.onStatus?.(phase)
    } else if (event === 'token') {
      const delta = typeof data.delta === 'string' ? data.delta : ''
      handlers.onToken?.(delta)
    } else if (event === 'next') {
      handlers.onNext?.(data as unknown as PortalInterviewTurnResponse)
    } else if (event === 'error') {
      const code = typeof data.code === 'number' ? data.code : -1
      const message = typeof data.message === 'string' ? data.message : '面试评分失败'
      throw new ApiError(code, message)
    }
  }

  try {
    while (true) {
      const { done, value } = await reader.read()
      if (done) break
      buffer += decoder.decode(value, { stream: true })
      let boundary = buffer.indexOf('\n\n')
      while (boundary >= 0) {
        const frame = buffer.slice(0, boundary)
        buffer = buffer.slice(boundary + 2)
        handleFrame(frame)
        boundary = buffer.indexOf('\n\n')
      }
    }
    if (buffer.trim()) {
      handleFrame(buffer)
    }
  } finally {
    reader.releaseLock()
  }
}

function parseFrame(frame: string): { event: string; data: Record<string, unknown> } | null {
  let event = 'message'
  const dataLines: string[] = []
  for (const line of frame.split(/\r?\n/)) {
    if (!line || line.startsWith(':')) continue
    if (line.startsWith('event:')) {
      event = line.slice(6).trim()
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).replace(/^\s/, ''))
    }
  }
  if (dataLines.length === 0) return null
  try {
    const data = JSON.parse(dataLines.join('\n')) as Record<string, unknown>
    return { event, data }
  } catch {
    return null
  }
}
