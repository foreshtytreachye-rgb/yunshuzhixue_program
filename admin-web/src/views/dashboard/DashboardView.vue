<script setup lang="ts">
import { ref } from 'vue'
import AdminPage from '@/components/AdminPage.vue'
import StatCards from '@/components/StatCards.vue'
import ChartPlaceholder from '@/components/ChartPlaceholder.vue'
import { notImplemented } from '@/utils/feedback'

const range = ref('7')

const stats = [
  { label: '学科数量', value: '—', hint: '较上周 —', tone: 'primary' as const },
  { label: '题目数量', value: '—', hint: '已上架 —', tone: 'success' as const },
  { label: '注册用户', value: '—', hint: '近 7 天新增 —', tone: 'warning' as const },
  { label: 'AI 面试次数', value: '—', hint: '今日 —', tone: 'danger' as const }
]
</script>

<template>
  <AdminPage title="数据看板" description="平台运营指标、增长趋势与最近活动。">
    <StatCards :items="stats" />

    <div class="dashboard-grid">
      <el-card class="chart-card span-2" shadow="never">
        <div class="chart-card-head">
          <b>用户增长趋势</b>
          <el-radio-group v-model="range" size="small">
            <el-radio-button label="7">近 7 天</el-radio-button>
            <el-radio-button label="30">近 30 天</el-radio-button>
            <el-radio-button label="90">近 90 天</el-radio-button>
          </el-radio-group>
        </div>
        <ChartPlaceholder title="用户增长趋势" height="260px" />
      </el-card>

      <el-card class="chart-card" shadow="never">
        <div class="chart-card-head"><b>题目学科分布</b></div>
        <ChartPlaceholder title="题目学科分布" height="260px" />
      </el-card>

      <el-card class="chart-card" shadow="never">
        <div class="chart-card-head">
          <b>最近活动</b>
          <el-button text type="primary" @click="notImplemented('操作日志')" icon="ArrowRight">查看全部</el-button>
        </div>
        <el-table :data="[]" empty-text="暂无最近活动">
          <el-table-column prop="user" label="用户" width="100" />
          <el-table-column prop="action" label="操作" width="100" />
          <el-table-column prop="detail" label="详情" />
          <el-table-column prop="time" label="时间" width="150" />
        </el-table>
      </el-card>

      <el-card class="chart-card span-2" shadow="never">
        <div class="chart-card-head"><b>快捷操作</b></div>
        <div class="quick-actions">
          <el-button @click="notImplemented('学习路线管理')" icon="Management">管理学习路线</el-button>
          <el-button @click="notImplemented('创建新路线')" icon="Plus">创建新路线</el-button>
          <el-button @click="notImplemented('B站课程库')" icon="VideoPlay">B站课程库</el-button>
        </div>
      </el-card>
    </div>
  </AdminPage>
</template>

<style scoped>
.quick-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.quick-actions .el-button {
  margin-left: 0;
}
</style>
