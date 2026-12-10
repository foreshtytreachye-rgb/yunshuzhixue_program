import { defineStore } from 'pinia'
import { getPortalSettings } from '@/api/settings'

/**
 * 站点品牌（D4-23）：名称/Logo 跟随后台系统设置；
 * 后端不可用时回退内置默认值，保证原型/开发环境可用。
 */
export const useSiteStore = defineStore('site', {
  state: () => ({
    name: '云枢智学',
    description: 'AI 赋能的智能面试训练平台',
    logo: '',
    defaultAvatar: '',
    loaded: false
  }),
  actions: {
    async load(): Promise<void> {
      try {
        const settings = await getPortalSettings()
        this.name = settings.siteName?.trim() || '云枢智学'
        this.description = settings.siteDescription || this.description
        this.logo = settings.logoUrl || ''
        this.defaultAvatar = settings.defaultAvatar || ''
      } catch {
        // 后端未启动或接口未实现时保留兜底品牌，不打断页面
      } finally {
        this.loaded = true
        this.applyFavicon()
      }
    },
    applyFavicon(): void {
      const link = document.querySelector<HTMLLinkElement>('link[rel="icon"]')
      if (link) {
        link.href = this.logo || '/favicon.svg'
      }
    }
  }
})
