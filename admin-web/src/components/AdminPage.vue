<script setup lang="ts">
defineProps<{
  title: string
  description?: string
}>()
</script>

<template>
  <section class="admin-page">
    <div class="page-head">
      <div class="page-head-text">
        <h1>{{ title }}</h1>
        <p v-if="description">{{ description }}</p>
      </div>
      <div class="page-head-actions">
        <slot name="actions" />
      </div>
    </div>
    <slot />
  </section>
</template>
