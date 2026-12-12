<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import AppIcon from '@/components/AppIcon.vue'
import {
  completeRouteCourse,
  getPortalRouteDetail,
  getPortalRoutes
} from '@/api/route'
import type {
  PortalRouteCourse,
  PortalRouteDetail,
  PortalRouteSubjectNode,
  PortalRouteSummary
} from '@/types/api'

const catalog = ref<PortalRouteSubjectNode[]>([])
const loading = ref(true)
const loadError = ref(false)
const selectedSubjectId = ref<number | null>(null)
const selectedRouteId = ref<number | null>(null)
const detail = ref<PortalRouteDetail | null>(null)
const detailLoading = ref(false)
const completingIds = ref<Set<number>>(new Set())
const failedCovers = ref<Set<number>>(new Set())

let detailRequestSeq = 0

const COVER_PALETTES = [
  'linear-gradient(135deg, #4f46e5, #7c3aed)',
  'linear-gradient(135deg, #0ea5e9, #06b6d4)',
  'linear-gradient(135deg, #10b981, #14b8a6)',
  'linear-gradient(135deg, #f59e0b, #f97316)',
  'linear-gradient(135deg, #ec4899, #f43f5e)',
  'linear-gradient(135deg, #6366f1, #0ea5e9)'
]

const selectedSubject = computed(
  () => catalog.value.find((item) => item.subjectId === selectedSubjectId.value) ?? null
)
const routes = computed<PortalRouteSummary[]>(() => selectedSubject.value?.routes ?? [])
const selectedRoute = computed(
  () => routes.value.find((item) => item.id === selectedRouteId.value) ?? routes.value[0] ?? null
)
const courses = computed<PortalRouteCourse[]>(() =>
  detail.value && detail.value.id === selectedRouteId.value ? detail.value.courses : []
)

const totalDurationMinutes = computed(() => {
  if (!detail.value || detail.value.id !== selectedRouteId.value) return null
  return detail.value.courses.reduce((sum, course) => sum + (course.durationMinutes ?? 0), 0)
})

function formatDuration(minutes: number): string {
  if (!minutes || minutes <= 0) return '0 分钟'
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  if (hours <= 0) return `${rest} 分钟`
  return rest > 0 ? `${hours} 小时 ${rest} 分钟` : `${hours} 小时`
}

function educationText(value: string | null): string {
  return value?.trim() || '不限'
}

function bilibiliUrl(bvid: string): string {
  return `https://www.bilibili.com/video/${bvid}`
}

function coverStyle(course: PortalRouteCourse): Record<string, string> {
  return {
    background: COVER_PALETTES[course.courseId % COVER_PALETTES.length] ?? COVER_PALETTES[0]
  }
}

/** B 站封面为 http 外链，统一升级为 https，避免生产环境混合内容拦截。 */
function coverSrc(course: PortalRouteCourse): string {
  const url = course.coverUrl ?? ''
  return url.replace(/^http:\/\//, 'https://')
}

function onCoverError(courseId: number): void {
  failedCovers.value = new Set([...failedCovers.value, courseId])
}

function isCompleting(routeCourseId: number): boolean {
  return completingIds.value.has(routeCourseId)
}

async function loadDetail(routeId: number): Promise<void> {
  const seq = ++detailRequestSeq
  detailLoading.value = true
  try {
    const data = await getPortalRouteDetail(routeId)
    if (seq === detailRequestSeq) detail.value = data
  } catch {
    if (seq === detailRequestSeq) detail.value = null
  } finally {
    if (seq === detailRequestSeq) detailLoading.value = false
  }
}

function syncSelection(): void {
  const currentSubject = catalog.value.find((item) => item.subjectId === selectedSubjectId.value)
  const subject =
    currentSubject ??
    catalog.value.find((item) => item.routes.length > 0) ??
    catalog.value[0] ??
    null
  selectedSubjectId.value = subject?.subjectId ?? null

  const route =
    subject?.routes.find((item) => item.id === selectedRouteId.value) ?? subject?.routes[0] ?? null
  selectedRouteId.value = route?.id ?? null
  detail.value = null
  if (route) void loadDetail(route.id)
}

async function loadCatalog(): Promise<void> {
  loading.value = true
  loadError.value = false
  try {
    catalog.value = await getPortalRoutes()
    syncSelection()
  } catch {
    loadError.value = true
  } finally {
    loading.value = false
  }
}

function selectSubject(node: PortalRouteSubjectNode): void {
  if (node.subjectId === selectedSubjectId.value) return
  selectedSubjectId.value = node.subjectId
  selectedRouteId.value = node.routes[0]?.id ?? null
  detail.value = null
  if (selectedRouteId.value) void loadDetail(selectedRouteId.value)
}

function selectRoute(route: PortalRouteSummary): void {
  if (route.id === selectedRouteId.value) return
  selectedRouteId.value = route.id
  detail.value = null
  void loadDetail(route.id)
}

async function markCompleted(course: PortalRouteCourse): Promise<void> {
  if (course.completed || isCompleting(course.routeCourseId)) return
  completingIds.value = new Set([...completingIds.value, course.routeCourseId])
  try {
    const progress = await completeRouteCourse(course.routeCourseId, course.courseId)
    course.completed = true
    const summary = routes.value.find((item) => item.id === selectedRouteId.value)
    if (summary) {
      summary.courseCount = progress.courseCount
      summary.completedCourseCount = progress.completedCourseCount
      summary.progress = progress.progress
    }
    ElMessage.success(`已标记《${course.name}》为学完`)
  } catch {
    // 统一错误提示由请求拦截器处理
  } finally {
    const next = new Set(completingIds.value)
    next.delete(course.routeCourseId)
    completingIds.value = next
  }
}

onMounted(() => {
  void loadCatalog()
})
</script>

<template>
  <section class="page-hero">
    <div class="container">
      <div class="eyebrow">LEARNING PATH</div>
      <h1>学习路线</h1>
      <p>跟着路线系统学完一个方向 · 每门课程可跳转 B 站学习，学完记得标记进度</p>
    </div>
  </section>

  <section class="page-body">
    <div class="container">
      <div v-if="loading" class="route-state card">
        <span class="route-spinner" aria-hidden="true" />
        <p>正在加载学习路线…</p>
      </div>

      <div v-else-if="loadError" class="route-state card">
        <span class="state-emoji">😵</span>
        <h3>学习路线加载失败</h3>
        <p>请检查网络后重试</p>
        <button class="btn btn-primary btn-sm" type="button" @click="loadCatalog">重新加载</button>
      </div>

      <div v-else-if="catalog.length === 0" class="route-state card">
        <span class="state-emoji">🗺️</span>
        <h3>暂无学习路线</h3>
        <p>课程路线正在整理中，敬请期待</p>
      </div>

      <template v-else>
        <div class="subject-cards">
          <button
            v-for="node in catalog"
            :key="node.subjectId"
            type="button"
            class="subject-card"
            :class="{ active: node.subjectId === selectedSubjectId, disabled: node.routeCount === 0 }"
            @click="selectSubject(node)"
          >
            <span v-if="node.subjectId === selectedSubjectId" class="sc-check">
              <AppIcon name="check" :size="10" />
            </span>
            <span class="sc-ico">{{ node.subjectIcon }}</span>
            <span class="sc-name">{{ node.subjectName }}</span>
            <span class="sc-count">
              <AppIcon name="route" :size="11" />
              {{ node.routeCount }} 条路线
            </span>
          </button>
        </div>

        <div v-if="!selectedSubject" class="route-state card">
          <span class="state-emoji">🧭</span>
          <h3>请选择一个学科方向</h3>
          <p>选择上方的学科卡片，查看对应的学习路线</p>
        </div>

        <div v-else-if="routes.length === 0" class="route-state card">
          <span class="state-emoji">🌱</span>
          <h3>该学科暂无学习路线</h3>
          <p>可以先选择其他学科，或稍后再来看看</p>
        </div>

        <template v-else>
          <div v-if="routes.length > 1" class="route-tabs">
            <button
              v-for="route in routes"
              :key="route.id"
              type="button"
              class="route-tab"
              :class="{ active: selectedRoute?.id === route.id }"
              @click="selectRoute(route)"
            >
              <span class="rt-name">{{ route.name }}</span>
              <span class="rt-prog">
                {{ route.completedCourseCount }}/{{ route.courseCount }} 门 · {{ route.progress }}%
              </span>
            </button>
          </div>

          <div v-if="selectedRoute" class="route-head">
            <div class="rh-inner">
              <div class="rh-top">
                <div class="grow">
                  <h2>{{ selectedRoute.name }}</h2>
                  <div class="rh-aud">
                    <AppIcon name="graduation" :size="13" />
                    适合学历：{{ educationText(selectedRoute.targetEducation) }}
                  </div>
                  <p class="rh-desc">{{ selectedRoute.description || '按列表顺序逐门学习，稳步推进。' }}</p>
                </div>
                <div class="rh-meta">
                  <div class="rm">
                    <b>{{ selectedRoute.courseCount }}</b>
                    <span>门课程</span>
                  </div>
                  <div class="rm">
                    <b>{{ totalDurationMinutes === null ? '—' : formatDuration(totalDurationMinutes) }}</b>
                    <span>总计时长</span>
                  </div>
                  <div class="rm">
                    <b>{{ selectedRoute.completedCourseCount }}</b>
                    <span>已学完</span>
                  </div>
                </div>
              </div>
              <div class="rh-progress">
                <span class="rp-txt">
                  学习进度 <b>{{ selectedRoute.completedCourseCount }} / {{ selectedRoute.courseCount }}</b>
                  · {{ selectedRoute.progress }}%
                </span>
                <div class="progress">
                  <span :style="{ width: `${selectedRoute.progress}%` }" />
                </div>
                <span class="rp-txt">
                  {{ selectedRoute.progress === 100 ? '已全部学完 🎉' : '按列表顺序学习' }}
                </span>
              </div>
            </div>
          </div>

          <div v-if="detailLoading" class="course-list">
            <div v-for="index in 4" :key="index" class="course-skeleton">
              <span class="sk-no" />
              <span class="sk-cover" />
              <span class="sk-lines">
                <i /><i />
              </span>
            </div>
          </div>

          <div v-else-if="courses.length === 0" class="route-state card">
            <span class="state-emoji">📚</span>
            <h3>课程筹备中，敬请期待</h3>
            <p>路线课程正在整理中</p>
          </div>

          <div v-else class="course-list">
            <div
              v-for="(course, index) in courses"
              :key="course.routeCourseId"
              class="course-item"
              :class="{ done: course.completed }"
            >
              <span class="ci-no">
                <AppIcon v-if="course.completed" name="check" :size="13" />
                <template v-else>{{ index + 1 }}</template>
              </span>
              <span class="course-cover" :style="coverStyle(course)">
                <img
                  v-if="course.coverUrl && !failedCovers.has(course.courseId)"
                  :src="coverSrc(course)"
                  alt=""
                  referrerpolicy="no-referrer"
                  loading="lazy"
                  @error="onCoverError(course.courseId)"
                />
                <span v-else class="cv-fallback"><AppIcon name="play" :size="18" /></span>
              </span>
              <div class="ci-main">
                <div class="ci-title">{{ course.name }}</div>
                <div class="ci-meta">
                  <span><AppIcon name="clock" :size="11" /> {{ formatDuration(course.durationMinutes) }}</span>
                  <span><AppIcon name="book" :size="11" /> {{ course.source === 1 ? 'B站' : '其他平台' }}</span>
                  <span v-if="course.bvid" class="bv">BV{{ course.bvid.replace(/^BV/, '') }}</span>
                </div>
              </div>
              <div class="ci-actions">
                <a
                  v-if="course.bvid"
                  class="btn btn-ghost btn-sm"
                  :href="bilibiliUrl(course.bvid)"
                  target="_blank"
                  rel="noopener"
                >
                  <AppIcon name="external" :size="13" /> 去 B 站学习
                </a>
                <span v-else class="btn btn-ghost btn-sm" aria-disabled="true">其他平台课程</span>
                <span v-if="course.completed" class="done-tag">
                  <AppIcon name="check" :size="14" /> 已学完
                </span>
                <button
                  v-else
                  type="button"
                  class="btn btn-primary btn-sm"
                  :disabled="isCompleting(course.routeCourseId)"
                  @click="markCompleted(course)"
                >
                  <AppIcon name="check" :size="13" />
                  {{ isCompleting(course.routeCourseId) ? '标记中…' : '标记已学完' }}
                </button>
              </div>
            </div>
          </div>
        </template>
      </template>
    </div>
  </section>
</template>

<style scoped>
.subject-cards {
  display: grid;
  grid-template-columns: repeat(5, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 22px;
}

.subject-card {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  padding: 15px;
  border: 1.5px solid var(--line-2);
  border-radius: 13px;
  background: var(--surface);
  text-align: left;
  cursor: pointer;
  transition: all 0.18s var(--ease);
}

.subject-card:hover {
  border-color: var(--primary-200);
  transform: translateY(-2px);
  box-shadow: var(--shadow-sm);
}

.subject-card.active {
  border-color: var(--primary);
  background: #fbfbff;
  box-shadow: 0 6px 18px rgba(79, 70, 229, 0.1);
}

.subject-card.disabled {
  opacity: 0.55;
  background: #fafbfd;
}

.subject-card.disabled.active {
  opacity: 0.8;
}

.sc-ico {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  margin-bottom: 9px;
  border-radius: 9px;
  background: var(--bg);
  font-size: 17px;
}

.subject-card.active .sc-ico {
  background: var(--primary-soft);
}

.sc-name {
  min-height: 34px;
  color: var(--text-2);
  font-size: 12px;
  font-weight: 600;
  line-height: 1.45;
}

.subject-card.active .sc-name {
  color: var(--primary);
}

.sc-count {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 3px;
  color: var(--text-3);
  font-size: 10.5px;
}

.sc-check {
  position: absolute;
  top: 10px;
  right: 10px;
  display: grid;
  place-items: center;
  width: 16px;
  height: 16px;
  border-radius: 50%;
  background: var(--primary);
  color: #fff;
}

.route-tabs {
  display: flex;
  gap: 8px;
  margin-bottom: 16px;
  padding-bottom: 2px;
  overflow-x: auto;
}

.route-tab {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 3px;
  min-width: 160px;
  padding: 10px 16px;
  border: 1px solid var(--line);
  border-radius: 11px;
  background: var(--surface);
  text-align: left;
  cursor: pointer;
  transition: all 0.18s var(--ease);
}

.route-tab:hover {
  border-color: var(--primary-200);
}

.route-tab.active {
  border-color: var(--primary);
  background: var(--primary-soft);
}

.rt-name {
  color: var(--text-2);
  font-size: 12.5px;
  font-weight: 600;
  white-space: nowrap;
}

.route-tab.active .rt-name {
  color: var(--primary);
}

.rt-prog {
  color: var(--text-3);
  font-size: 10.5px;
}

.route-tab.active .rt-prog {
  color: var(--primary);
  opacity: 0.8;
}

.route-head {
  position: relative;
  margin-bottom: 16px;
  padding: 26px 28px;
  overflow: hidden;
  border-radius: 18px;
  color: #fff;
  background: radial-gradient(500px 260px at 88% 0%, rgba(124, 58, 237, 0.5), transparent 60%),
    linear-gradient(120deg, #1e1b4b, #312e81 55%, #155e75);
}

.route-head::after {
  content: "";
  position: absolute;
  right: -50px;
  bottom: -100px;
  width: 260px;
  height: 260px;
  border-radius: 50%;
  border: 1px solid rgba(255, 255, 255, 0.12);
  box-shadow: 0 0 0 36px rgba(255, 255, 255, 0.03), 0 0 0 72px rgba(255, 255, 255, 0.02);
}

.rh-inner {
  position: relative;
  z-index: 1;
}

.rh-top {
  display: flex;
  flex-wrap: wrap;
  align-items: flex-start;
  gap: 16px;
}

.rh-top .grow {
  flex: 1;
  min-width: 240px;
}

.route-head h2 {
  margin: 0;
  font-size: 24px;
  font-weight: 800;
  letter-spacing: -0.3px;
}

.rh-aud {
  display: flex;
  align-items: center;
  gap: 5px;
  margin-top: 5px;
  color: #a5b4fc;
  font-size: 11.5px;
}

.rh-desc {
  max-width: 660px;
  margin: 10px 0 0;
  color: #cbd5e1;
  font-size: 12.5px;
  line-height: 1.7;
}

.rh-meta {
  display: flex;
  flex: none;
  gap: 26px;
  margin-left: auto;
}

.rm {
  text-align: center;
}

.rm b {
  display: block;
  font-size: 19px;
  font-weight: 800;
}

.rm span {
  color: #a5b4fc;
  font-size: 10.5px;
}

.rh-progress {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.1);
}

.rp-txt {
  color: #c7d2fe;
  font-size: 11.5px;
  white-space: nowrap;
}

.rp-txt b {
  color: #fff;
}

.rh-progress .progress {
  flex: 1;
  height: 6px;
  overflow: hidden;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.14);
}

.rh-progress .progress > span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #818cf8, #22d3ee);
  transition: width 0.4s var(--ease);
}

.course-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.course-item {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 14px 18px;
  border: 1px solid var(--line-2);
  border-radius: 13px;
  background: var(--surface);
  transition: all 0.18s var(--ease);
}

.course-item:hover {
  border-color: var(--primary-200);
  box-shadow: var(--shadow-sm);
}

.course-item.done {
  background: #fbfdfc;
}

.ci-no {
  display: grid;
  place-items: center;
  flex: none;
  width: 27px;
  height: 27px;
  border-radius: 8px;
  background: var(--bg);
  color: var(--text-3);
  font-size: 12px;
  font-weight: 700;
}

.course-item.done .ci-no {
  background: var(--success-soft);
  color: var(--success);
}

.course-cover {
  position: relative;
  display: grid;
  place-items: center;
  flex: none;
  width: 92px;
  height: 56px;
  overflow: hidden;
  border-radius: 9px;
  color: #fff;
}

.course-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.cv-fallback {
  display: grid;
  place-items: center;
  width: 100%;
  height: 100%;
  opacity: 0.9;
}

.ci-main {
  flex: 1;
  min-width: 0;
}

.ci-title {
  color: var(--text);
  font-size: 13.5px;
  font-weight: 600;
  line-height: 1.45;
}

.ci-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 14px;
  margin-top: 4px;
  color: var(--text-3);
  font-size: 11px;
}

.ci-meta span {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.ci-meta .bv {
  font-family: var(--mono);
  font-size: 10.5px;
  letter-spacing: 0.2px;
}

.ci-actions {
  display: flex;
  flex: none;
  align-items: center;
  gap: 7px;
}

.done-tag {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  padding: 0 10px;
  color: var(--success);
  font-size: 12px;
  font-weight: 600;
}

.route-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 50px 20px;
  text-align: center;
}

.route-state h3 {
  margin: 4px 0 0;
  color: var(--ink);
  font-size: 16px;
}

.route-state p {
  margin: 0 0 12px;
  color: var(--text-3);
  font-size: 12.5px;
}

.state-emoji {
  font-size: 34px;
  line-height: 1;
}

.route-spinner {
  width: 26px;
  height: 26px;
  border: 3px solid var(--primary-100);
  border-top-color: var(--primary);
  border-radius: 50%;
  animation: route-spin 0.8s linear infinite;
}

@keyframes route-spin {
  to {
    transform: rotate(360deg);
  }
}

.course-skeleton {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 14px 18px;
  border: 1px solid var(--line-2);
  border-radius: 13px;
  background: var(--surface);
}

.sk-no {
  flex: none;
  width: 27px;
  height: 27px;
  border-radius: 8px;
  background: var(--bg-2);
}

.sk-cover {
  flex: none;
  width: 92px;
  height: 56px;
  border-radius: 9px;
  background: var(--bg-2);
}

.sk-lines {
  display: flex;
  flex: 1;
  flex-direction: column;
  gap: 8px;
}

.sk-lines i {
  display: block;
  height: 11px;
  border-radius: 6px;
  background: var(--bg-2);
}

.sk-lines i:first-child {
  width: 55%;
}

.sk-lines i:last-child {
  width: 32%;
}

@media (max-width: 1024px) {
  .subject-cards {
    grid-template-columns: repeat(4, minmax(0, 1fr));
  }
}

@media (max-width: 860px) {
  .subject-cards {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 640px) {
  .subject-cards {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .route-head {
    padding: 22px 20px;
  }

  .rh-meta {
    width: 100%;
    justify-content: space-around;
    margin: 14px 0 0;
    padding-top: 14px;
    border-top: 1px solid rgba(255, 255, 255, 0.1);
  }

  .course-item {
    flex-wrap: wrap;
  }

  .ci-actions {
    width: 100%;
    justify-content: flex-end;
  }

  .rh-progress {
    flex-wrap: wrap;
  }
}
</style>
