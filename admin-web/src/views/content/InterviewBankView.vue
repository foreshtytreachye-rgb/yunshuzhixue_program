<script setup lang="ts">
import AdminPage from '@/components/AdminPage.vue'
import FilterBar from '@/components/FilterBar.vue'
import TablePanel from '@/components/TablePanel.vue'
import { notImplemented } from '@/utils/feedback'
</script>

<template>
  <AdminPage title="面试题库管理" description="按学科归属维护面试题，主题自由输入、筛选按文本模糊匹配。">
    <template #actions>
      <el-button @click="notImplemented('手动导入')" icon="Upload">手动导入</el-button>
      <el-button type="primary" @click="notImplemented('录入题目')" icon="Plus">+ 录入题目</el-button>
    </template>

    <FilterBar>
      <el-input placeholder="搜索题干" clearable />
      <el-select placeholder="全部学科">
        <el-option label="全部学科" value="" />
      </el-select>
      <el-input placeholder="主题（模糊匹配）" clearable />
      <el-select placeholder="全部难度">
        <el-option label="全部难度" value="" />
        <el-option label="简单" value="1" />
        <el-option label="中等" value="2" />
        <el-option label="困难" value="3" />
      </el-select>
      <el-checkbox>只看未分类</el-checkbox>
      <template #actions>
        <el-button type="primary" @click="notImplemented('查询')" icon="Search">查询</el-button>
        <el-button @click="notImplemented('重置')" icon="RefreshRight">重置</el-button>
      </template>
    </FilterBar>

    <TablePanel title="面试题目总览" description="来源信息只读，编辑不改变来源" :total="0">
      <el-table :data="[]" empty-text="暂无符合条件的题目">
        <el-table-column prop="content" label="题目" min-width="320" />
        <el-table-column prop="source" label="来源" width="200" />
        <el-table-column prop="difficulty" label="难度" width="90" />
        <el-table-column prop="topic" label="主题" width="140" />
        <el-table-column label="操作" width="220" fixed="right">
          <template #default>
            <el-button link type="primary" @click="notImplemented('题目详情')" icon="View">详情</el-button>
            <el-button link type="primary" @click="notImplemented('编辑题目')" icon="Edit">编辑</el-button>
            <el-button link type="danger" @click="notImplemented('删除题目')" icon="Delete">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TablePanel>
  </AdminPage>
</template>
