<script setup lang="ts">
import { onMounted, watchEffect } from 'vue'
import { useRoute } from 'vue-router'
import { useSiteStore } from '@/store/site'

const route = useRoute()
const site = useSiteStore()

onMounted(() => {
  void site.load()
})

watchEffect(() => {
  const title = route.meta.title as string | undefined
  document.title = title ? `${title} - ${site.name}` : site.name
})
</script>

<template>
  <router-view />
</template>
