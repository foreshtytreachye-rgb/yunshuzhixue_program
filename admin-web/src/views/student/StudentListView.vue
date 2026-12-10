<script setup lang="ts">
import AdminPage from '@/components/AdminPage.vue'
import FilterBar from '@/components/FilterBar.vue'
import TablePanel from '@/components/TablePanel.vue'
import { notImplemented } from '@/utils/feedback'
</script>

<template>
  <AdminPage title="学员管理" description="查看学员资料与学习数据，仅可改状态与删除（学员由前台注册产生）。">
    <template #actions>
      <el-button @click="notImplemented('导出学员')" icon="Download">导出</el-button>
    </template>

    <FilterBar>
      <el-input placeholder="昵称 / 手机号搜索" clearable />
      <el-select placeholder="全部状态">
        <el-option label="全部状态" value="" />
        <el-option label="已启用" value="1" />
        <el-option label="已禁用" value="0" />
      </el-select>
      <template #actions>
        <el-button type="primary" @click="notImplemented('查询')" icon="Search">查询</el-button>
        <el-button @click="notImplemented('重置')" icon="RefreshRight">重置</el-button>
      </template>
    </FilterBar>

    <TablePanel title="学员列表" :total="0">
      <el-table :data="[]" empty-text="没有找到匹配的学员">
        <el-table-column type="selection" width="46" />
        <el-table-column prop="nickname" label="学员" min-width="140" />
        <el-table-column prop="mobile" label="手机号" width="140" />
        <el-table-column prop="registeredAt" label="注册时间" width="170" />
        <el-table-column prop="studyDays" label="学习天数" width="100" />
        <el-table-column prop="practice" label="刷题 · 面试" width="130" />
        <el-table-column prop="status" label="状态" width="90" />
        <el-table-column label="操作" width="210" fixed="right">
          <template #default>
            <el-button link type="primary" @click="notImplemented('学员详情')" icon="View">详情</el-button>
            <el-button link type="primary" @click="notImplemented('启用/禁用学员')" icon="CircleClose">禁用</el-button>
            <el-button link type="danger" @click="notImplemented('删除学员')" icon="Delete">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TablePanel>
  </AdminPage>
</template>
