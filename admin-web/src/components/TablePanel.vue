<script setup lang="ts">
withDefaults(defineProps<{
  title: string
  description?: string
  total?: number
  page?: number
  pageSize?: number
  showPagination?: boolean
}>(), {
  total: 0,
  page: 1,
  pageSize: 10,
  showPagination: true
})

const emit = defineEmits<{
  (event: 'update:page', value: number): void
  (event: 'update:pageSize', value: number): void
  (event: 'change'): void
}>()

function handleCurrentChange(value: number): void {
  emit('update:page', value)
  emit('change')
}

function handleSizeChange(value: number): void {
  emit('update:pageSize', value)
  emit('update:page', 1)
  emit('change')
}
</script>

<template>
  <el-card class="table-panel" shadow="never">
    <div class="panel-head">
      <div class="panel-title">
        <b>{{ title }}</b>
        <span v-if="description">{{ description }}</span>
      </div>
      <div class="panel-actions">
        <slot name="actions" />
      </div>
    </div>
    <slot />
    <div v-if="showPagination" class="panel-foot">
      <span class="panel-total">共 {{ total }} 条</span>
      <el-pagination
        layout="sizes, prev, pager, next"
        :total="total"
        :current-page="page"
        :page-size="pageSize"
        :page-sizes="[10, 20, 50]"
        background
        @current-change="handleCurrentChange"
        @size-change="handleSizeChange"
      />
    </div>
  </el-card>
</template>
