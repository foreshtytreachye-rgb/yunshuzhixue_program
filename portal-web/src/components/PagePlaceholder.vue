<script setup lang="ts">
defineProps<{
  title: string
  description?: string
}>()
</script>

<template>
  <section class="page-placeholder">
    <h1>{{ title }}</h1>
    <p v-if="description">{{ description }}</p>
    <slot />
    <el-empty description="页面骨架已就绪，业务功能待实现" />
  </section>
</template>
