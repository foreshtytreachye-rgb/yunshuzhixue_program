<script setup lang="ts">
import { computed, onMounted, type Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowDown,
  Avatar,
  ChatDotRound,
  Collection,
  Document,
  Guide,
  House,
  Odometer,
  Reading,
  Setting,
  Tickets,
  Tools,
  User,
  UserFilled,
  VideoPlay
} from '@element-plus/icons-vue'
import { useUserStore } from '@/store/user'
import { usePermissionStore } from '@/store/permission'
import { useSiteStore } from '@/store/site'
import { AUTH_BYPASS } from '@/config/auth'

interface MenuItem {
  index: string
  label: string
  icon?: Component
  permission?: string
  superAdminOnly?: boolean
  children?: MenuItem[]
}

const route = useRoute()
const router = useRouter()
const user = useUserStore()
const permission = usePermissionStore()
const site = useSiteStore()

const allMenus: MenuItem[] = [
  { index: '/dashboard', label: '数据看板', icon: Odometer, permission: 'dashboard:view' },
  {
    index: '/content',
    label: '内容管理',
    icon: Collection,
    children: [
      { index: '/content/subjects', label: '学科管理', icon: Reading, permission: 'subject:view' },
      { index: '/content/courses', label: 'B站课程库', icon: VideoPlay, permission: 'course:view' },
      { index: '/content/questions', label: '题库管理', icon: Document, permission: 'question:view' },
      { index: '/content/interview-questions', label: '面试题库管理', icon: ChatDotRound, permission: 'interviewbank:view' },
      { index: '/content/routes', label: '学习路线', icon: Guide, permission: 'route:view' }
    ]
  },
  { index: '/students', label: '学员管理', icon: User, permission: 'student:view' },
  {
    index: '/system',
    label: '系统管理',
    icon: Setting,
    children: [
      { index: '/system/users', label: '用户管理', icon: UserFilled, permission: 'user:view' },
      { index: '/system/roles', label: '角色管理', icon: Avatar, superAdminOnly: true },
      { index: '/system/logs', label: '操作日志', icon: Tickets, permission: 'system:log_view' },
      { index: '/system/settings', label: '系统设置', icon: Tools, permission: 'system:setting' }
    ]
  }
]

/** 权限资料未加载时不隐藏菜单，避免后端未启动时页面无法进入。 */
const visibleMenus = computed(() => {
  if (!permission.roleCode) return allMenus
  return allMenus
    .map((item) => {
      if (item.children) {
        return { ...item, children: item.children.filter(isVisible) }
      }
      return item
    })
    .filter((item) => (item.children ? item.children.length > 0 : isVisible(item)))
})

const breadcrumbs = computed(() => {
  return ['管理控制台', route.meta.group as string | undefined, route.meta.title as string | undefined]
    .filter((item): item is string => Boolean(item))
})

const accountName = computed(() => user.profile?.account || '管理员')
const roleName = computed(() => user.profile?.roleName || '后台账号')
const avatarText = computed(() => accountName.value.trim().slice(0, 1).toUpperCase() || 'A')

function isVisible(item: MenuItem): boolean {
  if (item.superAdminOnly && !permission.isSuperAdmin) return false
  if (item.permission && !permission.hasPermission(item.permission)) return false
  return true
}

onMounted(async () => {
  if (!site.loaded) {
    void site.load()
  }
  if (!AUTH_BYPASS && user.isLoggedIn && !user.profile) {
    try {
      await user.loadProfile()
    } catch {
      // 401 由请求拦截器处理；后端未实现时保留骨架可用
    }
  }
  await ensureCurrentRouteAllowed()
})

/** 权限资料加载后再校验当前路由，避免直链绕过菜单权限。 */
async function ensureCurrentRouteAllowed(): Promise<void> {
  const needed = route.meta.permission as string | undefined
  if (route.meta.superAdminOnly && !permission.isSuperAdmin) {
    await router.replace('/dashboard')
    return
  }
  if (needed && !permission.hasPermission(needed)) {
    await router.replace('/dashboard')
  }
}

async function logout(): Promise<void> {
  await user.logout()
  await router.replace('/login')
}

function handleUserCommand(command: string): void {
  if (command === 'logout') {
    void logout()
  } else if (command === 'portal') {
    window.open('/', '_blank', 'noopener')
  }
}
</script>

<template>
  <el-container class="admin-shell">
    <el-aside width="220px" class="admin-aside">
      <div class="admin-brand">
        <img v-if="site.logo" :src="site.logo" alt="Logo" class="admin-brand-logo" />
        <span v-else class="admin-brand-mark">YS</span>
        <span class="admin-brand-text">{{ site.name }}<small>管理后台</small></span>
      </div>
      <el-menu
        :default-active="route.path"
        :default-openeds="['/content', '/system']"
        router
        class="admin-menu"
        background-color="transparent"
        text-color="#cbd5e1"
        active-text-color="#ffffff"
      >
        <template v-for="item in visibleMenus" :key="item.index">
          <el-sub-menu v-if="item.children" :index="item.index">
            <template #title>
              <el-icon v-if="item.icon"><component :is="item.icon" /></el-icon>
              <span>{{ item.label }}</span>
            </template>
            <el-menu-item v-for="child in item.children" :key="child.index" :index="child.index">
              <el-icon v-if="child.icon"><component :is="child.icon" /></el-icon>
              <span>{{ child.label }}</span>
            </el-menu-item>
          </el-sub-menu>
          <el-menu-item v-else :index="item.index">
            <el-icon v-if="item.icon"><component :is="item.icon" /></el-icon>
            <span>{{ item.label }}</span>
          </el-menu-item>
        </template>
      </el-menu>
      <a class="admin-aside-foot" href="/" target="_blank" rel="noopener">
        <el-icon><House /></el-icon> 返回学员前台 ↗
      </a>
    </el-aside>

    <el-container>
      <el-header class="admin-header">
        <el-breadcrumb separator="/">
          <el-breadcrumb-item v-for="(item, index) in breadcrumbs" :key="item + index">
            {{ item }}
          </el-breadcrumb-item>
        </el-breadcrumb>
        <span v-if="AUTH_BYPASS" class="admin-preview-badge">预览模式 · 免登录</span>
        <el-dropdown v-else trigger="click" @command="handleUserCommand">
          <button class="admin-user-trigger" type="button">
            <span class="admin-avatar">
              <img v-if="site.defaultAvatar" :src="site.defaultAvatar" alt="" />
              <template v-else>{{ avatarText }}</template>
            </span>
            <span class="admin-user-meta">
              <span class="admin-user-name">{{ accountName }}</span>
              <span class="admin-user-role">{{ roleName }}</span>
            </span>
            <el-icon class="admin-user-caret"><ArrowDown /></el-icon>
          </button>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item command="portal" icon="House">返回学员前台</el-dropdown-item>
              <el-dropdown-item command="logout" divided icon="SwitchButton">退出登录</el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </el-header>
      <el-main class="admin-main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>
