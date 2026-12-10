<script setup lang="ts">
import { ElMessage } from 'element-plus'
import { useSiteStore } from '@/store/site'

const site = useSiteStore()

function notOpen(): void {
  ElMessage.info('注册接口接入后启用')
}
</script>

<template>
  <div class="auth-page">
    <el-card class="auth-card" shadow="never">
      <div class="auth-brand">
        <img v-if="site.logo" :src="site.logo" alt="" class="brand-logo" />
        <span v-else class="brand-mark">YS</span>
        <span>{{ site.name }}</span>
      </div>
      <h2>注册</h2>
      <p class="auth-sub">注册流程骨架已就绪，待 P-A01/P-A02 接口接入</p>
      <el-alert type="info" :closable="false" show-icon title="手机号验证码注册将在认证模块实现后启用" />
      <el-button class="auth-submit" type="primary" @click="notOpen">注册（待接入）</el-button>
      <div class="auth-foot">
        已有账号？<router-link to="/login">返回登录</router-link>
      </div>
    </el-card>
  </div>
</template>
