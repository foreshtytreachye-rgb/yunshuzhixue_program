import { defineStore } from 'pinia'
import { fetchSettings, type Settings } from '@/api/system'

/** 后台顶部品牌：跟随后台系统设置（名称 + Logo），保存后即时刷新。 */
export const useSiteStore = defineStore('site', {
  state: () => ({
    name: '云枢智学',
    logo: '',
    defaultAvatar: '',
    loaded: false
  }),
  actions: {
    async load(): Promise<void> {
      try {
        this.apply(await fetchSettings())
      } catch {
        // 后端不可用时保留内置品牌
      } finally {
        this.loaded = true
      }
    },
    apply(settings: Settings): void {
      this.name = settings.siteName?.trim() || '云枢智学'
      this.logo = settings.logoUrl || ''
      this.defaultAvatar = settings.defaultAvatar || ''
      this.applyFavicon()
    },
    applyFavicon(): void {
      const link = document.querySelector<HTMLLinkElement>('link[rel="icon"]')
      if (link) {
        link.href = this.logo || '/admin/favicon.svg'
      }
    }
  }
})
