<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import AppIcon from '@/components/AppIcon.vue'
import HomeGuide from '@/components/HomeGuide.vue'
import { mockHotStages, mockLearningOverview, mockPlatformStats, subjectPresentation } from '@/mock/home'
import type { PortalHotStage } from '@/types/api'
import { useSiteStore } from '@/store/site'
import { useUserStore } from '@/store/user'

type AnimatedKey = 'studentCount' | 'questionCount' | 'interviewCount' | 'goodRate'

interface QuickCard {
  icon: string
  bg: string
  fg: string
  title: string
  desc: string
  action: () => void
}

interface FeatureCard {
  icon: string
  gradient: string
  title: string
  desc: string
  link: string
  to: string
}

const router = useRouter()
const site = useSiteStore()
const user = useUserStore()

const isLoggedIn = computed(() => user.isLoggedIn)
const overview = computed(() => (isLoggedIn.value ? mockLearningOverview : null))

const GUIDE_KEY = 'yszx_portal_guide_finished'
const DIRECTION_KEY = 'yszx_portal_preferred_direction'
const showGuide = ref(false)
const avatarFailed = ref(false)
const userAvatar = computed(() => user.avatarUrl || site.defaultAvatar)

watch(
  () => userAvatar.value,
  () => {
    avatarFailed.value = false
  }
)

let guideTimer = 0
let chartTimer = 0

const animated = reactive({
  studentCount: 0,
  questionCount: 0,
  interviewCount: 0,
  goodRate: 0
})
const chartReady = ref(false)

const heroStats = computed(() => [
  { label: '精选面试题', value: formatInteger(animated.questionCount), suffix: '+' },
  { label: '注册学员', value: formatInteger(animated.studentCount), suffix: '+' },
  { label: 'AI 面试次数', value: formatInteger(animated.interviewCount), suffix: '+' },
  { label: '学员好评率', value: animated.goodRate.toFixed(1), suffix: '%' }
])

const quickCards: QuickCard[] = [
  {
    icon: 'zap',
    bg: '#eef2ff',
    fg: '#4f46e5',
    title: '随机练习 10 题',
    desc: '从全题库随机抽取，快速热身',
    action: startRandomPractice
  },
  {
    icon: 'sparkles',
    bg: '#ecfeff',
    fg: '#0891b2',
    title: '开始 AI 面试',
    desc: 'AI 面试官实时追问与评分',
    action: () => void router.push('/interview')
  },
  {
    icon: 'play',
    bg: '#ecfdf5',
    fg: '#059669',
    title: '继续上次学习',
    desc: '从上次的进度继续，保持节奏',
    action: continueLearning
  },
  {
    icon: 'route',
    bg: '#fff7ed',
    fg: '#ea580c',
    title: '规划学习路线',
    desc: '按学科路线系统学习课程',
    action: () => void router.push('/routes')
  }
]

const featureCards: FeatureCard[] = [
  {
    icon: 'book',
    gradient: 'linear-gradient(135deg,#6366f1,#8b5cf6)',
    title: '海量题库',
    desc: '8 大技术方向、阶段化题目，覆盖单选、多选、判断与简答。',
    link: '进入题库中心',
    to: '/bank'
  },
  {
    icon: 'mic',
    gradient: 'linear-gradient(135deg,#0ea5e9,#06b6d4)',
    title: 'AI 模拟面试',
    desc: '真实面试节奏，实时分析回答并给出多维度评分与建议。',
    link: '开始一场面试',
    to: '/interview'
  },
  {
    icon: 'target',
    gradient: 'linear-gradient(135deg,#f59e0b,#f97316)',
    title: '刷题练习',
    desc: '顺序 / 随机两种模式，即时判分、AI 批改简答与完整解析。',
    link: '去刷题练习',
    to: '/bank'
  },
  {
    icon: 'graduation',
    gradient: 'linear-gradient(135deg,#10b981,#14b8a6)',
    title: '学习路线',
    desc: '学科 → 路线 → 课程，跟着 B 站课程有序推进学习进度。',
    link: '查看学习路线',
    to: '/routes'
  }
]

const hotStages = computed(() =>
  mockHotStages.map((item) => ({
    ...item,
    presentation: subjectPresentation[item.subjectId] ?? { icon: '📚', color: '#6366f1' }
  }))
)

const weekTrend = computed(() => overview.value?.weekTrend ?? [])
const maxWeekCount = computed(() => Math.max(...weekTrend.value.map((item) => item.count), 1))
const todayCount = computed(() => overview.value?.todayCount ?? 0)

const WEEKDAY_LABELS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六']

function formatInteger(value: number): string {
  return Math.round(value).toLocaleString('en-US')
}

function animateNumber(key: AnimatedKey, target: number, duration = 1400): void {
  const start = performance.now()
  const tick = (now: number): void => {
    const progress = Math.min(1, (now - start) / duration)
    const eased = 1 - Math.pow(1 - progress, 3)
    animated[key] = target * eased
    if (progress < 1) requestAnimationFrame(tick)
  }
  requestAnimationFrame(tick)
}

function startRandomPractice(): void {
  void router.push({ path: '/practice', query: { mode: 'random', count: '10' } })
}

function continueLearning(): void {
  if (!isLoggedIn.value) {
    void router.push({ path: '/login', query: { redirect: '/practice?continue=1' } })
    return
  }
  void router.push({ path: '/practice', query: { continue: '1' } })
}

function openHotStage(item: PortalHotStage): void {
  void router.push({
    path: '/bank',
    query: { subjectId: String(item.subjectId), stageId: String(item.stageId) }
  })
}

function barHeight(count: number): string {
  if (!chartReady.value) return '0%'
  return `${Math.max(6, Math.round((count / maxWeekCount.value) * 100))}%`
}

function dayLabel(date: string, index: number): string {
  if (index === weekTrend.value.length - 1) return '今天'
  const day = new Date(`${date}T00:00:00`).getDay()
  return WEEKDAY_LABELS[day] ?? ''
}

function hasFinishedGuide(): boolean {
  if (localStorage.getItem(GUIDE_KEY) === '1') return true
  return isLoggedIn.value && overview.value?.guideFinished === true
}

function markGuideFinished(): void {
  localStorage.setItem(GUIDE_KEY, '1')
  showGuide.value = false
}

function handleGuideFinish(payload: { directionId: number; directionName: string }): void {
  markGuideFinished()
  localStorage.setItem(DIRECTION_KEY, String(payload.directionId))
  void router.push({ path: '/bank', query: { subjectId: String(payload.directionId) } })
}

onMounted(() => {
  animateNumber('questionCount', mockPlatformStats.questionCount)
  animateNumber('studentCount', mockPlatformStats.studentCount)
  animateNumber('interviewCount', mockPlatformStats.interviewCount)
  animateNumber('goodRate', mockPlatformStats.goodRate)

  chartTimer = window.setTimeout(() => {
    chartReady.value = true
  }, 160)

  if (!hasFinishedGuide()) {
    guideTimer = window.setTimeout(() => {
      showGuide.value = true
    }, 700)
  }
})

onBeforeUnmount(() => {
  window.clearTimeout(guideTimer)
  window.clearTimeout(chartTimer)
})
</script>

<template>
  <section class="hero">
    <div class="container">
      <div class="hero-grid">
        <div class="fade-up">
          <span class="hero-chip">
            <span class="mini"><AppIcon name="sparkles" :size="12" /></span>
            AI 模拟面试能力已上线 · 实时评分
          </span>
          <h1>把每一次练习<br />变成更接近 <span class="grad">Offer</span> 的底气</h1>
          <p class="lead">
            云枢智学用真实面试场景驱动训练：从系统刷题、错题纠偏，到 AI 模拟面试与能力报告，帮你清晰地看见每一步成长。
          </p>
          <div class="hero-actions">
            <router-link class="btn btn-primary btn-xl" to="/bank">
              <AppIcon name="book" :size="18" /> 海量题库
            </router-link>
            <router-link class="btn btn-ghost btn-xl" to="/interview">
              <AppIcon name="mic" :size="18" /> 开始 AI 面试
            </router-link>
          </div>
          <div class="hero-trust">
            <span><AppIcon name="checkCircle" :size="14" /> 无需下载，打开即练</span>
            <span><AppIcon name="checkCircle" :size="14" /> 每日更新精选题目</span>
            <span><AppIcon name="checkCircle" :size="14" /> AI 报告可回看</span>
          </div>
        </div>

        <div class="hero-visual" aria-hidden="true">
          <span class="hero-ring-bg" />
          <div class="mock-interview">
            <div class="mi-head">
              <div class="mi-title"><span class="mi-live" /> AI 模拟面试 · 进行中</div>
              <span class="mi-tag">中等难度</span>
            </div>
            <div class="mi-bubble">
              <span class="av">AI</span>
              <div class="txt">请讲讲你在项目中如何优化 RAG 的召回效果？可以结合具体指标说明。</div>
            </div>
            <div class="mi-bubble me">
              <img
                v-if="userAvatar && !avatarFailed"
                :src="userAvatar"
                alt=""
                class="av"
                @error="avatarFailed = true"
              />
              <span v-else class="av">林</span>
              <div class="txt">我先做了混合检索，引入 BM25 补充关键词召回，再用 Rerank 重排……</div>
            </div>
            <div class="mi-bubble">
              <span class="av">AI</span>
              <div class="txt">很好。如果知识库中存在大量过期文档，你会怎样处理？</div>
            </div>
            <div class="mi-score">
              <div>
                <div class="num">8.6</div>
                <div class="lbl">本题评分</div>
              </div>
              <div class="bars"><i style="--w: 86%" /><i style="--w: 74%" /><i style="--w: 92%" /></div>
            </div>
          </div>
          <div class="float-card fc-1">
            <div class="fc-top">
              <span style="color: #10b981"><AppIcon name="activity" :size="14" /></span> 能力提升
            </div>
            <div class="fc-num">+12.4<small>分</small></div>
          </div>
          <div v-if="isLoggedIn" class="float-card fc-2">
            <div class="fc-top">
              <span style="color: #4f46e5"><AppIcon name="target" :size="14" /></span> 今日练习
            </div>
            <div class="fc-num">{{ todayCount }}<small>题</small></div>
          </div>
        </div>
      </div>

      <div class="hero-stats fade-up">
        <div v-for="stat in heroStats" :key="stat.label" class="hero-stat">
          <div class="n">{{ stat.value }}<small>{{ stat.suffix }}</small></div>
          <div class="l">{{ stat.label }}</div>
        </div>
      </div>
    </div>
  </section>

  <section class="p-section p-section-quick">
    <div class="container">
      <div class="section-head">
        <div>
          <div class="eyebrow">快速开始</div>
          <div class="h2">今天，从哪一步开始？</div>
        </div>
        <span class="text-3 small">根据你的状态，选一个最顺手的入口</span>
      </div>
      <div class="quick-grid">
        <button
          v-for="card in quickCards"
          :key="card.title"
          class="quick-card"
          type="button"
          :style="{ '--qc': card.bg, '--qcc': card.fg }"
          @click="card.action"
        >
          <span class="quick-icon"><AppIcon :name="card.icon" :size="21" /></span>
          <h4>{{ card.title }}</h4>
          <p>{{ card.desc }}</p>
          <span class="go">立即开始 <AppIcon name="arrowRight" :size="13" /></span>
        </button>
      </div>
    </div>
  </section>

  <section class="p-section alt">
    <div class="container">
      <div class="section-head">
        <div>
          <div class="eyebrow">核心功能</div>
          <div class="h2">一套完整的面试训练闭环</div>
        </div>
        <router-link class="btn btn-ghost btn-sm" to="/bank">
          浏览全部内容 <AppIcon name="arrowRight" :size="14" />
        </router-link>
      </div>
      <div class="feature-grid">
        <router-link v-for="card in featureCards" :key="card.title" class="feature-card" :to="card.to">
          <span class="f-ico" :style="{ background: card.gradient }">
            <AppIcon :name="card.icon" :size="23" />
          </span>
          <h4>{{ card.title }}</h4>
          <p>{{ card.desc }}</p>
          <span class="f-link">{{ card.link }} <AppIcon name="arrowRight" :size="13" /></span>
        </router-link>
      </div>
    </div>
  </section>

  <section class="p-section">
    <div class="container">
      <div v-if="isLoggedIn && overview" class="home-split">
        <div class="card stats-card">
          <div class="row-between stats-head">
            <div>
              <div class="h3">学习统计</div>
              <div class="text-3 small mt-8">保持节奏，积累会给你答案</div>
            </div>
            <router-link class="btn btn-text btn-sm" to="/profile">
              查看全部 <AppIcon name="arrowRight" :size="13" />
            </router-link>
          </div>
          <div class="stat-mini-row">
            <div class="stat-mini">
              <div class="v" style="color: #f97316">
                {{ overview.learningStats.consecutiveDays }} <small>天</small>
              </div>
              <div class="k">连续学习</div>
            </div>
            <div class="stat-mini">
              <div class="v" style="color: #10b981">
                {{ Math.round(overview.learningStats.accuracyRate) }}<small>%</small>
              </div>
              <div class="k">平均正确率</div>
            </div>
            <div class="stat-mini">
              <div class="v">{{ overview.learningStats.totalPracticeCount }} <small>题</small></div>
              <div class="k">总练习数</div>
            </div>
          </div>
          <div class="tip">
            <AppIcon name="info" :size="15" />
            <span>你的正确率高于 78% 的同期学员，继续保持每日练习节奏。</span>
          </div>
        </div>

        <div class="card stats-card">
          <div class="chart-head">
            <div>
              <div class="h3">近 7 天练习</div>
              <div class="text-3 small mt-8">每日完成题量</div>
            </div>
            <span class="today-pill"><AppIcon name="zap" :size="13" /> 今日已刷 {{ overview.todayCount }} 题</span>
          </div>
          <div class="bars-chart">
            <div
              v-for="(item, index) in weekTrend"
              :key="item.date"
              class="bar-col"
              :class="{ today: index === weekTrend.length - 1 }"
            >
              <div class="bar" :style="{ height: barHeight(item.count) }" :title="`${item.count} 题`">
                <span class="v">{{ item.count }}</span>
              </div>
              <span class="d">{{ dayLabel(item.date, index) }}</span>
            </div>
          </div>
        </div>
      </div>

      <div v-else class="card guest-stats">
        <span class="guest-icon"><AppIcon name="lock" :size="22" /></span>
        <div class="guest-copy">
          <div class="h3">登录后查看你的学习数据</div>
          <p class="text-3 small">连续学习天数、平均正确率、总练习数与近 7 天练习量，登录后自动同步。</p>
        </div>
        <div class="row gap-8">
          <router-link class="btn btn-primary" to="/login">登录</router-link>
          <router-link class="btn btn-ghost" to="/register">注册账号</router-link>
        </div>
      </div>
    </div>
  </section>

  <section class="p-section p-section-hot">
    <div class="container">
      <div class="section-head">
        <div>
          <div class="eyebrow">热门阶段</div>
          <div class="h2">大家正在练什么</div>
        </div>
        <router-link class="text-3 small hot-more" to="/bank">
          进入题库 <AppIcon name="arrowRight" :size="13" />
        </router-link>
      </div>
      <div class="hot-grid">
        <button
          v-for="item in hotStages"
          :key="`${item.subjectId}-${item.stageId}`"
          class="hot-card"
          type="button"
          :style="{ '--hc': item.presentation.color, '--hbg': `${item.presentation.color}18` }"
          @click="openHotStage(item)"
        >
          <div class="h-sub">
            <span class="hei">{{ item.presentation.icon }}</span> {{ item.subjectName }}
          </div>
          <h4>{{ item.stageName }}</h4>
          <div class="h-foot">
            <span class="h-count">{{ item.questionCount }} 道题目</span>
            <span class="h-arrow"><AppIcon name="arrowRight" :size="13" /></span>
          </div>
        </button>
      </div>
    </div>
  </section>

  <section class="p-section p-section-ai">
    <div class="container">
      <div class="ai-banner">
        <div>
          <div class="eyebrow">AI INTERVIEW</div>
          <h2>像真实面试一样，<br />被认真地问一次</h2>
          <p>
            AI 面试官会基于你的方向与难度动态出题，根据回答实时追问、评分，并在结束后给出能力分析、优缺点与可执行的提升建议。
          </p>
          <div class="ai-points">
            <span class="ai-point"><span class="ic"><AppIcon name="sparkles" :size="14" /></span> 智能出题</span>
            <span class="ai-point"><span class="ic"><AppIcon name="activity" :size="14" /></span> 实时评分</span>
            <span class="ai-point"><span class="ic"><AppIcon name="file" :size="14" /></span> 面试报告</span>
            <span class="ai-point"><span class="ic"><AppIcon name="book" :size="14" /></span> 海量知识</span>
          </div>
          <div class="row gap-12 ai-actions">
            <router-link class="btn btn-primary btn-lg" to="/interview">
              <AppIcon name="mic" :size="17" /> 立即体验
            </router-link>
            <router-link class="btn btn-ghost btn-lg ai-history" to="/interview/records">
              查看历史报告
            </router-link>
          </div>
        </div>
        <div class="ai-demo">
          <div class="demo-head"><span class="dot" /> 面试进行中 · AI应用与智能体开发 · 中等</div>
          <div class="demo-msg">
            <span class="av">AI</span>
            <div class="b">你好，我是本次的 AI 面试官。先请你简单介绍一下自己，以及你做过的智能体项目。</div>
          </div>
          <div class="demo-msg me">
            <img
              v-if="userAvatar && !avatarFailed"
              :src="userAvatar"
              alt=""
              class="av"
              @error="avatarFailed = true"
            />
            <span v-else class="av">林</span>
            <div class="b">我有 2 年 Python 开发经验，最近做了一套基于 RAG 的企业知识库问答……</div>
          </div>
          <div class="demo-msg">
            <span class="av">AI</span>
            <div class="b">回答得不错。如果召回结果经常包含过期文档，你会如何设计过滤策略？</div>
          </div>
          <div class="demo-score"><AppIcon name="award" :size="13" /> 当前平均分 8.2 · 已答 3 / 10 题</div>
        </div>
      </div>
    </div>
  </section>

  <HomeGuide
    v-if="showGuide"
    @skip="markGuideFinished"
    @finish="handleGuideFinish"
  />
</template>
