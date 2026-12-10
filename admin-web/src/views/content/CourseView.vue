<script setup lang="ts">
import AdminPage from '@/components/AdminPage.vue'
import StatCards from '@/components/StatCards.vue'
import FilterBar from '@/components/FilterBar.vue'
import TablePanel from '@/components/TablePanel.vue'
import { notImplemented } from '@/utils/feedback'

const stats = [
  { label: '课程总数', value: '—' },
  { label: '总时长（小时）', value: '—' },
  { label: '关联学科数', value: '—', hint: '「其他学科」不计入' }
]
</script>

<template>
  <AdminPage title="B站课程库" description="维护课程、多学科关联与 Excel 批量导入。">
    <template #actions>
      <el-button @click="notImplemented('下载导入模板')" icon="Download">下载模板</el-button>
      <el-button @click="notImplemented('批量导入')" icon="Upload">批量导入</el-button>
      <el-button type="primary" @click="notImplemented('新增课程')" icon="Plus">+ 新增课程</el-button>
    </template>

    <StatCards :items="stats" />

    <FilterBar>
      <el-input placeholder="课程标题搜索" clearable />
      <el-select placeholder="全部学科">
        <el-option label="全部学科" value="" />
        <el-option label="其他学科" value="other" />
      </el-select>
      <el-select placeholder="全部来源">
        <el-option label="全部来源" value="" />
        <el-option label="B站" value="1" />
        <el-option label="其他" value="2" />
      </el-select>
      <template #actions>
        <el-button type="primary" @click="notImplemented('查询')" icon="Search">查询</el-button>
        <el-button @click="notImplemented('重置')" icon="RefreshRight">重置</el-button>
      </template>
    </FilterBar>

    <TablePanel title="课程列表" description="按导入批次与最新创建排序" :total="0">
      <el-table :data="[]" empty-text="暂无匹配的课程，试试调整筛选条件">
        <el-table-column type="index" label="序号" width="64" />
        <el-table-column label="封面" width="80">
          <template #default>
            <span class="cover-placeholder">—</span>
          </template>
        </el-table-column>
        <el-table-column prop="name" label="课程名称" min-width="200" />
        <el-table-column prop="bvid" label="BV号" width="150" />
        <el-table-column prop="duration" label="时长" width="100" />
        <el-table-column prop="subjects" label="学科" min-width="160" />
        <el-table-column prop="source" label="来源" width="90" />
        <el-table-column label="操作" width="180" fixed="right">
          <template #default>
            <el-button link type="primary" @click="notImplemented('编辑课程')" icon="Edit">编辑</el-button>
            <el-button link type="danger" @click="notImplemented('删除课程')" icon="Delete">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </TablePanel>
  </AdminPage>
</template>

<style scoped>
.cover-placeholder {
  display: inline-flex;
  width: 48px;
  height: 30px;
  align-items: center;
  justify-content: center;
  border-radius: 6px;
  background: #f1f5f9;
  color: var(--ys-text-3);
}
</style>
