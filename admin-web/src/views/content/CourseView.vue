<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import {
  ElMessage,
  ElMessageBox,
  type FormInstance,
  type FormRules,
  type UploadFile,
  type UploadInstance
} from 'element-plus'
import AdminPage from '@/components/AdminPage.vue'
import StatCards from '@/components/StatCards.vue'
import FilterBar from '@/components/FilterBar.vue'
import TablePanel from '@/components/TablePanel.vue'
import { ApiError } from '@/api/request'
import type { FileErrorItem } from '@/types/api'
import {
  confirmCourseImport,
  createCourse,
  deleteCourse,
  downloadCourseTemplate,
  fetchCourseStats,
  fetchCourses,
  previewCourseImport,
  updateCourse,
  type CourseImportPreview,
  type CourseItem,
  type CoursePayload,
  type CourseStats
} from '@/api/course'

const OTHER_SUBJECT_ID = 0

const loading = ref(false)
const rows = ref<CourseItem[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)

const stats = ref<CourseStats>({ courseCount: 0, totalMinutes: 0, subjectCount: 0, subjects: [] })

const filters = reactive<{
  keyword: string
  subjectId: number | ''
  source: number | ''
}>({ keyword: '', subjectId: '', source: '' })

const statItems = computed(() => [
  { label: '课程总数', value: `${stats.value.courseCount} 门`, hint: '含导入与手工新增', tone: 'primary' as const },
  { label: '总时长（小时）', value: (stats.value.totalMinutes / 60).toFixed(1), hint: '按分钟汇总换算', tone: 'success' as const },
  { label: '关联学科数', value: `${stats.value.subjectCount} 个`, hint: '「其他学科」不计入', tone: 'warning' as const }
])

const subjectOptions = computed(() => [
  ...stats.value.subjects.map((item) => ({ id: item.id, name: item.name })),
  { id: OTHER_SUBJECT_ID, name: '其他学科' }
])

async function loadStats(): Promise<void> {
  try {
    stats.value = await fetchCourseStats()
  } catch {
    // 拦截器已提示
  }
}

async function loadList(): Promise<void> {
  loading.value = true
  try {
    const data = await fetchCourses({
      keyword: filters.keyword.trim() || undefined,
      subjectId: filters.subjectId === '' ? undefined : filters.subjectId,
      source: filters.source === '' ? undefined : filters.source,
      page: page.value,
      pageSize: pageSize.value
    })
    rows.value = data.list
    total.value = data.total
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

function search(): void {
  page.value = 1
  void loadList()
}

function resetFilters(): void {
  filters.keyword = ''
  filters.subjectId = ''
  filters.source = ''
  search()
}

function changePage(value: number): void {
  page.value = value
}

function changePageSize(value: number): void {
  pageSize.value = value
}

function formatDuration(minutes: number): string {
  if (!minutes) return '—'
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  if (hours === 0) return `${rest} 分钟`
  return rest === 0 ? `${hours} 小时` : `${hours} 小时 ${rest} 分`
}

/* 封面：B 站图床按 Referer 防盗链（本地 Referer 返回 403），改用无 Referer 加载；http 升级 https 避免混合内容 */
const failedCovers = reactive(new Set<number>())

function markCoverFailed(id: number): void {
  failedCovers.add(id)
}

function coverSrc(url: string): string {
  return url.replace(/^http:\/\/([a-z0-9.-]*hdslb\.com)/i, 'https://$1')
}

function formatDate(value: string): string {
  return value ? value.slice(0, 10) : '—'
}

function subjectName(id: number): string {
  return subjectOptions.value.find((item) => item.id === id)?.name ?? `学科#${id}`
}

/** 课程外链：优先用课程链接，缺失时按 BV 号生成 B 站地址。 */
function courseUrl(course: { link: string | null; bvid: string | null }): string {
  if (course.link) return course.link
  return course.bvid ? `https://www.bilibili.com/video/${course.bvid}` : ''
}

/* ---------------- 新增 / 编辑 ---------------- */

const formVisible = ref(false)
const formMode = ref<'create' | 'edit'>('create')
const editingId = ref<number | null>(null)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  name: '',
  bvid: '',
  source: 1,
  hours: 0,
  minutes: 0,
  coverUrl: '',
  link: '',
  subjectIds: [] as number[]
})

const formRules: FormRules = {
  name: [
    { required: true, message: '请输入课程名称', trigger: 'blur' },
    { max: 100, message: '课程名称不能超过 100 个字符', trigger: 'blur' }
  ],
  duration: [
    {
      validator: (_rule, _value, callback) => {
        if (form.hours * 60 + form.minutes > 0) callback()
        else callback(new Error('请输入课程时长'))
      },
      trigger: 'change'
    }
  ],
  subjectIds: [
    { type: 'array', required: true, min: 1, message: '请至少选择一个所属学科', trigger: 'change' }
  ]
}

function openCreate(): void {
  formMode.value = 'create'
  editingId.value = null
  form.name = ''
  form.bvid = ''
  form.source = 1
  form.hours = 0
  form.minutes = 0
  form.coverUrl = ''
  form.link = ''
  form.subjectIds = []
  formVisible.value = true
  void nextTick(() => formRef.value?.clearValidate())
}

function openEdit(row: CourseItem): void {
  formMode.value = 'edit'
  editingId.value = row.id
  form.name = row.name
  form.bvid = row.bvid ?? ''
  form.source = row.source
  form.hours = Math.floor(row.durationMinutes / 60)
  form.minutes = row.durationMinutes % 60
  form.coverUrl = row.coverUrl ?? ''
  form.link = row.link ?? ''
  form.subjectIds = row.subjects.length ? row.subjects.map((item) => item.id) : [OTHER_SUBJECT_ID]
  formVisible.value = true
  void nextTick(() => formRef.value?.clearValidate())
}

/** 「其他学科」不可与其他学科同时选中：后选中的优先。 */
function normalizeSubjectSelection(): void {
  const ids = form.subjectIds
  if (!ids.includes(OTHER_SUBJECT_ID) || ids.length === 1) return
  if (ids[ids.length - 1] === OTHER_SUBJECT_ID) {
    form.subjectIds = [OTHER_SUBJECT_ID]
  } else {
    form.subjectIds = ids.filter((id) => id !== OTHER_SUBJECT_ID)
  }
}

async function saveCourse(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const payload: CoursePayload = {
    name: form.name.trim(),
    bvid: form.bvid.trim() || null,
    source: form.source,
    durationMinutes: form.hours * 60 + form.minutes,
    coverUrl: form.coverUrl.trim() || null,
    link: form.link.trim() || null,
    subjectIds: [...form.subjectIds]
  }
  saving.value = true
  try {
    if (formMode.value === 'create') {
      await createCourse(payload)
      ElMessage.success('课程已创建')
    } else if (editingId.value != null) {
      await updateCourse(editingId.value, payload)
      ElMessage.success('课程已更新')
    }
    formVisible.value = false
    await Promise.all([loadList(), loadStats()])
  } catch {
    // 拦截器已提示（BV 号冲突等）
  } finally {
    saving.value = false
  }
}

async function removeCourse(row: CourseItem): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `课程「${row.name}」将从课程库中移除。`,
      '删除课程',
      { type: 'warning', confirmButtonText: '删除课程', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await deleteCourse(row.id)
    ElMessage.success('课程已删除')
    if (rows.value.length === 1 && page.value > 1) page.value -= 1
    await Promise.all([loadList(), loadStats()])
  } catch {
    // 拦截器已提示（被学习路线引用时不可删除）
  }
}

/* ---------------- 批量导入 ---------------- */

const importVisible = ref(false)
const importStep = ref<'upload' | 'preview'>('upload')
const previewing = ref(false)
const importing = ref(false)
const importFile = ref<File | null>(null)
const importFileName = ref('')
const importErrors = ref<FileErrorItem[]>([])
const preview = ref<CourseImportPreview | null>(null)
const uploadRef = ref<UploadInstance>()

const MAX_IMPORT_SIZE = 5 * 1024 * 1024

function openImport(): void {
  resetImport()
  importVisible.value = true
}

function resetImport(): void {
  importStep.value = 'upload'
  importFile.value = null
  importFileName.value = ''
  importErrors.value = []
  preview.value = null
  previewing.value = false
  importing.value = false
  uploadRef.value?.clearFiles()
}

function onFileChange(file: UploadFile): void {
  const raw = file.raw
  if (!raw) return
  const lower = raw.name.toLowerCase()
  if (!lower.endsWith('.xlsx') && !lower.endsWith('.xls')) {
    ElMessage.error('仅支持 .xlsx / .xls 格式的 Excel 文件')
    uploadRef.value?.clearFiles()
    return
  }
  if (raw.size > MAX_IMPORT_SIZE) {
    ElMessage.error('文件大小不能超过 5MB')
    uploadRef.value?.clearFiles()
    return
  }
  importFile.value = raw
  importFileName.value = raw.name
  importErrors.value = []
}

function onFileRemove(): void {
  importFile.value = null
  importFileName.value = ''
}

function onFileExceed(): void {
  ElMessage.warning('一次只能上传一个文件，请先移除已选文件')
}

async function parseImportFile(): Promise<void> {
  if (!importFile.value) {
    ElMessage.warning('请先选择要导入的 Excel 文件')
    return
  }
  previewing.value = true
  importErrors.value = []
  try {
    preview.value = await previewCourseImport(importFile.value)
    importStep.value = 'preview'
  } catch (error) {
    if (error instanceof ApiError && error.fileErrors.length) {
      importErrors.value = error.fileErrors
    }
  } finally {
    previewing.value = false
  }
}

function backToUpload(): void {
  importStep.value = 'upload'
  preview.value = null
  importErrors.value = []
  uploadRef.value?.clearFiles()
  importFile.value = null
}

async function confirmImport(): Promise<void> {
  if (!preview.value) return
  importing.value = true
  try {
    const result = await confirmCourseImport(preview.value.previewToken)
    ElMessage.success(`导入完成：新增 ${result.createCount} 门，更新 ${result.updateCount} 门`)
    importVisible.value = false
    page.value = 1
    await Promise.all([loadList(), loadStats()])
  } catch (error) {
    if (error instanceof ApiError && error.code === 10003) {
      backToUpload()
    }
  } finally {
    importing.value = false
  }
}

async function downloadTemplate(): Promise<void> {
  try {
    await downloadCourseTemplate()
    ElMessage.success('导入模板已下载')
  } catch {
    ElMessage.error('模板下载失败，请稍后重试')
  }
}

const statusMeta: Record<string, { label: string; type: 'success' | 'primary' | 'warning' }> = {
  NEW: { label: '新增', type: 'success' },
  UPDATE: { label: '覆盖更新', type: 'primary' },
  WARNING: { label: '警告', type: 'warning' }
}

onMounted(() => {
  void loadStats()
  void loadList()
})
</script>

<template>
  <AdminPage title="B站课程库" description="维护 B 站课程资源，支持多学科关联与 Excel 批量导入。">
    <template #actions>
      <el-button v-permission="'course:add'" icon="Download" @click="downloadTemplate">下载模板</el-button>
      <el-button v-permission="'course:add'" icon="Upload" @click="openImport">批量导入</el-button>
      <el-button v-permission="'course:add'" type="primary" icon="Plus" @click="openCreate">新增课程</el-button>
    </template>

    <StatCards :items="statItems" />

    <FilterBar>
      <el-input
        v-model="filters.keyword"
        placeholder="搜索课程标题 / BV 号"
        clearable
        style="width: 240px"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select v-model="filters.subjectId" placeholder="全部学科" style="width: 200px" @change="search">
        <el-option label="全部学科" value="" />
        <el-option v-for="subject in stats.subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
        <el-option label="其他学科" :value="OTHER_SUBJECT_ID" />
      </el-select>
      <el-select v-model="filters.source" placeholder="全部来源" style="width: 130px" @change="search">
        <el-option label="全部来源" value="" />
        <el-option label="B站" :value="1" />
        <el-option label="其他" :value="2" />
      </el-select>
      <template #actions>
        <el-button type="primary" icon="Search" @click="search">查询</el-button>
        <el-button icon="RefreshRight" @click="resetFilters">重置</el-button>
      </template>
    </FilterBar>

    <TablePanel
      title="课程列表"
      description="导入批次按 Excel 行序展示"
      :total="total"
      :page="page"
      :page-size="pageSize"
      @update:page="changePage"
      @update:page-size="changePageSize"
      @change="loadList"
    >
      <el-table v-loading="loading" :data="rows" empty-text="暂无匹配的课程，试试调整筛选条件">
        <el-table-column label="序号" width="64">
          <template #default="{ $index }">{{ (page - 1) * pageSize + $index + 1 }}</template>
        </el-table-column>
        <el-table-column label="封面" width="80">
          <template #default="{ row }">
            <img
              v-if="row.coverUrl && !failedCovers.has(row.id)"
              :src="coverSrc(row.coverUrl)"
              class="course-cover"
              referrerpolicy="no-referrer"
              loading="lazy"
              alt=""
              @error="markCoverFailed(row.id)"
            />
            <span v-else class="cover-fallback">🎬</span>
          </template>
        </el-table-column>
        <el-table-column label="课程名称" min-width="240">
          <template #default="{ row }">
            <a
              v-if="courseUrl(row as CourseItem)"
              class="course-name course-link"
              :href="courseUrl(row as CourseItem)"
              target="_blank"
              rel="noopener noreferrer"
              :title="`打开课程：${row.name}`"
            >{{ row.name }}</a>
            <div v-else class="course-name" :title="row.name">{{ row.name }}</div>
            <div class="course-meta">
              来自 {{ row.source === 1 ? 'B 站' : '外部课程' }} · 创建于 {{ formatDate(row.createdAt) }}
            </div>
          </template>
        </el-table-column>
        <el-table-column label="BV号" width="150">
          <template #default="{ row }">
            <span class="mono">{{ row.bvid || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="时长" width="130">
          <template #default="{ row }">{{ formatDuration(row.durationMinutes) }}</template>
        </el-table-column>
        <el-table-column label="学科" min-width="200">
          <template #default="{ row }">
            <div class="subject-tags">
              <el-tag
                v-for="subject in row.subjects"
                :key="subject.id"
                :type="subject.primary ? 'primary' : 'info'"
                effect="light"
                size="small"
              >
                {{ subject.name }}
              </el-tag>
              <span v-if="!row.subjects.length" class="text-muted">其他学科</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="来源" width="90">
          <template #default="{ row }">
            <el-tag :type="row.source === 1 ? 'info' : 'warning'" effect="plain" size="small">
              {{ row.source === 1 ? 'B站' : '其他' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right">
          <template #default="{ row }">
            <el-button v-permission="'course:edit'" link type="primary" icon="Edit" @click="openEdit(row as CourseItem)">
              编辑
            </el-button>
            <el-button v-permission="'course:delete'" link type="danger" icon="Delete" @click="removeCourse(row as CourseItem)">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </TablePanel>

    <!-- 新增 / 编辑课程 -->
    <el-dialog
      v-model="formVisible"
      :title="formMode === 'create' ? '新增课程' : '编辑课程'"
      width="720px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="96px">
        <el-form-item label="课程名称" prop="name">
          <el-input v-model="form.name" maxlength="100" show-word-limit placeholder="请输入课程名称" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="BV 号">
              <el-input v-model="form.bvid" maxlength="20" placeholder="选填，如 BV1xx411c7mD" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="课程来源">
              <el-select v-model="form.source" style="width: 100%">
                <el-option label="B站" :value="1" />
                <el-option label="其他" :value="2" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="课程时长" prop="duration">
          <div class="duration-input">
            <el-input-number v-model="form.hours" :min="0" :max="99" controls-position="right" />
            <span class="text-muted">小时</span>
            <el-input-number v-model="form.minutes" :min="0" :max="59" controls-position="right" />
            <span class="text-muted">分钟</span>
          </div>
        </el-form-item>
        <el-form-item label="封面 URL">
          <el-input v-model="form.coverUrl" maxlength="500" placeholder="选填，留空使用默认封面" />
        </el-form-item>
        <el-form-item label="所属学科" prop="subjectIds">
          <el-select
            v-model="form.subjectIds"
            multiple
            filterable
            placeholder="请选择所属学科（可多选）"
            style="width: 100%"
            @change="normalizeSubjectSelection"
          >
            <el-option v-for="subject in subjectOptions" :key="subject.id" :label="subject.name" :value="subject.id" />
          </el-select>
          <div v-if="form.subjectIds.length" class="subject-order">
            <el-tag
              v-for="(id, index) in form.subjectIds"
              :key="id"
              :type="index === 0 ? 'primary' : 'info'"
              size="small"
              effect="light"
            >
              {{ index === 0 ? '主' : index + 1 }} · {{ subjectName(id) }}
            </el-tag>
          </div>
          <div class="field-hint">可同时关联多个学科，第一个选中的学科为主学科；「其他学科」不能与其他学科同时选择。</div>
        </el-form-item>
        <el-form-item label="课程链接">
          <el-input v-model="form.link" maxlength="500" placeholder="选填，留空则按 BV 号生成 B 站链接" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveCourse">
          {{ formMode === 'create' ? '创建课程' : '保存修改' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 批量导入 -->
    <el-dialog
      v-model="importVisible"
      title="批量导入课程"
      width="780px"
      destroy-on-close
      @closed="resetImport"
    >
      <template v-if="importStep === 'upload'">
        <div class="template-row">
          <span>首次导入？先下载标准模板填写</span>
          <el-button link type="primary" icon="Download" @click="downloadTemplate">下载导入模板</el-button>
        </div>
        <el-upload
          ref="uploadRef"
          drag
          :auto-upload="false"
          :limit="1"
          accept=".xlsx,.xls"
          :on-change="onFileChange"
          :on-remove="onFileRemove"
          :on-exceed="onFileExceed"
        >
          <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
          <div class="el-upload__text">点击选择文件，或将 Excel 拖拽到此处</div>
          <template #tip>
            <div class="el-upload__tip">支持 .xlsx / .xls，单文件 ≤ 5MB，单次 ≤ 2000 行</div>
          </template>
        </el-upload>
        <div class="import-note">
          表头按列名识别，列顺序可变。必需列：课程名称、时长（分钟）；可选列：所属学科、来源、BV号、封面、播放链接。
          「所属学科」一格可写多个学科（中英文逗号分隔），第一个作为主学科。任一行无效时整份文件将被拒绝。
        </div>
        <div v-if="importErrors.length" class="import-errors">
          <el-alert type="error" :closable="false" show-icon title="文件校验未通过，未写入任何数据" />
          <el-table :data="importErrors" size="small" max-height="180">
            <el-table-column prop="row" label="行号" width="70" />
            <el-table-column prop="field" label="列" width="120" />
            <el-table-column prop="reason" label="原因" />
          </el-table>
        </div>
        <div class="dialog-footer">
          <el-button @click="importVisible = false">取消</el-button>
          <el-button type="primary" :loading="previewing" @click="parseImportFile">解析并预览</el-button>
        </div>
      </template>

      <template v-else-if="preview">
        <div class="preview-head">
          <el-icon color="#22c55e"><CircleCheck /></el-icon>
          <b>{{ preview.fileName }}</b>
          <el-tag type="success" size="small">解析成功</el-tag>
        </div>
        <div class="import-stats">
          <div class="import-stat"><b class="success">{{ preview.createCount }}</b><span>新增</span></div>
          <div class="import-stat"><b class="primary">{{ preview.updateCount }}</b><span>覆盖更新</span></div>
          <div class="import-stat"><b class="warning">{{ preview.warningCount }}</b><span>警告</span></div>
          <div class="import-stat"><b>{{ preview.totalCount }}</b><span>数据行</span></div>
        </div>
        <el-alert
          v-if="preview.referencedCourseCount > 0"
          type="info"
          :closable="false"
          show-icon
          :title="`其中 ${preview.referencedCourseCount} 门课程已被 ${preview.referencedRouteCount} 条学习路线引用，导入后将按 Excel 内容覆盖更新，关联学科整体替换。`"
          class="preview-alert"
        />
        <div v-if="preview.warnings.length" class="import-warnings">
          <el-alert
            type="warning"
            :closable="false"
            show-icon
            :title="`共 ${preview.warningCount} 行带警告（警告行仍会照常入库）`"
          />
          <el-table :data="preview.warnings" size="small" max-height="140">
            <el-table-column prop="row" label="行号" width="70" />
            <el-table-column prop="reason" label="原因" />
          </el-table>
        </div>
        <el-table :data="preview.rows" size="small" max-height="300" class="preview-table">
          <el-table-column prop="row" label="行号" width="64" />
          <el-table-column prop="name" label="课程名称" min-width="200" show-overflow-tooltip />
          <el-table-column label="时长" width="110">
            <template #default="{ row }">{{ formatDuration(row.durationMinutes) }}</template>
          </el-table-column>
          <el-table-column label="所属学科" min-width="180">
            <template #default="{ row }">
              <el-tag v-for="name in row.subjectNames" :key="name" size="small" effect="plain" class="subject-tag">
                {{ name }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="结果" width="100">
            <template #default="{ row }">
              <el-tag :type="statusMeta[row.status].type" size="small">{{ statusMeta[row.status].label }}</el-tag>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="preview.rows.length < preview.totalCount" class="preview-limit">
          仅展示前 {{ preview.rows.length }} 行，确认后将导入全部 {{ preview.totalCount }} 行。
        </div>
        <div class="import-note">
          校验口径：任一行无效即整份拒绝导入，不写入任何数据。确认后列表按 Excel 行序排列。
        </div>
        <div class="dialog-footer">
          <el-button @click="backToUpload">重新上传</el-button>
          <el-button type="primary" :loading="importing" @click="confirmImport">
            确认导入 {{ preview.totalCount }} 门课程
          </el-button>
        </div>
      </template>
    </el-dialog>
  </AdminPage>
</template>

<style scoped>
.course-cover {
  display: inline-block;
  width: 56px;
  height: 34px;
  border-radius: 6px;
  object-fit: cover;
  background: #f1f5f9;
  vertical-align: middle;
}

.cover-fallback {
  display: inline-flex;
  width: 56px;
  height: 34px;
  align-items: center;
  justify-content: center;
  border-radius: 6px;
  overflow: hidden;
  background: linear-gradient(135deg, #eef2ff, #e0e7ff);
  font-size: 16px;
  vertical-align: middle;
}

.course-name {
  font-weight: 600;
  color: var(--ys-text-1);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.course-link {
  display: inline-block;
  max-width: 100%;
  text-decoration: none;
  cursor: pointer;
}

.course-link:hover {
  color: var(--ys-primary);
  text-decoration: underline;
}

.course-meta {
  margin-top: 2px;
  font-size: 12px;
  color: var(--ys-text-3);
}

.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  color: var(--ys-text-2);
}

.subject-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}

.text-muted {
  color: var(--ys-text-3);
  font-size: 12px;
}

.subject-order {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-top: 8px;
}

.field-hint {
  margin-top: 4px;
  font-size: 12px;
  color: var(--ys-text-3);
  line-height: 1.5;
}

.duration-input {
  display: flex;
  align-items: center;
  gap: 8px;
}

.template-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  padding: 10px 14px;
  border-radius: 8px;
  background: var(--ys-bg-soft, #f8fafc);
  font-size: 13px;
  color: var(--ys-text-2);
}

.import-note {
  margin-top: 12px;
  padding: 10px 14px;
  border-radius: 8px;
  background: var(--ys-bg-soft, #f8fafc);
  font-size: 12px;
  color: var(--ys-text-3);
  line-height: 1.7;
}

.import-errors {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 16px;
}

.preview-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
  font-size: 14px;
}

.import-stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
  margin-bottom: 12px;
}

.import-stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 12px;
  border-radius: 10px;
  background: var(--ys-bg-soft, #f8fafc);
}

.import-stat b {
  font-size: 20px;
  color: var(--ys-text-1);
}

.import-stat b.success { color: #16a34a; }
.import-stat b.primary { color: #4f46e5; }
.import-stat b.warning { color: #d97706; }

.import-stat span {
  font-size: 12px;
  color: var(--ys-text-3);
}

.preview-alert {
  margin-bottom: 12px;
}

.import-warnings {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 12px;
}

.preview-table {
  border-radius: 8px;
}

.subject-tag {
  margin-right: 4px;
}

.preview-limit {
  margin-top: 6px;
  font-size: 12px;
  color: var(--ys-text-3);
}
</style>
