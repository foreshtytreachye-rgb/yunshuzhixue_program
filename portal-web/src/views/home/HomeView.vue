<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()
</script>

<template>
  <section class="hero">
    <div class="container">
      <p class="hero-eyebrow">AI 赋能的智能面试训练平台</p>
      <h1>把每一次练习<br />变成更接近 Offer 的一步</h1>
      <p class="hero-lead">
        从系统刷题、错题纠偏，到 AI 模拟面试与能力报告，清晰看见每一步成长。
      </p>
      <div class="hero-actions">
        <el-button type="primary" size="large" @click="router.push('/bank')">进入题库</el-button>
        <el-button size="large" @click="router.push('/interview')">开始 AI 面试</el-button>
      </div>
    </div>
  </section>

  <section class="container feature-grid">
    <article v-for="item in [
      { title: '海量题库', desc: '学科 → 阶段 → 题目，覆盖单选、多选、判断与简答。', to: '/bank' },
      { title: 'AI 模拟面试', desc: '逐题评分、能力雷达与提升建议，还原真实面试节奏。', to: '/interview' },
      { title: '错题本', desc: '错误分级、连续答对掌握判定，聚焦真正薄弱点。', to: '/mistakes' },
      { title: '学习路线', desc: '按学科规划课程顺序，学完一门标记一门。', to: '/routes' }
    ]" :key="item.to" class="feature-card">
      <h3>{{ item.title }}</h3>
      <p>{{ item.desc }}</p>
      <el-button text type="primary" @click="router.push(item.to)">去体验 →</el-button>
    </article>
  </section>
</template>
