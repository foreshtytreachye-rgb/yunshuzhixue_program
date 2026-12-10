<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, type FormInstance, type FormRules } from 'element-plus'
import { Lock, User } from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'

const router = useRouter()
const route = useRoute()
const user = useUserStore()

const isDev = import.meta.env.DEV
const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({ account: '', password: '' })

const rules: FormRules = {
  account: [{ required: true, message: '请输入用户名或手机号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit(): Promise<void> {
  if (!formRef.value) return
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    await user.login({ account: form.account.trim(), password: form.password })
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    await router.replace(redirect.startsWith('/') ? redirect : '/dashboard')
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-shell">
    <aside class="login-visual">
      <div class="login-brand">
        <span class="login-brand-mark">YS</span>
        <span class="login-brand-text">云枢智学<small>ADMIN CONSOLE</small></span>
      </div>

      <div class="login-visual-body">
        <p class="login-eyebrow">AI 赋能的智能面试训练平台</p>
        <h1>让内容运营<br /><span>更专注、更高效</span></h1>
        <p class="login-visual-desc">
          统一管理学科、课程、题库与学习路线，掌握学员学习数据与 AI 面试洞察。
        </p>
        <ul class="login-points">
          <li><i></i>内容生产与审核流转</li>
          <li><i></i>学员数据与面试报告</li>
          <li><i></i>RBAC 权限与操作审计</li>
        </ul>
      </div>

      <div class="login-visual-foot">云枢智学 · 管理后台</div>
      <span class="login-orb orb-a"></span>
      <span class="login-orb orb-b"></span>
      <span class="login-grid"></span>
    </aside>

    <main class="login-panel">
      <div class="login-card">
        <div class="login-mobile-brand">
          <span class="login-brand-mark">YS</span>
          <span>云枢智学 · 管理后台</span>
        </div>

        <h2>欢迎回来</h2>
        <p class="login-card-sub">登录管理后台，继续你的运营工作</p>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large" @submit.prevent>
          <el-form-item label="账号" prop="account">
            <el-input
              v-model="form.account"
              placeholder="用户名或手机号"
              :prefix-icon="User"
              autocomplete="username"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              show-password
              placeholder="请输入密码"
              :prefix-icon="Lock"
              autocomplete="current-password"
              @keyup.enter="submit"
            />
          </el-form-item>
          <el-button type="primary" class="login-submit" :loading="loading" @click="submit" icon="Right">
            登录
          </el-button>
        </el-form>

        <div v-if="isDev" class="login-hint">演示账号：admin / yszx@123456</div>
        <div class="login-foot">© 2026 云枢智学 · 仅限授权人员访问</div>
      </div>
    </main>
  </div>
</template>
