<script setup lang="ts">
withDefaults(defineProps<{
  title: string
  hint?: string
  height?: string
}>(), {
  hint: '图表区域（接口接入后展示）',
  height: '260px'
})
</script>

<template>
  <div class="chart-placeholder" :style="{ height }">
    <div class="chart-placeholder-inner">
      <b>{{ title }}</b>
      <span>{{ hint }}</span>
    </div>
  </div>
</template>
