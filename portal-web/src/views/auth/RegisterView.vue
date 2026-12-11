<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import AppIcon from '@/components/AppIcon.vue'
import AuthShell from '@/components/AuthShell.vue'
import { sendSmsCode } from '@/api/auth'
import { useCountdown } from '@/composables/useCountdown'
import { useUserStore } from '@/store/user'

const router = useRouter()
const user = useUserStore()

const submitting = ref(false)
const sendingCode = ref(false)
const agree = ref(false)
const showPassword = ref(false)
const showConfirm = ref(false)
const { remaining, start: startCountdown } = useCountdown(60)

const form = reactive({
  mobile: '',
  code: '',
  password: '',
  confirm: ''
})

const errors = reactive<Record<string, string>>({})

const strengthLevel = computed(() => {
  const value = form.password
  if (!value) return 0
  let score = 0
  if (value.length >= 6) score += 1
  if (/[a-z]/.test(value) && /[A-Z]/.test(value)) score += 1
  if (/\d/.test(value)) score += 1
  if (/[^A-Za-z0-9]/.test(value)) score += 1
  return score <= 1 ? 1 : score <= 3 ? 2 : 3
})

const strengthText = computed(() => ['', '弱', '中', '强'][strengthLevel.value])
const strengthClass = computed(() => ['', 'weak', 'mid', 'strong'][strengthLevel.value])

function clearErrors(): void {
  for (const key of Object.keys(errors)) {
    delete errors[key]
  }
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
    const result = await sendSmsCode({ mobile, type: 'register' })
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

function validate(): boolean {
  clearErrors()
  let valid = true
  const mobile = form.mobile.trim()
  if (!/^1\d{10}$/.test(mobile)) {
    errors.mobile = '请输入正确的 11 位手机号'
    valid = false
  }
  if (!/^\d{6}$/.test(form.code.trim())) {
    errors.code = '请输入 6 位验证码'
    valid = false
  }
  if (form.password.length < 6 || form.password.length > 20) {
    errors.password = '密码长度需为 6-20 位'
    valid = false
  }
  if (form.confirm !== form.password) {
    errors.confirm = '两次输入的密码不一致'
    valid = false
  }
  if (!agree.value) {
    ElMessage.warning('请先阅读并同意《用户协议》和《隐私政策》')
    valid = false
  }
  return valid
}

async function submit(): Promise<void> {
  if (!validate()) return
  submitting.value = true
  try {
    await user.register({
      mobile: form.mobile.trim(),
      code: form.code.trim(),
      password: form.password
    })
    ElMessage.success('注册成功，已为你登录')
    await router.replace('/')
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    submitting.value = false
  }
}

function notOpen(label: string): void {
  ElMessage.info(`${label}将在后续版本开放`)
}
</script>

<template>
  <AuthShell mode="register">
    <div class="auth-top">
      <h2>创建你的账号</h2>
      <p>已有账号？<router-link to="/login">直接登录</router-link></p>
    </div>

    <form @submit.prevent="submit">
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

      <div class="field">
        <label>设置密码 <span class="req">*</span></label>
        <div class="input-icon">
          <AppIcon name="lock" :size="17" />
          <input
            v-model="form.password"
            class="input"
            :class="{ 'is-error': errors.password }"
            :type="showPassword ? 'text' : 'password'"
            placeholder="6-20 位，建议包含字母、数字与符号"
            maxlength="20"
            autocomplete="new-password"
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
        <div class="pwd-strength">
          <i v-for="index in 3" :key="index" :class="index <= strengthLevel ? `on ${strengthClass}` : ''" />
          <span class="lbl">{{ strengthText }}</span>
        </div>
        <div v-if="errors.password" class="form-error">
          <AppIcon name="alert" :size="12" />{{ errors.password }}
        </div>
      </div>

      <div class="field">
        <label>确认密码 <span class="req">*</span></label>
        <div class="input-icon">
          <AppIcon name="lock" :size="17" />
          <input
            v-model="form.confirm"
            class="input"
            :class="{ 'is-error': errors.confirm }"
            :type="showConfirm ? 'text' : 'password'"
            placeholder="请再次输入密码"
            maxlength="20"
            autocomplete="new-password"
          />
          <button
            type="button"
            class="btn-icon input-action"
            :aria-label="showConfirm ? '隐藏密码' : '显示密码'"
            @click="showConfirm = !showConfirm"
          >
            <AppIcon :name="showConfirm ? 'eyeOff' : 'eye'" :size="16" />
          </button>
        </div>
        <div v-if="errors.confirm" class="form-error">
          <AppIcon name="alert" :size="12" />{{ errors.confirm }}
        </div>
      </div>

      <div class="agree-row">
        <button type="button" class="check-line" @click="agree = !agree">
          <span class="checkbox" :class="{ checked: agree }"><AppIcon name="check" :size="11" /></span>
        </button>
        <span>
          我已阅读并同意
          <button type="button" class="link-inline" @click="notOpen('用户协议')">《用户协议》</button>
          和
          <button type="button" class="link-inline" @click="notOpen('隐私政策')">《隐私政策》</button>
        </span>
      </div>

      <button class="btn btn-primary btn-lg btn-block" type="submit" :disabled="submitting">
        {{ submitting ? '创建中…' : '创建账号' }}
      </button>
    </form>

    <div class="auth-foot">注册成功后，我们会引导你完善资料并选择技术方向</div>
  </AuthShell>
</template>
