<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { loginWithPassword } from '@/api/auth'
import { useUserStore } from '@/store/user'
import { useSiteStore } from '@/store/site'

const router = useRouter()
const route = useRoute()
const user = useUserStore()
const site = useSiteStore()
const loading = ref(false)
const remember = ref(true)
const form = reactive({ mobile: '', password: '' })

async function submit(): Promise<void> {
  if (!form.mobile.trim() || !form.password) {
    ElMessage.warning('请输入手机号/邮箱与密码')
    return
  }
  loading.value = true
  try {
    const tokens = await loginWithPassword({ mobile: form.mobile.trim(), password: form.password })
    user.setSession(tokens, remember.value)
    ElMessage.success('登录成功')
    await router.replace((route.query.redirect as string) || '/')
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    loading.value = false
  }
}

function forgot(): void {
  ElMessage.info('找回密码暂未开放')
}
</script>

<template>
  <div class="auth-page">
    <el-card class="auth-card" shadow="never">
      <div class="auth-brand">
        <img v-if="site.logo" :src="site.logo" alt="" class="brand-logo" />
        <span v-else class="brand-mark">YS</span>
        <span>{{ site.name }}</span>
      </div>
      <h2>登录</h2>
      <p class="auth-sub">登录后继续你的训练</p>
      <el-form :model="form" label-position="top">
        <el-form-item label="手机号 / 邮箱">
          <el-input v-model="form.mobile" placeholder="请输入手机号或邮箱" autocomplete="username" @keyup.enter="submit" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password placeholder="请输入密码" autocomplete="current-password" @keyup.enter="submit" />
        </el-form-item>
        <div class="auth-row">
          <el-checkbox v-model="remember">记住我</el-checkbox>
          <el-button text type="primary" @click="forgot">忘记密码？</el-button>
        </div>
        <el-button type="primary" :loading="loading" class="auth-submit" @click="submit">登录</el-button>
      </el-form>
      <div class="auth-foot">
        还没有账号？<router-link to="/register">立即注册</router-link>
      </div>
    </el-card>
  </div>
</template>
