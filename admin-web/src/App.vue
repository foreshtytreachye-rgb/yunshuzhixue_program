<script setup lang="ts">
import { watchEffect } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()

watchEffect(() => {
  const title = route.meta.title as string | undefined
  document.title = title ? `${title} - 云枢智学管理后台` : '云枢智学管理后台'
})
</script>

<template>
  <router-view />
</template>
