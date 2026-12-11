<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import {
  ElMessage,
  ElMessageBox,
  type FormInstance,
  type FormRules,
  type UploadFile,
  type UploadInstance
} from 'element-plus'
import AdminPage from '@/components/AdminPage.vue'
import FilterBar from '@/components/FilterBar.vue'
import TablePanel from '@/components/TablePanel.vue'
import { ApiError } from '@/api/request'
import type { FileErrorItem } from '@/types/api'
import {
  confirmInterviewImport,
  createInterviewQuestion,
  deleteInterviewQuestion,
  downloadInterviewTemplate,
  fetchInterviewQuestionDetail,
  fetchInterviewQuestions,
  previewInterviewImport,
  updateInterviewQuestion,
  type InterviewImportPreview,
  type InterviewQuestionDetail,
  type InterviewQuestionPayload,
  type InterviewQuestionRowItem
} from '@/api/interviewbank'
import { fetchSubjects, type SubjectItem } from '@/api/subject'

const DIFFICULTY_LABELS: Record<number, string> = { 1: '简单', 2: '中等', 3: '困难' }
const DIFFICULTY_OPTIONS = [
  { label: '简单', value: 1 },
  { label: '中等', value: 2 },
  { label: '困难', value: 3 }
]
const SOURCE_LABELS: Record<number, string> = {
  1: '知识库解析（历史）',
  2: '手工录入',
  3: '手动导入'
}

const loading = ref(false)
const rows = ref<InterviewQuestionRowItem[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const subjects = ref<SubjectItem[]>([])

const filters = reactive<{
  keyword: string
  subjectId: number | ''
  topic: string
  difficulty: number | ''
  unclassified: boolean
}>({ keyword: '', subjectId: '', topic: '', difficulty: '', unclassified: false })

async function loadSubjects(): Promise<void> {
  try {
    subjects.value = await fetchSubjects()
  } catch {
    // 学科字典复用 A-S02；无 subject:view 时页面主体仍可用（D4-22 已知代价）
  }
}

async function loadList(): Promise<void> {
  loading.value = true
  try {
    const data = await fetchInterviewQuestions({
      keyword: filters.keyword.trim() || undefined,
      subjectId: filters.subjectId === '' ? undefined : filters.subjectId,
      topic: filters.unclassified ? undefined : filters.topic.trim() || undefined,
      unclassified: filters.unclassified || undefined,
      difficulty: filters.difficulty === '' ? undefined : filters.difficulty,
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
  filters.topic = ''
  filters.difficulty = ''
  filters.unclassified = false
  page.value = 1
  void loadList()
}

function onUnclassifiedChange(): void {
  if (filters.unclassified) filters.topic = ''
}

function changePage(value: number): void {
  page.value = value
}

function changePageSize(value: number): void {
  pageSize.value = value
}

function formatDateTime(value: string): string {
  return value ? value.slice(0, 16) : '—'
}

function tagList(tags: string | null): string[] {
  return tags ? tags.split(',').filter(Boolean) : []
}

function difficultyLabel(value: number): string {
  return DIFFICULTY_LABELS[value] ?? `难度#${value}`
}

function difficultyTagType(value: number): 'success' | 'warning' | 'danger' | 'info' {
  if (value === 1) return 'success'
  if (value === 3) return 'danger'
  return 'warning'
}

function sourceLabel(row: InterviewQuestionRowItem): string {
  if (row.sourceType === 3) {
    const file = row.sourceDocName || '导入文件'
    return row.sourceSeq ? `${file} · 第 ${row.sourceSeq} 行` : file
  }
  return SOURCE_LABELS[row.sourceType] ?? `来源#${row.sourceType}`
}

/* ---------------- 详情 ---------------- */

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<InterviewQuestionDetail | null>(null)

async function openDetail(row: InterviewQuestionRowItem): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchInterviewQuestionDetail(row.id)
  } catch {
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

/* ---------------- 新增 / 编辑 ---------------- */

const formVisible = ref(false)
const formMode = ref<'create' | 'edit'>('create')
const editingId = ref<number | null>(null)
const saving = ref(false)
const formRef = ref<FormInstance>()

const form = reactive({
  subjectId: 0,
  difficulty: 2,
  content: '',
  referenceAnswer: '',
  topic: '',
  tags: ''
})

const formRules: FormRules = {
  subjectId: [
    {
      validator: (_rule, _value, callback) => {
        if (!form.subjectId) callback(new Error('请选择所属学科'))
        else callback()
      },
      trigger: 'change'
    }
  ],
  content: [
    { required: true, message: '请输入题干', trigger: 'blur' },
    { max: 2000, message: '题干不能超过 2000 个字符', trigger: 'blur' }
  ],
  referenceAnswer: [{ max: 10000, message: '参考答案不能超过 10000 个字符', trigger: 'blur' }],
  topic: [{ max: 50, message: '主题不能超过 50 个字符', trigger: 'blur' }],
  tags: [{ max: 255, message: '标签不能超过 255 个字符', trigger: 'blur' }]
}

function resetForm(): void {
  form.subjectId = 0
  form.difficulty = 2
  form.content = ''
  form.referenceAnswer = ''
  form.topic = ''
  form.tags = ''
}

function openCreate(): void {
  formMode.value = 'create'
  editingId.value = null
  resetForm()
  formVisible.value = true
  void nextTick(() => formRef.value?.clearValidate())
}

async function openEdit(row: InterviewQuestionRowItem): Promise<void> {
  detailVisible.value = false
  try {
    const data = await fetchInterviewQuestionDetail(row.id)
    formMode.value = 'edit'
    editingId.value = row.id
    form.subjectId = data.subjectId
    form.difficulty = data.difficulty
    form.content = data.content
    form.referenceAnswer = data.referenceAnswer ?? ''
    form.topic = data.topic ?? ''
    form.tags = data.tags ?? ''
    formVisible.value = true
    void nextTick(() => formRef.value?.clearValidate())
  } catch {
    // 拦截器已提示
  }
}

async function submitForm(): Promise<void> {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  if (!form.subjectId) return
  const payload: InterviewQuestionPayload = {
    subjectId: form.subjectId,
    difficulty: form.difficulty,
    content: form.content.trim(),
    referenceAnswer: form.referenceAnswer.trim() || null,
    topic: form.topic.trim() || null,
    tags: form.tags.trim() || null
  }
  saving.value = true
  try {
    if (formMode.value === 'create') {
      await createInterviewQuestion(payload)
      ElMessage.success('面试题已录入')
    } else if (editingId.value != null) {
      await updateInterviewQuestion(editingId.value, payload)
      ElMessage.success('面试题已更新')
    }
    formVisible.value = false
    await loadList()
  } catch {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

/* ---------------- 删除 ---------------- */

async function removeRow(row: InterviewQuestionRowItem): Promise<void> {
  const message = row.sourceType === 3
    ? `该题目来自导入文件「${row.sourceDocName || '导入文件'}」，删除后可通过重新导入恢复。确定删除吗？`
    : row.sourceType === 2
      ? '该题目为手工录入，没有源文件，逻辑删除后不可恢复。确定删除吗？'
      : '删除后该题目将从题库移除（逻辑删除）。确定删除吗？'
  try {
    await ElMessageBox.confirm(message, '删除面试题', {
      type: 'warning',
      confirmButtonText: '删除题目',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await deleteInterviewQuestion(row.id)
    ElMessage.success('面试题已删除')
    if (rows.value.length === 1 && page.value > 1) page.value -= 1
    await loadList()
  } catch {
    // 拦截器已提示
  }
}

/* ---------------- 导入 ---------------- */

const importVisible = ref(false)
const importStep = ref<'upload' | 'preview'>('upload')
const previewing = ref(false)
const importing = ref(false)
const importFile = ref<File | null>(null)
const importErrors = ref<FileErrorItem[]>([])
const preview = ref<InterviewImportPreview | null>(null)
const uploadRef = ref<UploadInstance>()
const MAX_IMPORT_SIZE = 5 * 1024 * 1024

function openImport(): void {
  resetImport()
  importVisible.value = true
}

function resetImport(): void {
  importStep.value = 'upload'
  importFile.value = null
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
  importErrors.value = []
}

function onFileRemove(): void {
  importFile.value = null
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
    preview.value = await previewInterviewImport(importFile.value)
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
    const result = await confirmInterviewImport(preview.value.previewToken)
    ElMessage.success(`导入成功 ${result.totalCount} 道面试题（状态：已上架）`)
    importVisible.value = false
    page.value = 1
    await loadList()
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
    await downloadInterviewTemplate()
    ElMessage.success('导入模板已下载')
  } catch {
    ElMessage.error('模板下载失败，请稍后重试')
  }
}

function formatFileSize(size: number): string {
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(2)} MB`
}

function subjectSummaryText(value: InterviewImportPreview): string {
  return value.subjectSummary.map((item) => `${item.subjectName}（${item.count} 道）`).join('、')
}

onMounted(() => {
  void loadSubjects()
  void loadList()
})
</script>

<template>
  <AdminPage
    title="面试题库管理"
    description="跨学科的面试题总览，支持按学科、主题、难度筛选；来源信息只读，编辑不改变来源。"
  >
    <template #actions>
      <el-button v-permission="'interviewbank:edit'" icon="Upload" @click="openImport">手动导入</el-button>
      <el-button v-permission="'interviewbank:edit'" type="primary" icon="Plus" @click="openCreate">
        录入题目
      </el-button>
    </template>

    <FilterBar>
      <el-input
        v-model="filters.keyword"
        placeholder="搜索题干"
        clearable
        style="width: 220px"
        @keyup.enter="search"
      />
      <el-select v-model="filters.subjectId" placeholder="全部学科" style="width: 170px">
        <el-option label="全部学科" value="" />
        <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
      </el-select>
      <el-input
        v-model="filters.topic"
        placeholder="主题（模糊匹配）"
        clearable
        maxlength="50"
        style="width: 190px"
        :disabled="filters.unclassified"
        @keyup.enter="search"
      />
      <el-select v-model="filters.difficulty" placeholder="全部难度" style="width: 130px">
        <el-option label="全部难度" value="" />
        <el-option
          v-for="option in DIFFICULTY_OPTIONS"
          :key="option.value"
          :label="option.label"
          :value="option.value"
        />
      </el-select>
      <el-checkbox v-model="filters.unclassified" @change="onUnclassifiedChange">
        只看未分类
      </el-checkbox>
      <template #actions>
        <el-button type="primary" icon="Search" @click="search">查询</el-button>
        <el-button icon="RefreshRight" @click="resetFilters">重置</el-button>
      </template>
    </FilterBar>

    <TablePanel
      title="面试题目总览"
      description="题干与参考答案全字段可编辑，来源信息保持不变"
      :total="total"
      :page="page"
      :page-size="pageSize"
      @update:page="changePage"
      @update:page-size="changePageSize"
      @change="loadList"
    >
      <el-table v-loading="loading" :data="rows" empty-text="暂无符合条件的面试题">
        <el-table-column label="题目" min-width="320">
          <template #default="{ row }">
            <div class="question-cell">
              <div class="question-main">
                <el-tag size="small" :type="row.sourceType === 3 ? 'warning' : 'info'">
                  {{ row.sourceType === 3 ? '导入' : row.sourceType === 1 ? '解析' : '手工' }}
                </el-tag>
                <span
                  class="question-text"
                  :title="row.content"
                  @click="openDetail(row as InterviewQuestionRowItem)"
                >{{ row.content }}</span>
              </div>
              <div class="question-sub">
                {{ row.subjectName }}
                <template v-if="tagList(row.tags).length">
                  · {{ tagList(row.tags).join(' / ') }}
                </template>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="来源" min-width="340" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="source-text" :title="sourceLabel(row as InterviewQuestionRowItem)">
              {{ sourceLabel(row as InterviewQuestionRowItem) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="难度" width="80">
          <template #default="{ row }">
            <el-tag size="small" :type="difficultyTagType(row.difficulty)">
              {{ difficultyLabel(row.difficulty) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="主题" width="140">
          <template #default="{ row }">
            <el-tag v-if="!row.topic" size="small" type="info">未分类</el-tag>
            <span v-else>{{ row.topic }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" icon="View" @click="openDetail(row as InterviewQuestionRowItem)">
                详情
              </el-button>
              <el-button
                v-permission="'interviewbank:edit'"
                link
                type="primary"
                icon="Edit"
                @click="openEdit(row as InterviewQuestionRowItem)"
              >编辑</el-button>
              <el-button
                v-permission="'interviewbank:delete'"
                link
                type="danger"
                icon="Delete"
                @click="removeRow(row as InterviewQuestionRowItem)"
              >删除</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </TablePanel>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="面试题详情" width="760px" destroy-on-close>
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <div class="detail-head">
            <el-tag size="small" :type="difficultyTagType(detail.difficulty)">
              {{ difficultyLabel(detail.difficulty) }}
            </el-tag>
            <el-tag v-if="!detail.topic" size="small" type="info">未分类</el-tag>
            <el-tag v-else size="small">{{ detail.topic }}</el-tag>
            <el-tag size="small" type="info">{{ detail.subjectName || `学科#${detail.subjectId}` }}</el-tag>
          </div>

          <div class="detail-section">
            <div class="detail-label">题干</div>
            <div class="detail-content">{{ detail.content }}</div>
          </div>

          <div class="detail-section">
            <div class="detail-label">参考答案</div>
            <div class="detail-content pre">{{ detail.referenceAnswer || '—' }}</div>
          </div>

          <div class="detail-section">
            <div class="detail-label">来源信息</div>
            <el-descriptions :column="2" border size="small">
              <el-descriptions-item label="来源方式">
                {{ SOURCE_LABELS[detail.sourceType] ?? `来源#${detail.sourceType}` }}
              </el-descriptions-item>
              <el-descriptions-item label="来源文件">{{ detail.sourceDocName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="数据行序号">{{ detail.sourceSeq ?? '—' }}</el-descriptions-item>
              <el-descriptions-item label="所属学科">{{ detail.subjectName || '—' }}</el-descriptions-item>
              <el-descriptions-item label="录入时间">{{ formatDateTime(detail.createdAt) }}</el-descriptions-item>
              <el-descriptions-item label="更新时间">{{ formatDateTime(detail.updatedAt) }}</el-descriptions-item>
            </el-descriptions>
          </div>

          <div class="detail-section">
            <div class="detail-label">标签</div>
            <div class="detail-content">
              <template v-if="tagList(detail.tags).length">
                <el-tag v-for="tag in tagList(detail.tags)" :key="tag" size="small" class="tag-gap">
                  {{ tag }}
                </el-tag>
              </template>
              <span v-else>—</span>
            </div>
          </div>
        </template>
      </div>
      <template #footer>
        <el-button
          v-permission="'interviewbank:edit'"
          type="primary"
          icon="Edit"
          :disabled="!detail"
          @click="detail && openEdit(detail)"
        >编辑</el-button>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 新增 / 编辑 -->
    <el-dialog
      v-model="formVisible"
      :title="formMode === 'create' ? '录入面试题目' : '编辑面试题目'"
      width="720px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="14">
            <el-form-item label="所属学科" prop="subjectId">
              <el-select v-model="form.subjectId" placeholder="请选择学科" style="width: 100%">
                <el-option
                  v-for="subject in subjects"
                  :key="subject.id"
                  :label="subject.name"
                  :value="subject.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="10">
            <el-form-item label="难度" prop="difficulty">
              <el-select v-model="form.difficulty" style="width: 100%">
                <el-option
                  v-for="option in DIFFICULTY_OPTIONS"
                  :key="option.value"
                  :label="option.label"
                  :value="option.value"
                />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="题干" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="4"
            maxlength="2000"
            show-word-limit
            placeholder="请输入面试题目"
          />
        </el-form-item>

        <el-form-item label="参考答案" prop="referenceAnswer">
          <el-input
            v-model="form.referenceAnswer"
            type="textarea"
            :rows="5"
            maxlength="10000"
            placeholder="选填，可留空；支持换行"
          />
        </el-form-item>

        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="主题" prop="topic">
              <el-input
                v-model="form.topic"
                maxlength="50"
                show-word-limit
                placeholder="选填，留空为未分类"
              />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="标签" prop="tags">
              <el-input v-model="form.tags" maxlength="255" placeholder="逗号分隔，如：agent, 架构" />
            </el-form-item>
          </el-col>
        </el-row>

        <div class="form-note">
          主题为自由文本，不比对主题词表；编辑为全字段覆盖，来源方式、来源文件与数据行序号保持不变。
        </div>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitForm">
          {{ formMode === 'create' ? '保存题目' : '保存修改' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 手动导入 Excel -->
    <el-dialog
      v-model="importVisible"
      title="手动导入面试题"
      width="820px"
      destroy-on-close
      @closed="resetImport"
    >
      <template v-if="importStep === 'upload'">
        <div class="template-row">
          <span>表头按名称识别，共 6 列：所属学科、题干、难度、主题、标签、参考答案</span>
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
            <div class="el-upload__tip">
              支持 .xlsx / .xls，单文件 ≤ 5MB，单次 ≤ 500 行，仅读取第一张工作表
            </div>
          </template>
        </el-upload>
        <div class="import-note">
          必需列：所属学科、题干；可选列：难度、主题、标签、参考答案。一个文件可跨学科混排，
          以文件中的「所属学科」列为准，学科不存在时不会自动创建。难度留空按「中等」处理；
          主题留空即未分类，不做词表比对。任一行无效时整份文件将被拒绝，不写入任何数据。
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
          <el-button type="primary" :loading="previewing" @click="parseImportFile">校验并预览</el-button>
        </div>
      </template>

      <template v-else-if="preview">
        <div class="preview-head">
          <el-icon color="#22c55e"><CircleCheck /></el-icon>
          <b>{{ preview.fileName }}</b>
          <el-tag type="success" size="small">{{ formatFileSize(preview.fileSize) }}</el-tag>
          <el-tag type="success" size="small">校验通过</el-tag>
        </div>
        <div class="import-stats">
          <div class="import-stat"><b class="success">{{ preview.totalCount }}</b><span>有效题目</span></div>
          <div class="import-stat"><b>{{ preview.subjectSummary.length }}</b><span>涉及学科</span></div>
          <div class="import-stat"><b class="warning">{{ preview.warningCount }}</b><span>警告行</span></div>
        </div>
        <div class="import-note">
          涉及学科：{{ subjectSummaryText(preview) }}。导入后题目状态为「已上架」，
          来源记为文件名与该题在文件中的数据行序号。
        </div>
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
        <el-table :data="preview.rows" size="small" max-height="300" border>
          <el-table-column prop="row" label="行号" width="70" />
          <el-table-column prop="subjectName" label="所属学科" width="170" show-overflow-tooltip />
          <el-table-column prop="content" label="题干" min-width="260" show-overflow-tooltip />
          <el-table-column label="难度" width="80">
            <template #default="{ row }">{{ difficultyLabel(row.difficulty) }}</template>
          </el-table-column>
          <el-table-column label="主题" width="130" show-overflow-tooltip>
            <template #default="{ row }">{{ row.topic || '未分类' }}</template>
          </el-table-column>
          <el-table-column label="结果" width="80">
            <template #default>
              <el-tag type="success" size="small">有效</el-tag>
            </template>
          </el-table-column>
        </el-table>
        <div v-if="preview.totalCount > preview.rows.length" class="preview-more">
          仅预览前 {{ preview.rows.length }} 行，导入将写入全部 {{ preview.totalCount }} 道题目。
        </div>
        <div class="dialog-footer">
          <el-button @click="backToUpload">重新上传</el-button>
          <el-button type="primary" :loading="importing" @click="confirmImport">
            确认导入 {{ preview.totalCount }} 道面试题
          </el-button>
        </div>
      </template>
    </el-dialog>
  </AdminPage>
</template>

<style scoped>
.question-cell {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.question-main {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.question-text {
  min-width: 0;
  color: var(--ys-text-1);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  cursor: pointer;
}

.question-text:hover {
  color: var(--ys-primary);
}

.question-sub {
  padding-left: 2px;
  font-size: 12px;
  color: var(--ys-text-3);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.source-text {
  font-size: 12px;
  color: var(--ys-text-2);
}

.table-actions {
  display: flex;
  align-items: center;
  white-space: nowrap;
}

.table-actions :deep(.el-button + .el-button) {
  margin-left: 0;
}

.table-actions :deep(.el-button) {
  padding: 0 1px;
  font-size: 12px;
}

.table-actions :deep(.el-button .el-icon) {
  margin-right: 2px;
  font-size: 12px;
}

.detail-body {
  min-height: 160px;
  max-height: 60vh;
  overflow-y: auto;
  padding-right: 4px;
}

.detail-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.detail-section {
  margin-top: 14px;
}

.detail-label {
  margin-bottom: 6px;
  font-size: 12px;
  color: var(--ys-text-3);
}

.detail-content {
  padding: 10px 12px;
  border-radius: 8px;
  background: var(--ys-bg-soft, #f8fafc);
  color: var(--ys-text-1);
  font-size: 13px;
  line-height: 1.7;
}

.detail-content.pre {
  white-space: pre-wrap;
}

.tag-gap + .tag-gap {
  margin-left: 6px;
}

.form-note {
  margin-top: 2px;
  padding: 10px 14px;
  border-radius: 8px;
  background: var(--ys-bg-soft, #f8fafc);
  font-size: 12px;
  color: var(--ys-text-3);
  line-height: 1.7;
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
  margin: 12px 0;
  padding: 10px 14px;
  border-radius: 8px;
  background: var(--ys-bg-soft, #f8fafc);
  font-size: 12px;
  color: var(--ys-text-3);
  line-height: 1.7;
}

.import-errors {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 12px;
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
  grid-template-columns: repeat(3, 1fr);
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

.import-stat b.success {
  color: #16a34a;
}

.import-stat b.warning {
  color: #d97706;
}

.import-stat span {
  font-size: 12px;
  color: var(--ys-text-3);
}

.import-warnings {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-bottom: 12px;
}

.preview-more {
  margin-top: 8px;
  font-size: 12px;
  color: var(--ys-text-3);
}
</style>
