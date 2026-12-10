import { defineStore } from 'pinia'
import type { AdminProfile } from '@/types/api'

/** 权限上下文（X9）：菜单与按钮均以叶子权限码判定，超管全量放行。 */
export const usePermissionStore = defineStore('permission', {
  state: () => ({
    roleCode: '',
    permissions: [] as string[]
  }),
  getters: {
    isSuperAdmin: (state) => state.roleCode === 'super_admin',
    hasPermission: (state) => (code: string) => {
      return state.roleCode === 'super_admin' || state.permissions.includes(code)
    }
  },
  actions: {
    setProfile(profile: AdminProfile): void {
      this.roleCode = profile.roleCode
      this.permissions = profile.permissions ?? []
    },
    reset(): void {
      this.roleCode = ''
      this.permissions = []
    }
  }
})
