<script setup lang="ts">
import { useRouter } from 'vue-router'
import { useSiteStore } from '@/store/site'
import { useUserStore } from '@/store/user'

const site = useSiteStore()
const user = useUserStore()
const router = useRouter()

function logout(): void {
  user.logout()
  void router.push('/')
}
</script>

<template>
  <div class="portal-shell">
    <header class="p-nav">
      <div class="container p-nav-inner">
        <router-link class="brand" to="/">
          <img v-if="site.logo" :src="site.logo" alt="" class="brand-logo" />
          <span v-else class="brand-mark">YS</span>
          <span class="brand-name">{{ site.name }}</span>
        </router-link>
        <nav class="p-links">
          <router-link to="/">首页</router-link>
          <router-link to="/routes">学习路线</router-link>
          <router-link to="/bank">题库</router-link>
          <router-link to="/interview">AI 面试</router-link>
        </nav>
        <div class="p-nav-right">
          <template v-if="user.isLoggedIn">
            <router-link to="/profile" class="text-link">个人中心</router-link>
            <el-button size="small" text @click="logout">退出登录</el-button>
          </template>
          <template v-else>
            <router-link to="/login" class="text-link">登录</router-link>
            <el-button type="primary" size="small" @click="router.push('/register')">注册</el-button>
          </template>
        </div>
      </div>
    </header>

    <main class="p-main">
      <router-view />
    </main>

    <footer class="p-footer">
      <div class="container">
        <span>© 2026 {{ site.name }} · AI 赋能的智能面试训练平台</span>
        <a href="/admin/" class="admin-entry">管理后台</a>
      </div>
    </footer>
  </div>
</template>
