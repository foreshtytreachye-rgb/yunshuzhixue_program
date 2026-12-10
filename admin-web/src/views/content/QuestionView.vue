<script setup lang="ts">
import AdminPage from '@/components/AdminPage.vue'
import StatCards from '@/components/StatCards.vue'
import FilterBar from '@/components/FilterBar.vue'
import TablePanel from '@/components/TablePanel.vue'
import { notImplemented } from '@/utils/feedback'

const stats = [
  { label: '题目总数', value: '—' },
  { label: '已上架', value: '—', tone: 'success' as const },
  { label: '待审核', value: '—', tone: 'warning' as const },
  { label: '单选题', value: '—' },
  { label: '多选题', value: '—' },
  { label: '判断题', value: '—' },
  { label: '简答题', value: '—' }
]
</script>

<template>
  <AdminPage title="题库管理" description="题目录入、审核、上下架、批量操作与 Excel 导入导出。">
    <template #actions>
      <el-button @click="notImplemented('导入 Excel')" icon="Upload">导入 Excel</el-button>
      <el-button @click="notImplemented('导出 Excel')" icon="Download">导出 Excel</el-button>
      <el-button type="primary" @click="notImplemented('新增题目')" icon="Plus">+ 新增题目</el-button>
    </template>

    <StatCards :items="stats" />

    <FilterBar>
      <el-input placeholder="关键词搜索" clearable />
      <el-select placeholder="全部学科">
        <el-option label="全部学科" value="" />
      </el-select>
      <el-select placeholder="全部阶段">
        <el-option label="全部阶段" value="" />
      </el-select>
      <el-select placeholder="全部题型">
        <el-option label="全部题型" value="" />
        <el-option label="单选" value="1" />
        <el-option label="多选" value="2" />
        <el-option label="判断" value="3" />
        <el-option label="简答" value="4" />
      </el-select>
      <el-select placeholder="全部难度">
        <el-option label="全部难度" value="" />
        <el-option label="简单" value="1" />
        <el-option label="中等" value="2" />
        <el-option label="困难" value="3" />
      </el-select>
      <el-select placeholder="全部状态">
        <el-option label="全部状态" value="" />
        <el-option label="已上架" value="1" />
        <el-option label="已下架" value="2" />
        <el-option label="待审核" value="3" />
        <el-option label="已驳回" value="5" />
      </el-select>
      <template #actions>
        <el-button type="primary" @click="notImplemented('查询')" icon="Search">查询</el-button>
        <el-button @click="notImplemented('重置')" icon="RefreshRight">重置</el-button>
      </template>
    </FilterBar>

    <TablePanel title="题目列表" :total="0">
      <el-table :data="[]" empty-text="暂无匹配的题目，试试调整筛选条件">
        <el-table-column type="selection" width="46" />
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="content" label="题目" min-width="220" />
        <el-table-column prop="stage" label="阶段" width="120" />
        <el-table-column prop="type" label="类型" width="70" />
        <el-table-column prop="difficulty" label="难度" width="70" />
        <el-table-column prop="status" label="状态" width="90" />
        <el-table-column prop="createdAt" label="创建时间" width="170" />
        <el-table-column label="操作" width="210" fixed="right">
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
