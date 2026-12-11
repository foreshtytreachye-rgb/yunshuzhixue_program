<script setup lang="ts">
import { computed } from 'vue'
import AppIcon from '@/components/AppIcon.vue'
import { useSiteStore } from '@/store/site'

type AuthMode = 'login' | 'register' | 'forgot'

interface AuthContent {
  title: string
  desc: string
  features?: Array<{ icon: string; text: string }>
}

const props = defineProps<{ mode: AuthMode }>()
const site = useSiteStore()

const contents: Record<AuthMode, AuthContent> = {
  login: {
    title: '让每一次练习<br />都更接近 <span class="grad">Offer</span>',
    desc: '基于真实面试场景的 AI 模拟训练，帮助你系统刷题、精准补强、自信上场。',
    features: [
      { icon: 'book', text: '8 大技术方向、千道精选面试题' },
      { icon: 'sparkles', text: 'AI 面试官实时追问与多维评分' },
      { icon: 'chart', text: '能力雷达与个性化补强建议' }
    ]
  },
  register: {
    title: '开启你的<br /><span class="grad">AI 学习旅程</span>',
    desc: '创建账号，选择技术方向，从今天开始积累属于你的面试竞争力。'
  },
  forgot: {
    title: '找回账号<br /><span class="grad">继续学习</span>',
    desc: '通过手机验证码重置密码，你的学习进度与错题记录都会完整保留。'
  }
}

const content = computed(() => contents[props.mode])
</script>

<template>
  <div class="auth">
    <aside class="auth-side">
      <router-link class="brand" to="/">
        <img v-if="site.logo" :src="site.logo" alt="" class="brand-logo" />
        <span v-else class="brand-mark"><AppIcon name="layers" :size="21" /></span>
        <span class="brand-text">
          <span class="brand-name">{{ site.name }}</span>
          <span class="brand-sub">YUNSHU AI</span>
        </span>
      </router-link>

      <div class="auth-side-body">
        <h2 v-html="content.title" />
        <p>{{ content.desc }}</p>

        <div v-if="content.features" class="auth-features">
          <div v-for="feature in content.features" :key="feature.text" class="auth-feature">
            <span class="ic"><AppIcon :name="feature.icon" :size="17" /></span>
            {{ feature.text }}
          </div>
        </div>

        <div v-else-if="mode === 'register'" class="auth-steps">
          <div class="auth-step on">
            <span class="dot">1</span>
            <span class="txt"><b>创建账号</b><span>手机号验证并设置密码</span></span>
          </div>
          <div class="auth-step">
            <span class="dot">2</span>
            <span class="txt"><b>完善信息</b><span>设置昵称与选择技术方向</span></span>
          </div>
          <div class="auth-step">
            <span class="dot">3</span>
            <span class="txt"><b>开始训练</b><span>刷题、错题与 AI 模拟面试</span></span>
          </div>
        </div>
      </div>

      <div class="auth-side-foot">
        <router-link to="/"><AppIcon name="arrowLeft" :size="13" /> 返回学员前台</router-link>
      </div>
    </aside>

    <main class="auth-main">
      <div class="auth-card">
        <div class="auth-mobile-brand">
          <img v-if="site.logo" :src="site.logo" alt="" class="brand-logo" />
          <span v-else class="brand-mark"><AppIcon name="layers" :size="21" /></span>
          <span class="brand-text">
            <span class="brand-name">{{ site.name }}</span>
            <span class="brand-sub">YUNSHU AI</span>
          </span>
        </div>
        <slot />
      </div>
    </main>
  </div>
</template>
