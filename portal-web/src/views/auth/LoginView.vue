<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AppIcon from '@/components/AppIcon.vue'
import AuthShell from '@/components/AuthShell.vue'
import { sendSmsCode } from '@/api/auth'
import { useCountdown } from '@/composables/useCountdown'
import { useUserStore } from '@/store/user'

type LoginTab = 'password' | 'sms'

const route = useRoute()
const router = useRouter()
const user = useUserStore()

const tab = ref<LoginTab>('password')
const remember = ref(true)
const submitting = ref(false)
const sendingCode = ref(false)
const showPassword = ref(false)
const { remaining, start: startCountdown } = useCountdown(60)

const form = reactive({
  account: '',
  password: '',
  mobile: '',
  code: ''
})

const errors = reactive<Record<string, string>>({})

function clearErrors(): void {
  for (const key of Object.keys(errors)) {
    delete errors[key]
  }
}

function switchTab(next: LoginTab): void {
  tab.value = next
  clearErrors()
}

function redirectAfterLogin(): void {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
  const target = redirect.startsWith('/') && !redirect.startsWith('/login') ? redirect : '/'
  void router.replace(target)
}

async function requestCode(): Promise<void> {
  clearErrors()
  const mobile = form.mobile.trim()
  if (!/^1\d{10}$/.test(mobile)) {
    errors.mobile = '请输入正确的 11 位手机号'
    return
  }
  sendingCode.value = true
  try {
    const result = await sendSmsCode({ mobile, type: 'login' })
    startCountdown()
    if (result.devCode) {
      ElMessage({
        type: 'success',
        message: `验证码已发送（开发态验证码：${result.devCode}）`,
        duration: 6000
      })
    } else {
      ElMessage.success('验证码已发送')
    }
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    sendingCode.value = false
  }
}

async function submit(): Promise<void> {
  clearErrors()
  if (tab.value === 'password') {
    if (!form.account.trim()) {
      errors.account = '请输入手机号或邮箱'
      return
    }
    if (!form.password) {
      errors.password = '请输入密码'
      return
    }
    submitting.value = true
    try {
      await user.loginWithPassword(
        { account: form.account.trim(), password: form.password },
        remember.value
      )
      ElMessage.success('登录成功')
      redirectAfterLogin()
    } catch {
      // 错误提示由请求拦截器统一处理
    } finally {
      submitting.value = false
    }
    return
  }

  const mobile = form.mobile.trim()
  if (!/^1\d{10}$/.test(mobile)) {
    errors.mobile = '请输入正确的 11 位手机号'
    return
  }
  if (!/^\d{6}$/.test(form.code.trim())) {
    errors.code = '请输入 6 位验证码'
    return
  }
  submitting.value = true
  try {
    await user.loginWithSms({ mobile, code: form.code.trim() }, remember.value)
    ElMessage.success('登录成功')
    redirectAfterLogin()
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    submitting.value = false
  }
}

function socialNotOpen(name: string): void {
  ElMessage.info(`${name}登录暂未开放`)
}

function notOpen(label: string): void {
  ElMessage.info(`${label}将在后续版本开放`)
}
</script>

<template>
  <AuthShell mode="login">
    <div class="auth-top">
      <h2>欢迎回来</h2>
      <p>还没有账号？<router-link to="/register">立即注册</router-link></p>
    </div>

    <div class="auth-tabs">
      <button type="button" :class="{ active: tab === 'password' }" @click="switchTab('password')">
        账号密码登录
      </button>
      <button type="button" :class="{ active: tab === 'sms' }" @click="switchTab('sms')">
        手机验证码登录
      </button>
    </div>

    <form @submit.prevent="submit">
      <template v-if="tab === 'password'">
        <div class="field">
          <label>手机号 / 邮箱 <span class="req">*</span></label>
          <div class="input-icon">
            <AppIcon name="user" :size="17" />
            <input
              v-model="form.account"
              class="input"
              :class="{ 'is-error': errors.account }"
              placeholder="请输入手机号或邮箱"
              autocomplete="username"
            />
          </div>
          <div v-if="errors.account" class="form-error">
            <AppIcon name="alert" :size="12" />{{ errors.account }}
          </div>
        </div>

        <div class="field">
          <label>密码 <span class="req">*</span></label>
          <div class="input-icon">
            <AppIcon name="lock" :size="17" />
            <input
              v-model="form.password"
              class="input"
              :class="{ 'is-error': errors.password }"
              :type="showPassword ? 'text' : 'password'"
              placeholder="请输入密码"
              autocomplete="current-password"
            />
            <button
              type="button"
              class="btn-icon input-action"
              :aria-label="showPassword ? '隐藏密码' : '显示密码'"
              @click="showPassword = !showPassword"
            >
              <AppIcon :name="showPassword ? 'eyeOff' : 'eye'" :size="16" />
            </button>
          </div>
          <div v-if="errors.password" class="form-error">
            <AppIcon name="alert" :size="12" />{{ errors.password }}
          </div>
        </div>
      </template>

      <template v-else>
        <div class="field">
          <label>手机号 <span class="req">*</span></label>
          <div class="input-icon">
            <AppIcon name="phone" :size="17" />
            <input
              v-model="form.mobile"
              class="input"
              :class="{ 'is-error': errors.mobile }"
              placeholder="请输入 11 位手机号"
              inputmode="numeric"
              maxlength="11"
              autocomplete="tel"
            />
          </div>
          <div v-if="errors.mobile" class="form-error">
            <AppIcon name="alert" :size="12" />{{ errors.mobile }}
          </div>
        </div>

        <div class="field">
          <label>验证码 <span class="req">*</span></label>
          <div class="code-row">
            <input
              v-model="form.code"
              class="input"
              :class="{ 'is-error': errors.code }"
              placeholder="请输入 6 位验证码"
              inputmode="numeric"
              maxlength="6"
              autocomplete="one-time-code"
            />
            <button
              type="button"
              class="code-btn"
              :disabled="remaining > 0 || sendingCode"
              @click="requestCode"
            >
              {{ remaining > 0 ? `${remaining}s 后重发` : '获取验证码' }}
            </button>
          </div>
          <div v-if="errors.code" class="form-error">
            <AppIcon name="alert" :size="12" />{{ errors.code }}
          </div>
        </div>
      </template>

      <div class="auth-row">
        <button type="button" class="check-line" @click="remember = !remember">
          <span class="checkbox" :class="{ checked: remember }"><AppIcon name="check" :size="11" /></span>
          记住我
        </button>
        <router-link class="auth-link" to="/forgot">忘记密码？</router-link>
      </div>

      <button class="btn btn-primary btn-lg btn-block" type="submit" :disabled="submitting">
        {{ submitting ? '登录中…' : '登 录' }}
      </button>
    </form>

    <div class="auth-divider">其他登录方式</div>
    <div class="socials">
      <button type="button" class="social-btn" @click="socialNotOpen('微信')">
        <span class="s-ic social-wx">微</span>微信
      </button>
      <button type="button" class="social-btn" @click="socialNotOpen('QQ')">
        <span class="s-ic social-qq">Q</span>QQ
      </button>
      <button type="button" class="social-btn" @click="socialNotOpen('GitHub')">
        <span class="s-ic social-gh">GH</span>GitHub
      </button>
    </div>

    <div class="auth-foot">
      登录即代表同意
      <button type="button" class="link-inline" @click="notOpen('用户协议')">《用户协议》</button>
      与
      <button type="button" class="link-inline" @click="notOpen('隐私政策')">《隐私政策》</button>
    </div>
  </AuthShell>
</template>
