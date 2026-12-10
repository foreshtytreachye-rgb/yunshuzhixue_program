import { defineStore } from 'pinia'

/** AI 面试会话：未完成会话仅前端本地保存（D16）。 */
export const useInterviewStore = defineStore('interview', {
  state: () => ({
    sessionId: '',
    subjectId: null as number | null,
    difficulty: 2,
    questionCount: 10,
    answers: [] as Array<{ order: number; studentAnswer: string; durationSeconds?: number }>
  }),
  actions: {
    reset(): void {
      this.sessionId = ''
      this.subjectId = null
      this.difficulty = 2
      this.questionCount = 10
      this.answers = []
    }
  }
})
