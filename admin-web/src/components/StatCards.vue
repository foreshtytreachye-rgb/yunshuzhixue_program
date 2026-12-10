<script setup lang="ts">
interface StatItem {
  label: string
  value?: string | number
  hint?: string
  tone?: 'primary' | 'success' | 'warning' | 'danger'
}

withDefaults(defineProps<{
  items: StatItem[]
}>(), {
  items: () => []
})
</script>

<template>
  <div class="stat-grid">
    <el-card v-for="item in items" :key="item.label" class="stat-card" shadow="never">
      <span class="stat-label">{{ item.label }}</span>
      <b class="stat-value" :class="item.tone ? `tone-${item.tone}` : ''">{{ item.value ?? '—' }}</b>
      <span v-if="item.hint" class="stat-hint">{{ item.hint }}</span>
    </el-card>
  </div>
</template>
