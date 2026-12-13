import { defineStore } from 'pinia'
import { startInterview } from '@/api/interview'
import type { PortalInterviewStartResponse } from '@/types/api'

export interface InterviewMessage {
  role: 'ai' | 'me'
  type: 'intro' | 'reply' | 'follow_up' | 'main' | 'closing' | 'answer'
  text: string
  time: string
  mainOrder?: number
  degraded?: boolean
}

export interface InterviewMainQuestionView {
  order: number
  content: string
  source: string
  questionId: number | null
  answered: boolean
}

export interface InterviewSession {
  sessionId: string
  subjectId: number
  subjectName: string
  difficulty: number
  count: number
  messages: InterviewMessage[]
  mainQuestions: InterviewMainQuestionView[]
  answeredMain: number
  currentTurnType: 'intro' | 'follow_up' | 'main' | 'closing'
  currentMainOrder: number | null
  completed: boolean
  elapsed: number
  answerLeft: number
  startedAt: number
  pending: boolean
  completionShown: boolean
  voiceOn: boolean
}

interface StartConfig {
  subjectId: number
  subjectName: string
  difficulty: number
  count: number
  timeoutMinutes?: number
}

const STORAGE_KEY = 'yszx_portal_interview_session'
const VOICE_KEY = 'yszx_portal_interview_voice'

function nowTime(): string {
  return new Date().toLocaleTimeString('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  })
}

/** AI 面试会话与本地断点续答（02 §3.3 useInterviewStore）。 */
export const useInterviewStore = defineStore('interview', {
  state: () => ({
    session: null as InterviewSession | null
  }),
  getters: {
    completed: (state) => Boolean(state.session?.completed),
    progress: (state) => {
      if (!state.session || state.session.count === 0) return 0
      return Math.round((state.session.answeredMain / state.session.count) * 100)
    }
  },
  actions: {
    /** 发起面试并创建本地会话；调用前由页面确认配额与断点状态。 */
    async start(config: StartConfig): Promise<void> {
      const response = await startInterview({
        subjectId: config.subjectId,
        difficulty: config.difficulty,
        count: config.count
      })
      this.createSession(response, config)
    },

    createSession(response: PortalInterviewStartResponse, config: StartConfig): void {
      const voiceOn = readVoicePreference()
      this.session = {
        sessionId: response.sessionId,
        subjectId: config.subjectId,
        subjectName: config.subjectName,
        difficulty: config.difficulty,
        count: response.questionCount,
        messages: [
          {
            role: 'ai',
            type: 'intro',
            text: response.opening,
            time: nowTime()
          }
        ],
        mainQuestions: [],
        answeredMain: 0,
        currentTurnType: 'intro',
        currentMainOrder: null,
        completed: false,
        elapsed: 0,
        answerLeft: (config.timeoutMinutes ?? 5) * 60,
        startedAt: Date.now(),
        pending: false,
        completionShown: false,
        voiceOn
      }
      this.persist()
    },

    load(): InterviewSession | null {
      this.session = null
      try {
        const raw = localStorage.getItem(STORAGE_KEY)
        if (!raw) return null
        const parsed = JSON.parse(raw) as Partial<InterviewSession>
        // 旧版逐题评分会话（无 mainQuestions）不兼容新流程，直接清理
        if (
          !parsed.sessionId ||
          !Array.isArray(parsed.messages) ||
          parsed.messages.length === 0 ||
          !Array.isArray(parsed.mainQuestions)
        ) {
          this.clear()
          return null
        }
        const count = typeof parsed.count === 'number' ? parsed.count : 10
        const messages = parsed.messages.filter(
          (message): message is InterviewMessage =>
            !!message &&
            (message.role === 'ai' || message.role === 'me') &&
            typeof message.text === 'string'
        )
        if (messages.length === 0) {
          this.clear()
          return null
        }
        const mainQuestions = parsed.mainQuestions
          .filter(
            (question): question is InterviewMainQuestionView =>
              !!question &&
              typeof question.order === 'number' &&
              typeof question.content === 'string'
          )
          .map((question) => ({
            order: question.order,
            content: question.content,
            source: typeof question.source === 'string' ? question.source : 'ai',
            questionId: typeof question.questionId === 'number' ? question.questionId : null,
            answered: Boolean(question.answered)
          }))
        const currentTurnType: InterviewSession['currentTurnType'] =
          parsed.currentTurnType === 'follow_up' ||
          parsed.currentTurnType === 'main' ||
          parsed.currentTurnType === 'closing' ||
          parsed.currentTurnType === 'intro'
            ? parsed.currentTurnType
            : 'intro'
        this.session = {
          sessionId: parsed.sessionId,
          subjectId: parsed.subjectId ?? 0,
          subjectName: parsed.subjectName ?? 'AI 面试',
          difficulty: parsed.difficulty ?? 2,
          count,
          messages,
          mainQuestions,
          answeredMain: Math.min(count, Math.max(0, parsed.answeredMain ?? 0)),
          currentTurnType,
          currentMainOrder:
            typeof parsed.currentMainOrder === 'number' ? parsed.currentMainOrder : null,
          completed: Boolean(parsed.completed),
          elapsed: Math.max(0, parsed.elapsed ?? 0),
          answerLeft:
            typeof parsed.answerLeft === 'number' && parsed.answerLeft > 0
              ? parsed.answerLeft
              : 300,
          startedAt: parsed.startedAt ?? Date.now(),
          pending: false,
          completionShown: Boolean(parsed.completionShown),
          voiceOn: typeof parsed.voiceOn === 'boolean' ? parsed.voiceOn : readVoicePreference()
        }
        return this.session
      } catch {
        this.clear()
        return null
      }
    },

    persist(): void {
      if (!this.session) return
      try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(this.session))
      } catch {
        // 本地存储不可用时不影响本次面试
      }
    },

    clear(): void {
      this.session = null
      try {
        localStorage.removeItem(STORAGE_KEY)
      } catch {
        // ignore
      }
    },

    setVoice(on: boolean): void {
      if (this.session) {
        this.session.voiceOn = on
        this.persist()
      }
      try {
        localStorage.setItem(VOICE_KEY, on ? '1' : '0')
      } catch {
        // ignore
      }
    }
  }
})

function readVoicePreference(): boolean {
  try {
    return localStorage.getItem(VOICE_KEY) !== '0'
  } catch {
    return true
  }
}
