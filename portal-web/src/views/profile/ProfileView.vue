<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import AppIcon from '@/components/AppIcon.vue'
import { updateProfile, uploadAvatar as uploadAvatarRequest } from '@/api/profile'
import { useSiteStore } from '@/store/site'
import { useUserStore } from '@/store/user'
import { cropSquareJpeg } from '@/utils/image'

const user = useUserStore()
const site = useSiteStore()

const loading = ref(false)
const loadFailed = ref(false)
const saving = ref(false)
const uploading = ref(false)
const avatarFailed = ref(false)
const avatarPreview = ref('')
const fileInput = ref<HTMLInputElement | null>(null)

const form = reactive({
  nickname: '',
  email: '',
  gender: 0
})
const errors = reactive<Record<string, string>>({})

const genderOptions = [
  { value: 1, label: '男' },
  { value: 2, label: '女' },
  { value: 0, label: '保密' }
]

const profile = computed(() => user.profile)
const avatarSource = computed(
  () => avatarPreview.value || profile.value?.avatar || site.defaultAvatar
)
const avatarChar = computed(() => (profile.value?.nickname || '学').trim().slice(0, 1) || '学')
const suggestion = computed(() => {
  const count = profile.value?.stats.wrongQuestionCount ?? 0
  return count > 0
    ? `你还有 ${count} 道错题待复习，建议先完成错题重做，再进行一次 AI 模拟面试检验效果。`
    : '当前没有待复习错题，保持每日练习节奏，继续巩固你的掌握度。'
})

watch(
  () => avatarSource.value,
  () => {
    avatarFailed.value = false
  }
)

function syncForm(): void {
  const current = profile.value
  if (!current) return
  form.nickname = current.nickname
  form.email = current.email || ''
  form.gender = current.gender
  avatarPreview.value = ''
}

async function load(): Promise<void> {
  loading.value = true
  loadFailed.value = false
  try {
    await user.loadProfile()
    syncForm()
  } catch {
    loadFailed.value = true
  } finally {
    loading.value = false
  }
}

function clearErrors(): void {
  for (const key of Object.keys(errors)) {
    delete errors[key]
  }
}

function validateForm(): boolean {
  clearErrors()
  let valid = true
  const nickname = form.nickname.trim()
  if (!nickname || nickname.length > 20) {
    errors.nickname = '用户名需为 1-20 个字符'
    valid = false
  }
  const email = form.email.trim()
  if (email && !/^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/.test(email)) {
    errors.email = '请输入正确的邮箱地址'
    valid = false
  }
  return valid
}

async function save(): Promise<void> {
  if (!validateForm()) return
  saving.value = true
  try {
    await updateProfile({
      nickname: form.nickname.trim(),
      email: form.email.trim(),
      gender: form.gender
    })
    await user.loadProfile()
    syncForm()
    ElMessage.success('个人信息已保存')
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    saving.value = false
  }
}

function resetForm(): void {
  syncForm()
  clearErrors()
  ElMessage.info('已恢复到上次保存的内容')
}

function pickAvatar(): void {
  fileInput.value?.click()
}

async function onAvatarChange(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (!/^image\/(jpeg|png)$/.test(file.type)) {
    ElMessage.error('仅支持 JPG / PNG 格式')
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.error('图片大小不能超过 5MB')
    return
  }

  uploading.value = true
  try {
    const blob = await cropSquareJpeg(file, 200)
    const cropped = new File([blob], 'avatar.jpg', { type: 'image/jpeg' })
    const { url } = await uploadAvatarRequest(cropped)
    await updateProfile({ avatar: url })
    await user.loadProfile()
    avatarPreview.value = url
    ElMessage.success('头像已更新')
  } catch (error) {
    if (error instanceof Error && (error.message === '图片读取失败' || error.message === '图片处理失败')) {
      ElMessage.error(error.message)
    }
    // 接口错误已由请求拦截器提示
  } finally {
    uploading.value = false
  }
}

onMounted(() => {
  void load()
})
</script>

<template>
  <div class="page-hero">
    <div class="container">
      <div class="eyebrow">个人中心</div>
      <h1>我的学习空间</h1>
      <p>维护个人资料，查看你的学习与面试数据。</p>
    </div>
  </div>

  <div class="page-body">
    <div class="container" v-loading="loading">
      <template v-if="profile">
        <div class="profile-hero">
          <div class="ph-inner">
            <div class="profile-avatar">
              <img
                v-if="avatarSource && !avatarFailed"
                :src="avatarSource"
                alt=""
                class="avatar"
                @error="avatarFailed = true"
              />
              <span v-else class="avatar">{{ avatarChar }}</span>
              <button type="button" class="edit-badge" aria-label="更换头像" @click="pickAvatar">
                <AppIcon name="edit" :size="13" />
              </button>
            </div>
            <div>
              <h2>{{ profile.nickname }}</h2>
              <div class="ph-meta">
                <span class="role-chip">学员</span>
                <span>{{ profile.mobile }}</span>
                <span>{{ profile.email || '未填写邮箱' }}</span>
              </div>
            </div>
            <div class="ph-stats">
              <div class="ph-stat"><b>{{ profile.stats.practiceCount }}</b><span>做题数</span></div>
              <div class="ph-stat"><b>{{ profile.stats.interviewCount }}</b><span>AI 面试</span></div>
              <div class="ph-stat"><b>{{ profile.stats.wrongQuestionCount }}</b><span>待复习错题</span></div>
            </div>
          </div>
        </div>

        <div class="profile-grid">
          <div class="card profile-card">
            <div class="card-title"><AppIcon name="user" :size="17" /> 基本信息</div>
            <div class="card-desc">这些信息会展示在你的学习空间中</div>

            <div class="avatar-upload">
              <img
                v-if="avatarSource && !avatarFailed"
                :src="avatarSource"
                alt=""
                class="avatar"
                @error="avatarFailed = true"
              />
              <span v-else class="avatar">{{ avatarChar }}</span>
              <div class="inf grow">
                <b>个人头像</b>
                <span>支持 JPG、PNG，上传后自动裁剪为 200×200</span>
              </div>
              <input
                ref="fileInput"
                type="file"
                accept="image/png,image/jpeg"
                hidden
                @change="onAvatarChange"
              />
              <button type="button" class="btn btn-ghost btn-sm" :disabled="uploading" @click="pickAvatar">
                <AppIcon name="upload" :size="14" /> {{ uploading ? '上传中…' : '上传头像' }}
              </button>
            </div>

            <form @submit.prevent="save">
              <div class="form-grid">
                <div class="field">
                  <label>用户名 <span class="req">*</span></label>
                  <input
                    v-model="form.nickname"
                    class="input"
                    :class="{ 'is-error': errors.nickname }"
                    maxlength="20"
                  />
                  <div v-if="errors.nickname" class="form-error">
                    <AppIcon name="alert" :size="12" />{{ errors.nickname }}
                  </div>
                </div>
                <div class="field">
                  <label>手机号</label>
                  <input class="input" :value="profile.mobile" readonly />
                  <div class="hint">手机号不可修改，如需更换请联系客服</div>
                </div>
                <div class="field">
                  <label>邮箱</label>
                  <input
                    v-model="form.email"
                    class="input"
                    :class="{ 'is-error': errors.email }"
                    type="email"
                    placeholder="选填"
                    maxlength="100"
                  />
                  <div v-if="errors.email" class="form-error">
                    <AppIcon name="alert" :size="12" />{{ errors.email }}
                  </div>
                </div>
                <div class="field">
                  <label>性别</label>
                  <div class="radio-group">
                    <label
                      v-for="option in genderOptions"
                      :key="option.value"
                      @click="form.gender = option.value"
                    >
                      <span class="radio" :class="{ checked: form.gender === option.value }" />
                      {{ option.label }}
                    </label>
                  </div>
                </div>
              </div>
              <div class="row profile-actions">
                <button type="button" class="btn btn-ghost" @click="resetForm">重置</button>
                <button type="submit" class="btn btn-primary" :disabled="saving">
                  {{ saving ? '保存中…' : '保存修改' }}
                </button>
              </div>
            </form>
          </div>

          <div class="profile-side">
            <div class="card profile-card">
              <div class="card-title"><AppIcon name="chart" :size="17" /> 学习数据</div>
              <div class="card-desc">数据每日 0 点更新</div>
              <div class="data-tile">
                <span class="k">已完成题目</span>
                <span class="v">{{ profile.stats.practiceCount }} <small>题</small></span>
              </div>
              <div class="data-tile">
                <span class="k">平均正确率</span>
                <span class="v" style="color: var(--success)">{{ profile.study.accuracyRate }}%</span>
              </div>
              <div class="data-tile">
                <span class="k">AI 面试次数</span>
                <span class="v">{{ profile.stats.interviewCount }} <small>次</small></span>
              </div>
              <div class="data-tile">
                <span class="k">累计学习</span>
                <span class="v" style="color: var(--accent)">
                  {{ profile.study.totalDays }} <small>天</small>
                </span>
              </div>
            </div>

            <div class="tip-card">
              <h5><AppIcon name="sparkles" :size="15" /> 学习建议</h5>
              <p>{{ suggestion }}</p>
              <router-link
                v-if="profile.stats.wrongQuestionCount > 0"
                class="btn btn-soft btn-sm"
                to="/mistakes"
              >
                去复习错题 <AppIcon name="arrowRight" :size="13" />
              </router-link>
            </div>
          </div>
        </div>
      </template>

      <el-empty v-else-if="loadFailed" description="个人资料加载失败">
        <el-button type="primary" @click="load">重新加载</el-button>
      </el-empty>
    </div>
  </div>
</template>

<style scoped>
.profile-actions {
  justify-content: flex-end;
  gap: 10px;
  margin-top: 4px;
}
</style>
