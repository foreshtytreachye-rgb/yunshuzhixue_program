<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ElMessage,
  ElMessageBox,
  type FormInstance,
  type FormRules
} from 'element-plus'
import AdminPage from '@/components/AdminPage.vue'
import {
  addRouteCourses,
  createRoute,
  deleteRoute,
  fetchRouteCandidates,
  fetchRouteCourseOptions,
  fetchRouteDetail,
  fetchRouteSubjects,
  fetchRoutes,
  removeRouteCourse,
  sortRouteCourses,
  updateRoute,
  updateRouteStatus,
  type RouteCandidateGroup,
  type RouteCard,
  type RouteCourseOption,
  type RouteDetail,
  type RoutePayload,
  type RouteSubjectOption
} from '@/api/route'

const EDUCATION_OPTIONS = ['大专及以上', '本科及以上', '硕士及以上', '不限']

const routeQuery = useRoute()
const router = useRouter()

const loading = ref(false)
const routes = ref<RouteCard[]>([])
const subjects = ref<RouteSubjectOption[]>([])

const view = ref<'list' | 'detail'>('list')
const detail = ref<RouteDetail | null>(null)
const detailLoading = ref(false)

async function loadList(): Promise<void> {
  loading.value = true
  try {
    routes.value = await fetchRoutes()
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

async function loadSubjects(): Promise<void> {
  try {
    subjects.value = await fetchRouteSubjects()
  } catch {
    // 拦截器已提示
  }
}

async function loadDetail(): Promise<void> {
  if (!detail.value) return
  detailLoading.value = true
  try {
    detail.value = await fetchRouteDetail(detail.value.id)
  } catch {
    view.value = 'list'
    detail.value = null
  } finally {
    detailLoading.value = false
  }
}

async function openDetail(route: RouteCard): Promise<void> {
  view.value = 'detail'
  detail.value = { ...route, courses: [] }
  await loadDetail()
  if (detail.value) {
    await loadList()
  }
}

function backToList(): void {
  view.value = 'list'
  detail.value = null
  void loadList()
}

function formatDuration(minutes: number): string {
  if (!minutes) return '—'
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  if (hours === 0) return `${rest} 分钟`
  return rest === 0 ? `${hours} 小时` : `${hours} 小时 ${rest} 分`
}

function educationText(value: string | null): string {
  return value || '不限'
}

/** B 站课程外链：由 BV 号生成，与课程库导入的播放链接一致。 */
function courseUrl(course: { bvid: string | null }): string {
  return course.bvid ? `https://www.bilibili.com/video/${course.bvid}` : ''
}

async function toggleStatus(route: RouteCard, value: string | number | boolean): Promise<void> {
  const status = value ? 1 : 0
  try {
    await updateRouteStatus(route.id, status)
    route.status = status
    route.statusLabel = status === 1 ? '启用' : '禁用'
    ElMessage.success(`路线「${route.name}」已${status === 1 ? '启用' : '禁用'}`)
    if (detail.value && detail.value.id === route.id) {
      detail.value.status = status
      detail.value.statusLabel = route.statusLabel
    }
  } catch {
    await loadList()
  }
}

async function removeRoute(route: RouteCard): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `删除路线「${route.name}」？将同时移除其课程关联，学员完成记录会保留。`,
      '删除学习路线',
      { type: 'warning', confirmButtonText: '删除路线', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await deleteRoute(route.id)
    ElMessage.success('学习路线已删除')
    if (detail.value && detail.value.id === route.id) {
      backToList()
    } else {
      await loadList()
    }
  } catch {
    // 拦截器已提示
  }
}

/* ---------------- 新建 / 编辑 ---------------- */

const formVisible = ref(false)
const formMode = ref<'create' | 'edit'>('create')
const editingId = ref<number | null>(null)
const saving = ref(false)
const formLoaded = ref(true)
const formRef = ref<FormInstance>()
const availableLoading = ref(false)
const availableCourses = ref<RouteCourseOption[]>([])
const availableKeyword = ref('')
const selectedCourses = ref<RouteCourseOption[]>([])
const initialCourseIds = ref<number[]>([])

const filteredAvailableCourses = computed(() => {
  const keyword = availableKeyword.value.trim().toLowerCase()
  if (!keyword) return availableCourses.value
  return availableCourses.value.filter((course) =>
    course.name.toLowerCase().includes(keyword) ||
    (course.bvid ?? '').toLowerCase().includes(keyword)
  )
})

const form = reactive({
  name: '',
  subjectId: 0,
  icon: '',
  targetEducation: '本科及以上' as string | null,
  description: '',
  status: 1
})

const formRules: FormRules = {
  name: [
    { required: true, message: '请输入路线名称', trigger: 'blur' },
    { max: 100, message: '路线名称不能超过 100 个字符', trigger: 'blur' }
  ],
  subjectId: [{ required: true, message: '请选择关联学科', trigger: 'change' }]
}

const formSubjectName = computed(
  () => subjects.value.find((item) => item.id === form.subjectId)?.name ?? '所选学科'
)

async function loadAvailableCourses(subjectId: number, filterSelected: boolean): Promise<void> {
  availableKeyword.value = ''
  if (!subjectId) {
    availableCourses.value = []
    return
  }
  availableLoading.value = true
  try {
    const data = await fetchRouteCourseOptions(subjectId)
    availableCourses.value = data.courses
    if (filterSelected) {
      const availableIds = new Set(data.courses.map((course) => course.courseId))
      selectedCourses.value = selectedCourses.value.filter((course) => availableIds.has(course.courseId))
    }
  } catch {
    availableCourses.value = []
  } finally {
    availableLoading.value = false
  }
}

function openCreate(): void {
  formMode.value = 'create'
  editingId.value = null
  form.name = ''
  form.subjectId = subjects.value[0]?.id ?? 0
  form.icon = ''
  form.targetEducation = '本科及以上'
  form.description = ''
  form.status = 1
  selectedCourses.value = []
  initialCourseIds.value = []
  formLoaded.value = true
  formVisible.value = true
  void nextTick(() => formRef.value?.clearValidate())
  void loadAvailableCourses(form.subjectId, false)
}

async function openEdit(route: RouteCard): Promise<void> {
  formMode.value = 'edit'
  editingId.value = route.id
  form.name = route.name
  form.subjectId = route.subjectId
  form.icon = route.icon ?? ''
  form.targetEducation = route.targetEducation ?? '不限'
  form.description = route.description ?? ''
  form.status = route.status
  selectedCourses.value = []
  initialCourseIds.value = []
  formLoaded.value = false
  formVisible.value = true
  void nextTick(() => formRef.value?.clearValidate())
  const [detailData] = await Promise.all([
    fetchRouteDetail(route.id).catch(() => null),
    loadAvailableCourses(route.subjectId, false)
  ])
  if (detailData) {
    selectedCourses.value = detailData.courses.map((course) => ({
      courseId: course.courseId,
      name: course.name,
      bvid: course.bvid,
      durationMinutes: course.durationMinutes
    }))
    initialCourseIds.value = detailData.courses.map((course) => course.courseId)
    formLoaded.value = true
  } else {
    formLoaded.value = false
    ElMessage.warning('路线课程加载失败，请关闭后重试')
  }
}

function onSubjectChange(): void {
  void loadAvailableCourses(form.subjectId, true)
}

function isSelected(courseId: number): boolean {
  return selectedCourses.value.some((course) => course.courseId === courseId)
}

function toggleCourse(course: RouteCourseOption): void {
  const index = selectedCourses.value.findIndex((item) => item.courseId === course.courseId)
  if (index >= 0) {
    selectedCourses.value.splice(index, 1)
  } else {
    selectedCourses.value.push({ ...course })
  }
}

function moveCourse(index: number, delta: number): void {
  const target = index + delta
  if (target < 0 || target >= selectedCourses.value.length) return
  const list = selectedCourses.value
  ;[list[index], list[target]] = [list[target], list[index]]
}

function removeSelectedCourse(courseId: number): void {
  selectedCourses.value = selectedCourses.value.filter((course) => course.courseId !== courseId)
}

async function syncEditCourses(routeId: number, targetIds: number[]): Promise<void> {
  const targetSet = new Set(targetIds)
  const initialSet = new Set(initialCourseIds.value)
  const removeIds = initialCourseIds.value.filter((id) => !targetSet.has(id))
  const addIds = targetIds.filter((id) => !initialSet.has(id))
  try {
    for (const courseId of removeIds) {
      await removeRouteCourse(routeId, courseId)
    }
    if (addIds.length) {
      await addRouteCourses(routeId, addIds)
    }
    if (targetIds.length) {
      await sortRouteCourses(routeId, targetIds)
    }
  } catch {
    ElMessage.warning('基本信息已保存，但课程编排失败，请到课程管理页重试')
  }
}

async function saveRoute(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  if (!form.subjectId) {
    ElMessage.warning('请选择关联学科')
    return
  }
  if (formMode.value === 'edit' && !formLoaded.value) {
    ElMessage.error('路线课程尚未加载成功，请关闭弹窗后重试')
    return
  }
  const payload: RoutePayload = {
    name: form.name.trim(),
    subjectId: form.subjectId,
    icon: form.icon.trim() || null,
    targetEducation: form.targetEducation?.trim() || null,
    description: form.description.trim() || null,
    status: form.status
  }
  const courseIds = selectedCourses.value.map((course) => course.courseId)
  saving.value = true
  try {
    if (formMode.value === 'create') {
      const created = await createRoute(payload)
      if (courseIds.length) {
        try {
          await addRouteCourses(created.id, courseIds)
          await sortRouteCourses(created.id, courseIds)
        } catch {
          ElMessage.warning('路线已保存，但课程编排失败，请到课程管理页重试')
        }
      }
      ElMessage.success('学习路线已创建')
    } else if (editingId.value != null) {
      await updateRoute(editingId.value, payload)
      await syncEditCourses(editingId.value, courseIds)
      ElMessage.success('学习路线已更新')
    }
    formVisible.value = false
    await loadList()
    if (view.value === 'detail' && detail.value && detail.value.id === editingId.value) {
      await loadDetail()
    }
  } catch {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

/* ---------------- 详情：课程排序 / 移除 ---------------- */

const sorting = ref(false)

async function moveDetailCourse(index: number, delta: number): Promise<void> {
  if (!detail.value || sorting.value) return
  const target = index + delta
  const courses = detail.value.courses.slice()
  if (target < 0 || target >= courses.length) return
  ;[courses[index], courses[target]] = [courses[target], courses[index]]
  sorting.value = true
  try {
    await sortRouteCourses(detail.value.id, courses.map((course) => course.courseId))
    await loadDetail()
  } catch {
    // 拦截器已提示
  } finally {
    sorting.value = false
  }
}

async function removeDetailCourse(courseId: number, courseName: string): Promise<void> {
  if (!detail.value) return
  try {
    await ElMessageBox.confirm(
      `从路线中移除课程「${courseName}」？`,
      '移除课程',
      { type: 'warning', confirmButtonText: '移除', cancelButtonText: '取消' }
    )
  } catch {
    return
  }
  try {
    await removeRouteCourse(detail.value.id, courseId)
    ElMessage.success('课程已从路线中移除')
    await loadDetail()
    await loadList()
  } catch {
    // 拦截器已提示
  }
}

/* ---------------- 详情：从课程库添加 ---------------- */

const addVisible = ref(false)
const candidatesLoading = ref(false)
const adding = ref(false)
const candidateGroups = ref<RouteCandidateGroup[]>([])
const candidateKeyword = ref('')
const selectedCandidateIds = ref<number[]>([])

const filteredCandidateGroups = computed(() => {
  const keyword = candidateKeyword.value.trim()
  return candidateGroups.value
    .map((group) => ({
      ...group,
      courses: group.courses.filter((course) => !keyword || course.name.includes(keyword))
    }))
    .filter((group) => group.courses.length)
})

const availableCandidateCount = computed(() =>
  filteredCandidateGroups.value.reduce(
    (sum, group) => sum + group.courses.filter((course) => !course.added).length,
    0
  )
)

async function openAddDialog(): Promise<void> {
  if (!detail.value) return
  addVisible.value = true
  candidatesLoading.value = true
  candidateKeyword.value = ''
  selectedCandidateIds.value = []
  candidateGroups.value = []
  try {
    const data = await fetchRouteCandidates(detail.value.id)
    candidateGroups.value = data.groups
  } catch {
    // 拦截器已提示
  } finally {
    candidatesLoading.value = false
  }
}

function toggleCandidate(courseId: number): void {
  const index = selectedCandidateIds.value.indexOf(courseId)
  if (index >= 0) {
    selectedCandidateIds.value.splice(index, 1)
  } else {
    selectedCandidateIds.value.push(courseId)
  }
}

async function confirmAddCourses(): Promise<void> {
  if (!detail.value) return
  if (!selectedCandidateIds.value.length) {
    ElMessage.warning('请先勾选要添加的课程')
    return
  }
  adding.value = true
  try {
    const result = await addRouteCourses(detail.value.id, [...selectedCandidateIds.value])
    const skipped = result.skippedCount ? `，跳过 ${result.skippedCount} 门已添加课程` : ''
    ElMessage.success(`已添加 ${result.addedCount} 门课程${skipped}`)
    addVisible.value = false
    await loadDetail()
    await loadList()
  } catch {
    // 拦截器已提示
  } finally {
    adding.value = false
  }
}

/* ---------------- 学员视角预览 ---------------- */

const previewVisible = ref(false)
const previewLoading = ref(false)
const previewData = ref<RouteDetail | null>(null)

async function openPreview(route: RouteCard): Promise<void> {
  previewVisible.value = true
  previewLoading.value = true
  previewData.value = null
  try {
    previewData.value = await fetchRouteDetail(route.id)
  } catch {
    previewVisible.value = false
  } finally {
    previewLoading.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadList(), loadSubjects()])
  // 数据看板「创建新路线」快捷操作：进入本页后自动打开新建弹窗
  if (routeQuery.query.create === '1') {
    openCreate()
    void router.replace({ query: {} })
  }
})
</script>

<template>
  <AdminPage
    v-if="view === 'detail'"
    :title="detail ? `${detail.name} - 课程管理` : '课程管理'"
    description="维护路线课程与学习顺序，课程来自 B 站课程库。"
  >
    <template #actions>
      <el-button icon="ArrowLeft" @click="backToList">返回列表</el-button>
      <el-button
        v-permission="'route:edit'"
        type="primary"
        icon="Plus"
        @click="openAddDialog"
      >
        从课程库添加
      </el-button>
    </template>

    <div v-loading="detailLoading">
      <el-card v-if="detail" class="detail-card" shadow="never">
        <el-descriptions :column="4" border>
          <el-descriptions-item label="关联学科">{{ detail.subjectName }}</el-descriptions-item>
          <el-descriptions-item label="路线状态">
            <el-tag :type="detail.status === 1 ? 'success' : 'info'" size="small">
              {{ detail.statusLabel }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="适合学历">{{ educationText(detail.targetEducation) }}</el-descriptions-item>
          <el-descriptions-item label="课程 / 总时长">
            {{ detail.courseCount }} 门 · {{ formatDuration(detail.totalDurationMinutes) }}
          </el-descriptions-item>
        </el-descriptions>
        <p class="detail-desc">{{ detail.description || '暂无路线描述' }}</p>
      </el-card>

      <el-card v-if="detail" class="detail-table" shadow="never">
        <div class="panel-head">
          <b>路线课程</b>
          <span class="text-muted">按学习顺序排列，序号由当前顺序生成</span>
        </div>
        <el-table :data="detail.courses" empty-text="暂无课程，点击右上角从课程库添加">
          <el-table-column label="序号" width="70">
            <template #default="{ $index }">{{ $index + 1 }}</template>
          </el-table-column>
          <el-table-column label="BV号" width="150">
            <template #default="{ row }">
              <span class="mono">{{ row.bvid || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="name" label="课程名称" min-width="260" show-overflow-tooltip />
          <el-table-column label="时长" width="130">
            <template #default="{ row }">{{ formatDuration(row.durationMinutes) }}</template>
          </el-table-column>
          <el-table-column label="排序" width="120">
            <template #default="{ $index }">
              <el-button
                v-permission="'route:edit'"
                link
                icon="ArrowUp"
                :disabled="$index === 0 || sorting"
                @click="moveDetailCourse($index, -1)"
              />
              <el-button
                v-permission="'route:edit'"
                link
                icon="ArrowDown"
                :disabled="$index === detail.courses.length - 1 || sorting"
                @click="moveDetailCourse($index, 1)"
              />
            </template>
          </el-table-column>
          <el-table-column label="操作" width="100" fixed="right">
            <template #default="{ row }">
              <el-button
                v-permission="'route:edit'"
                link
                type="danger"
                icon="Delete"
                @click="removeDetailCourse(row.courseId, row.name)"
              >
                移除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </el-card>
    </div>
  </AdminPage>

  <AdminPage
    v-else
    title="学习路线管理"
    description="按学科编排课程顺序，为学员提供清晰的学习路径。"
  >
    <template #actions>
      <el-button icon="RefreshRight" @click="loadList">刷新</el-button>
      <el-button v-permission="'route:add'" type="primary" icon="Plus" @click="openCreate">
        新建路线
      </el-button>
    </template>

    <div v-loading="loading" class="route-grid">
      <el-card v-for="route in routes" :key="route.id" class="route-card" shadow="never">
        <div class="route-head">
          <div class="route-title route-title-clickable" title="点击预览路线" @click="openPreview(route)">
            <span class="route-icon">{{ route.icon || '🚀' }}</span>
            <b :title="route.name">{{ route.name }}</b>
          </div>
          <el-tag :type="route.status === 1 ? 'success' : 'info'" size="small">
            {{ route.statusLabel }}
          </el-tag>
        </div>
        <div class="route-meta">
          <span>{{ route.subjectName }}</span>
          <span>适合学历：{{ educationText(route.targetEducation) }}</span>
          <span>{{ route.courseCount }} 门课程</span>
          <span>{{ formatDuration(route.totalDurationMinutes) }}</span>
        </div>
        <p class="route-desc">{{ route.description || '暂无路线描述' }}</p>
        <div class="route-preview">
          <div v-for="(course, index) in route.coursePreview" :key="course.courseId" class="preview-row">
            <span class="preview-index">{{ index + 1 }}</span>
            <span class="preview-name" :title="course.name">{{ course.name }}</span>
          </div>
          <div v-if="!route.coursePreview.length" class="preview-empty">暂无课程</div>
          <div v-else-if="route.courseCount > route.coursePreview.length" class="preview-more">
            还有 {{ route.courseCount - route.coursePreview.length }} 门课程…
          </div>
        </div>
        <div class="route-footer">
          <el-button link icon="View" @click="openPreview(route)">预览</el-button>
          <el-button v-permission="'route:edit'" link type="primary" icon="Edit" @click="openEdit(route)">
            编辑
          </el-button>
          <el-button link icon="Management" @click="openDetail(route)">课程管理</el-button>
          <el-button
            v-permission="'route:delete'"
            link
            type="danger"
            icon="Delete"
            @click="removeRoute(route)"
          >
            删除
          </el-button>
          <el-switch
            v-permission="'route:edit'"
            class="route-switch"
            :model-value="route.status === 1"
            @change="(value) => toggleStatus(route, value)"
          />
        </div>
      </el-card>

      <div v-if="!loading && !routes.length" class="route-empty">
        <el-empty description="暂无学习路线，点击上方新建路线创建一条">
          <el-button v-permission="'route:add'" type="primary" icon="Plus" @click="openCreate">
            新建路线
          </el-button>
        </el-empty>
      </div>
    </div>
  </AdminPage>

  <!-- 新建 / 编辑 -->
  <el-dialog
    v-model="formVisible"
    :title="formMode === 'create' ? '新建学习路线' : '编辑学习路线'"
    width="900px"
    destroy-on-close
  >
    <el-form ref="formRef" :model="form" :rules="formRules" label-width="96px">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="路线名称" prop="name">
            <el-input v-model="form.name" maxlength="100" show-word-limit placeholder="如：AI 智能体工程师进阶路线" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="关联学科" prop="subjectId">
            <el-select v-model="form.subjectId" placeholder="请选择学科" style="width: 100%" @change="onSubjectChange">
              <el-option v-for="subject in subjects" :key="subject.id" :label="subject.name" :value="subject.id" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="路线图标">
            <el-input v-model="form.icon" maxlength="50" placeholder="选填，如 🚀" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="适合学历">
            <el-select
              v-model="form.targetEducation"
              filterable
              allow-create
              clearable
              placeholder="请选择或输入"
              style="width: 100%"
            >
              <el-option v-for="item in EDUCATION_OPTIONS" :key="item" :label="item" :value="item" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>
      <el-form-item label="路线描述">
        <el-input
          v-model="form.description"
          type="textarea"
          :rows="2"
          maxlength="1000"
          show-word-limit
          placeholder="说明适合人群与学习目标"
        />
      </el-form-item>
      <el-form-item label="路线状态">
        <el-switch
          v-model="form.status"
          :active-value="1"
          :inactive-value="0"
          active-text="启用"
          inactive-text="禁用"
          inline-prompt
        />
        <span class="status-hint">仅影响学员端可见性，0 门课程也可启用</span>
      </el-form-item>

      <div class="picker-head">
        <b>路线课程</b>
        <span class="text-muted">从「{{ formSubjectName }}」的课程库中勾选，右侧可调整顺序</span>
      </div>
      <div class="route-picker">
        <div class="picker-col">
          <div class="picker-title">
            <span>可选课程</span>
            <span class="text-muted">
              {{ availableKeyword.trim() ? `${filteredAvailableCourses.length} / ${availableCourses.length}` : availableCourses.length }} 门
            </span>
          </div>
          <div class="picker-search">
            <el-input
              v-model="availableKeyword"
              size="small"
              placeholder="搜索课程名称 / BV 号"
              clearable
            />
          </div>
          <div v-loading="availableLoading" class="picker-list">
            <div
              v-for="course in filteredAvailableCourses"
              :key="course.courseId"
              class="picker-row"
              :class="{ picked: isSelected(course.courseId) }"
              @click="toggleCourse(course)"
            >
              <el-checkbox :model-value="isSelected(course.courseId)" @click.stop @change="toggleCourse(course)" />
              <span class="picker-name" :title="course.name">{{ course.name }}</span>
              <span class="picker-duration">{{ formatDuration(course.durationMinutes) }}</span>
            </div>
            <el-empty
              v-if="!availableLoading && !filteredAvailableCourses.length"
              :description="availableKeyword.trim() ? '没有匹配的课程' : '该学科暂无可选课程'"
              :image-size="60"
            />
          </div>
        </div>
        <div class="picker-col">
          <div class="picker-title">
            <span>已选课程</span>
            <span class="text-muted">{{ selectedCourses.length }} 门 · 可排序</span>
          </div>
          <div class="picker-list">
            <div v-for="(course, index) in selectedCourses" :key="course.courseId" class="picker-row selected">
              <span class="selected-index">{{ index + 1 }}</span>
              <span class="picker-name" :title="course.name">{{ course.name }}</span>
              <span class="selected-actions">
                <el-button link icon="ArrowUp" :disabled="index === 0" @click.stop="moveCourse(index, -1)" />
                <el-button
                  link
                  icon="ArrowDown"
                  :disabled="index === selectedCourses.length - 1"
                  @click.stop="moveCourse(index, 1)"
                />
                <el-button link type="danger" icon="Close" @click.stop="removeSelectedCourse(course.courseId)" />
              </span>
            </div>
            <el-empty
              v-if="!selectedCourses.length"
              description="从左侧勾选课程"
              :image-size="60"
            />
          </div>
        </div>
      </div>
    </el-form>
    <template #footer>
      <el-button @click="formVisible = false">取消</el-button>
      <el-button type="primary" :loading="saving" @click="saveRoute">
        {{ formMode === 'create' ? '创建路线' : '保存修改' }}
      </el-button>
    </template>
  </el-dialog>

  <!-- 从课程库添加 -->
  <el-dialog v-model="addVisible" title="从课程库添加课程" width="780px" destroy-on-close>
    <el-input
      v-model="candidateKeyword"
      placeholder="搜索课程名称"
      clearable
      style="margin-bottom: 12px"
    />
    <div v-loading="candidatesLoading" class="candidate-groups">
      <div v-for="group in filteredCandidateGroups" :key="group.subjectId ?? 'other'" class="candidate-group">
        <div class="candidate-head">
          <b>{{ group.subjectName }}</b>
          <el-tag v-if="group.mainSubject" type="primary" size="small">本学科</el-tag>
          <span v-else class="text-muted">跨学科补充</span>
          <span class="candidate-count">
            {{ group.courses.filter((course) => !course.added).length }} 门可选
          </span>
        </div>
        <div class="candidate-list">
          <label
            v-for="course in group.courses"
            :key="course.courseId"
            class="candidate-row"
            :class="{ added: course.added }"
          >
            <el-checkbox
              :model-value="selectedCandidateIds.includes(course.courseId)"
              :disabled="course.added"
              @change="toggleCandidate(course.courseId)"
            />
            <span class="candidate-name" :title="course.name">{{ course.name }}</span>
            <span class="candidate-bv">{{ course.bvid || '—' }}</span>
            <span class="candidate-duration">{{ formatDuration(course.durationMinutes) }}</span>
            <el-tag v-if="course.added" type="info" size="small">已添加</el-tag>
          </label>
        </div>
      </div>
      <el-empty
        v-if="!candidatesLoading && !filteredCandidateGroups.length"
        description="没有匹配的课程"
      />
      <div class="candidate-tip">
        已在本路线中的课程不可重复选择；共 {{ availableCandidateCount }} 门可选课程。
      </div>
    </div>
    <template #footer>
      <el-button @click="addVisible = false">取消</el-button>
      <el-button type="primary" :loading="adding" @click="confirmAddCourses">
        添加选中课程（{{ selectedCandidateIds.length }}）
      </el-button>
    </template>
  </el-dialog>

  <!-- 学员视角预览 -->
  <el-dialog v-model="previewVisible" title="路线预览（学员视角）" width="640px">
    <div v-loading="previewLoading" class="preview-dialog">
      <template v-if="previewData">
        <h3 class="preview-title">{{ previewData.icon || '🚀' }} {{ previewData.name }}</h3>
        <div class="preview-meta">
          {{ previewData.subjectName }} · 适合学历：{{ educationText(previewData.targetEducation) }} ·
          {{ previewData.courseCount }} 门课程 · {{ formatDuration(previewData.totalDurationMinutes) }}
        </div>
        <p class="preview-desc">{{ previewData.description || '暂无路线描述' }}</p>
        <div v-if="previewData.courses.length" class="preview-syllabus">
          <div v-for="(course, index) in previewData.courses" :key="course.courseId" class="syllabus-row">
            <span class="syllabus-index">{{ index + 1 }}</span>
            <a
              v-if="courseUrl(course)"
              class="syllabus-name syllabus-link"
              :href="courseUrl(course)"
              target="_blank"
              rel="noopener noreferrer"
              :title="`去 B 站学习：${course.name}`"
            >
              {{ course.name }}
              <span class="link-arrow">↗</span>
            </a>
            <span v-else class="syllabus-name">{{ course.name }}</span>
            <span class="syllabus-bv">{{ course.bvid || '—' }}</span>
            <span class="syllabus-duration">{{ formatDuration(course.durationMinutes) }}</span>
          </div>
        </div>
        <el-empty v-else description="暂无课程" :image-size="60" />
      </template>
    </div>
  </el-dialog>
</template>

<style scoped>
.route-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(380px, 1fr));
  gap: 16px;
  min-height: 160px;
}

.route-empty {
  grid-column: 1 / -1;
}

.route-card {
  border-radius: 12px;
}

.route-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}

.route-title {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.route-title-clickable {
  cursor: pointer;
}

.route-title-clickable:hover b {
  color: var(--ys-primary);
}

.route-title b {
  font-size: 15px;
  color: var(--ys-text-1);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.route-icon {
  font-size: 18px;
}

.route-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 14px;
  margin-top: 10px;
  font-size: 12px;
  color: var(--ys-text-3);
}

.route-desc {
  margin: 10px 0 0;
  font-size: 13px;
  color: var(--ys-text-2);
  line-height: 1.6;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.route-preview {
  margin-top: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: var(--ys-bg-soft, #f8fafc);
}

.preview-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 3px 0;
  font-size: 12px;
  color: var(--ys-text-2);
}

.preview-index {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  flex-shrink: 0;
  border-radius: 50%;
  background: #e0e7ff;
  color: #4f46e5;
  font-size: 11px;
}

.preview-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.preview-empty,
.preview-more {
  font-size: 12px;
  color: var(--ys-text-3);
}

.preview-more {
  margin-top: 4px;
}

.route-footer {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid var(--ys-border, #eef2f7);
}

.route-switch {
  margin-left: auto;
}

.detail-card {
  border-radius: 12px;
}

.detail-desc {
  margin: 12px 0 0;
  font-size: 13px;
  color: var(--ys-text-2);
  line-height: 1.7;
}

.detail-table {
  margin-top: 16px;
  border-radius: 12px;
}

.panel-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin-bottom: 12px;
}

.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 12px;
  color: var(--ys-text-2);
}

.text-muted {
  color: var(--ys-text-3);
  font-size: 12px;
}

.picker-head {
  display: flex;
  align-items: baseline;
  gap: 10px;
  margin: 6px 0 10px;
  padding-top: 12px;
  border-top: 1px solid var(--ys-border, #eef2f7);
}

.route-picker {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.picker-col {
  border: 1px solid var(--ys-border, #e5e7eb);
  border-radius: 10px;
  overflow: hidden;
}

.picker-title {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 12px;
  background: var(--ys-bg-soft, #f8fafc);
  font-size: 13px;
  font-weight: 600;
}

.picker-list {
  height: 260px;
  overflow-y: auto;
  padding: 4px;
}

.picker-search {
  padding: 8px 8px 0;
}

.picker-row {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 7px 8px;
  border-radius: 6px;
  font-size: 12px;
  cursor: pointer;
}

.picker-row:hover {
  background: #f5f7ff;
}

.picker-row.picked {
  background: #eef2ff;
}

.picker-row.selected {
  cursor: default;
  background: var(--ys-bg-soft, #f8fafc);
  margin-bottom: 4px;
}

.picker-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  color: var(--ys-text-2);
}

.picker-duration {
  color: var(--ys-text-3);
  font-size: 11px;
  flex-shrink: 0;
}

.selected-index {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  border-radius: 6px;
  background: #e0e7ff;
  color: #4f46e5;
  font-size: 11px;
  flex-shrink: 0;
}

.selected-actions {
  display: inline-flex;
  align-items: center;
  gap: 0;
  flex-shrink: 0;
}

.status-hint {
  margin-left: 10px;
  font-size: 12px;
  color: var(--ys-text-3);
}

.candidate-groups {
  display: flex;
  flex-direction: column;
  gap: 14px;
  max-height: 440px;
  overflow-y: auto;
}

.candidate-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
  font-size: 13px;
}

.candidate-count {
  margin-left: auto;
  font-size: 12px;
  color: var(--ys-text-3);
}

.candidate-list {
  border: 1px solid var(--ys-border, #eef2f7);
  border-radius: 8px;
  overflow: hidden;
}

.candidate-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 7px 10px;
  font-size: 12px;
  border-bottom: 1px solid var(--ys-border, #f3f5f9);
  cursor: pointer;
}

.candidate-row:last-child {
  border-bottom: none;
}

.candidate-row.added {
  opacity: 0.55;
  cursor: not-allowed;
}

.candidate-name {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.candidate-bv {
  width: 130px;
  color: var(--ys-text-3);
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.candidate-duration {
  width: 90px;
  color: var(--ys-text-3);
}

.candidate-tip {
  font-size: 12px;
  color: var(--ys-text-3);
}

.preview-dialog {
  min-height: 120px;
}

.preview-title {
  margin: 0 0 8px;
  font-size: 18px;
  color: var(--ys-text-1);
}

.preview-meta {
  font-size: 12px;
  color: var(--ys-text-3);
}

.preview-desc {
  margin: 10px 0;
  font-size: 13px;
  color: var(--ys-text-2);
  line-height: 1.7;
}

.preview-syllabus {
  border: 1px solid var(--ys-border, #eef2f7);
  border-radius: 10px;
  overflow: hidden;
}

.syllabus-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 12px;
  font-size: 13px;
  border-bottom: 1px solid var(--ys-border, #f3f5f9);
}

.syllabus-row:last-child {
  border-bottom: none;
}

.syllabus-index {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  border-radius: 6px;
  background: #e0e7ff;
  color: #4f46e5;
  font-size: 11px;
  flex-shrink: 0;
}

.syllabus-name {
  flex: 1;
  min-width: 0;
}

.syllabus-link {
  color: var(--ys-text-1);
  text-decoration: none;
  cursor: pointer;
}

.syllabus-link:hover {
  color: var(--ys-primary);
  text-decoration: underline;
}

.link-arrow {
  font-size: 11px;
  color: var(--ys-primary);
}

.syllabus-bv {
  width: 130px;
  color: var(--ys-text-3);
  font-size: 11px;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.syllabus-duration {
  color: var(--ys-text-3);
  font-size: 12px;
}
</style>
