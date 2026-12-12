<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AppIcon from '@/components/AppIcon.vue'
import { useSiteStore } from '@/store/site'
import { useUserStore } from '@/store/user'

const site = useSiteStore()
const user = useUserStore()
const route = useRoute()
const router = useRouter()

const menuOpen = ref(false)
const menuRef = ref<HTMLElement | null>(null)
const logoFailed = ref(false)
const avatarFailed = ref(false)

watch(
  () => site.logo,
  () => {
    logoFailed.value = false
  }
)

const avatarSource = computed(() => (user.isLoggedIn ? user.avatarUrl || site.defaultAvatar : ''))

watch(
  () => avatarSource.value,
  () => {
    avatarFailed.value = false
  }
)

/** 刷题练习等沉浸式页面隐藏全站导航与页脚，由页面自带顶部栏。 */
const immersive = computed(() => Boolean(route.meta.immersive))

const activeMenu = computed(() => {
  const name = String(route.name ?? '')
  if (name === 'home') return 'home'
  if (name === 'routes') return 'routes'
  if (name === 'bank' || name === 'practice') return 'bank'
  if (name.startsWith('interview')) return 'interview'
  return ''
})

const showHomeCta = computed(() => route.name === 'home')
const displayName = computed(() => (user.isLoggedIn ? user.displayName : ''))
const avatarChar = computed(() => displayName.value.trim().slice(0, 1) || '学')
const studyDays = computed(() => user.studyDays)

function toggleMenu(): void {
  menuOpen.value = !menuOpen.value
}

function closeMenu(): void {
  menuOpen.value = false
}

function onDocumentClick(event: MouseEvent): void {
  if (menuRef.value && !menuRef.value.contains(event.target as Node)) closeMenu()
}

function onKeydown(event: KeyboardEvent): void {
  if (event.key === 'Escape') closeMenu()
}

function logout(): void {
  user.logout()
  closeMenu()
  void router.push('/')
}

function notOpen(label: string): void {
  ElMessage.info(`${label}暂未开放`)
}

onMounted(() => {
  document.addEventListener('click', onDocumentClick)
  document.addEventListener('keydown', onKeydown)
})

onBeforeUnmount(() => {
  document.removeEventListener('click', onDocumentClick)
  document.removeEventListener('keydown', onKeydown)
})
</script>

<template>
  <div class="portal-shell">
    <header v-if="!immersive" class="p-nav">
      <div class="container p-nav-inner">
        <router-link class="brand" to="/" aria-label="返回首页">
          <img
            v-if="site.logo && !logoFailed"
            :src="site.logo"
            alt=""
            class="brand-logo"
            @error="logoFailed = true"
          />
          <span v-else class="brand-mark"><AppIcon name="layers" :size="21" /></span>
          <span class="brand-text">
            <span class="brand-name">{{ site.name }}</span>
            <span class="brand-sub">YUNSHU AI</span>
          </span>
        </router-link>

        <nav class="p-links">
          <router-link class="p-link" :class="{ active: activeMenu === 'home' }" to="/">首页</router-link>
          <router-link class="p-link" :class="{ active: activeMenu === 'routes' }" to="/routes">学习路线</router-link>
          <router-link class="p-link" :class="{ active: activeMenu === 'bank' }" to="/bank">题库</router-link>
          <router-link class="p-link" :class="{ active: activeMenu === 'interview' }" to="/interview">
            AI 面试
          </router-link>
        </nav>

        <div class="p-nav-right">
          <router-link v-if="showHomeCta" class="btn btn-primary btn-sm nav-cta" to="/interview">
            <AppIcon name="sparkles" :size="14" /> 开始 AI 面试
          </router-link>

          <div v-if="user.isLoggedIn" ref="menuRef" class="user-menu" :class="{ open: menuOpen }">
            <button
              class="user-trigger"
              type="button"
              aria-haspopup="true"
              :aria-expanded="menuOpen"
              @click.stop="toggleMenu"
            >
              <img
                v-if="avatarSource && !avatarFailed"
                :src="avatarSource"
                alt=""
                class="avatar"
                @error="avatarFailed = true"
              />
              <span v-else class="avatar">{{ avatarChar }}</span>
              <span class="name">{{ displayName }}</span>
              <span class="caret"><AppIcon name="chevronDown" :size="14" /></span>
            </button>
            <div class="user-drop" role="menu">
              <div class="who">
                <b>{{ displayName }}</b>
                <span v-if="studyDays > 0">学员 · 累计学习 {{ studyDays }} 天</span>
                <span v-else>学员</span>
              </div>
              <router-link to="/profile" @click="closeMenu">
                <AppIcon name="user" :size="16" /> 个人中心
              </router-link>
              <router-link to="/mistakes" @click="closeMenu">
                <AppIcon name="book" :size="16" /> 我的错题
              </router-link>
              <router-link to="/interview/records" @click="closeMenu">
                <AppIcon name="mic" :size="16" /> 面试记录
              </router-link>
              <div class="sep" />
              <button class="danger" type="button" @click="logout">
                <AppIcon name="logout" :size="16" /> 退出登录
              </button>
            </div>
          </div>

          <template v-else>
            <router-link class="text-link" to="/login">登录</router-link>
            <router-link class="btn btn-primary btn-sm" to="/register">注册</router-link>
          </template>
        </div>
      </div>
    </header>

    <main class="p-main">
      <router-view />
    </main>

    <footer v-if="!immersive" class="p-footer">
      <div class="container">
        <div class="footer-grid">
          <div class="footer-brand">
            <router-link class="brand" to="/">
              <img
                v-if="site.logo && !logoFailed"
                :src="site.logo"
                alt=""
                class="brand-logo"
                @error="logoFailed = true"
              />
              <span v-else class="brand-mark"><AppIcon name="layers" :size="21" /></span>
              <span class="brand-text">
                <span class="brand-name">{{ site.name }}</span>
                <span class="brand-sub">YUNSHU AI</span>
              </span>
            </router-link>
            <p>AI 赋能的智能面试训练平台，从系统刷题到 AI 模拟面试，陪你走完每一步。</p>
          </div>
          <div class="footer-col">
            <h5>产品</h5>
            <router-link to="/routes">学习路线</router-link>
            <router-link to="/bank">题库</router-link>
            <router-link to="/interview">AI 面试</router-link>
          </div>
          <div class="footer-col">
            <h5>支持</h5>
            <button type="button" class="footer-link" @click="notOpen('帮助中心')">帮助中心</button>
            <button type="button" class="footer-link" @click="notOpen('意见反馈')">意见反馈</button>
            <button type="button" class="footer-link" @click="notOpen('联系我们')">联系我们</button>
          </div>
          <div class="footer-col">
            <h5>关于</h5>
            <button type="button" class="footer-link" @click="notOpen('关于我们')">关于我们</button>
            <button type="button" class="footer-link" @click="notOpen('用户协议')">用户协议</button>
            <button type="button" class="footer-link" @click="notOpen('隐私政策')">隐私政策</button>
          </div>
        </div>
        <div class="footer-bottom">
          <span>© 2026 {{ site.name }} · AI 赋能的智能面试训练平台</span>
          <a class="admin-entry" href="/admin/"><AppIcon name="shield" :size="13" /> 管理后台</a>
        </div>
      </div>
    </footer>
  </div>
</template>
