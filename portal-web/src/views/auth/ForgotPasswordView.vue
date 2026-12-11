<script setup lang="ts">
import AppIcon from '@/components/AppIcon.vue'
import AuthShell from '@/components/AuthShell.vue'
</script>

<template>
  <AuthShell mode="forgot">
    <div class="auth-top">
      <h2>找回密码</h2>
      <p>通过手机号验证身份，重新设置登录密码</p>
    </div>

    <el-alert
      type="warning"
      :closable="false"
      show-icon
      title="找回密码暂未开放"
      description="P-A05 / P-A06 本轮未实现，接口与页面编号已保留。"
    />

    <router-link class="btn btn-primary btn-lg btn-block auth-back" to="/login">
      <AppIcon name="arrowLeft" :size="16" /> 返回登录
    </router-link>
  </AuthShell>
</template>
