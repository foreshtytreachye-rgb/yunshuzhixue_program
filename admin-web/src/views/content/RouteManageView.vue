<script setup lang="ts">
import AdminPage from '@/components/AdminPage.vue'
import FilterBar from '@/components/FilterBar.vue'
import { notImplemented } from '@/utils/feedback'
</script>

<template>
  <AdminPage title="学习路线管理" description="创建单学科路线、编排课程顺序并控制启用状态。">
    <template #actions>
      <el-button type="primary" @click="notImplemented('新建路线')" icon="Plus">+ 新建路线</el-button>
    </template>

    <FilterBar>
      <el-select placeholder="全部学科">
        <el-option label="全部学科" value="" />
      </el-select>
      <template #actions>
        <el-button type="primary" @click="notImplemented('查询')" icon="Search">查询</el-button>
        <el-button @click="notImplemented('重置')" icon="RefreshRight">重置</el-button>
      </template>
    </FilterBar>

    <div class="card-grid">
      <div class="empty-card" style="grid-column: 1 / -1">
        <el-empty description="暂无学习路线，点击上方新建路线创建一条">
          <el-button @click="notImplemented('新建路线')" icon="Plus">新建路线</el-button>
        </el-empty>
      </div>
    </div>
  </AdminPage>
</template>
