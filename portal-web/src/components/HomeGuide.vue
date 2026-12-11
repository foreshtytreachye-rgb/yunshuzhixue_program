<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import AppIcon from '@/components/AppIcon.vue'
import { guideDirections } from '@/mock/home'

interface GuideStep {
  icon: string
  title: string
  desc: string
  tip?: string
  tipIcon?: string
}

const emit = defineEmits<{
  (event: 'skip'): void
  (event: 'finish', payload: { directionId: number; directionName: string }): void
}>()

const steps: GuideStep[] = [
  {
    icon: '🧭',
    title: '选择你的技术方向',
    desc: '云枢智学覆盖 8 大 AI 技术方向。先选一个最感兴趣的方向，题目、路线与面试都会围绕它展开。'
  },
  {
    icon: '📚',
    title: '开始刷题练习',
    desc: '题库按「学科 → 阶段 → 题目」组织。你可以顺序练习，也可以随机抽题；简答题会由 AI 批改并给出关键点。',
    tip: '练习进度会自动保存在本地，下次进入可以继续上次的进度。',
    tipIcon: 'info'
  },
  {
    icon: '🎙️',
    title: '用 AI 面试检验成果',
    desc: '完成一轮练习后，发起一场 AI 模拟面试。AI 面试官会围绕你的方向实时追问，并生成包含能力分析、优缺点与提升建议的报告。',
    tip: '每天有 5 次免费 AI 面试机会，建议先复习错题再来检验。',
    tipIcon: 'sparkles'
  }
]

const step = ref(1)
const selectedId = ref(guideDirections[0].id)

const current = computed(() => steps[step.value - 1])
const selectedName = computed(
  () => guideDirections.find((item) => item.id === selectedId.value)?.name ?? guideDirections[0].name
)

function finish(): void {
  emit('finish', { directionId: selectedId.value, directionName: selectedName.value })
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') emit('skip')
}

onMounted(() => {
  document.body.style.overflow = 'hidden'
  document.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  document.body.style.overflow = ''
  document.removeEventListener('keydown', onKeydown)
})
</script>

<template>
  <Teleport to="body">
    <div class="guide-mask" role="dialog" aria-modal="true" aria-label="新手引导">
      <div class="guide-box">
        <button class="guide-skip" type="button" @click="emit('skip')">跳过引导</button>

        <div class="guide-steps">
          <i v-for="index in 3" :key="index" :class="{ on: index <= step }" />
        </div>

        <div class="guide-icon">{{ current.icon }}</div>
        <h3>{{ current.title }}</h3>
        <p>{{ current.desc }}</p>

        <div v-if="step === 1" class="direction-grid">
          <button
            v-for="direction in guideDirections"
            :key="direction.id"
            type="button"
            class="dir-option"
            :class="{ active: selectedId === direction.id }"
            @click="selectedId = direction.id"
          >
            <span class="di">{{ direction.icon }}</span>
            <span class="dn">{{ direction.name }}</span>
            <span class="dcheck"><AppIcon name="check" :size="9" /></span>
          </button>
        </div>

        <div v-else-if="current.tip" class="guide-tip">
          <AppIcon :name="current.tipIcon || 'info'" :size="16" />
          <span>{{ current.tip }}</span>
        </div>

        <div class="guide-foot">
          <span class="step-lbl">第 {{ step }} / 3 步</span>
          <div class="row gap-8">
            <button v-if="step > 1" class="btn btn-ghost btn-sm" type="button" @click="step -= 1">
              上一步
            </button>
            <button v-if="step < 3" class="btn btn-primary" type="button" @click="step += 1">
              下一步 <AppIcon name="arrowRight" :size="14" />
            </button>
            <button v-else class="btn btn-primary" type="button" @click="finish">
              开始学习 <AppIcon name="arrowRight" :size="14" />
            </button>
          </div>
        </div>
      </div>
    </div>
  </Teleport>
</template>
