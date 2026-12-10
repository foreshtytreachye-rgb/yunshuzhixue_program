import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'
import { hasToken } from '@/utils/token'
import { usePermissionStore } from '@/store/permission'
import { AUTH_BYPASS } from '@/config/auth'

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('@/views/login/LoginView.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/',
    component: () => import('@/layouts/AdminLayout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'dashboard',
        component: () => import('@/views/dashboard/DashboardView.vue'),
        meta: { title: '数据看板', group: '概览', permission: 'dashboard:view' }
      },
      {
        path: 'content/subjects',
        name: 'subjects',
        component: () => import('@/views/content/SubjectView.vue'),
        meta: { title: '学科管理', group: '内容管理', permission: 'subject:view' }
      },
      {
        path: 'content/courses',
        name: 'courses',
        component: () => import('@/views/content/CourseView.vue'),
        meta: { title: 'B站课程库', group: '内容管理', permission: 'course:view' }
      },
      {
        path: 'content/questions',
        name: 'questions',
        component: () => import('@/views/content/QuestionView.vue'),
        meta: { title: '题库管理', group: '内容管理', permission: 'question:view' }
      },
      {
        path: 'content/interview-questions',
        name: 'interview-questions',
        component: () => import('@/views/content/InterviewBankView.vue'),
        meta: { title: '面试题库管理', group: '内容管理', permission: 'interviewbank:view' }
      },
      {
        path: 'content/routes',
        name: 'routes',
        component: () => import('@/views/content/RouteManageView.vue'),
        meta: { title: '学习路线管理', group: '内容管理', permission: 'route:view' }
      },
      {
        path: 'students',
        name: 'students',
        component: () => import('@/views/student/StudentListView.vue'),
        meta: { title: '学员管理', group: '学员管理', permission: 'student:view' }
      },
      {
        path: 'system/users',
        name: 'users',
        component: () => import('@/views/system/UserView.vue'),
        meta: { title: '用户管理', group: '系统管理', permission: 'user:view' }
      },
      {
        path: 'system/roles',
        name: 'roles',
        component: () => import('@/views/system/RoleView.vue'),
        meta: { title: '角色管理', group: '系统管理', superAdminOnly: true }
      },
      {
        path: 'system/logs',
        name: 'logs',
        component: () => import('@/views/system/OperationLogView.vue'),
        meta: { title: '操作日志', group: '系统管理', permission: 'system:log_view' }
      },
      {
        path: 'system/settings',
        name: 'settings',
        component: () => import('@/views/system/SettingsView.vue'),
        meta: { title: '系统设置', group: '系统管理', permission: 'system:setting' }
      }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/dashboard' }
]

const router = createRouter({
  history: createWebHistory('/admin/'),
  routes
})

router.beforeEach((to) => {
  // 开发预览：免登录直接进入后台布局（生产构建关闭）
  if (AUTH_BYPASS) {
    return to.name === 'login' ? { name: 'dashboard' } : true
  }
  if (!to.meta.public && !hasToken()) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.name === 'login' && hasToken()) {
    return { name: 'dashboard' }
  }
  const permissionStore = usePermissionStore()
  // 权限资料未加载（后端未启动/首次进入）时不拦截，加载后由布局与指令控制
  if (permissionStore.roleCode) {
    if (to.meta.superAdminOnly && !permissionStore.isSuperAdmin) {
      return { name: 'dashboard' }
    }
    if (to.meta.permission && !permissionStore.hasPermission(to.meta.permission as string)) {
      return { name: 'dashboard' }
    }
  }
  return true
})

export default router
