<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import AppIcon from '@/components/AppIcon.vue'
import { finishInterview, streamInterviewAnswer } from '@/api/interview'
import { ApiError } from '@/api/request'
import { useInterviewStore } from '@/store/interview'
import type { InterviewMessage } from '@/store/interview'
import type { PortalInterviewTurnResponse } from '@/types/api'
import { useUserStore } from '@/store/user'

const router = useRouter()
const interviewStore = useInterviewStore()
const user = useUserStore()

const session = computed(() => interviewStore.session)
const inputText = ref('')
const inputRef = ref<HTMLTextAreaElement | null>(null)
const chatRef = ref<HTMLElement | null>(null)
const sideCollapsed = ref(false)
const online = ref(navigator.onLine)
const finishing = ref(false)
const phase = ref('')
const streamText = ref('')
const micOn = ref(false)
const timeoutSubmitted = ref(false)
const voiceStarted = ref(false)

let timer = 0
let recognition: { stop: () => void } | null = null

const answeredMain = computed(() => session.value?.answeredMain ?? 0)
const total = computed(() => session.value?.count ?? 0)
const completed = computed(() => interviewStore.completed)
const progress = computed(() => interviewStore.progress)
const userInitial = computed(() => (user.displayName || '我').trim().slice(0, 1) || '我')
const userAvatar = computed(() => user.avatarUrl)
const currentTurnType = computed(() => session.value?.currentTurnType ?? 'intro')
const currentMainOrder = computed(() => session.value?.currentMainOrder ?? null)
const activeMainOrder = computed(() => {
  if (currentTurnType.value === 'main') return currentMainOrder.value
  if (currentTurnType.value === 'follow_up') return currentMainOrder.value
  return null
})
const turnLabel = computed(() => {
  if (currentTurnType.value === 'intro') return '自我介绍 / 项目介绍'
  if (currentTurnType.value === 'follow_up') return '追问'
  if (currentTurnType.value === 'closing') return '面试已完成'
  return `第 ${currentMainOrder.value ?? Math.min(total.value, answeredMain.value + 1)} / ${total.value} 题`
})
const phaseText = computed(() =>
  phase.value === 'thinking' ? 'AI 面试官正在思考...' : 'AI 面试官正在准备下一个问题...'
)

onMounted(() => {
  if (!interviewStore.session) {
    interviewStore.load()
  }
  if (!interviewStore.session) {
    ElMessage.info('请先配置并开始一场面试')
    void router.replace('/interview')
    return
  }
  if (window.innerWidth < 1100) sideCollapsed.value = true
  online.value = navigator.onLine
  window.addEventListener('online', refreshNet)
  window.addEventListener('offline', refreshNet)
  window.addEventListener('pointerdown', onFirstInteraction)
  window.addEventListener('keydown', onFirstInteraction)
  timer = window.setInterval(tick, 1000)
  scrollToBottom()
  window.setTimeout(autoSpeakCurrent, 400)
  if (interviewStore.completed && !interviewStore.session.completionShown) {
    interviewStore.session.completionShown = true
    interviewStore.persist()
    window.setTimeout(showCompletion, 700)
  }
})

onBeforeUnmount(() => {
  if (timer) window.clearInterval(timer)
  window.removeEventListener('online', refreshNet)
  window.removeEventListener('offline', refreshNet)
  window.removeEventListener('pointerdown', onFirstInteraction)
  window.removeEventListener('keydown', onFirstInteraction)
  stopSpeak()
  recognition?.stop()
})

/** 进入面试自动朗读当前 AI 问题；浏览器拦截时由首次交互兜底重试。 */
function autoSpeakCurrent(): void {
  const current = interviewStore.session
  if (!current || !current.voiceOn || current.completed) return
  const lastAi = [...current.messages].reverse().find((message) => message.role === 'ai')
  if (!lastAi) return
  if (typeof window === 'undefined' || !window.speechSynthesis) return
  window.speechSynthesis.cancel()
  const utterance = new SpeechSynthesisUtterance(lastAi.text)
  utterance.lang = 'zh-CN'
  utterance.rate = 1
  utterance.onstart = () => {
    voiceStarted.value = true
  }
  utterance.onerror = () => {
    voiceStarted.value = false
  }
  window.speechSynthesis.speak(utterance)
}

function onFirstInteraction(): void {
  if (!voiceStarted.value && interviewStore.session && !interviewStore.session.completed) {
    autoSpeakCurrent()
  }
  window.removeEventListener('pointerdown', onFirstInteraction)
  window.removeEventListener('keydown', onFirstInteraction)
}

function tick(): void {
  const current = interviewStore.session
  if (!current) return
  current.elapsed += 1
  if (!current.pending && !completed.value) {
    current.answerLeft = Math.max(0, current.answerLeft - 1)
    if (current.answerLeft === 0 && !timeoutSubmitted.value) {
      timeoutSubmitted.value = true
      ElMessage.warning('本题作答时间已到，已自动提交')
      void sendAnswer('（本题超时，未作答）', true)
    }
  }
  if (current.elapsed % 5 === 0) interviewStore.persist()
}

function refreshNet(): void {
  online.value = navigator.onLine
}

async function sendAnswer(textArg?: string, timedOut = false): Promise<void> {
  const current = interviewStore.session
  if (!current || current.pending || completed.value) return
  const text = (textArg ?? inputText.value).trim()
  if (!text) {
    ElMessage.warning('请先输入你的回答')
    inputRef.value?.focus()
    return
  }
  const duration = Math.max(0, 300 - Math.max(0, current.answerLeft))
  current.messages.push({ role: 'me', type: 'answer', text, time: nowTime() })
  current.pending = true
  phase.value = 'analyzing'
  streamText.value = ''
  if (!timedOut) inputText.value = ''
  autoResize()
  interviewStore.persist()
  scrollToBottom()

  let nextReceived = false
  try {
    await streamInterviewAnswer(
      current.sessionId,
      { studentAnswer: text, durationSeconds: duration },
      {
        onStatus: (nextPhase) => {
          phase.value = nextPhase
          scrollToBottom()
        },
        onToken: (delta) => {
          streamText.value += delta
          scrollToBottom()
        },
        onNext: (next) => {
          nextReceived = true
          finalizeTurn(next)
        }
      }
    )
    if (!nextReceived) {
      current.pending = false
      phase.value = ''
      streamText.value = ''
      timeoutSubmitted.value = false
      ElMessage.warning('AI 面试官未返回内容，请重试')
      interviewStore.persist()
    }
  } catch (error) {
    current.pending = false
    phase.value = ''
    streamText.value = ''
    timeoutSubmitted.value = false
    if (error instanceof ApiError && error.code === 20008) {
      handleSessionExpired()
      return
    }
    ElMessage.error(error instanceof ApiError ? error.message : 'AI 面试官暂不可用，请稍后重试')
    interviewStore.persist()
  }
}

function finalizeTurn(next: PortalInterviewTurnResponse): void {
  const current = interviewStore.session
  if (!current) return
  current.pending = false
  current.answerLeft = 300
  phase.value = ''
  streamText.value = ''
  timeoutSubmitted.value = false
  current.answeredMain = next.answeredMain
  for (const question of current.mainQuestions) {
    question.answered = question.order <= next.answeredMain
  }

  const parts: string[] = []
  if (next.reply) parts.push(next.reply)
  if (next.question) parts.push(next.question.content)
  const text = parts.join('\n')

  if (next.completed || next.action === 'closing') {
    current.messages.push({
      role: 'ai',
      type: 'closing',
      text: next.reply || '好的，今天的面试就到这里。感谢你的参与，我正在为你整理面试报告。',
      time: nowTime(),
      degraded: next.degraded
    })
    current.completed = true
    current.currentTurnType = 'closing'
    current.currentMainOrder = null
  } else if (next.question) {
    if (next.question.type === 'main') {
      const order = next.question.order ?? current.mainQuestions.length + 1
      if (!current.mainQuestions.some((question) => question.order === order)) {
        current.mainQuestions.push({
          order,
          content: next.question.content,
          source: next.question.source || 'ai',
          questionId: next.question.questionId ?? null,
          answered: false
        })
      }
      current.currentTurnType = 'main'
      current.currentMainOrder = order
      current.messages.push({
        role: 'ai',
        type: 'main',
        text,
        time: nowTime(),
        mainOrder: order,
        degraded: next.degraded
      })
    } else {
      current.currentTurnType = 'follow_up'
      current.messages.push({
        role: 'ai',
        type: 'follow_up',
        text,
        time: nowTime(),
        mainOrder: current.currentMainOrder ?? undefined,
        degraded: next.degraded
      })
    }
  }

  interviewStore.persist()
  scrollToBottom()
  if (current.voiceOn) speak(text)
  if (current.completed && current.completionShown === false) {
    current.completionShown = true
    interviewStore.persist()
    window.setTimeout(showCompletion, 900)
  }
}

async function showCompletion(): Promise<void> {
  if (!interviewStore.session || finishing.value) return
  try {
    await ElMessageBox.confirm(
      '本次面试已完成。结束后将统一对已问主问题进行 AI 评分并生成面试报告，是否继续？',
      '面试已完成',
      {
        confirmButtonText: '生成面试报告',
        cancelButtonText: '稍后再看',
        type: 'success'
      }
    )
  } catch {
    return
  }
  void finishCurrent()
}

async function finishCurrent(): Promise<void> {
  const current = interviewStore.session
  if (!current || finishing.value) return
  finishing.value = true
  try {
    const result = await finishInterview(current.sessionId)
    interviewStore.clear()
    ElMessage.success('面试报告已生成')
    await router.push(`/interview/report/${result.reportId}`)
  } catch (error) {
    if (error instanceof ApiError && error.code === 20008) {
      handleSessionExpired()
    }
  } finally {
    finishing.value = false
  }
}

function handleSessionExpired(): void {
  interviewStore.clear()
  ElMessage.error('面试会话已过期，请重新开始一场面试')
  void router.replace('/interview')
}

async function endInterview(): Promise<void> {
  const current = interviewStore.session
  if (!current || finishing.value) return
  if (current.completed) {
    void finishCurrent()
    return
  }
  try {
    await ElMessageBox.confirm(
      `当前已完成 ${current.answeredMain} / ${current.count} 道主问题。结束后将根据已问主问题统一评分并生成报告，未问到的题目不再出题。`,
      '结束本次面试？',
      {
        confirmButtonText: '结束并生成报告',
        cancelButtonText: '继续面试',
        type: 'warning'
      }
    )
  } catch {
    return
  }
  void finishCurrent()
}

async function exitInterview(): Promise<void> {
  if (finishing.value) return
  try {
    await ElMessageBox.confirm(
      '退出后本次面试进度会保存，下次进入可以继续。',
      '退出当前面试？',
      {
        confirmButtonText: '退出并保存',
        cancelButtonText: '继续面试',
        type: 'warning'
      }
    )
  } catch {
    return
  }
  interviewStore.persist()
  ElMessage.success('面试进度已保存')
  await router.push('/interview')
}

function toggleVoice(): void {
  const current = interviewStore.session
  if (!current) return
  const next = !current.voiceOn
  interviewStore.setVoice(next)
  if (!next) {
    stopSpeak()
  } else if (!current.completed && !voiceStarted.value) {
    window.setTimeout(autoSpeakCurrent, 80)
  }
  ElMessage.info(next ? '语音播报已开启' : '语音播报已关闭')
}

function replayMessage(message: InterviewMessage): void {
  if (!interviewStore.session?.voiceOn) {
    interviewStore.setVoice(true)
  }
  speak(message.text)
}

function speak(text: string): void {
  if (!interviewStore.session?.voiceOn) return
  if (typeof window === 'undefined' || !window.speechSynthesis) return
  window.speechSynthesis.cancel()
  const utterance = new SpeechSynthesisUtterance(text)
  utterance.lang = 'zh-CN'
  utterance.rate = 1
  window.speechSynthesis.speak(utterance)
}

function stopSpeak(): void {
  if (typeof window !== 'undefined' && window.speechSynthesis) {
    window.speechSynthesis.cancel()
  }
}

interface SpeechRecognitionLike {
  lang: string
  interimResults: boolean
  maxAlternatives: number
  onresult: ((event: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null
  onerror: (() => void) | null
  onend: (() => void) | null
  start: () => void
  stop: () => void
}

function startMic(): void {
  if (micOn.value) {
    recognition?.stop()
    return
  }
  const win = window as unknown as {
    SpeechRecognition?: new () => SpeechRecognitionLike
    webkitSpeechRecognition?: new () => SpeechRecognitionLike
  }
  const Constructor = win.SpeechRecognition || win.webkitSpeechRecognition
  if (Constructor) {
    try {
      const recognizer = new Constructor()
      recognizer.lang = 'zh-CN'
      recognizer.interimResults = false
      recognizer.maxAlternatives = 1
      recognizer.onresult = (event) => {
        const text = event.results[0]?.[0]?.transcript ?? ''
        if (text) {
          inputText.value = `${inputText.value}${inputText.value ? ' ' : ''}${text}`
          autoResize()
        }
      }
      recognizer.onerror = () => {
        ElMessage.error('语音识别失败，请检查麦克风权限')
      }
      recognizer.onend = () => {
        micOn.value = false
      }
      micOn.value = true
      recognition = recognizer
      recognizer.start()
      ElMessage.info('正在聆听，请开始说话')
      return
    } catch {
      micOn.value = false
    }
  }
  micOn.value = true
  ElMessage.warning('当前浏览器不支持语音识别，已为你模拟输入')
  window.setTimeout(() => {
    const simulated =
      '我先简单介绍一下自己：我有相关的项目经验，最近主要参与需求分析、方案设计与落地验证，并负责关键模块的实现与优化。'
    inputText.value = `${inputText.value}${inputText.value ? ' ' : ''}${simulated}`
    micOn.value = false
    autoResize()
    inputRef.value?.focus()
  }, 1200)
}

function onInputKeydown(event: KeyboardEvent): void {
  if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
    event.preventDefault()
    void sendAnswer()
  }
}

function autoResize(): void {
  void nextTick(() => {
    const element = inputRef.value
    if (!element) return
    element.style.height = 'auto'
    element.style.height = `${Math.min(140, element.scrollHeight)}px`
  })
}

function scrollToBottom(): void {
  void nextTick(() => {
    const element = chatRef.value
    if (element) element.scrollTop = element.scrollHeight
  })
}

function jumpToMain(order: number): void {
  const target = document.querySelector<HTMLElement>(`[data-main-order="${order}"]`)
  if (target) {
    target.scrollIntoView({ behavior: 'smooth', block: 'center' })
  } else {
    scrollToBottom()
  }
}

function formatTotal(seconds: number): string {
  const hours = Math.floor(seconds / 3600)
  const minutes = Math.floor((seconds % 3600) / 60)
  const rest = seconds % 60
  return [hours, minutes, rest].map((part) => String(part).padStart(2, '0')).join(':')
}

function formatLeft(seconds: number): string {
  const minutes = Math.floor(Math.max(0, seconds) / 60)
  const rest = Math.max(0, seconds) % 60
  return `${String(minutes).padStart(2, '0')}:${String(rest).padStart(2, '0')}`
}

function messageLabel(message: InterviewMessage): string {
  if (message.role === 'me') return '我'
  if (message.type === 'intro') return 'AI 面试官 · 开场'
  if (message.type === 'follow_up') return 'AI 面试官 · 追问'
  if (message.type === 'main') {
    const order = message.mainOrder ?? 0
    return `AI 面试官 · 第 ${order} / ${total.value} 题`
  }
  if (message.type === 'closing') return 'AI 面试官 · 结束语'
  return 'AI 面试官'
}

function nowTime(): string {
  return new Date().toLocaleTimeString('zh-CN', {
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  })
}
</script>

<template>
  <div class="iv-shell">
    <header class="iv-top">
      <button class="iv-back" type="button" title="退出面试" @click="exitInterview">
        <AppIcon name="chevronLeft" :size="16" />
      </button>
      <div class="iv-brand">
        <span class="iv-brand-mark"><AppIcon name="layers" :size="17" /></span>
        <span class="iv-brand-name">云枢智学</span>
      </div>
      <span class="iv-divider" />
      <div v-if="session" class="iv-title">
        <b>AI 模拟面试</b>
        <span class="iv-badge">{{ session.subjectName }}</span>
        <span class="iv-badge">
          {{ session.difficulty === 1 ? '简单' : session.difficulty === 3 ? '困难' : '中等' }}
        </span>
      </div>
      <div class="iv-top-right">
        <span class="iv-net" :class="{ offline: !online }">
          <i /> {{ online ? '在线' : '离线' }}
        </span>
        <span v-if="session" class="iv-timer">
          <AppIcon name="clock" :size="13" /> {{ formatTotal(session.elapsed) }}
        </span>
        <button
          class="iv-icon-btn"
          :class="{ active: session?.voiceOn }"
          type="button"
          title="语音播报开关"
          @click="toggleVoice"
        >
          <AppIcon :name="session?.voiceOn ? 'volume' : 'volumeOff'" :size="16" />
        </button>
        <button
          class="iv-icon-btn"
          type="button"
          title="展开/收起侧边栏"
          @click="sideCollapsed = !sideCollapsed"
        >
          <AppIcon name="list" :size="16" />
        </button>
        <button class="iv-end-btn" type="button" :disabled="finishing" @click="endInterview">
          结束面试
        </button>
      </div>
    </header>

    <div v-if="session" class="iv-body" :class="{ 'side-collapsed': sideCollapsed }">
      <main class="iv-chat-panel">
        <div class="iv-progress-strip">
          <span>已答主问题 <b>{{ answeredMain }}</b> / {{ total }}</span>
          <span class="iv-strip-sep" />
          <span class="iv-strip-progress">进度 {{ progress }}%</span>
          <div class="iv-progress-bar"><span :style="{ width: `${progress}%` }" /></div>
        </div>

        <div ref="chatRef" class="iv-chat">
          <div
            v-for="(message, index) in session.messages"
            :key="`${index}-${message.time}`"
            class="iv-chat-row"
            :class="message.role === 'ai' ? 'ai' : 'me'"
            :data-main-order="message.type === 'main' && message.mainOrder ? message.mainOrder : undefined"
          >
            <span v-if="message.role === 'ai'" class="iv-chat-avatar ai">AI</span>
            <span v-else class="iv-chat-avatar me">
              <img v-if="userAvatar" :src="userAvatar" alt="" />
              <template v-else>{{ userInitial }}</template>
            </span>
            <div class="iv-chat-content">
              <div class="iv-chat-name">
                {{ messageLabel(message) }} · {{ message.time }}
              </div>
              <div class="iv-chat-bubble">
                {{ message.text }}
                <span v-if="message.degraded" class="iv-degraded-tag">规则对话</span>
              </div>
              <div v-if="message.role === 'ai'" class="iv-chat-tools">
                <button type="button" @click="replayMessage(message)">
                  <AppIcon name="volume" :size="12" /> 重播
                </button>
              </div>
            </div>
          </div>

          <div v-if="session.pending" class="iv-chat-row ai">
            <span class="iv-chat-avatar ai">AI</span>
            <div class="iv-chat-content">
              <div class="iv-chat-name">AI 面试官 · 正在思考</div>
              <div class="iv-chat-bubble">
                <template v-if="streamText">
                  {{ streamText }}<span class="iv-caret" />
                </template>
                <template v-else>
                  <span class="iv-typing"><i /><i /><i /></span>
                  <div class="iv-phase">{{ phaseText }}</div>
                </template>
              </div>
            </div>
          </div>
        </div>

        <div v-if="completed" class="iv-input-wrap">
          <div class="iv-completed-bar">
            <div class="iv-completed-info">
              <span class="iv-completed-icon"><AppIcon name="checkCircle" :size="20" /></span>
              <div>
                <b>本次面试已全部完成</b>
                <p>结束后将统一对全部主问题进行 AI 评分，并生成能力分析报告。</p>
              </div>
            </div>
            <button class="btn btn-primary btn-sm" type="button" :disabled="finishing" @click="finishCurrent">
              生成面试报告
            </button>
          </div>
        </div>

        <div v-else class="iv-input-wrap">
          <div class="iv-input-box">
            <textarea
              ref="inputRef"
              v-model="inputText"
              class="iv-textarea"
              :disabled="session.pending || finishing"
              :placeholder="
                session.pending
                  ? 'AI 面试官正在思考下一个问题，请稍候…'
                  : '输入你的回答…（Enter 发送，Shift + Enter 换行）'
              "
              rows="1"
              @input="autoResize"
              @keydown="onInputKeydown"
            />
            <div class="iv-input-tools">
              <button
                type="button"
                class="iv-tool-btn"
                :class="{ active: micOn }"
                :disabled="session.pending"
                @click="startMic"
              >
                <AppIcon name="mic" :size="14" /> {{ micOn ? '正在聆听…' : '语音输入' }}
              </button>
              <span class="iv-answer-left">
                <AppIcon name="clock" :size="14" /> 本题剩余
                <b :class="{ danger: session.answerLeft <= 60 }">{{ formatLeft(session.answerLeft) }}</b>
              </span>
              <button
                class="btn btn-primary btn-sm iv-send-btn"
                type="button"
                :disabled="session.pending || finishing || !inputText.trim()"
                @click="sendAnswer()"
              >
                <AppIcon name="send" :size="13" /> 发送
              </button>
            </div>
          </div>
          <div class="iv-input-foot">
            <span>AI 生成内容仅供训练参考 · 请勿输入敏感个人信息</span>
            <span>{{ turnLabel }}</span>
          </div>
        </div>
      </main>

      <aside class="iv-side-panel">
        <div class="iv-side-card">
          <div class="iv-side-head">
            <span>面试题目</span>
            <small>{{ answeredMain }} / {{ total }} 主问题</small>
          </div>
          <div class="iv-question-list">
            <button
              v-for="question in session.mainQuestions"
              :key="question.order"
              type="button"
              class="iv-question-item"
              :class="{ active: question.order === activeMainOrder, done: question.answered }"
              @click="jumpToMain(question.order)"
            >
              <span class="iv-qn">{{ question.answered ? '✓' : question.order }}</span>
              <span class="iv-qt">{{ question.content }}</span>
            </button>
            <div v-if="session.mainQuestions.length === 0" class="iv-side-empty">
              完成自我介绍后，AI 面试官会从题库中动态选择主问题。
            </div>
          </div>
        </div>

        <div class="iv-side-card">
          <div class="iv-side-head"><span>面试统计</span></div>
          <div class="iv-stat-grid">
            <div><span>已回答</span><b>{{ answeredMain }} <small>/ {{ total }}</small></b></div>
            <div><span>总主问题</span><b>{{ total }}</b></div>
            <div><span>当前环节</span><b class="iv-stat-turn">{{ turnLabel }}</b></div>
            <div><span>用时</span><b>{{ formatTotal(session.elapsed) }}</b></div>
          </div>
        </div>

        <div class="iv-side-tip">
          <AppIcon name="sparkles" :size="13" />
          <span>面试过程中不会显示评分；结束面试后会统一评分并生成完整报告。回答时先给结论，再分点展开，并结合具体项目或数据。</span>
        </div>
      </aside>
    </div>

    <div v-if="finishing" class="iv-finishing">
      <span class="iv-spinner" aria-hidden="true" />
      <p>正在统一评分并生成面试报告…</p>
    </div>
  </div>
</template>

<style scoped>
.iv-shell {
  display: flex;
  flex-direction: column;
  height: 100vh;
  overflow: hidden;
  background: var(--bg);
}

.iv-top {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 64px;
  flex: none;
  padding: 0 20px;
  background: #fff;
  border-bottom: 1px solid var(--line);
  z-index: 10;
}

.iv-back {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 0;
  border-radius: 9px;
  background: transparent;
  color: var(--text-3);
  cursor: pointer;
}

.iv-back:hover {
  background: var(--bg);
  color: var(--ink);
}

.iv-brand {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.iv-brand-mark {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--primary);
  color: #fff;
}

.iv-brand-name {
  font-size: 14px;
  font-weight: 800;
  color: var(--ink);
}

.iv-divider {
  width: 1px;
  height: 22px;
  background: var(--line);
}

.iv-title {
  display: flex;
  align-items: center;
  gap: 7px;
  min-width: 0;
}

.iv-title b {
  font-size: 14px;
  color: var(--ink);
}

.iv-badge {
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--bg);
  color: var(--text-3);
  font-size: 11px;
}

.iv-top-right {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: auto;
}

.iv-net {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11px;
  color: #059669;
}

.iv-net.offline {
  color: var(--danger);
}

.iv-net i {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: currentColor;
}

.iv-timer {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 9px;
  border-radius: 7px;
  background: var(--bg);
  color: var(--text-2);
  font-family: var(--mono);
  font-size: 12px;
}

.iv-icon-btn {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: var(--text-3);
  cursor: pointer;
}

.iv-icon-btn:hover,
.iv-icon-btn.active {
  background: var(--primary-soft);
  color: var(--primary);
}

.iv-end-btn {
  height: 32px;
  padding: 0 12px;
  border: 0;
  border-radius: 8px;
  background: var(--danger-soft);
  color: #dc2626;
  font: inherit;
  font-size: 12px;
  cursor: pointer;
}

.iv-end-btn:disabled {
  opacity: 0.6;
  cursor: wait;
}

.iv-body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  flex: 1;
  min-height: 0;
}

.iv-body.side-collapsed {
  grid-template-columns: minmax(0, 1fr);
}

.iv-chat-panel {
  display: flex;
  flex-direction: column;
  min-width: 0;
  min-height: 0;
}

.iv-progress-strip {
  display: flex;
  align-items: center;
  gap: 9px;
  flex-wrap: wrap;
  flex: none;
  padding: 10px 22px;
  border-bottom: 1px solid var(--line);
  background: #fff;
  font-size: 12px;
  color: var(--text-3);
}

.iv-progress-strip b {
  color: var(--ink);
}

.iv-strip-sep {
  width: 1px;
  height: 14px;
  background: var(--line);
}

.iv-strip-progress {
  margin-left: auto;
  white-space: nowrap;
}

.iv-progress-bar {
  width: 120px;
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: var(--bg-2);
}

.iv-progress-bar span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, var(--primary), #7c3aed);
  transition: width 0.2s var(--ease);
}

.iv-chat {
  flex: 1;
  overflow-y: auto;
  padding: 22px 24px;
  scroll-behavior: smooth;
}

.iv-chat-row {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  max-width: 86%;
  margin-bottom: 16px;
}

.iv-chat-row.me {
  flex-direction: row-reverse;
  margin-left: auto;
}

.iv-chat-avatar {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  flex: none;
  overflow: hidden;
  border-radius: 10px;
  font-size: 12px;
  font-weight: 700;
}

.iv-chat-avatar.ai {
  background: linear-gradient(135deg, #4f46e5, #0ea5e9);
  color: #fff;
}

.iv-chat-avatar.me {
  background: var(--primary-soft);
  color: var(--primary);
}

.iv-chat-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.iv-chat-content {
  min-width: 0;
}

.iv-chat-name {
  margin-bottom: 4px;
  font-size: 11px;
  color: var(--text-3);
}

.iv-chat-bubble {
  padding: 11px 14px;
  border: 1px solid var(--line-2);
  border-radius: 12px;
  border-top-left-radius: 4px;
  background: #fff;
  color: var(--text);
  font-size: 13.5px;
  line-height: 1.75;
  white-space: pre-wrap;
  word-break: break-word;
}

.iv-chat-row.me .iv-chat-bubble {
  border-color: var(--primary);
  border-top-left-radius: 12px;
  border-top-right-radius: 4px;
  background: var(--primary);
  color: #fff;
}

.iv-chat-tools {
  display: flex;
  gap: 8px;
  margin-top: 4px;
}

.iv-chat-tools button {
  display: inline-flex;
  align-items: center;
  gap: 3px;
  padding: 0;
  border: 0;
  background: transparent;
  color: var(--text-3);
  font: inherit;
  font-size: 11px;
  cursor: pointer;
}

.iv-chat-tools button:hover {
  color: var(--primary);
}

.iv-typing {
  display: inline-flex;
  gap: 4px;
  padding: 3px 0;
}

.iv-typing i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--text-3);
  animation: iv-bounce 1.2s infinite ease-in-out;
}

.iv-typing i:nth-child(2) {
  animation-delay: 0.15s;
}

.iv-typing i:nth-child(3) {
  animation-delay: 0.3s;
}

.iv-phase {
  margin-top: 3px;
  font-size: 10.5px;
  color: var(--text-3);
}

.iv-caret {
  display: inline-block;
  width: 2px;
  height: 14px;
  margin-left: 2px;
  vertical-align: -2px;
  background: var(--primary);
  animation: iv-blink 1s steps(2, start) infinite;
}

.iv-degraded-tag {
  display: inline-block;
  margin-left: 6px;
  padding: 1px 6px;
  border-radius: 5px;
  background: #fffbeb;
  color: #b45309;
  font-size: 10px;
  vertical-align: 2px;
}

.iv-input-wrap {
  flex: none;
  padding: 12px 22px 14px;
  border-top: 1px solid var(--line);
  background: #fff;
}

.iv-input-box {
  border: 1.5px solid var(--line);
  border-radius: 12px;
  background: #fff;
  transition: border-color 0.16s var(--ease), box-shadow 0.16s var(--ease);
}

.iv-input-box:focus-within {
  border-color: var(--primary);
  box-shadow: var(--ring);
}

.iv-textarea {
  display: block;
  width: 100%;
  min-height: 46px;
  max-height: 140px;
  padding: 12px 14px 4px;
  border: 0;
  background: transparent;
  color: var(--text);
  font: inherit;
  font-size: 13.5px;
  line-height: 1.65;
  resize: none;
}

.iv-textarea:focus {
  outline: none;
}

.iv-input-tools {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 4px 10px 8px;
}

.iv-tool-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 4px 7px;
  border: 0;
  border-radius: 6px;
  background: transparent;
  color: var(--text-3);
  font: inherit;
  font-size: 11.5px;
  cursor: pointer;
}

.iv-tool-btn:hover,
.iv-tool-btn.active {
  background: var(--primary-soft);
  color: var(--primary);
}

.iv-answer-left {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  font-size: 11.5px;
  color: var(--text-3);
}

.iv-answer-left b {
  color: var(--text-2);
  font-variant-numeric: tabular-nums;
}

.iv-answer-left b.danger {
  color: var(--danger);
}

.iv-send-btn {
  margin-left: auto;
}

.iv-input-foot {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  margin-top: 7px;
  font-size: 10.5px;
  color: var(--text-3);
}

.iv-completed-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  padding: 14px 16px;
  border: 1px solid #d1fae5;
  border-radius: 12px;
  background: var(--success-soft);
}

.iv-completed-info {
  display: flex;
  align-items: center;
  gap: 10px;
}

.iv-completed-icon {
  display: grid;
  place-items: center;
  color: var(--success);
}

.iv-completed-info b {
  display: block;
  font-size: 13px;
  color: #047857;
}

.iv-completed-info p {
  margin: 2px 0 0;
  font-size: 11.5px;
  color: #059669;
}

.iv-side-panel {
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow-y: auto;
  padding: 16px;
  border-left: 1px solid var(--line);
  background: #fbfcfe;
}

.side-collapsed .iv-side-panel {
  display: none;
}

.iv-side-card {
  padding: 14px;
  border: 1px solid var(--line-2);
  border-radius: 13px;
  background: #fff;
  box-shadow: var(--shadow-xs);
}

.iv-side-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 13px;
  font-weight: 700;
  color: var(--ink);
}

.iv-side-head small {
  font-size: 10.5px;
  font-weight: 500;
  color: var(--text-3);
}

.iv-question-list {
  display: flex;
  flex-direction: column;
  gap: 5px;
  max-height: 46vh;
  margin-top: 10px;
  overflow-y: auto;
}

.iv-question-item {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 8px 9px;
  border: 1px solid transparent;
  border-radius: 8px;
  background: transparent;
  color: var(--text-2);
  font: inherit;
  text-align: left;
  cursor: pointer;
}

.iv-question-item:hover {
  background: var(--bg);
}

.iv-question-item.active {
  border-color: var(--primary-200);
  background: var(--primary-soft);
}

.iv-qn {
  display: grid;
  place-items: center;
  width: 21px;
  height: 21px;
  flex: none;
  border-radius: 6px;
  background: var(--bg);
  color: var(--text-3);
  font-size: 10.5px;
  font-weight: 700;
}

.iv-question-item.done .iv-qn {
  background: var(--success-soft);
  color: #059669;
}

.iv-qt {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11.5px;
}

.iv-side-empty {
  padding: 12px 8px;
  font-size: 11.5px;
  line-height: 1.6;
  color: var(--text-3);
}

.iv-stat-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  margin-top: 10px;
}

.iv-stat-grid > div {
  padding: 9px 10px;
  border-radius: 9px;
  background: var(--bg);
}

.iv-stat-grid span {
  display: block;
  font-size: 10.5px;
  color: var(--text-3);
}

.iv-stat-grid b {
  font-size: 15px;
  color: var(--ink);
}

.iv-stat-grid .iv-stat-turn {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 11px;
}

.iv-stat-grid small {
  font-size: 10px;
  color: var(--text-3);
}

.iv-side-tip {
  display: flex;
  align-items: flex-start;
  gap: 7px;
  padding: 12px 14px;
  border-radius: 11px;
  background: linear-gradient(135deg, #eef2ff, #ecfeff);
  color: var(--text-2);
  font-size: 11px;
  line-height: 1.65;
}

.iv-side-tip svg {
  flex: none;
  margin-top: 2px;
  color: var(--primary);
}

.iv-finishing {
  position: fixed;
  inset: 0;
  z-index: 300;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  background: rgba(15, 23, 42, 0.5);
  color: #fff;
  backdrop-filter: blur(4px);
}

.iv-finishing p {
  margin: 0;
  font-size: 14px;
}

.iv-spinner {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 3px solid rgba(255, 255, 255, 0.25);
  border-top-color: #fff;
  animation: iv-spin 0.8s linear infinite;
}

@keyframes iv-spin {
  to {
    transform: rotate(360deg);
  }
}

@keyframes iv-bounce {
  0%,
  80%,
  100% {
    transform: translateY(0);
    opacity: 0.5;
  }
  40% {
    transform: translateY(-4px);
    opacity: 1;
  }
}

@keyframes iv-blink {
  50% {
    opacity: 0;
  }
}

@media (max-width: 1100px) {
  .iv-side-panel {
    position: fixed;
    top: 64px;
    right: 0;
    bottom: 0;
    z-index: 150;
    width: 300px;
    box-shadow: -8px 0 24px rgba(15, 23, 42, 0.12);
  }

  .side-collapsed .iv-side-panel {
    display: none;
  }
}

@media (max-width: 640px) {
  .iv-top {
    flex-wrap: wrap;
    height: auto;
    gap: 8px;
    padding: 9px 12px;
  }

  .iv-title {
    display: none;
  }

  .iv-top-right {
    gap: 5px;
  }

  .iv-net {
    display: none;
  }

  .iv-chat {
    padding: 14px;
  }

  .iv-chat-row {
    max-width: 94%;
  }

  .iv-input-wrap {
    padding: 10px 12px 12px;
  }

  .iv-progress-strip {
    padding: 8px 14px;
  }

  .iv-progress-bar {
    width: 70px;
  }

  .iv-completed-bar {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>
