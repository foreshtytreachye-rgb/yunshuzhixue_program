<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import AdminPage from '@/components/AdminPage.vue'
import FilterBar from '@/components/FilterBar.vue'
import TablePanel from '@/components/TablePanel.vue'
import {
  clearLogs,
  exportLogs,
  fetchLogDetail,
  fetchLogs,
  type OperationLogItem
} from '@/api/system'

const operationTypes = [
  { label: '全部类型', value: '' },
  { label: '登录', value: '登录' },
  { label: '新增/创建/上传', value: '新增|创建|上传' },
  { label: '修改/更新/编辑', value: '修改|更新|编辑' },
  { label: '删除', value: '删除' },
  { label: '禁用/启用', value: '禁用|启用' },
  { label: '其他', value: '其他' }
]

const loading = ref(false)
const exporting = ref(false)
const list = ref<OperationLogItem[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const filters = reactive<{
  keyword: string
  operationType: string
  dateRange: [string, string] | null
}>({ keyword: '', operationType: '', dateRange: null })

const detailVisible = ref(false)
const detail = ref<OperationLogItem | null>(null)

async function loadData(): Promise<void> {
  loading.value = true
  try {
    const result = await fetchLogs({
      keyword: filters.keyword || undefined,
      operationType: filters.operationType || undefined,
      startDate: filters.dateRange?.[0],
      endDate: filters.dateRange?.[1],
      page: page.value,
      pageSize: pageSize.value
    })
    list.value = result.list
    total.value = result.total
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

function search(): void {
  page.value = 1
  void loadData()
}

function resetFilters(): void {
  filters.keyword = ''
  filters.operationType = ''
  filters.dateRange = null
  page.value = 1
  void loadData()
}

async function openDetail(row: any): Promise<void> {
  try {
    detail.value = await fetchLogDetail(row.id)
    detailVisible.value = true
  } catch {
    // 拦截器已提示
  }
}

async function exportCsv(): Promise<void> {
  exporting.value = true
  try {
    const result = await exportLogs({
      keyword: filters.keyword || undefined,
      operationType: filters.operationType || undefined,
      startDate: filters.dateRange?.[0],
      endDate: filters.dateRange?.[1]
    })
    const url = URL.createObjectURL(result.blob)
    const anchor = document.createElement('a')
    anchor.href = url
    anchor.download = result.filename
    document.body.appendChild(anchor)
    anchor.click()
    anchor.remove()
    URL.revokeObjectURL(url)
    ElMessage.success('导出已开始')
  } catch {
    ElMessage.error('导出失败，请稍后重试')
  } finally {
    exporting.value = false
  }
}

async function clearAll(): Promise<void> {
  try {
    await ElMessageBox.confirm(
      '清空后将删除全部日志（物理删除），仅保留一条清空留痕记录，确定继续吗？',
      '清空日志',
      { type: 'warning', confirmButtonText: '清空' }
    )
    await clearLogs()
    ElMessage.success('日志已清空')
    page.value = 1
    await loadData()
  } catch {
    // 取消或失败
  }
}

onMounted(() => {
  void loadData()
})
</script>

<template>
  <AdminPage title="操作日志" description="审计全部管理端写操作、登录登出与数据导出。">
    <template #actions>
      <el-button :loading="exporting" @click="exportCsv" icon="Download">导出日志</el-button>
      <el-button type="danger" plain @click="clearAll" icon="Delete">清空日志</el-button>
    </template>

    <FilterBar>
      <el-input
        v-model="filters.keyword"
        placeholder="用户 / 操作 / 目标搜索"
        clearable
        @keyup.enter="search"
      />
      <el-select v-model="filters.operationType" placeholder="全部类型">
        <el-option
          v-for="item in operationTypes"
          :key="item.value"
          :label="item.label"
          :value="item.value"
        />
      </el-select>
      <el-date-picker
        v-model="filters.dateRange"
        type="daterange"
        value-format="YYYY-MM-DD"
        start-placeholder="开始日期"
        end-placeholder="结束日期"
        style="width: 260px"
      />
      <template #actions>
        <el-button type="primary" @click="search" icon="Search">查询</el-button>
        <el-button @click="resetFilters" icon="RefreshRight">重置</el-button>
      </template>
    </FilterBar>

    <TablePanel
      v-model:page="page"
      v-model:page-size="pageSize"
      title="日志列表"
      :total="total"
      @change="loadData"
    >
      <el-table v-loading="loading" :data="list" empty-text="暂无匹配的日志记录">
        <el-table-column label="时间" width="170">
          <template #default="{ row }">{{ row.createdAt || '—' }}</template>
        </el-table-column>
        <el-table-column prop="username" label="用户" width="120" />
        <el-table-column label="操作" width="110">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.action }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="目标" min-width="220">
          <template #default="{ row }">
            <span class="log-target-type">{{ row.targetType }}</span>
            <span>{{ row.targetName }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="ip" label="IP地址" width="140" />
        <el-table-column prop="id" label="日志ID" width="100" />
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)" icon="View">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TablePanel>

    <el-drawer v-model="detailVisible" title="日志详情" size="420px">
      <el-descriptions v-if="detail" :column="1" border>
        <el-descriptions-item label="日志 ID">{{ detail.id }}</el-descriptions-item>
        <el-descriptions-item label="操作用户">{{ detail.username }}</el-descriptions-item>
        <el-descriptions-item label="操作类型">{{ detail.action }}</el-descriptions-item>
        <el-descriptions-item label="对象类型">{{ detail.targetType }}</el-descriptions-item>
        <el-descriptions-item label="操作对象">{{ detail.targetName }}</el-descriptions-item>
        <el-descriptions-item label="IP 地址">{{ detail.ip }}</el-descriptions-item>
        <el-descriptions-item label="操作时间">{{ detail.createdAt }}</el-descriptions-item>
      </el-descriptions>
    </el-drawer>
  </AdminPage>
</template>

<style scoped>
.log-target-type {
  display: inline-block;
  margin-right: 8px;
  padding: 1px 7px;
  border-radius: 999px;
  background: #f1f5f9;
  color: var(--ys-text-3);
  font-size: 11px;
}
</style>
