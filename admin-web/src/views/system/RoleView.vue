<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import AdminPage from '@/components/AdminPage.vue'
import {
  createRole,
  deleteRole,
  fetchPermissionTree,
  fetchRoles,
  saveRolePermissions,
  type PermissionGroup,
  type RoleItem
} from '@/api/system'

const loading = ref(false)
const roles = ref<RoleItem[]>([])
const permissionNames = ref<Record<string, string>>({})

const createVisible = ref(false)
const saving = ref(false)
const formRef = ref<FormInstance>()
const form = reactive({ name: '', code: '', description: '' })
const rules: FormRules = {
  name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  code: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    { pattern: /^[a-z][a-z0-9_]{1,49}$/, message: '小写字母开头，仅含小写字母、数字、下划线', trigger: 'blur' }
  ]
}

const permissionVisible = ref(false)
const permissionLoading = ref(false)
const permissionSaving = ref(false)
const permissionRole = ref<RoleItem | null>(null)
const permissionGroups = ref<PermissionGroup[]>([])
const checkedIds = ref<number[]>([])

const totalPermissions = computed(() =>
  permissionGroups.value.reduce((sum, group) => sum + group.permissions.length, 0)
)

async function loadRoles(): Promise<void> {
  loading.value = true
  try {
    roles.value = await fetchRoles()
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

/** 权限码 → 中文名（复用 A-L04 权限树，一次加载）。 */
async function loadPermissionNames(): Promise<void> {
  try {
    const groups = await fetchPermissionTree()
    const map: Record<string, string> = {}
    groups.forEach((group) => {
      const groupLabel = shortGroupName(group.name)
      group.permissions.forEach((leaf) => {
        map[leaf.code] = `${groupLabel}·${leaf.name}`
      })
    })
    permissionNames.value = map
  } catch {
    permissionNames.value = {}
  }
}

function permissionName(code: string): string {
  return permissionNames.value[code] || code
}

function shortGroupName(name: string): string {
  if (name === '学习路线') return '路线'
  if (name === '课程库') return '课程'
  if (name === '数据看板') return '看板'
  return name.replace(/管理$/, '')
}

function openCreate(): void {
  form.name = ''
  form.code = ''
  form.description = ''
  createVisible.value = true
  void nextTick(() => formRef.value?.clearValidate())
}

async function submitCreate(): Promise<void> {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return
  saving.value = true
  try {
    await createRole({
      name: form.name.trim(),
      code: form.code.trim(),
      description: form.description.trim() || undefined
    })
    ElMessage.success('角色已创建')
    createVisible.value = false
    await loadRoles()
  } catch {
    // 拦截器已提示
  } finally {
    saving.value = false
  }
}

async function removeRole(role: RoleItem): Promise<void> {
  try {
    await ElMessageBox.confirm(`确定删除角色「${role.name}」吗？`, '删除角色', {
      type: 'warning',
      confirmButtonText: '删除'
    })
    await deleteRole(role.id)
    ElMessage.success('角色已删除')
    await loadRoles()
  } catch {
    // 取消或失败
  }
}

async function openPermissions(role: RoleItem): Promise<void> {
  if (role.isSuperAdmin) return
  permissionRole.value = role
  permissionVisible.value = true
  permissionLoading.value = true
  permissionGroups.value = []
  checkedIds.value = []
  try {
    const groups = await fetchPermissionTree(role.id)
    permissionGroups.value = groups
    checkedIds.value = groups.flatMap((group) =>
      group.permissions.filter((leaf) => leaf.checked).map((leaf) => leaf.id)
    )
  } catch {
    permissionVisible.value = false
  } finally {
    permissionLoading.value = false
  }
}

function groupChecked(group: PermissionGroup): boolean {
  return group.permissions.length > 0
    && group.permissions.every((leaf) => checkedIds.value.includes(leaf.id))
}

function groupIndeterminate(group: PermissionGroup): boolean {
  const count = group.permissions.filter((leaf) => checkedIds.value.includes(leaf.id)).length
  return count > 0 && count < group.permissions.length
}

function toggleGroup(group: PermissionGroup, value: string | number | boolean): void {
  const ids = group.permissions.map((leaf) => leaf.id)
  if (value) {
    checkedIds.value = Array.from(new Set([...checkedIds.value, ...ids]))
  } else {
    checkedIds.value = checkedIds.value.filter((id) => !ids.includes(id))
  }
}

async function savePermissions(): Promise<void> {
  if (!permissionRole.value) return
  permissionSaving.value = true
  try {
    await saveRolePermissions(permissionRole.value.id, checkedIds.value)
    ElMessage.success('权限已保存')
    permissionVisible.value = false
    await loadRoles()
  } catch {
    // 拦截器已提示
  } finally {
    permissionSaving.value = false
  }
}

onMounted(() => {
  void loadRoles()
  void loadPermissionNames()
})
</script>

<template>
  <AdminPage title="角色管理" description="维护角色与权限树（9 组 33 项），仅超级管理员可访问本页。">
    <template #actions>
      <el-button type="primary" @click="openCreate" icon="Plus">+ 新增角色</el-button>
    </template>

    <div v-loading="loading" class="role-grid">
      <el-card v-for="role in roles" :key="role.id" class="role-card" shadow="never">
        <div class="role-card-head">
          <div class="role-title">
            <span class="role-icon">{{ role.name.slice(0, 1) }}</span>
            <div>
              <b>{{ role.name }}</b>
              <code>{{ role.code }}</code>
            </div>
          </div>
          <el-tag v-if="role.isSuperAdmin" type="warning" effect="plain" size="small">内置</el-tag>
        </div>
        <p class="role-desc">{{ role.description || '暂无描述' }}</p>
        <div class="role-meta">
          <span>用户 {{ role.userCount }}</span>
          <span>权限 {{ role.isSuperAdmin ? '全部' : role.permissions.length }}</span>
        </div>
        <div class="role-tags">
          <template v-if="role.isSuperAdmin">
            <el-tag size="small" type="warning" effect="light">全部权限</el-tag>
          </template>
          <template v-else-if="role.permissions.length">
            <el-tag
              v-for="code in role.permissions"
              :key="code"
              size="small"
              effect="plain"
              :title="code"
            >
              {{ permissionName(code) }}
            </el-tag>
          </template>
          <span v-else class="text-muted">暂无权限</span>
        </div>
        <div class="role-actions">
          <el-button size="small" icon="Edit" :disabled="role.isSuperAdmin" @click="openPermissions(role)">
            编辑权限
          </el-button>
          <el-button
            size="small"
            type="danger"
            plain
            icon="Delete"
            :disabled="role.isSuperAdmin || role.userCount > 0"
            @click="removeRole(role)"
          >删除</el-button>
        </div>
      </el-card>

      <div v-if="!loading && !roles.length" class="empty-card" style="grid-column: 1 / -1">
        <el-empty description="暂无角色数据，点击右上角新增角色" />
      </div>
    </div>

    <el-dialog v-model="createVisible" title="新增角色" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="form.name" maxlength="50" placeholder="如：内容审核" />
        </el-form-item>
        <el-form-item label="角色编码" prop="code">
          <el-input v-model="form.code" maxlength="50" placeholder="如：content_reviewer" />
        </el-form-item>
        <el-form-item label="角色描述">
          <el-input v-model="form.description" type="textarea" :rows="3" maxlength="255" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false" icon="Close">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate" icon="Plus">创建</el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="permissionVisible"
      :title="`编辑权限 - ${permissionRole?.name || ''}`"
      width="760px"
    >
      <div v-loading="permissionLoading" class="permission-body">
        <div class="permission-summary">
          权限树共 9 组 {{ totalPermissions }} 项，仅组内至少一项被选中时该组可见。
        </div>
        <div v-for="group in permissionGroups" :key="group.id" class="permission-group">
          <div class="permission-group-head">
            <el-checkbox
              :model-value="groupChecked(group)"
              :indeterminate="groupIndeterminate(group)"
              @change="(value: string | number | boolean) => toggleGroup(group, value)"
            >{{ group.name }}</el-checkbox>
            <span class="permission-count">{{ group.permissions.length }} 项</span>
          </div>
          <el-checkbox-group v-model="checkedIds" class="permission-leaves">
            <el-checkbox v-for="leaf in group.permissions" :key="leaf.id" :value="leaf.id">
              {{ leaf.name }}<span class="permission-code">{{ leaf.code }}</span>
            </el-checkbox>
          </el-checkbox-group>
        </div>
      </div>
      <template #footer>
        <el-button @click="permissionVisible = false" icon="Close">取消</el-button>
        <el-button type="primary" :loading="permissionSaving" @click="savePermissions" icon="Check">保存权限</el-button>
      </template>
    </el-dialog>
  </AdminPage>
</template>

<style scoped>
.role-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  align-items: start;
  gap: 16px;
  min-height: 120px;
}

.role-card {
  border-radius: 12px;
}

.role-card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 10px;
}

.role-title {
  display: flex;
  align-items: center;
  gap: 10px;
}

.role-icon {
  display: inline-flex;
  width: 36px;
  height: 36px;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: #eef2ff;
  color: var(--ys-primary);
  font-weight: 700;
}

.role-title b {
  display: block;
  font-size: 15px;
}

.role-title code {
  color: var(--ys-text-3);
  font-size: 12px;
}

.role-desc {
  min-height: 40px;
  margin: 14px 0 10px;
  color: var(--ys-text-2);
  font-size: 13px;
  line-height: 1.7;
}

.role-meta {
  display: flex;
  gap: 16px;
  color: var(--ys-text-3);
  font-size: 12px;
}

.role-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  min-height: 46px;
  margin-top: 12px;
}

.role-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 16px;
  padding-top: 14px;
  border-top: 1px solid var(--ys-border);
}

.text-muted {
  color: var(--ys-text-3);
  font-size: 12px;
}

.permission-body {
  max-height: 60vh;
  overflow: auto;
  padding-right: 4px;
}

.permission-summary {
  margin-bottom: 14px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #f8fafc;
  color: var(--ys-text-3);
  font-size: 12px;
}

.permission-group {
  padding: 12px 14px;
  margin-bottom: 10px;
  border: 1px solid var(--ys-border);
  border-radius: 10px;
}

.permission-group-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.permission-count {
  color: var(--ys-text-3);
  font-size: 12px;
}

.permission-leaves {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 18px;
  padding-left: 22px;
}

.permission-code {
  margin-left: 6px;
  color: var(--ys-text-3);
  font-size: 11px;
}
</style>
