import { watchEffect, type Directive } from 'vue'
import { usePermissionStore } from '@/store/permission'

/**
 * v-permission="'subject:edit'"：按权限码控制元素显隐（04 §2.8）。
 * 权限上下文加载中（roleCode 为空）先展示，加载完成后自动按权限切换；
 * 使用 display 切换而非移除 DOM，避免权限晚到导致元素永久消失。
 */
const stops = new WeakMap<HTMLElement, () => void>()

export const permission: Directive<HTMLElement, string> = {
  mounted(el, binding) {
    const store = usePermissionStore()
    const stop = watchEffect(() => {
      const allowed = !store.roleCode || store.hasPermission(binding.value)
      el.style.display = allowed ? '' : 'none'
    })
    stops.set(el, stop)
  },
  unmounted(el) {
    stops.get(el)?.()
    stops.delete(el)
  }
}
