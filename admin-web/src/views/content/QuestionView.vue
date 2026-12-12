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
  auditQuestion,
  batchAuditQuestions,
  batchChangeQuestionStatus,
  batchChangeQuestionStatusByFilter,
  batchDeleteQuestions,
  changeQuestionStatus,
  confirmQuestionImport,
  createQuestion,
  deleteQuestion,
  downloadQuestionTemplate,
  exportQuestions,
  fetchFilteredQuestionTotal,
  fetchQuestionDetail,
  fetchQuestions,
  fetchQuestionStats,
  previewQuestionImport,
  resubmitQuestion,
  updateQuestion,
  type QuestionDetail,
  type QuestionFilter,
  type QuestionImportPreview,
  type QuestionOptionInput,
  type QuestionPayload,
  type QuestionRowItem,
  type QuestionStats
} from '@/api/question'

const TYPE_LABELS: Record<number, string> = { 1: '单选', 2: '多选', 3: '判断', 4: '简答' }
const DIFFICULTY_LABELS: Record<number, string> = { 1: '简单', 2: '中等', 3: '困难' }
const STATUS_META: Record<number, { label: string; type: 'success' | 'info' | 'warning' | 'danger' }> = {
  1: { label: '已上架', type: 'success' },
  2: { label: '已下架', type: 'info' },
  3: { label: '待审核', type: 'warning' },
  5: { label: '已驳回', type: 'danger' }
}
const TYPE_OPTIONS = [
  { label: '单选', value: 1 },
  { label: '多选', value: 2 },
  { label: '判断', value: 3 },
  { label: '简答', value: 4 }
]
const DIFFICULTY_OPTIONS = [
  { label: '简单', value: 1 },
  { label: '中等', value: 2 },
  { label: '困难', value: 3 }
]
const STATUS_OPTIONS = [1, 2, 3, 5]

const loading = ref(false)
const rows = ref<QuestionRowItem[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const selectedRows = ref<QuestionRowItem[]>([])
const stats = ref<QuestionStats>({
  total: 0, published: 0, pending: 0, single: 0, multiple: 0, judge: 0, shortAnswer: 0, stages: []
})

const filters = reactive<{
  keyword: string
  stageId: number | ''
  type: number | ''
  difficulty: number | ''
  status: number | ''
}>({ keyword: '', stageId: '', type: '', difficulty: '', status: '' })

const statItems = computed(() => [
  { label: '题目总数', value: stats.value.total, tone: 'primary' as const },
  { label: '已上架', value: stats.value.published, tone: 'success' as const },
  { label: '待审核', value: stats.value.pending, tone: 'warning' as const },
  { label: '单选题', value: stats.value.single },
  { label: '多选题', value: stats.value.multiple },
  { label: '判断题', value: stats.value.judge },
  { label: '简答题', value: stats.value.shortAnswer }
])

async function loadStats(): Promise<void> {
  try {
    stats.value = await fetchQuestionStats()
  } catch {
    // 拦截器已提示
  }
}

async function loadList(): Promise<void> {
  loading.value = true
  try {
    const data = await fetchQuestions({
      keyword: filters.keyword.trim() || undefined,
      stageId: filters.stageId === '' ? undefined : filters.stageId,
      type: filters.type === '' ? undefined : filters.type,
      difficulty: filters.difficulty === '' ? undefined : filters.difficulty,
      status: filters.status === '' ? undefined : filters.status,
      page: page.value,
      pageSize: pageSize.value
    })
    rows.value = data.list
    total.value = data.total
    selectedRows.value = []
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

function statusTag(status: number): { label: string; type: 'success' | 'info' | 'warning' | 'danger' } {
  return STATUS_META[status] ?? { label: `状态#${status}`, type: 'info' }
}

/* ---------------- 行操作 ---------------- */

async function reloadAll(): Promise<void> {
  await Promise.all([loadList(), loadStats()])
}

async function auditPass(row: QuestionRowItem): Promise<void> {
  try {
    await ElMessageBox.confirm(`审核通过后题目「${row.content.slice(0, 30)}…」将上架。`, '审核通过', {
      type: 'warning', confirmButtonText: '通过', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await auditQuestion(row.id, true)
    ElMessage.success('审核已通过，题目已上架')
    if (detail.value?.id === row.id) detailVisible.value = false
    await reloadAll()
  } catch {
    // 拦截器已提示
  }
}

const rejectVisible = ref(false)
const rejectTargetId = ref<number | null>(null)
const rejectReason = ref('')
const rejecting = ref(false)

function openReject(id: number): void {
  rejectTargetId.value = id
  rejectReason.value = ''
  rejectVisible.value = true
}

async function confirmReject(): Promise<void> {
  const reason = rejectReason.value.trim()
  if (!reason) {
    ElMessage.warning('请填写驳回原因')
    return
  }
  if (rejectTargetId.value == null) return
  rejecting.value = true
  try {
    await auditQuestion(rejectTargetId.value, false, reason)
    ElMessage.success('已驳回')
    rejectVisible.value = false
    if (detail.value?.id === rejectTargetId.value) detailVisible.value = false
    await reloadAll()
  } catch {
    // 拦截器已提示
  } finally {
    rejecting.value = false
  }
}

async function offline(row: QuestionRowItem): Promise<void> {
  try {
    await ElMessageBox.confirm('下架后学员端将不可见，确认下架？', '下架题目', {
      type: 'warning', confirmButtonText: '下架', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await changeQuestionStatus(row.id, 'off')
    ElMessage.success('题目已下架')
    if (detail.value?.id === row.id) detailVisible.value = false
    await reloadAll()
  } catch {
    // 拦截器已提示
  }
}

async function online(row: QuestionRowItem): Promise<void> {
  try {
    await ElMessageBox.confirm('上架将重新进入审核队列，确认提交？', '上架题目', {
      type: 'warning', confirmButtonText: '提交审核', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await changeQuestionStatus(row.id, 'on')
    ElMessage.success('已提交审核')
    if (detail.value?.id === row.id) detailVisible.value = false
    await reloadAll()
  } catch {
    // 拦截器已提示
  }
}

async function resubmit(row: QuestionRowItem): Promise<void> {
  try {
    await ElMessageBox.confirm('重新提交后题目将回到待审核队列，确认？', '重新提交', {
      type: 'warning', confirmButtonText: '重新提交', cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    await resubmitQuestion(row.id)
    ElMessage.success('已重新提交审核')
    if (detail.value?.id === row.id) detailVisible.value = false
    await reloadAll()
  } catch {
    // 拦截器已提示
  }
}

async function removeRow(row: QuestionRowItem): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `删除题目「${row.content.slice(0, 30)}…」？逻辑删除后列表不可见，答题统计不再展示。`,
      '删除题目',
      { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await deleteQuestion(row.id)
    ElMessage.success('题目已删除')
    if (detail.value?.id === row.id) detailVisible.value = false
    if (rows.value.length === 1 && page.value > 1) page.value -= 1
    await reloadAll()
  } catch {
    // 拦截器已提示
  }
}

/* ---------------- 批量操作 ---------------- */

function onSelectionChange(selection: QuestionRowItem[]): void {
  selectedRows.value = selection
}

async function batchStatus(action: 'on' | 'off'): Promise<void> {
  if (!selectedRows.value.length) return
  const label = action === 'on' ? '上架' : '下架'
  try {
    await ElMessageBox.confirm(
      `对选中的 ${selectedRows.value.length} 道题目执行「批量${label}」？不符合状态流转的题目会被跳过。`,
      `批量${label}`,
      { type: 'warning', confirmButtonText: `批量${label}`, cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    const result = await batchChangeQuestionStatus(
      selectedRows.value.map((row) => row.id), action
    )
    const skipped = result.skippedCount ? `，跳过 ${result.skippedCount} 道` : ''
    ElMessage.success(`已更新 ${result.updatedCount} 道题目${skipped}`)
    await reloadAll()
  } catch {
    // 拦截器已提示
  }
}

async function batchDelete(): Promise<void> {
  if (!selectedRows.value.length) return
  try {
    await ElMessageBox.confirm(
      `批量删除选中的 ${selectedRows.value.length} 道题目？逻辑删除后不可恢复。`,
      '批量删除',
      { type: 'warning', confirmButtonText: '批量删除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await batchDeleteQuestions(selectedRows.value.map((row) => row.id))
    ElMessage.success('已批量删除')
    await reloadAll()
  } catch {
    // 拦截器已提示
  }
}

const MAX_ONE_CLICK_SCOPE = 1000
const oneClickAuditing = ref(false)
const oneClickOfflining = ref(false)

const batchAuditVisible = ref(false)
const batchAuditPass = ref(true)
const batchAuditReason = ref('')
const batchAuditSubmitting = ref(false)
const selectedPendingCount = computed(
  () => selectedRows.value.filter((row) => row.status === 3).length
)

/** 当前筛选条件（不含状态：一键操作由后端强制目标状态）。 */
function buildFilter(): QuestionFilter {
  return {
    keyword: filters.keyword.trim() || undefined,
    stageId: filters.stageId === '' ? undefined : filters.stageId,
    type: filters.type === '' ? undefined : filters.type,
    difficulty: filters.difficulty === '' ? undefined : filters.difficulty
  }
}

async function oneClickAudit(): Promise<void> {
  oneClickAuditing.value = true
  try {
    const filter = buildFilter()
    const total = await fetchFilteredQuestionTotal(filter, 3)
    if (!total) {
      ElMessage.info('当前筛选下没有待审核题目')
      return
    }
    if (total > MAX_ONE_CLICK_SCOPE) {
      ElMessage.warning(`当前筛选下有 ${total} 道待审核题目，单次最多处理 ${MAX_ONE_CLICK_SCOPE} 道，请缩小筛选范围`)
      return
    }
    try {
      await ElMessageBox.confirm(
        `当前筛选下共有 ${total} 道待审核题目，将全部审核通过并上架。状态筛选不参与本次操作。`,
        '一键审核',
        {
          type: 'warning',
          confirmButtonText: `全部通过（${total} 道）`,
          cancelButtonText: '取消'
        }
      )
    } catch {
      return
    }
    const result = await batchAuditQuestions({ filter, pass: true })
    const skipped = result.skippedCount ? `，跳过 ${result.skippedCount} 道` : ''
    ElMessage.success(`已审核通过 ${result.updatedCount} 道题目${skipped}`)
    await reloadAll()
  } catch {
    // 拦截器已提示
  } finally {
    oneClickAuditing.value = false
  }
}

async function oneClickOffline(): Promise<void> {
  oneClickOfflining.value = true
  try {
    const filter = buildFilter()
    const total = await fetchFilteredQuestionTotal(filter, 1)
    if (!total) {
      ElMessage.info('当前筛选下没有已上架题目')
      return
    }
    if (total > MAX_ONE_CLICK_SCOPE) {
      ElMessage.warning(`当前筛选下有 ${total} 道已上架题目，单次最多处理 ${MAX_ONE_CLICK_SCOPE} 道，请缩小筛选范围`)
      return
    }
    try {
      await ElMessageBox.confirm(
        `当前筛选下共有 ${total} 道已上架题目，将全部下架。状态筛选不参与本次操作。`,
        '一键下架',
        {
          type: 'warning',
          confirmButtonText: `全部下架（${total} 道）`,
          cancelButtonText: '取消'
        }
      )
    } catch {
      return
    }
    const result = await batchChangeQuestionStatusByFilter(filter, 'off')
    ElMessage.success(`已下架 ${result.updatedCount} 道题目`)
    await reloadAll()
  } catch {
    // 拦截器已提示
  } finally {
    oneClickOfflining.value = false
  }
}

function openBatchAudit(): void {
  if (!selectedRows.value.length) return
  if (!selectedPendingCount.value) {
    ElMessage.warning('选中的题目中没有待审核题目')
    return
  }
  batchAuditPass.value = true
  batchAuditReason.value = ''
  batchAuditVisible.value = true
}

async function submitBatchAudit(): Promise<void> {
  if (!selectedRows.value.length) return
  if (!batchAuditPass.value && !batchAuditReason.value.trim()) {
    ElMessage.warning('请填写驳回原因')
    return
  }
  batchAuditSubmitting.value = true
  try {
    const result = await batchAuditQuestions({
      ids: selectedRows.value.map((row) => row.id),
      pass: batchAuditPass.value,
      rejectReason: batchAuditPass.value ? undefined : batchAuditReason.value.trim()
    })
    const skipped = result.skippedCount ? `，跳过 ${result.skippedCount} 道` : ''
    ElMessage.success(`已审核 ${result.updatedCount} 道题目${skipped}`)
    batchAuditVisible.value = false
    await reloadAll()
  } catch {
    // 拦截器已提示
  } finally {
    batchAuditSubmitting.value = false
  }
}

/* ---------------- 详情 ---------------- */

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<QuestionDetail | null>(null)

async function openDetail(row: QuestionRowItem): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchQuestionDetail(row.id)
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
  stageId: 0,
  type: 1,
  difficulty: 2,
  content: '',
  options: [] as Array<{ text: string; correct: boolean }>,
  answerJudge: '正确',
  answerShort: '',
  analysis: '',
  tags: '',
  statusLabel: ''
})

const isChoice = computed(() => form.type === 1 || form.type === 2)

const formRules: FormRules = {
  stageId: [
    {
      validator: (_rule, _value, callback) => {
        if (!form.stageId) callback(new Error('请选择阶段'))
        else callback()
      },
      trigger: 'change'
    }
  ],
  content: [
    { required: true, message: '请输入题干', trigger: 'blur' },
    { max: 10000, message: '题干不能超过 10000 个字符', trigger: 'blur' }
  ]
}

function optionKey(index: number): string {
  return String.fromCharCode(65 + index)
}

function resetOptions(): void {
  form.options = [{ text: '', correct: false }, { text: '', correct: false }]
}

function openCreate(): void {
  formMode.value = 'create'
  editingId.value = null
  form.stageId = 0
  form.type = 1
  form.difficulty = 2
  form.content = ''
  form.answerJudge = '正确'
  form.answerShort = ''
  form.analysis = ''
  form.tags = ''
  form.statusLabel = '待审核'
  resetOptions()
  formVisible.value = true
  void nextTick(() => formRef.value?.clearValidate())
}

async function openEdit(row: QuestionRowItem): Promise<void> {
  detailVisible.value = false
  formMode.value = 'edit'
  editingId.value = row.id
  form.stageId = row.stageId
  form.type = row.type
  form.difficulty = row.difficulty
  form.content = row.content
  form.analysis = ''
  form.tags = ''
  form.statusLabel = statusTag(row.status).label
  form.answerJudge = '正确'
  form.answerShort = ''
  form.options = []
  formVisible.value = true
  void nextTick(() => formRef.value?.clearValidate())
  try {
    const data = await fetchQuestionDetail(row.id)
    form.stageId = data.stageId
    form.type = data.type
    form.difficulty = data.difficulty
    form.content = data.content
    form.analysis = data.analysis ?? ''
    form.tags = data.tags ?? ''
    form.statusLabel = statusTag(data.status).label
    form.options = data.options.map((option) => ({ text: option.text, correct: option.correct }))
    if (form.type === 3) form.answerJudge = data.answer ?? '正确'
    if (form.type === 4) form.answerShort = data.answer ?? ''
    if (isChoice.value && form.options.length < 2) resetOptions()
  } catch {
    formVisible.value = false
  }
}

function onTypeChange(): void {
  if (isChoice.value) {
    if (form.options.length < 2) resetOptions()
    if (form.type === 1) {
      const firstCorrect = form.options.findIndex((option) => option.correct)
      form.options.forEach((option, index) => {
        option.correct = index === firstCorrect
      })
    }
  }
}

function onCorrectChange(index: number): void {
  if (form.type !== 1) return
  form.options.forEach((option, optionIndex) => {
    if (optionIndex !== index) option.correct = false
  })
}

function addOption(): void {
  if (form.options.length >= 6) return
  form.options.push({ text: '', correct: false })
}

function removeOption(index: number): void {
  if (form.options.length <= 2) return
  form.options.splice(index, 1)
}

function validateOptions(): string | null {
  if (!isChoice.value) return null
  if (form.options.length < 2 || form.options.length > 6) return '选项数量应为 2~6 项'
  if (form.options.some((option) => !option.text.trim())) return '选项内容不能为空'
  const correctCount = form.options.filter((option) => option.correct).length
  if (correctCount === 0) return '请至少设置 1 个正确选项'
  if (form.type === 1 && correctCount !== 1) return '单选题必须且只能有 1 个正确选项'
  return null
}

async function saveQuestion(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  const optionError = validateOptions()
  if (optionError) {
    ElMessage.warning(optionError)
    return
  }
  if (form.type === 3 && !form.answerJudge) {
    ElMessage.warning('请选择判断题答案')
    return
  }
  const options: QuestionOptionInput[] = isChoice.value
    ? form.options.map((option) => ({ text: option.text.trim(), correct: option.correct }))
    : []
  const payload: QuestionPayload = {
    stageId: form.stageId,
    type: form.type,
    difficulty: form.difficulty,
    content: form.content.trim(),
    options,
    answer: form.type === 3 ? form.answerJudge : form.type === 4 ? (form.answerShort.trim() || null) : null,
    analysis: form.analysis.trim() || null,
    tags: form.tags.trim() || null
  }
  saving.value = true
  try {
    if (formMode.value === 'create') {
      await createQuestion(payload)
      ElMessage.success('题目已创建，等待审核')
    } else if (editingId.value != null) {
      await updateQuestion(editingId.value, payload)
      ElMessage.success('题目已更新')
    }
    formVisible.value = false
    await reloadAll()
  } catch {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

/* ---------------- 导入 ---------------- */

const importVisible = ref(false)
const importStep = ref<'upload' | 'preview'>('upload')
const previewing = ref(false)
const importing = ref(false)
const importFile = ref<File | null>(null)
const importErrors = ref<FileErrorItem[]>([])
const preview = ref<QuestionImportPreview | null>(null)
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
    preview.value = await previewQuestionImport(importFile.value)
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
    const result = await confirmQuestionImport(preview.value.previewToken)
    ElMessage.success(`导入成功 ${result.totalCount} 道题目（状态：待审核）`)
    importVisible.value = false
    page.value = 1
    await reloadAll()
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
    await downloadQuestionTemplate()
    ElMessage.success('导入模板已下载')
  } catch {
    ElMessage.error('模板下载失败，请稍后重试')
  }
}

/* ---------------- 导出 ---------------- */

const exporting = ref(false)

async function handleExport(): Promise<void> {
  exporting.value = true
  try {
    await exportQuestions({
      keyword: filters.keyword.trim() || undefined,
      stageId: filters.stageId === '' ? undefined : filters.stageId,
      type: filters.type === '' ? undefined : filters.type,
      difficulty: filters.difficulty === '' ? undefined : filters.difficulty,
      status: filters.status === '' ? undefined : filters.status
    })
    ElMessage.success('导出完成')
  } catch {
    ElMessage.error('导出失败，请稍后重试')
  } finally {
    exporting.value = false
  }
}

onMounted(() => {
  void loadStats()
  void loadList()
})
</script>

<template>
  <AdminPage title="题库管理" description="题目的录入、审核、上下架与批量维护，支持 Excel 导入导出。">
    <StatCards :items="statItems" />

    <FilterBar>
      <el-input
        v-model="filters.keyword"
        placeholder="搜索题目关键词…"
        clearable
        style="width: 220px"
        @keyup.enter="search"
        @clear="search"
      />
      <el-select v-model="filters.stageId" placeholder="全部阶段" clearable style="width: 200px" @change="search">
        <el-option-group v-for="group in stats.stages" :key="group.subjectId" :label="group.subjectName">
          <el-option v-for="stage in group.stages" :key="stage.id" :label="stage.name" :value="stage.id" />
        </el-option-group>
      </el-select>
      <el-select v-model="filters.type" placeholder="全部类型" clearable style="width: 120px" @change="search">
        <el-option v-for="item in TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="filters.difficulty" placeholder="全部难度" clearable style="width: 120px" @change="search">
        <el-option v-for="item in DIFFICULTY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
      </el-select>
      <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 130px" @change="search">
        <el-option v-for="status in STATUS_OPTIONS" :key="status" :label="STATUS_META[status].label" :value="status" />
      </el-select>
      <template #actions>
        <el-button
          v-permission="'question:audit'"
          type="success"
          plain
          icon="Check"
          :loading="oneClickAuditing"
          title="将当前筛选下全部待审核题目审核通过"
          @click="oneClickAudit"
        >一键审核</el-button>
        <el-button
          v-permission="'question:edit'"
          type="warning"
          plain
          icon="ArrowDown"
          :loading="oneClickOfflining"
          title="将当前筛选下全部已上架题目下架"
          @click="oneClickOffline"
        >一键下架</el-button>
        <el-button v-permission="'question:import'" icon="Upload" @click="openImport">导入 Excel</el-button>
        <el-button v-permission="'question:export'" icon="Download" :loading="exporting" @click="handleExport">
          导出 Excel
        </el-button>
        <el-button v-permission="'question:add'" type="primary" icon="Plus" @click="openCreate">新增题目</el-button>
      </template>
    </FilterBar>

    <TablePanel
      title="题目列表"
      description="新增 → 待审核 → 已上架；审核不通过可修改后重新提交"
      :total="total"
      :page="page"
      :page-size="pageSize"
      @update:page="changePage"
      @update:page-size="changePageSize"
      @change="loadList"
    >
      <div v-if="selectedRows.length" class="bulk-bar">
        <span>已选择 <b>{{ selectedRows.length }}</b> 道题目</span>
        <el-button
          v-permission="'question:audit'"
          size="small"
          type="success"
          plain
          icon="Check"
          @click="openBatchAudit"
        >批量审核</el-button>
        <el-button v-permission="'question:edit'" size="small" icon="ArrowUp" @click="batchStatus('on')">
          批量上架
        </el-button>
        <el-button v-permission="'question:edit'" size="small" icon="ArrowDown" @click="batchStatus('off')">
          批量下架
        </el-button>
        <el-button v-permission="'question:delete'" size="small" type="danger" plain icon="Delete" @click="batchDelete">
          批量删除
        </el-button>
      </div>

      <el-table
        v-loading="loading"
        :data="rows"
        row-key="id"
        empty-text="暂无匹配的题目，试试调整筛选条件"
        @selection-change="onSelectionChange"
      >
        <el-table-column type="selection" width="44" />
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column label="题目" min-width="220">
          <template #default="{ row }">
            <span class="stem-cell" :title="row.content" @click="openDetail(row as QuestionRowItem)">
              {{ row.content }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="stageName" label="阶段" width="105" show-overflow-tooltip />
        <el-table-column label="类型" width="64">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ TYPE_LABELS[row.type] ?? row.type }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="难度" width="64">
          <template #default="{ row }">{{ DIFFICULTY_LABELS[row.difficulty] ?? row.difficulty }}</template>
        </el-table-column>
        <el-table-column label="状态" width="84">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status).type" size="small">{{ statusTag(row.status).label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="创建时间" width="140">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="280">
          <template #default="{ row }">
            <div class="table-actions">
            <el-button link type="primary" icon="View" @click="openDetail(row as QuestionRowItem)">查看</el-button>
            <template v-if="row.status === 3">
              <el-button v-permission="'question:audit'" link type="success" icon="Check" @click="auditPass(row as QuestionRowItem)">
                通过
              </el-button>
              <el-button v-permission="'question:audit'" link type="warning" icon="Close" @click="openReject(row.id)">
                不通过
              </el-button>
            </template>
            <el-button
              v-else-if="row.status === 1"
              v-permission="'question:edit'"
              link
              type="warning"
              icon="ArrowDown"
              @click="offline(row as QuestionRowItem)"
            >下架</el-button>
            <el-button
              v-else-if="row.status === 2"
              v-permission="'question:edit'"
              link
              type="success"
              icon="ArrowUp"
              @click="online(row as QuestionRowItem)"
            >上架</el-button>
            <el-button
              v-else-if="row.status === 5"
              v-permission="'question:edit'"
              link
              type="primary"
              icon="RefreshLeft"
              @click="resubmit(row as QuestionRowItem)"
            >重新提交</el-button>
            <el-button
              v-permission="'question:edit'"
              link
              type="primary"
              icon="Edit"
              @click="openEdit(row as QuestionRowItem)"
            >编辑</el-button>
            <el-button
              v-permission="'question:delete'"
              link
              type="danger"
              icon="Delete"
              @click="removeRow(row as QuestionRowItem)"
            >删除</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </TablePanel>

    <!-- 新增 / 编辑题目 -->
    <el-dialog
      v-model="formVisible"
      :title="formMode === 'create' ? '新增题目' : '编辑题目'"
      width="800px"
      destroy-on-close
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="90px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="阶段" prop="stageId">
              <el-select v-model="form.stageId" placeholder="请选择阶段" filterable style="width: 100%">
                <el-option-group v-for="group in stats.stages" :key="group.subjectId" :label="group.subjectName">
                  <el-option v-for="stage in group.stages" :key="stage.id" :label="stage.name" :value="stage.id" />
                </el-option-group>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="题型">
              <el-select v-model="form.type" style="width: 100%" @change="onTypeChange">
                <el-option v-for="item in TYPE_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="难度">
              <el-select v-model="form.difficulty" style="width: 100%">
                <el-option v-for="item in DIFFICULTY_OPTIONS" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="题干" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :autosize="{ minRows: 3, maxRows: 10 }"
            maxlength="10000"
            show-word-limit
            placeholder="请输入题目内容"
          />
        </el-form-item>

        <el-form-item v-if="isChoice" label="选项">
          <div class="option-editor">
            <div v-for="(option, index) in form.options" :key="index" class="option-row">
              <span class="option-key">{{ optionKey(index) }}</span>
              <el-input v-model="option.text" maxlength="500" placeholder="选项内容" />
              <el-checkbox v-model="option.correct" @change="onCorrectChange(index)">正确</el-checkbox>
              <el-button
                link
                type="danger"
                icon="Delete"
                :disabled="form.options.length <= 2"
                @click="removeOption(index)"
              />
            </div>
            <el-button link type="primary" icon="Plus" :disabled="form.options.length >= 6" @click="addOption">
              添加选项（最多 6 项）
            </el-button>
          </div>
        </el-form-item>

        <el-form-item v-if="form.type === 3" label="判断题答案">
          <el-radio-group v-model="form.answerJudge">
            <el-radio value="正确">正确</el-radio>
            <el-radio value="错误">错误</el-radio>
          </el-radio-group>
        </el-form-item>

        <el-form-item v-if="form.type === 4" label="参考答案">
          <el-input
            v-model="form.answerShort"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 8 }"
            maxlength="10000"
            placeholder="选填，可留空"
          />
        </el-form-item>

        <el-form-item label="解析">
          <el-input
            v-model="form.analysis"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 6 }"
            maxlength="10000"
            placeholder="选填"
          />
        </el-form-item>
        <el-form-item label="标签">
          <el-input v-model="form.tags" maxlength="255" placeholder="多标签用逗号分隔，如：JavaSE基础,集合" />
        </el-form-item>
        <el-form-item label="状态">
          <span class="status-text">{{ form.statusLabel || '待审核' }}</span>
          <span class="status-hint">状态由审核流程控制，不可手动修改</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveQuestion">
          {{ formMode === 'create' ? '创建题目' : '保存修改' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 审核不通过 -->
    <el-dialog v-model="rejectVisible" title="审核不通过" width="460px">
      <el-input
        v-model="rejectReason"
        type="textarea"
        :rows="3"
        maxlength="255"
        show-word-limit
        placeholder="请填写驳回原因（必填）"
      />
      <template #footer>
        <el-button @click="rejectVisible = false">取消</el-button>
        <el-button type="danger" :loading="rejecting" @click="confirmReject">确认驳回</el-button>
      </template>
    </el-dialog>

    <!-- 批量审核 -->
    <el-dialog v-model="batchAuditVisible" title="批量审核" width="480px">
      <div class="batch-audit-summary">
        已选择 <b>{{ selectedRows.length }}</b> 道题目，其中
        <b>{{ selectedPendingCount }}</b> 道待审核；非待审核题目会被跳过。
      </div>
      <el-radio-group v-model="batchAuditPass" class="batch-audit-mode">
        <el-radio :value="true">审核通过</el-radio>
        <el-radio :value="false">审核不通过</el-radio>
      </el-radio-group>
      <el-input
        v-if="!batchAuditPass"
        v-model="batchAuditReason"
        type="textarea"
        :rows="3"
        maxlength="255"
        show-word-limit
        placeholder="请填写统一驳回原因（必填）"
      />
      <template #footer>
        <el-button @click="batchAuditVisible = false">取消</el-button>
        <el-button
          :type="batchAuditPass ? 'success' : 'danger'"
          :loading="batchAuditSubmitting"
          @click="submitBatchAudit"
        >
          {{ batchAuditPass ? '确认通过' : '确认驳回' }}
        </el-button>
      </template>
    </el-dialog>

    <!-- 详情 -->
    <el-dialog v-model="detailVisible" title="题目详情" width="780px">
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <el-descriptions :column="4" border>
            <el-descriptions-item label="阶段">{{ detail.stageName }}</el-descriptions-item>
            <el-descriptions-item label="题型">{{ TYPE_LABELS[detail.type] }}</el-descriptions-item>
            <el-descriptions-item label="难度">{{ DIFFICULTY_LABELS[detail.difficulty] }}</el-descriptions-item>
            <el-descriptions-item label="状态">
              <el-tag :type="statusTag(detail.status).type" size="small">{{ statusTag(detail.status).label }}</el-tag>
            </el-descriptions-item>
          </el-descriptions>
          <el-alert
            v-if="detail.rejectReason"
            type="error"
            :closable="false"
            show-icon
            :title="`驳回原因：${detail.rejectReason}`"
            class="detail-alert"
          />
          <div class="detail-section">
            <div class="detail-label">题干</div>
            <div class="detail-content">{{ detail.content }}</div>
          </div>
          <div v-if="detail.options.length" class="detail-section">
            <div class="detail-label">选项</div>
            <div class="detail-options">
              <div v-for="option in detail.options" :key="option.key" class="detail-option">
                <span class="option-key">{{ option.key }}</span>
                <span class="detail-option-text">{{ option.text }}</span>
                <el-tag v-if="option.correct" type="success" size="small">正确</el-tag>
              </div>
            </div>
          </div>
          <div v-if="detail.type === 3 || detail.type === 4" class="detail-section">
            <div class="detail-label">{{ detail.type === 3 ? '答案' : '参考答案' }}</div>
            <div class="detail-content pre">{{ detail.answer || '—' }}</div>
          </div>
          <div v-if="detail.analysis" class="detail-section">
            <div class="detail-label">解析</div>
            <div class="detail-content pre">{{ detail.analysis }}</div>
          </div>
          <div v-if="tagList(detail.tags).length" class="detail-section">
            <div class="detail-label">标签</div>
            <div class="stem-tags">
              <el-tag v-for="tag in tagList(detail.tags)" :key="tag" size="small" effect="plain">#{{ tag }}</el-tag>
            </div>
          </div>
          <div class="detail-stats">
            <div class="detail-stat"><b>{{ detail.doneCount }}</b><span>答题次数</span></div>
            <div class="detail-stat"><b>{{ detail.correctCount }}</b><span>正确次数</span></div>
            <div class="detail-stat"><b>{{ detail.accuracyRate }}%</b><span>正确率</span></div>
          </div>
        </template>
      </div>
      <template #footer>
        <template v-if="detail">
          <template v-if="detail.status === 3">
            <el-button v-permission="'question:audit'" type="success" @click="auditPass(detail)">通过</el-button>
            <el-button v-permission="'question:audit'" type="warning" @click="openReject(detail.id); detailVisible = false">
              不通过
            </el-button>
          </template>
          <el-button
            v-else-if="detail.status === 1"
            v-permission="'question:edit'"
            type="warning"
            @click="offline(detail)"
          >下架</el-button>
          <el-button
            v-else-if="detail.status === 2"
            v-permission="'question:edit'"
            type="success"
            @click="online(detail)"
          >上架</el-button>
          <el-button
            v-else-if="detail.status === 5"
            v-permission="'question:edit'"
            type="primary"
            @click="resubmit(detail)"
          >重新提交</el-button>
          <el-button v-permission="'question:edit'" @click="openEdit(detail)">编辑</el-button>
          <el-button v-permission="'question:delete'" type="danger" plain @click="removeRow(detail)">删除</el-button>
        </template>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 导入 -->
    <el-dialog v-model="importVisible" title="导入题目" width="760px" destroy-on-close @closed="resetImport">
      <template v-if="importStep === 'upload'">
        <div class="template-row">
          <span>首次导入？先下载标准模板填写（14 列，四类题型可混排）</span>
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
            <div class="el-upload__tip">支持 .xlsx / .xls，单文件 ≤ 5MB，单次 ≤ 500 道</div>
          </template>
        </el-upload>
        <div class="import-note">
          表头按列名识别，列顺序可变。必需列：学科、阶段、题干、题型、难度；可选列：选项A~F、正确答案、解析、标签。
          单/多选需至少 2 个选项，正确答案写 A~F；判断/简答的选项列留空或省略；任一行无效时整份文件将被拒绝。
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
          <div class="import-stat"><b class="success">{{ preview.validCount }}</b><span>有效题目</span></div>
          <div class="import-stat"><b class="warning">{{ preview.warningCount }}</b><span>警告行</span></div>
          <div class="import-stat"><b>{{ preview.totalCount }}</b><span>数据行</span></div>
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
        <div class="import-note">
          校验口径：任一行无效即整份拒绝导入，不写入任何数据；导入成功后题目状态为「待审核」。
        </div>
        <div class="dialog-footer">
          <el-button @click="backToUpload">重新上传</el-button>
          <el-button type="primary" :loading="importing" @click="confirmImport">
            确认导入 {{ preview.validCount }} 道题目
          </el-button>
        </div>
      </template>
    </el-dialog>
  </AdminPage>
</template>

<style scoped>
.bulk-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
  padding: 8px 12px;
  border-radius: 8px;
  background: var(--ys-bg-soft, #f8fafc);
  font-size: 13px;
}

.stem-cell {
  display: block;
  width: 100%;
  min-width: 0;
  color: var(--ys-text-1);
  cursor: pointer;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.stem-cell:hover {
  color: var(--ys-primary);
}

.stem-tags {
  display: flex;
  flex-shrink: 0;
  gap: 4px;
}

.table-actions {
  display: flex;
  align-items: center;
  gap: 0;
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
  font-size: 12px;
  margin-right: 2px;
}

.option-editor {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
}

.option-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.option-key {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  flex-shrink: 0;
  border-radius: 6px;
  background: #e0e7ff;
  color: #4f46e5;
  font-size: 12px;
  font-weight: 600;
}

.status-text {
  font-weight: 600;
}

.status-hint {
  margin-left: 10px;
  font-size: 12px;
  color: var(--ys-text-3);
}

.detail-body {
  min-height: 160px;
  max-height: 60vh;
  overflow-y: auto;
  padding-right: 4px;
}

.detail-alert {
  margin-top: 10px;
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

.detail-options {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.detail-option {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 6px 10px;
  border-radius: 6px;
  background: var(--ys-bg-soft, #f8fafc);
  font-size: 13px;
}

.detail-option-text {
  flex: 1;
  min-width: 0;
}

.detail-stats {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
  margin-top: 14px;
}

.detail-stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 10px;
  border-radius: 8px;
  background: var(--ys-bg-soft, #f8fafc);
}

.detail-stat b {
  font-size: 18px;
  color: var(--ys-text-1);
}

.detail-stat span {
  font-size: 12px;
  color: var(--ys-text-3);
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

.import-stat b.success { color: #16a34a; }
.import-stat b.warning { color: #d97706; }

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

.batch-audit-summary {
  margin-bottom: 16px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f8fafc;
  color: var(--ys-text-2, #475569);
  font-size: 13px;
  line-height: 1.7;
}

.batch-audit-summary b {
  color: var(--ys-text-1, #0f172a);
}

.batch-audit-mode {
  margin-bottom: 14px;
}
</style>
