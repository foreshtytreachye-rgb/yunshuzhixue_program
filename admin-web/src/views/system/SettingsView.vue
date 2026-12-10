<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPage from '@/components/AdminPage.vue'
import {
  fetchSettings,
  resetSettings,
  updateSettings,
  uploadImage,
  type Settings
} from '@/api/system'
import { useSiteStore } from '@/store/site'

const siteStore = useSiteStore()

const loading = ref(false)
const saving = ref(false)
const resetting = ref(false)
const uploadingLogo = ref(false)
const uploadingAvatar = ref(false)
const logoInput = ref<HTMLInputElement>()
const avatarInput = ref<HTMLInputElement>()

const form = reactive<Settings>({
  siteName: '',
  siteDescription: null,
  logoUrl: null,
  defaultAvatar: null
})

async function load(): Promise<void> {
  loading.value = true
  try {
    apply(await fetchSettings())
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

function apply(settings: Settings): void {
  form.siteName = settings.siteName
  form.siteDescription = settings.siteDescription
  form.logoUrl = settings.logoUrl
  form.defaultAvatar = settings.defaultAvatar
  siteStore.apply(settings)
}

async function save(): Promise<void> {
  if (!form.siteName.trim()) {
    ElMessage.warning('请输入平台名称')
    return
  }
  saving.value = true
  try {
    const settings = await updateSettings({
      siteName: form.siteName.trim(),
      siteDescription: form.siteDescription?.trim() || null,
      logoUrl: form.logoUrl,
      defaultAvatar: form.defaultAvatar
    })
    apply(settings)
    ElMessage.success('设置已保存')
  } catch {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

async function reset(): Promise<void> {
  try {
    await ElMessageBox.confirm(
      '将恢复为默认设置（平台名称「云枢智学」，其余配置清空），确定继续吗？',
      '恢复默认设置',
      { type: 'warning', confirmButtonText: '恢复默认' }
    )
    resetting.value = true
    apply(await resetSettings())
    ElMessage.success('已恢复默认设置')
  } catch {
    // 取消或失败
  } finally {
    resetting.value = false
  }
}

function pickFile(kind: 'logo' | 'avatar'): void {
  if (kind === 'logo') {
    logoInput.value?.click()
  } else {
    avatarInput.value?.click()
  }
}

async function onFileChange(kind: 'logo' | 'avatar', event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  input.value = ''
  if (!file) return
  if (!['image/jpeg', 'image/png'].includes(file.type)) {
    ElMessage.warning('仅支持 JPG / PNG 图片')
    return
  }
  if (file.size > 5 * 1024 * 1024) {
    ElMessage.warning('图片大小不能超过 5MB')
    return
  }

  const flag = kind === 'logo' ? uploadingLogo : uploadingAvatar
  flag.value = true
  try {
    const result = await uploadImage(file)
    if (kind === 'logo') {
      form.logoUrl = result.url
    } else {
      form.defaultAvatar = result.url
    }
    ElMessage.success('图片上传成功，保存设置后生效')
  } catch {
    // 拦截器已提示
  } finally {
    flag.value = false
  }
}

onMounted(() => {
  void load()
})
</script>

<template>
  <AdminPage title="系统设置" description="配置平台基本信息，保存后对学员端品牌展示生效。">
    <el-card v-loading="loading" class="settings-card" shadow="never">
      <el-form label-width="110px" label-position="left">
        <el-form-item label="平台名称" required>
          <el-input v-model="form.siteName" placeholder="请输入平台名称" maxlength="50" show-word-limit />
        </el-form-item>
        <el-form-item label="平台描述">
          <el-input
            v-model="form.siteDescription"
            type="textarea"
            :rows="3"
            placeholder="请输入平台描述"
            maxlength="255"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="Logo">
          <div class="upload-row">
            <div class="upload-preview">
              <img v-if="form.logoUrl" :src="form.logoUrl" alt="Logo" />
              <span v-else>Logo</span>
            </div>
            <div class="upload-meta">
              <div class="upload-actions">
                <el-button :loading="uploadingLogo" @click="pickFile('logo')" icon="UploadFilled">上传图片</el-button>
                <el-button v-if="form.logoUrl" text type="danger" @click="form.logoUrl = null" icon="Delete">移除</el-button>
              </div>
              <span>建议 256 × 256，JPG / PNG，≤ 5MB</span>
            </div>
            <input ref="logoInput" type="file" accept="image/png,image/jpeg" hidden @change="onFileChange('logo', $event)" />
          </div>
        </el-form-item>
        <el-form-item label="默认头像">
          <div class="upload-row">
            <div class="upload-preview round">
              <img v-if="form.defaultAvatar" :src="form.defaultAvatar" alt="默认头像" />
              <span v-else>头像</span>
            </div>
            <div class="upload-meta">
              <div class="upload-actions">
                <el-button :loading="uploadingAvatar" @click="pickFile('avatar')" icon="UploadFilled">上传图片</el-button>
                <el-button v-if="form.defaultAvatar" text type="danger" @click="form.defaultAvatar = null" icon="Delete">移除</el-button>
              </div>
              <span>用户未设置头像时显示</span>
            </div>
            <input ref="avatarInput" type="file" accept="image/png,image/jpeg" hidden @change="onFileChange('avatar', $event)" />
          </div>
        </el-form-item>
      </el-form>
      <div class="settings-actions">
        <el-button v-permission="'system:setting'" :loading="resetting" @click="reset" icon="RefreshLeft">恢复默认</el-button>
        <el-button v-permission="'system:setting'" type="primary" :loading="saving" @click="save" icon="Check">保存设置</el-button>
      </div>
    </el-card>
  </AdminPage>
</template>

<style scoped>
.settings-card {
  max-width: 760px;
  border-radius: 12px;
}

.upload-row {
  display: flex;
  align-items: center;
  gap: 16px;
}

.upload-preview {
  display: flex;
  width: 84px;
  height: 84px;
  align-items: center;
  justify-content: center;
  border: 1px dashed #d7dbe5;
  border-radius: 12px;
  background: #fafbfd;
  color: var(--ys-text-3);
  font-size: 12px;
  overflow: hidden;
}

.upload-preview.round {
  border-radius: 50%;
}

.upload-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.upload-meta {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 8px;
  color: var(--ys-text-3);
  font-size: 12px;
}

.upload-actions {
  display: flex;
  gap: 6px;
}

.settings-actions {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  margin-top: 8px;
}
</style>
