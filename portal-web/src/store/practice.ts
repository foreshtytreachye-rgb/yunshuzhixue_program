import { defineStore } from 'pinia'
import type { PortalPracticeAiFeedback, PortalPracticeQuestion } from '@/types/api'

/** 单题本地作答状态（含判分结果与解析展开状态）。 */
export interface LocalAnswer {
  selected: string[]
  shortText: string
  submitted: boolean
  correct: boolean
  score: number
  answer: string | null
  analysis: string | null
  feedback: PortalPracticeAiFeedback | null
  degraded: boolean
  grading: boolean
  showAnalysis: boolean
  revealed: boolean
  revealing: boolean
}

/** 练习范围：用于回到题库后标记阶段练习已完成。 */
export type PracticeScope =
  | { type: 'stage'; subjectId?: number; stageId: number }
  | { type: 'question'; questionId: number }
  | { type: 'all' }
  | { type: 'wrong_redo' }

/** 一次练习会话：题序、作答、当前题、用时均本地持久化（02 D16）。 */
export interface PracticeSession {
  practiceId: string
  title: string
  mode: number
  questions: PortalPracticeQuestion[]
  answers: Record<number, LocalAnswer>
  current: number
  elapsed: number
  startedAt: number
  updatedAt: number
  scope: PracticeScope | null
}

const STORAGE_KEY = 'yszx_portal_practice_session'
const COMPLETION_KEY_PREFIX = 'yszx_portal_completed_stages'
const MODE_SEQUENTIAL = 1
const MODE_RANDOM = 2

function blankAnswer(): LocalAnswer {
  return {
    selected: [],
    shortText: '',
    submitted: false,
    correct: false,
    score: 0,
    answer: null,
    analysis: null,
    feedback: null,
    degraded: false,
    grading: false,
    showAnalysis: false,
    revealed: false,
    revealing: false
  }
}

function normalizeAnswer(raw: Partial<LocalAnswer> | undefined): LocalAnswer {
  return {
    selected: Array.isArray(raw?.selected)
      ? raw.selected.filter((key): key is string => typeof key === 'string')
      : [],
    shortText: typeof raw?.shortText === 'string' ? raw.shortText : '',
    submitted: Boolean(raw?.submitted),
    correct: Boolean(raw?.correct),
    score: typeof raw?.score === 'number' ? raw.score : 0,
    answer: typeof raw?.answer === 'string' ? raw.answer : null,
    analysis: typeof raw?.analysis === 'string' ? raw.analysis : null,
    feedback: raw?.feedback ?? null,
    degraded: Boolean(raw?.degraded),
    grading: false,
    showAnalysis: Boolean(raw?.showAnalysis),
    revealed: Boolean(raw?.revealed),
    revealing: false
  }
}

function fallbackId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID()
  }
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`
}

function normalizeScope(raw: unknown): PracticeScope | null {
  if (!raw || typeof raw !== 'object') return null
  const value = raw as Record<string, unknown>
  if (value.type === 'stage' && typeof value.stageId === 'number' && value.stageId > 0) {
    return {
      type: 'stage',
      stageId: value.stageId,
      subjectId: typeof value.subjectId === 'number' ? value.subjectId : undefined
    }
  }
  if (value.type === 'question' && typeof value.questionId === 'number' && value.questionId > 0) {
    return { type: 'question', questionId: value.questionId }
  }
  if (value.type === 'all') return { type: 'all' }
  if (value.type === 'wrong_redo') return { type: 'wrong_redo' }
  return null
}

function completionKey(studentId: number): string {
  return `${COMPLETION_KEY_PREFIX}:${studentId}`
}

/** 练习会话与断点续练（02 §3.3 usePracticeStore）。 */
export const usePracticeStore = defineStore('practice', {
  state: () => ({
    session: null as PracticeSession | null,
    /** 已完成的阶段练习：stageId → 完成时间戳（按学员 id 分键存储）。 */
    completedStages: {} as Record<string, number>,
    completionOwner: 0
  }),
  getters: {
    stageCompleted: (state) => (stageId: number) => Boolean(state.completedStages[String(stageId)])
  },
  actions: {
    /** 读取本地未完成练习；数据损坏或格式不符时清除并返回 null。 */
    load(): PracticeSession | null {
      this.session = null
      try {
        const raw = localStorage.getItem(STORAGE_KEY)
        if (!raw) return null
        const parsed = JSON.parse(raw) as Partial<PracticeSession>
        if (!Array.isArray(parsed.questions) || parsed.questions.length === 0) {
          this.clear()
          return null
        }
        const questions = parsed.questions
          .filter(
            (question): question is PortalPracticeQuestion =>
              !!question && typeof question.id === 'number' && typeof question.content === 'string'
          )
          .map((question) => ({
            ...question,
            options: Array.isArray(question.options) ? question.options : [],
            tags: typeof question.tags === 'string' ? question.tags : null,
            subjectName: typeof question.subjectName === 'string' ? question.subjectName : '',
            stageName: typeof question.stageName === 'string' ? question.stageName : ''
          }))
        if (questions.length === 0) {
          this.clear()
          return null
        }
        const persistedAnswers = parsed.answers as
          | Record<number, Partial<LocalAnswer>>
          | undefined
        const answers: Record<number, LocalAnswer> = {}
        for (const question of questions) {
          answers[question.id] = normalizeAnswer(persistedAnswers?.[question.id])
        }
        this.session = {
          practiceId:
            typeof parsed.practiceId === 'string' && parsed.practiceId
              ? parsed.practiceId
              : fallbackId(),
          title: typeof parsed.title === 'string' ? parsed.title : '刷题练习',
          mode: parsed.mode === MODE_RANDOM ? MODE_RANDOM : MODE_SEQUENTIAL,
          questions,
          answers,
          current: Math.min(Math.max(parsed.current ?? 0, 0), questions.length - 1),
          elapsed: Math.max(parsed.elapsed ?? 0, 0),
          startedAt: parsed.startedAt ?? Date.now(),
          updatedAt: parsed.updatedAt ?? Date.now(),
          scope: normalizeScope(parsed.scope)
        }
        return this.session
      } catch {
        this.clear()
        return null
      }
    },

    /** 以新题卡创建会话；同一浏览器仅保留最近一次未完成练习。 */
    init(
      practiceId: string,
      title: string,
      mode: number,
      questions: PortalPracticeQuestion[],
      scope: PracticeScope | null = null
    ): void {
      const answers: Record<number, LocalAnswer> = {}
      for (const question of questions) {
        answers[question.id] = blankAnswer()
      }
      this.session = {
        practiceId,
        title,
        mode,
        questions,
        answers,
        current: 0,
        elapsed: 0,
        startedAt: Date.now(),
        updatedAt: Date.now(),
        scope
      }
      this.persist()
    },

    persist(): void {
      if (!this.session) return
      this.session.updatedAt = Date.now()
      try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(this.session))
      } catch {
        // 本地存储不可用时不阻断本次练习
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

    /** 按当前学员读取阶段完成标记；切换账号时重新加载，避免串号。 */
    loadCompletedStages(studentId: number): void {
      this.completionOwner = studentId
      try {
        const raw = localStorage.getItem(completionKey(studentId))
        if (!raw) {
          this.completedStages = {}
          return
        }
        const parsed = JSON.parse(raw) as Record<string, unknown>
        const normalized: Record<string, number> = {}
        for (const [key, value] of Object.entries(parsed)) {
          const stageId = Number(key)
          if (Number.isInteger(stageId) && stageId > 0 && typeof value === 'number') {
            normalized[String(stageId)] = value
          }
        }
        this.completedStages = normalized
      } catch {
        this.completedStages = {}
      }
    },

    /** 阶段练习全部答完并结束练习后调用；只标记当前学员、只增不减。 */
    markStageCompleted(studentId: number, stageId: number): void {
      if (this.completionOwner !== studentId) {
        this.loadCompletedStages(studentId)
      }
      const next = { ...this.completedStages, [String(stageId)]: Date.now() }
      this.completedStages = next
      try {
        localStorage.setItem(completionKey(studentId), JSON.stringify(next))
      } catch {
        // 本地存储不可用时本次标记仅在内存生效
      }
    }
  }
})
