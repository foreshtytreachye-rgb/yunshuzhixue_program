<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormItemRule, type FormRules } from 'element-plus'
import AdminPage from '@/components/AdminPage.vue'
import FilterBar from '@/components/FilterBar.vue'
import TablePanel from '@/components/TablePanel.vue'
import {
  batchDeleteUsers,
  batchUserStatus,
  createUser,
  deleteUser,
  fetchRoleOptions,
  fetchUserDetail,
  fetchUsers,
  resetUserPassword,
  updateUser,
  type AdminUserDetail,
  type AdminUserItem,
  type RoleOption
} from '@/api/system'
import { useUserStore } from '@/store/user'
import { useSiteStore } from '@/store/site'

const userStore = useUserStore()
const site = useSiteStore()
const currentId = computed(() => userStore.profile?.id)

const loading = ref(false)
const list = ref<AdminUserItem[]>([])
const total = ref(0)
const page = ref(1)
const pageSize = ref(10)
const selected = ref<AdminUserItem[]>([])
const tableRef = ref<{ clearSelection: () => void }>()
const roleOptions = ref<RoleOption[]>([])
const filters = reactive<{ keyword: string; roleId?: number; status?: number }>({
  keyword: '', roleId: undefined, status: undefined
})

const dialogVisible = ref(false)
const mode = ref<'create' | 'edit'>('create')
const editingId = ref<number | null>(null)
const editingBuiltin = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({
  username: '', mobile: '', email: '',
  roleId: undefined as number | undefined,
  password: '', newPassword: '', status: 1
})

const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref<AdminUserDetail | null>(null)

const statusSwitchDisabled = computed(() =>
  mode.value === 'edit' && (editingId.value === currentId.value || editingBuiltin.value)
)

const passwordRule: FormItemRule = {
  trigger: 'blur',
  validator: (_rule, value, callback) => {
    if (mode.value === 'create') {
      if (!value) return callback(new Error('请输入密码'))
      if (String(value).length < 6 || String(value).length > 20) {
        return callback(new Error('密码长度需为 6~20 位'))
      }
    } else if (value && (String(value).length < 6 || String(value).length > 20)) {
      return callback(new Error('密码长度需为 6~20 位'))
    }
    callback()
  }
}

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  mobile: [
    { required: true, message: '请输入手机号', trigger: 'blur' },
    { pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }
  ],
  roleId: [{ required: true, message: '请选择角色', trigger: 'change' }],
  password: [passwordRule],
  newPassword: [passwordRule]
}

async function loadData(): Promise<void> {
  loading.value = true
  try {
    const result = await fetchUsers({
      keyword: filters.keyword || undefined,
      roleId: filters.roleId,
      status: filters.status,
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

async function loadRoleOptions(): Promise<void> {
  try {
    roleOptions.value = await fetchRoleOptions()
  } catch {
    roleOptions.value = []
  }
}

function search(): void {
  page.value = 1
  void loadData()
}

function resetFilters(): void {
  filters.keyword = ''
  filters.roleId = undefined
  filters.status = undefined
  page.value = 1
  void loadData()
}

function resetForm(): void {
  form.username = ''
  form.mobile = ''
  form.email = ''
  form.roleId = undefined
  form.password = ''
  form.newPassword = ''
  form.status = 1
}

function openCreate(): void {
  mode.value = 'create'
  editingId.value = null
  editingBuiltin.value = false
  resetForm()
  dialogVisible.value = true
  void nextTick(() => formRef.value?.clearValidate())
}

function openEdit(row: any): void {
  mode.value = 'edit'
  editingId.value = row.id
  editingBuiltin.value = row.isBuiltin === 1
  form.username = row.username
  form.mobile = row.mobile ?? ''
  form.email = row.email ?? ''
  form.roleId = row.roleId
  form.password = ''
  form.newPassword = ''
  form.status = row.status
  dialogVisible.value = true
  void nextTick(() => formRef.value?.clearValidate())
}

async function submit(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid || !form.roleId) return
  saving.value = true
  try {
    if (mode.value === 'create') {
      await createUser({
        username: form.username.trim(),
        mobile: form.mobile.trim(),
        email: form.email || null,
        roleId: form.roleId,
        password: form.password,
        status: form.status
      })
      ElMessage.success('用户已创建')
    } else if (editingId.value) {
      await updateUser(editingId.value, {
        username: form.username.trim(),
        mobile: form.mobile.trim(),
        email: form.email || null,
        roleId: form.roleId,
        newPassword: form.newPassword || undefined,
        status: form.status
      })
      ElMessage.success('用户已更新')
    }
    dialogVisible.value = false
    await loadData()
  } catch {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

function isSelf(row: any): boolean {
  return row.id === currentId.value
}

function canOperate(row: any): boolean {
  return !isSelf(row) && row.isBuiltin !== 1
}

async function toggleStatus(row: any): Promise<void> {
  const nextStatus = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      `确定${nextStatus === 1 ? '启用' : '禁用'}用户「${row.username}」吗？`,
      nextStatus === 1 ? '启用用户' : '禁用用户',
      { type: 'warning', confirmButtonText: '确定' }
    )
    await batchUserStatus([row.id], nextStatus)
    ElMessage.success(nextStatus === 1 ? '用户已启用' : '用户已禁用')
    await loadData()
  } catch {
    // 取消或失败
  }
}

async function remove(row: any): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `删除后「${row.username}」将无法登录，确定删除吗？`,
      '删除用户',
      { type: 'warning', confirmButtonText: '删除' }
    )
    await deleteUser(row.id)
    ElMessage.success('用户已删除')
    await loadData()
  } catch {
    // 取消或失败
  }
}

async function resetPassword(row: any): Promise<void> {
  try {
    await ElMessageBox.confirm(
      `将「${row.username}」的密码重置为部署默认密码？`,
      '重置密码',
      { type: 'warning', confirmButtonText: '重置' }
    )
    const result = await resetUserPassword(row.id)
    await ElMessageBox.alert(
      `重置后的默认密码：${result.defaultPassword}`,
      '密码已重置',
      { type: 'success', confirmButtonText: '我已记录' }
    )
  } catch {
    // 取消或失败
  }
}

async function batchStatus(status: number): Promise<void> {
  if (!selected.value.length) return
  try {
    await ElMessageBox.confirm(
      `确定将选中的 ${selected.value.length} 个用户批量${status === 1 ? '启用' : '禁用'}吗？`,
      '批量状态修改',
      { type: 'warning', confirmButtonText: '确定' }
    )
    await batchUserStatus(selected.value.map((item) => item.id), status)
    ElMessage.success('批量操作成功')
    tableRef.value?.clearSelection()
    await loadData()
  } catch {
    // 取消或失败
  }
}

async function batchRemove(): Promise<void> {
  if (!selected.value.length) return
  try {
    await ElMessageBox.confirm(
      `确定删除选中的 ${selected.value.length} 个用户吗？删除后不可登录。`,
      '批量删除',
      { type: 'warning', confirmButtonText: '删除' }
    )
    await batchDeleteUsers(selected.value.map((item) => item.id))
    ElMessage.success('批量删除成功')
    tableRef.value?.clearSelection()
    await loadData()
  } catch {
    // 取消或失败
  }
}

async function openDetail(row: any): Promise<void> {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    detail.value = await fetchUserDetail(row.id)
  } catch {
    detailVisible.value = false
  } finally {
    detailLoading.value = false
  }
}

function onSelectionChange(rows: AdminUserItem[]): void {
  selected.value = rows
}

onMounted(() => {
  void loadRoleOptions()
  void loadData()
})
</script>

<template>
  <AdminPage title="用户管理" description="管理后台内部账号、角色分配与账号状态。">
    <template #actions>
      <el-button v-permission="'user:add'" type="primary" @click="openCreate" icon="Plus">+ 新增用户</el-button>
    </template>

    <FilterBar>
      <el-input v-model="filters.keyword" placeholder="用户名 / 手机号搜索" clearable @keyup.enter="search" />
      <el-select v-model="filters.roleId" placeholder="全部角色" clearable>
        <el-option v-for="role in roleOptions" :key="role.id" :label="role.name" :value="role.id" />
      </el-select>
      <el-select v-model="filters.status" placeholder="全部状态" clearable>
        <el-option label="已启用" :value="1" />
        <el-option label="已禁用" :value="0" />
      </el-select>
      <template #actions>
        <el-button type="primary" @click="search" icon="Search">查询</el-button>
        <el-button @click="resetFilters" icon="RefreshRight">重置</el-button>
      </template>
    </FilterBar>

    <div v-if="selected.length" class="bulk-bar">
      <span>已选 <b>{{ selected.length }}</b> 项</span>
      <div class="bulk-actions">
        <el-button v-permission="'user:edit'" size="small" @click="batchStatus(1)" icon="CircleCheck">批量启用</el-button>
        <el-button v-permission="'user:edit'" size="small" @click="batchStatus(0)" icon="CircleClose">批量禁用</el-button>
        <el-button v-permission="'user:disable'" size="small" type="danger" plain @click="batchRemove" icon="Delete">批量删除</el-button>
      </div>
    </div>

    <TablePanel
      v-model:page="page"
      v-model:page-size="pageSize"
      title="后台用户"
      :total="total"
      @change="loadData"
    >
      <el-table
        ref="tableRef"
        v-loading="loading"
        :data="list"
        empty-text="没有找到匹配的用户"
        @selection-change="onSelectionChange"
      >
        <el-table-column type="selection" width="46" :selectable="canOperate" />
        <el-table-column label="用户" min-width="180">
          <template #default="{ row }">
            <div class="user-cell">
              <span class="user-avatar">
                <img v-if="site.defaultAvatar" :src="site.defaultAvatar" alt="" />
                <template v-else>{{ row.username.slice(0, 1).toUpperCase() }}</template>
              </span>
              <div class="user-cell-meta">
                <b>{{ row.username }}</b>
                <span>{{ row.email || '—' }}</span>
              </div>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="mobile" label="手机号" width="130" />
        <el-table-column label="角色" width="115">
          <template #default="{ row }">
            <el-tag v-if="row.isBuiltin === 1" type="warning" effect="plain">超级管理员</el-tag>
            <span v-else>{{ row.roleName || '—' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" effect="light">
              {{ row.status === 1 ? '已启用' : '已禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最后登录" width="160">
          <template #default="{ row }">{{ row.lastLoginAt || '—' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="370" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)" icon="View">详情</el-button>
            <el-button v-permission="'user:edit'" link type="primary" @click="openEdit(row)" icon="Edit">编辑</el-button>
            <el-button v-permission="'user:edit'" link type="primary" @click="resetPassword(row)" icon="Key">重置密码</el-button>
            <el-button
              v-permission="'user:edit'"
              link
              :icon="row.status === 1 ? 'CircleClose' : 'CircleCheck'"
              :disabled="!canOperate(row)"
              @click="toggleStatus(row)"
            >{{ row.status === 1 ? '禁用' : '启用' }}</el-button>
            <el-button
              v-permission="'user:disable'"
              link
              type="danger"
              :disabled="!canOperate(row)"
              @click="remove(row)"
              icon="Delete">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TablePanel>

    <el-dialog v-model="dialogVisible" :title="mode === 'create' ? '新增用户' : '编辑用户'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" maxlength="50" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item label="手机号" prop="mobile">
          <el-input v-model="form.mobile" maxlength="11" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" maxlength="100" placeholder="选填" />
        </el-form-item>
        <el-form-item label="角色" prop="roleId">
          <el-select v-model="form.roleId" placeholder="请选择角色" :disabled="editingBuiltin" style="width: 100%">
            <el-option v-for="role in roleOptions" :key="role.id" :label="role.name" :value="role.id" />
          </el-select>
          <div v-if="editingBuiltin" class="form-hint">内置超级管理员角色不可修改</div>
        </el-form-item>
        <el-form-item v-if="mode === 'create'" label="密码" prop="password">
          <el-input v-model="form.password" type="password" show-password maxlength="20" placeholder="6~20 位" />
        </el-form-item>
        <el-form-item v-else label="新密码" prop="newPassword">
          <el-input v-model="form.newPassword" type="password" show-password maxlength="20" placeholder="留空则不修改" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" :disabled="statusSwitchDisabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false" icon="Close">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit" icon="Check">保存</el-button>
      </template>
    </el-dialog>

    <el-drawer v-model="detailVisible" title="用户详情" size="460px">
      <div v-loading="detailLoading" class="user-detail">
        <template v-if="detail">
          <div class="detail-profile">
            <span class="detail-avatar">
              <img v-if="detail.avatarUrl || site.defaultAvatar" :src="detail.avatarUrl || site.defaultAvatar" alt="" />
              <template v-else>{{ detail.username.slice(0, 1).toUpperCase() }}</template>
            </span>
            <div>
              <h3>{{ detail.username }}</h3>
              <div class="detail-tags">
                <el-tag :type="detail.status === 1 ? 'success' : 'info'" size="small">
                  {{ detail.status === 1 ? '已启用' : '已禁用' }}
                </el-tag>
                <el-tag type="warning" size="small" effect="plain">{{ detail.roleName || '—' }}</el-tag>
              </div>
            </div>
          </div>
          <el-descriptions :column="1" border size="small">
            <el-descriptions-item label="手机号">{{ detail.mobile || '—' }}</el-descriptions-item>
            <el-descriptions-item label="邮箱">{{ detail.email || '—' }}</el-descriptions-item>
            <el-descriptions-item label="创建时间">{{ detail.createdAt || '—' }}</el-descriptions-item>
            <el-descriptions-item label="最后登录">{{ detail.lastLoginAt || '—' }}</el-descriptions-item>
          </el-descriptions>
          <h4 class="detail-section-title">最近操作</h4>
          <el-table :data="detail.recentOperations" size="small" empty-text="暂无操作记录">
            <el-table-column prop="action" label="操作" width="90" />
            <el-table-column prop="targetName" label="对象" />
            <el-table-column prop="createdAt" label="时间" width="150" />
          </el-table>
        </template>
      </div>
    </el-drawer>
  </AdminPage>
</template>

<style scoped>
.user-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.user-avatar {
  display: inline-flex;
  width: 32px;
  height: 32px;
  overflow: hidden;
  align-items: center;
  justify-content: center;
  border-radius: 9px;
  background: #eef2ff;
  color: var(--ys-primary);
  font-size: 13px;
  font-weight: 700;
}

.user-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.user-cell-meta {
  display: flex;
  flex-direction: column;
  line-height: 1.4;
}

.user-cell-meta b {
  font-size: 13px;
  font-weight: 600;
}

.user-cell-meta span {
  color: var(--ys-text-3);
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

.form-hint {
  margin-top: 4px;
  color: var(--ys-text-3);
  font-size: 12px;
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
  align-items: center;
  justify-content: center;
  border-radius: 14px;
  background: linear-gradient(135deg, #818cf8, #6366f1);
  color: #fff;
  font-size: 20px;
  font-weight: 700;
  overflow: hidden;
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
}

.detail-section-title {
  margin: 20px 0 10px;
  font-size: 14px;
}
</style>
