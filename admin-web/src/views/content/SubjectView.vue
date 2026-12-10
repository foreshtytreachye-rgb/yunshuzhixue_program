<script setup lang="ts">
import AdminPage from '@/components/AdminPage.vue'
import StatCards from '@/components/StatCards.vue'
import { notImplemented } from '@/utils/feedback'

const stats = [
  { label: '总学科数', value: '—' },
  { label: '有阶段的学科', value: '—' },
  { label: '阶段总数', value: '—' },
  { label: '题目总数', value: '—' }
]
</script>

<template>
  <AdminPage title="学科管理" description="维护学科、阶段与排序，学员端题库按学科 → 阶段组织。">
    <template #actions>
      <el-button type="primary" @click="notImplemented('新增学科')" icon="Plus">+ 新增学科</el-button>
    </template>

    <StatCards :items="stats" />

    <div class="card-grid">
      <div class="empty-card" style="grid-column: 1 / -1">
        <el-empty description="暂无学科数据，点击右上角新增学科">
          <el-button @click="notImplemented('新增学科')" icon="Plus">新增学科</el-button>
        </el-empty>
      </div>
    </div>
  </AdminPage>
</template>
