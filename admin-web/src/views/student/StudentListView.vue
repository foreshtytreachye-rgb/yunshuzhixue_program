<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPage from '@/components/AdminPage.vue'
import FilterBar from '@/components/FilterBar.vue'
import TablePanel from '@/components/TablePanel.vue'
import { useSiteStore } from '@/store/site'
import {
  batchDeleteStudents,
  batchUpdateStudentStatus,
  deleteStudent,
  exportStudents,
  fetchStudentDetail,
  fetchStudentInterviews,
  fetchStudents,
  updateStudentStatus,
  type StudentDetail,
  type StudentInterviewItem,
  type StudentItem
} from '@/api/student'

const DIFFICULTY_LABELS: Record<number, string> = { 1: '简单', 2: '中等', 3: '困难' }
const INTERVIEW_PAGE_SIZE = 5

const site = useSiteStore()

const loading = ref(false)
const list = ref<StudentItem[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const selected = ref<StudentItem[]>([])
const tableRef = ref<{ clearSelection: () => void }>()
const exporting = ref(false)

const filters = reactive<{ keyword: string; status: number | undefined }>({
  keyword: '',
  status: undefined
})

async function loadList(): Promise<void> {
  loading.value = true
  try {
    const data = await fetchStudents({
      keyword: filters.keyword.trim() || undefined,
      status: filters.status,
      page: page.value,
      pageSize: pageSize.value
    })
    list.value = data.list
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
  filters.status = undefined
  page.value = 1
  void loadList()
}

function onSelectionChange(rows: StudentItem[]): void {
  selected.value = rows
}

function statusLabel(status: number): string {
  return status === 1 ? '已启用' : '已禁用'
}

function formatDateTime(value: string | null): string {
  return value ? value.slice(0, 16) : '—'
}

function avatarText(nickname: string): string {
  return nickname ? nickname.slice(0, 1).toUpperCase() : '学'
}

function difficultyLabel(value: number): string {
  return DIFFICULTY_LABELS[value] ?? `难度#${value}`
}

function formatScore(score: number | null): string {
  return score == null ? '-' : score.toFixed(1)
}

function scoreClass(score: number | null): string {
  if (score == null) return 'score-empty'
  if (score >= 8) return 'score-good'
  if (score >= 6) return 'score-mid'
  return 'score-low'
}

/* ---------------- 单个启用 / 禁用 ---------------- */

async function toggleStatus(row: StudentItem): Promise<void> {
  const nextStatus = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      nextStatus === 1
        ? `启用后学员「${row.nickname}」可恢复登录前台并继续学习。确定启用吗？`
        : `禁用后学员「${row.nickname}」将无法登录前台。确定禁用吗？`,
      nextStatus === 1 ? '启用学员' : '禁用学员',
      { type: 'warning', confirmButtonText: nextStatus === 1 ? '启用账号' : '禁用账号' }
    )
  } catch {
    return
  }
  try {
    await updateStudentStatus(row.id, nextStatus)
    ElMessage.success(nextStatus === 1 ? '学员已启用' : '学员已禁用')
    if (detail.value?.id === row.id) {
      await loadDetail(row.id)
    }
    await loadList()
  } catch {
    // 拦截器已提示
  }
}

/* ---------------- 删除 ---------------- */

async function remove(row: StudentItem): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `删除后学员「${row.nickname}」的账号将被逻辑删除，练习与面试明细保留但不再展示。确定删除吗？`,
      '删除学员',
      { type: 'warning', confirmButtonText: '删除学员' }
    )
  } catch {
    return
  }
  try {
    await deleteStudent(row.id)
    ElMessage.success('学员已删除')
    if (detail.value?.id === row.id) detailVisible.value = false
    if (list.value.length === 1 && page.value > 1) page.value -= 1
    await loadList()
  } catch {
    // 拦截器已提示
  }
}

/* ---------------- 批量操作 ---------------- */

async function batchStatus(status: number): Promise<void> {
  if (!selected.value.length) return
  const label = status === 1 ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(
      `确定批量${label}选中的 ${selected.value.length} 位学员吗？`,
      `批量${label}学员`,
      { type: 'warning', confirmButtonText: `批量${label}` }
    )
  } catch {
    return
  }
  try {
    await batchUpdateStudentStatus(selected.value.map((item) => item.id), status)
    ElMessage.success(`已批量${label} ${selected.value.length} 位学员`)
    tableRef.value?.clearSelection()
    selected.value = []
    await loadList()
  } catch {
    // 拦截器已提示
  }
}

async function batchRemove(): Promise<void> {
  if (!selected.value.length) return
  try {
    await ElMessageBox.confirm(
      `确定批量删除选中的 ${selected.value.length} 位学员吗？删除后账号不可恢复。`,
      '批量删除学员',
      { type: 'warning', confirmButtonText: '批量删除' }
    )
  } catch {
    return
  }
  try {
    await batchDeleteStudents(selected.value.map((item) => item.id))
    ElMessage.success(`已批量删除 ${selected.value.length} 位学员`)
    tableRef.value?.clearSelection()
    selected.value = []
    await loadList()
  } catch {
    // 拦截器已提示
  }
}

/* ---------------- 详情 ---------------- */

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<StudentDetail | null>(null)
const interviews = ref<StudentInterviewItem[]>([])
const interviewTotal = ref(0)
const interviewPage = ref(1)
const interviewLoading = ref(false)

async function loadDetail(id: number): Promise<void> {
  detailLoading.value = true
  try {
    detail.value = await fetchStudentDetail(id)
  } catch {
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

async function loadInterviews(id: number, currentPage: number): Promise<void> {
  interviewLoading.value = true
  try {
    const data = await fetchStudentInterviews(id, currentPage, INTERVIEW_PAGE_SIZE)
    interviews.value = data.list
    interviewTotal.value = data.total
    interviewPage.value = currentPage
  } catch {
    interviews.value = []
    interviewTotal.value = 0
  } finally {
    interviewLoading.value = false
  }
}

async function openDetail(row: StudentItem): Promise<void> {
  detailVisible.value = true
  detail.value = null
  interviews.value = []
  interviewTotal.value = 0
  interviewPage.value = 1
  await Promise.all([loadDetail(row.id), loadInterviews(row.id, 1)])
}

function changeInterviewPage(value: number): void {
  if (!detail.value) return
  void loadInterviews(detail.value.id, value)
}

/* ---------------- 导出 ---------------- */

async function handleExport(): Promise<void> {
  exporting.value = true
  try {
    await exportStudents({
      keyword: filters.keyword.trim() || undefined,
      status: filters.status
    })
    ElMessage.success('学员列表已导出')
  } catch {
    ElMessage.error('导出失败，请稍后重试')
  } finally {
    exporting.value = false
  }
}

onMounted(() => {
  void loadList()
})
</script>

<template>
  <AdminPage
    title="学员管理"
    description="管理前台注册学员的学习数据与账号状态；学员资料只读，仅可改状态与删除。"
  >
    <template #actions>
      <el-button
        v-permission="'student:view'"
        icon="Download"
        :loading="exporting"
        @click="handleExport"
      >导出</el-button>
    </template>

    <FilterBar>
      <el-input
        v-model="filters.keyword"
        placeholder="昵称 / 手机号搜索"
        clearable
        style="width: 240px"
        @keyup.enter="search"
      />
      <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 140px">
        <el-option label="已启用" :value="1" />
        <el-option label="已禁用" :value="0" />
      </el-select>
      <template #actions>
        <el-button type="primary" icon="Search" @click="search">查询</el-button>
        <el-button icon="RefreshRight" @click="resetFilters">重置</el-button>
      </template>
    </FilterBar>

    <div v-if="selected.length" class="bulk-bar">
      <span>已选 <b>{{ selected.length }}</b> 位学员</span>
      <div class="bulk-actions">
        <el-button
          v-permission="'student:edit'"
          size="small"
          icon="CircleCheck"
          @click="batchStatus(1)"
        >批量启用</el-button>
        <el-button
          v-permission="'student:edit'"
          size="small"
          icon="CircleClose"
          @click="batchStatus(0)"
        >批量禁用</el-button>
        <el-button
          v-permission="'student:delete'"
          size="small"
          type="danger"
          plain
          icon="Delete"
          @click="batchRemove"
        >批量删除</el-button>
      </div>
    </div>

    <TablePanel
      v-model:page="page"
      v-model:page-size="pageSize"
      title="学员列表"
      :total="total"
      @change="loadList"
    >
      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="list"
        empty-text="没有找到匹配的学员"
        @selection-change="onSelectionChange"
      >
        <el-table-column type="selection" width="46" />
        <el-table-column label="学员" min-width="200">
          <template #default="{ row }">
            <div class="student-cell">
              <span class="student-avatar">
                <img v-if="row.avatar || site.defaultAvatar" :src="row.avatar || site.defaultAvatar" alt="" />
                <template v-else>{{ avatarText(row.nickname) }}</template>
              </span>
              <div class="student-meta">
                <b class="student-name" @click="openDetail(row as StudentItem)">{{ row.nickname }}</b>
                <span>学员 ID #{{ row.id }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="mobile" label="手机号" width="130" />
        <el-table-column label="注册时间" width="160">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="学习天数" width="100">
          <template #default="{ row }">
            <b class="study-days">{{ row.studyDays }}</b>
            <span class="unit">天</span>
          </template>
        </el-table-column>
        <el-table-column label="刷题 · 面试" width="140">
          <template #default="{ row }">
            <span class="practice-text">{{ row.practiceCount }} 题 · {{ row.interviewCount }} 次</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right">
          <template #default="{ row }">
            <div class="table-actions">
              <el-button link type="primary" icon="View" @click="openDetail(row as StudentItem)">
                详情
              </el-button>
              <el-button
                v-permission="'student:edit'"
                link
                type="primary"
                :icon="row.status === 1 ? 'CircleClose' : 'CircleCheck'"
                @click="toggleStatus(row as StudentItem)"
              >{{ row.status === 1 ? '禁用' : '启用' }}</el-button>
              <el-button
                v-permission="'student:delete'"
                link
                type="danger"
                icon="Delete"
                @click="remove(row as StudentItem)"
              >删除</el-button>
            </div>
          </template>
        </el-table-column>
      </el-table>
    </TablePanel>

    <el-drawer v-model="detailVisible" title="学员详情" size="560px">
      <div v-loading="detailLoading" class="detail-body">
        <template v-if="detail">
          <div class="detail-profile">
            <span class="detail-avatar">
              <img v-if="detail.avatar || site.defaultAvatar" :src="detail.avatar || site.defaultAvatar" alt="" />
              <template v-else>{{ avatarText(detail.nickname) }}</template>
            </span>
            <div>
              <h3>{{ detail.nickname }}</h3>
              <div class="detail-tags">
                <el-tag :type="detail.status === 1 ? 'success' : 'info'" size="small">
                  {{ statusLabel(detail.status) }}
                </el-tag>
                <el-tag type="info" size="small" effect="plain">学员 ID #{{ detail.id }}</el-tag>
              </div>
              <div class="detail-meta">
                <span>{{ detail.mobile }}</span>
                <span>{{ detail.email || '未填写邮箱' }}</span>
              </div>
            </div>
          </div>

          <el-descriptions :column="2" border size="small">
            <el-descriptions-item label="注册时间">{{ formatDateTime(detail.createdAt) }}</el-descriptions-item>
            <el-descriptions-item label="最后登录">{{ formatDateTime(detail.lastLoginAt) }}</el-descriptions-item>
            <el-descriptions-item label="手机号">{{ detail.mobile }}</el-descriptions-item>
            <el-descriptions-item label="邮箱">{{ detail.email || '—' }}</el-descriptions-item>
          </el-descriptions>

          <h4 class="detail-section-title">学习统计</h4>
          <div class="study-stats">
            <div class="study-stat">
              <b>{{ detail.studyDays }}</b>
              <span>学习天数</span>
            </div>
            <div class="study-stat">
              <b>{{ detail.courseCount }}</b>
              <span>已学课程</span>
            </div>
            <div class="study-stat">
              <b>{{ detail.practiceCount }}</b>
              <span>刷题总数</span>
            </div>
            <div class="study-stat">
              <b>{{ detail.accuracyRate }}%</b>
              <span>正确率</span>
            </div>
          </div>

          <h4 class="detail-section-title">
            面试记录
            <el-tag type="info" size="small" effect="plain">累计 {{ detail.interviewCount }} 次</el-tag>
          </h4>
          <el-table
            v-loading="interviewLoading"
            :data="interviews"
            size="small"
            empty-text="该学员还没有 AI 面试记录"
          >
            <el-table-column label="面试时间" width="145">
              <template #default="{ row }">{{ formatDateTime(row.completedAt) }}</template>
            </el-table-column>
            <el-table-column prop="subjectName" label="学科" min-width="120" show-overflow-tooltip />
            <el-table-column label="难度" width="80">
              <template #default="{ row }">{{ difficultyLabel(row.difficulty) }}</template>
            </el-table-column>
            <el-table-column prop="questionCount" label="题数" width="70" />
            <el-table-column label="综合评分" width="90">
              <template #default="{ row }">
                <b :class="scoreClass(row.overallScore)">{{ formatScore(row.overallScore) }}</b>
              </template>
            </el-table-column>
          </el-table>
          <div v-if="interviewTotal > 0" class="interview-pager">
            <span class="pager-total">共 {{ interviewTotal }} 条</span>
            <el-pagination
              small
              layout="prev, pager, next"
              :total="interviewTotal"
              :page-size="INTERVIEW_PAGE_SIZE"
              :current-page="interviewPage"
              @current-change="changeInterviewPage"
            />
          </div>
        </template>
      </div>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
        <el-button
          v-permission="'student:edit'"
          :type="detail?.status === 1 ? 'danger' : 'primary'"
          :disabled="!detail"
          @click="detail && toggleStatus(detail)"
        >{{ detail?.status === 1 ? '禁用该学员' : '启用该学员' }}</el-button>
      </template>
    </el-drawer>
  </AdminPage>
</template>

<style scoped>
.student-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.student-avatar {
  display: inline-flex;
  width: 32px;
  height: 32px;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border-radius: 9px;
  background: #eef2ff;
  color: var(--ys-primary);
  font-size: 13px;
  font-weight: 700;
}

.student-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.student-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.4;
}

.student-meta b {
  font-size: 13px;
  font-weight: 600;
}

.student-name {
  cursor: pointer;
}

.student-name:hover {
  color: var(--ys-primary);
}

.student-meta span {
  color: var(--ys-text-3);
  font-size: 12px;
}

.study-days {
  font-size: 14px;
  color: var(--ys-text-1);
}

.unit {
  margin-left: 2px;
  font-size: 12px;
  color: var(--ys-text-3);
}

.practice-text {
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

.bulk-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 16px;
  margin-bottom: 14px;
  border: 1px solid #dbe2ff;
  border-radius: 10px;
  background: #f5f7ff;
  color: var(--ys-text-2);
  font-size: 13px;
}

.bulk-actions {
  display: flex;
  gap: 8px;
}

.detail-body {
  min-height: 220px;
}

.detail-profile {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 18px;
}

.detail-avatar {
  display: inline-flex;
  width: 54px;
  height: 54px;
  flex-shrink: 0;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border-radius: 14px;
  background: linear-gradient(135deg, #818cf8, #6366f1);
  color: #fff;
  font-size: 20px;
  font-weight: 700;
}

.detail-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.detail-profile h3 {
  margin: 0 0 6px;
  font-size: 18px;
}

.detail-tags {
  display: flex;
  gap: 6px;
  margin-bottom: 6px;
}

.detail-meta {
  display: flex;
  gap: 14px;
  font-size: 12px;
  color: var(--ys-text-3);
}

.detail-section-title {
  margin: 20px 0 10px;
  font-size: 14px;
}

.study-stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 10px;
}

.study-stat {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  padding: 12px 6px;
  border-radius: 10px;
  background: var(--ys-bg-soft, #f8fafc);
}

.study-stat b {
  font-size: 20px;
  color: var(--ys-text-1);
}

.study-stat span {
  font-size: 12px;
  color: var(--ys-text-3);
}

.interview-pager {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 10px;
}

.pager-total {
  font-size: 12px;
  color: var(--ys-text-3);
}

.score-good {
  color: #16a34a;
}

.score-mid {
  color: #d97706;
}

.score-low {
  color: #dc2626;
}

.score-empty {
  color: var(--ys-text-3);
}
</style>
