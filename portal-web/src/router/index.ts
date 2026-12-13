import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { hasToken } from '@/utils/token'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/auth/LoginView.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/register',
    name: 'register',
    component: () => import('@/views/auth/RegisterView.vue'),
    meta: { title: '注册', public: true }
  },
  {
    path: '/forgot',
    name: 'forgot',
    component: () => import('@/views/auth/ForgotPasswordView.vue'),
    meta: { title: '找回密码', public: true }
  },
  {
    path: '/',
    component: () => import('@/layouts/DefaultLayout.vue'),
    children: [
      {
        path: '',
        name: 'home',
        component: () => import('@/views/home/HomeView.vue'),
        meta: { title: '首页', public: true }
      },
      {
        path: 'bank',
        name: 'bank',
        component: () => import('@/views/questions/QuestionBankView.vue'),
        meta: { title: '题库中心', public: true }
      },
      {
        path: 'practice',
        name: 'practice',
        component: () => import('@/views/practice/PracticeView.vue'),
        meta: { title: '刷题练习', requiresAuth: true, immersive: true }
      },
      {
        path: 'mistakes',
        name: 'mistakes',
        component: () => import('@/views/wrong-book/WrongBookView.vue'),
        meta: { title: '错题本', requiresAuth: true }
      },
      {
        path: 'routes',
        name: 'routes',
        component: () => import('@/views/routes/RoutesView.vue'),
        meta: { title: '学习路线', requiresAuth: true }
      },
      {
        path: 'interview',
        name: 'interview-config',
        component: () => import('@/views/interview/InterviewConfigView.vue'),
        meta: { title: 'AI 面试', requiresAuth: true }
      },
      {
        path: 'interview/session',
        name: 'interview-session',
        component: () => import('@/views/interview/InterviewSessionView.vue'),
        meta: { title: '模拟面试', requiresAuth: true, immersive: true }
      },
      {
        path: 'interview/report/:id',
        name: 'interview-report',
        component: () => import('@/views/interview/InterviewReportView.vue'),
        meta: { title: '面试报告', requiresAuth: true }
      },
      {
        path: 'interview/records',
        name: 'interview-records',
        component: () => import('@/views/interview/InterviewRecordsView.vue'),
        meta: { title: '面试记录', requiresAuth: true }
      },
      {
        path: 'profile',
        name: 'profile',
        component: () => import('@/views/profile/ProfileView.vue'),
        meta: { title: '个人中心', requiresAuth: true }
      }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory('/'),
  routes
})

router.beforeEach((to) => {
  if (to.meta.requiresAuth && !hasToken()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if ((to.name === 'login' || to.name === 'register') && hasToken()) {
    return { name: 'home' }
  }
  return true
})

export default router
