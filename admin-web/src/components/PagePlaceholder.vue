<script setup lang="ts">
defineProps<{
  title: string
  description?: string
}>()
</script>

<template>
  <section class="admin-page">
    <div class="admin-page-head">
      <h1>{{ title }}</h1>
      <p v-if="description">{{ description }}</p>
    </div>
    <slot />
    <el-empty description="页面骨架已就绪，业务功能待实现" />
  </section>
</template>
