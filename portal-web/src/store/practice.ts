import { defineStore } from 'pinia'

/** 刷题会话（断点续练由前端本地持久化，D16）。 */
export const usePracticeStore = defineStore('practice', {
  state: () => ({
    practiceId: '',
    questionIds: [] as number[],
    answers: [] as Array<{ questionId: number; answer: string; durationSeconds?: number }>
  }),
  actions: {
    reset(): void {
      this.practiceId = ''
      this.questionIds = []
      this.answers = []
    }
  }
})
