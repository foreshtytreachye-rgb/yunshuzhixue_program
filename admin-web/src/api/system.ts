import { http, downloadFile, type DownloadResult } from './request'
import type { PageResult } from '@/types/api'

/* ---------------- 用户管理 ---------------- */

export interface AdminUserItem {
  id: number
  username: string
  mobile: string | null
  email: string | null
  roleId: number
  roleName: string | null
  roleCode: string | null
  status: number
  isBuiltin: number
  lastLoginAt: string | null
  createdAt: string | null
}

export interface RecentOperation {
  id: number
  action: string
  targetType: string
  targetName: string
  createdAt: string
}

export interface AdminUserDetail extends AdminUserItem {
  avatarUrl: string | null
  recentOperations: RecentOperation[]
}

export interface RoleOption {
  id: number
  name: string
  code: string
}

export interface UserQuery {
  keyword?: string
  roleId?: number
  status?: number
  page: number
  pageSize: number
}

export interface UserCreatePayload {
  username: string
  mobile: string
  email?: string | null
  roleId: number
  password: string
  status: number
}

export interface UserUpdatePayload {
  username: string
  mobile: string
  email?: string | null
  roleId: number
  newPassword?: string
  status: number
}

export function fetchUsers(params: UserQuery): Promise<PageResult<AdminUserItem>> {
  return http.get<PageResult<AdminUserItem>>('/users', { ...params })
}

export function createUser(payload: UserCreatePayload): Promise<AdminUserItem> {
  return http.post<AdminUserItem>('/users', payload)
}

export function updateUser(id: number, payload: UserUpdatePayload): Promise<AdminUserItem> {
  return http.put<AdminUserItem>(`/users/${id}`, payload)
}

export function batchUserStatus(ids: number[], status: number): Promise<void> {
  return http.put<void>('/users/batch-status', { ids, status })
}

export function deleteUser(id: number): Promise<void> {
  return http.delete<void>(`/users/${id}`)
}

export function batchDeleteUsers(ids: number[]): Promise<void> {
  return http.delete<void>('/users/batch', { ids })
}

export function resetUserPassword(id: number): Promise<{ defaultPassword: string }> {
  return http.post<{ defaultPassword: string }>(`/users/${id}/reset-password`)
}

export function fetchUserDetail(id: number): Promise<AdminUserDetail> {
  return http.get<AdminUserDetail>(`/users/${id}/detail`)
}

export function fetchRoleOptions(): Promise<RoleOption[]> {
  return http.get<RoleOption[]>('/users/role-options')
}

/* ---------------- 角色权限 ---------------- */

export interface RoleItem {
  id: number
  name: string
  code: string
  description: string | null
  userCount: number
  isSuperAdmin: boolean
  permissions: string[]
}

export interface PermissionLeaf {
  id: number
  name: string
  code: string
  checked: boolean
}

export interface PermissionGroup {
  id: number
  name: string
  code: string
  permissions: PermissionLeaf[]
}

export function fetchRoles(): Promise<RoleItem[]> {
  return http.get<RoleItem[]>('/roles')
}

export function createRole(payload: { name: string; code: string; description?: string }): Promise<RoleItem> {
  return http.post<RoleItem>('/roles', payload)
}

export function deleteRole(id: number): Promise<void> {
  return http.delete<void>(`/roles/${id}`)
}

export function fetchPermissionTree(roleId?: number): Promise<PermissionGroup[]> {
  return http.get<PermissionGroup[]>('/permissions/tree', roleId ? { roleId } : undefined)
}

export function saveRolePermissions(id: number, permissionIds: number[]): Promise<void> {
  return http.put<void>(`/roles/${id}/permissions`, { permissionIds })
}

/* ---------------- 操作日志 ---------------- */

export interface OperationLogItem {
  id: number
  userId: number
  username: string
  action: string
  targetType: string
  targetName: string
  ip: string
  createdAt: string
}

export interface LogQuery {
  keyword?: string
  operationType?: string
  startDate?: string
  endDate?: string
  page: number
  pageSize: number
}

export function fetchLogs(params: LogQuery): Promise<PageResult<OperationLogItem>> {
  return http.get<PageResult<OperationLogItem>>('/logs', { ...params })
}

export function fetchLogDetail(id: number): Promise<OperationLogItem> {
  return http.get<OperationLogItem>(`/logs/${id}`)
}

export function exportLogs(params: Omit<LogQuery, 'page' | 'pageSize'>): Promise<DownloadResult> {
  return downloadFile('/logs/export', { ...params })
}

export function clearLogs(): Promise<void> {
  return http.delete<void>('/logs')
}

/* ---------------- 系统设置 / 文件 ---------------- */

export interface Settings {
  siteName: string
  siteDescription: string | null
  logoUrl: string | null
  defaultAvatar: string | null
}

export function fetchSettings(): Promise<Settings> {
  return http.get<Settings>('/settings')
}

export function updateSettings(payload: Settings): Promise<Settings> {
  return http.put<Settings>('/settings', payload)
}

export function resetSettings(): Promise<Settings> {
  return http.post<Settings>('/settings/reset')
}

export function uploadImage(file: File): Promise<{ url: string }> {
  const form = new FormData()
  form.append('file', file)
  return http.post<{ url: string }>('/files/image', form, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}
