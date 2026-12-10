<script setup lang="ts">
import { useSiteStore } from '@/store/site'

const site = useSiteStore()
</script>

<template>
  <div class="auth-page">
    <el-card class="auth-card" shadow="never">
      <div class="auth-brand">
        <img v-if="site.logo" :src="site.logo" alt="" class="brand-logo" />
        <span v-else class="brand-mark">YS</span>
        <span>{{ site.name }}</span>
      </div>
      <h2>找回密码</h2>
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="找回密码暂未开放"
        description="P-A05 / P-A06 本轮未实现，接口与页面编号已保留。"
      />
      <div class="auth-foot">
        <router-link to="/login">返回登录</router-link>
      </div>
    </el-card>
  </div>
</template>
