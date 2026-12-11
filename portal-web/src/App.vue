<script setup lang="ts">
import { onMounted, watchEffect } from 'vue'
import { useRoute } from 'vue-router'
import { useSiteStore } from '@/store/site'
import { useUserStore } from '@/store/user'

const route = useRoute()
const site = useSiteStore()
const user = useUserStore()

onMounted(async () => {
  await site.load()
  if (user.isLoggedIn) {
    try {
      await user.loadProfile()
    } catch {
      // 401 由请求拦截器统一清理并跳转登录
    }
  }
})

watchEffect(() => {
  const title = route.meta.title as string | undefined
  document.title = title ? `${title} - ${site.name}` : site.name
})
</script>

<template>
  <router-view />
</template>
