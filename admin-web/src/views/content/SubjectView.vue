<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox, type FormInstance, type FormRules } from 'element-plus'
import AdminPage from '@/components/AdminPage.vue'
import StatCards from '@/components/StatCards.vue'
import {
  createStage,
  createSubject,
  deleteStage,
  deleteSubject,
  fetchSubjectStats,
  fetchSubjects,
  moveStage,
  moveSubject,
  updateStage,
  updateStageStatus,
  updateSubject,
  type SortMove,
  type StageItem,
  type SubjectItem,
  type SubjectStats
} from '@/api/subject'

const THEME_COLORS = [
  '#6366f1', '#8b5cf6', '#0ea5e9', '#14b8a6',
  '#f59e0b', '#ef4444', '#ec4899', '#f97316'
]

const loading = ref(false)
const stats = ref<SubjectStats>({
  subjectCount: 0,
  hasStageSubjectCount: 0,
  stageCount: 0,
  questionCount: 0
})
const subjects = ref<SubjectItem[]>([])

const statItems = computed(() => [
  { label: '总学科数', value: stats.value.subjectCount, hint: '按排序号展示', tone: 'primary' as const },
  { label: '有阶段的学科', value: stats.value.hasStageSubjectCount, hint: '至少 1 个阶段', tone: 'success' as const },
  { label: '阶段总数', value: stats.value.stageCount, hint: '含禁用阶段', tone: 'warning' as const },
  { label: '题目总数', value: stats.value.questionCount, hint: '全部未删除题目', tone: 'danger' as const }
])

/* ---------------- 学科表单 ---------------- */
const subjectDialog = ref(false)
const subjectMode = ref<'create' | 'edit'>('create')
const subjectId = ref<number | null>(null)
const subjectSaving = ref(false)
const subjectFormRef = ref<FormInstance>()
const subjectForm = reactive({
  name: '',
  icon: '',
  description: '',
  themeColor: THEME_COLORS[0],
  sortOrder: 1
})

const subjectRules: FormRules = {
  name: [{ required: true, message: '请输入学科名称', trigger: 'blur' }],
  icon: [{ required: true, message: '请输入学科图标 Emoji', trigger: 'blur' }],
  description: [{ required: true, message: '请输入学科描述', trigger: 'blur' }],
  themeColor: [{ required: true, message: '请选择主题颜色', trigger: 'change' }]
}

/* ---------------- 阶段表单 ---------------- */
const stageDialog = ref(false)
const stageMode = ref<'create' | 'edit'>('create')
const stageSubject = ref<SubjectItem | null>(null)
const stageId = ref<number | null>(null)
const stageSaving = ref(false)
const stageFormRef = ref<FormInstance>()
const stageForm = reactive({ name: '', icon: '', sortOrder: 1 })

const stageRules: FormRules = {
  name: [{ required: true, message: '请输入阶段名称', trigger: 'blur' }]
}

async function load(): Promise<void> {
  loading.value = true
  try {
    const [statsData, listData] = await Promise.all([fetchSubjectStats(), fetchSubjects()])
    stats.value = statsData
    subjects.value = listData
  } catch {
    // 拦截器已提示
  } finally {
    loading.value = false
  }
}

function nextSubjectSort(): number {
  return subjects.value.reduce((max, item) => Math.max(max, item.sortOrder || 0), 0) + 1
}

function openSubjectCreate(): void {
  subjectMode.value = 'create'
  subjectId.value = null
  subjectForm.name = ''
  subjectForm.icon = ''
  subjectForm.description = ''
  subjectForm.themeColor = THEME_COLORS[0]
  subjectForm.sortOrder = nextSubjectSort()
  subjectDialog.value = true
  void nextTick(() => subjectFormRef.value?.clearValidate())
}

function openSubjectEdit(subject: SubjectItem): void {
  subjectMode.value = 'edit'
  subjectId.value = subject.id
  subjectForm.name = subject.name
  subjectForm.icon = subject.icon
  subjectForm.description = subject.description
  subjectForm.themeColor = subject.themeColor || THEME_COLORS[0]
  subjectForm.sortOrder = subject.sortOrder
  subjectDialog.value = true
  void nextTick(() => subjectFormRef.value?.clearValidate())
}

async function submitSubject(): Promise<void> {
  const valid = await subjectFormRef.value?.validate().catch(() => false)
  if (!valid) return
  subjectSaving.value = true
  try {
    const payload = {
      name: subjectForm.name.trim(),
      icon: subjectForm.icon.trim(),
      description: subjectForm.description.trim(),
      themeColor: subjectForm.themeColor,
      sortOrder: subjectForm.sortOrder
    }
    if (subjectMode.value === 'create') {
      await createSubject(payload)
      ElMessage.success('学科已创建')
    } else if (subjectId.value) {
      await updateSubject(subjectId.value, payload)
      ElMessage.success('学科已更新')
    }
    subjectDialog.value = false
    await load()
  } catch {
    // 拦截器已提示
  } finally {
    subjectSaving.value = false
  }
}

async function handleMoveSubject(subject: SubjectItem, move: SortMove): Promise<void> {
  try {
    await moveSubject(subject.id, move)
    await load()
  } catch {
    // 拦截器已提示
  }
}

async function removeSubject(subject: SubjectItem): Promise<void> {
  const stagesWithQuestions = subject.stages.filter((stage) => stage.questionCount > 0)
  let message: string
  if (subject.stages.length && stagesWithQuestions.length) {
    message = `学科「${subject.name}」下有 ${subject.stages.length} 个阶段，共 ${subject.questionCount} 道题目。`
  } else if (subject.stages.length) {
    message = `学科「${subject.name}」下有 ${subject.stages.length} 个阶段（暂无题目）。`
  } else {
    message = `学科「${subject.name}」暂无阶段与题目。`
  }
  if (subject.courseCount || subject.routeCount) {
    message += `该学科关联 ${subject.courseCount} 门课程、${subject.routeCount} 条学习路线。`
  }
  message += '存在关联内容时需先删除阶段并解除课程、路线关联，确定继续吗？'
  try {
    await ElMessageBox.confirm(message, '删除学科', {
      type: 'warning',
      confirmButtonText: '删除学科',
      cancelButtonText: '取消'
    })
    await deleteSubject(subject.id)
    ElMessage.success('学科已删除')
    await load()
  } catch {
    // 取消或失败
  }
}

/* ---------------- 阶段 ---------------- */
function openStageCreate(subject: SubjectItem): void {
  stageMode.value = 'create'
  stageSubject.value = subject
  stageId.value = null
  stageForm.name = ''
  stageForm.icon = ''
  stageForm.sortOrder = subject.stages.reduce((max, item) => Math.max(max, item.sortOrder || 0), 0) + 1
  stageDialog.value = true
  void nextTick(() => stageFormRef.value?.clearValidate())
}

function openStageEdit(subject: SubjectItem, stage: StageItem): void {
  stageMode.value = 'edit'
  stageSubject.value = subject
  stageId.value = stage.id
  stageForm.name = stage.name
  stageForm.icon = stage.icon || ''
  stageForm.sortOrder = stage.sortOrder
  stageDialog.value = true
  void nextTick(() => stageFormRef.value?.clearValidate())
}

async function submitStage(): Promise<void> {
  if (!stageSubject.value) return
  const valid = await stageFormRef.value?.validate().catch(() => false)
  if (!valid) return
  stageSaving.value = true
  try {
    const payload = {
      name: stageForm.name.trim(),
      icon: stageForm.icon.trim() || undefined,
      sortOrder: stageForm.sortOrder
    }
    if (stageMode.value === 'create') {
      await createStage(stageSubject.value.id, payload)
      ElMessage.success('阶段已添加')
    } else if (stageId.value) {
      await updateStage(stageSubject.value.id, stageId.value, payload)
      ElMessage.success('阶段已更新')
    }
    stageDialog.value = false
    await load()
  } catch {
    // 拦截器已提示
  } finally {
    stageSaving.value = false
  }
}

async function handleMoveStage(subject: SubjectItem, stage: StageItem, move: SortMove): Promise<void> {
  try {
    await moveStage(subject.id, stage.id, move)
    await load()
  } catch {
    // 拦截器已提示
  }
}

async function toggleStage(subject: SubjectItem, stage: StageItem, enabled: boolean): Promise<void> {
  const status = enabled ? 1 : 0
  try {
    await updateStageStatus(subject.id, stage.id, status)
    ElMessage.success(`阶段「${stage.name}」已${enabled ? '启用' : '禁用'}`)
  } catch {
    // 拦截器已提示
  } finally {
    await load()
  }
}

async function removeStage(subject: SubjectItem, stage: StageItem): Promise<void> {
  const message = stage.questionCount > 0
    ? `阶段「${stage.name}」下关联 ${stage.questionCount} 道题目，存在题目时不可删除，请先处理关联题目。确定继续吗？`
    : `确定删除阶段「${stage.name}」吗？删除后该阶段将从内容体系中移除。`
  try {
    await ElMessageBox.confirm(message, '删除阶段', {
      type: 'warning',
      confirmButtonText: '删除阶段',
      cancelButtonText: '取消'
    })
    await deleteStage(subject.id, stage.id)
    ElMessage.success('阶段已删除')
    await load()
  } catch {
    // 取消或失败
  }
}

onMounted(() => {
  void load()
})
</script>

<template>
  <AdminPage title="学科管理" description="维护学科、阶段与排序，学员端题库按学科 → 阶段组织。">
    <template #actions>
      <el-button @click="load" icon="RefreshRight">刷新</el-button>
      <el-button v-permission="'subject:add'" type="primary" @click="openSubjectCreate" icon="Plus">新增学科</el-button>
    </template>

    <StatCards :items="statItems" />

    <div v-loading="loading" class="subject-grid">
      <div v-for="(subject, index) in subjects" :key="subject.id" class="subject-card">
        <div class="subject-head">
          <span
            class="subject-icon"
            :style="{ background: `${subject.themeColor}1a`, color: subject.themeColor }"
          >{{ subject.icon }}</span>
          <div class="subject-title">
            <div class="subject-name">
              <b>{{ subject.name }}</b>
              <span class="sort-badge">排序 {{ subject.sortOrder }}</span>
            </div>
            <p class="subject-desc">{{ subject.description }}</p>
          </div>
          <div class="subject-tools">
            <el-button
              v-permission="'subject:edit'"
              text
              circle
              size="small"
              icon="ArrowUp"
              title="上移"
              :disabled="index === 0"
              @click="handleMoveSubject(subject, 'up')"
            />
            <el-button
              v-permission="'subject:edit'"
              text
              circle
              size="small"
              icon="ArrowDown"
              title="下移"
              :disabled="index === subjects.length - 1"
              @click="handleMoveSubject(subject, 'down')"
            />
            <el-button
              v-permission="'subject:edit'"
              text
              circle
              size="small"
              icon="Edit"
              title="编辑学科"
              @click="openSubjectEdit(subject)"
            />
            <el-button
              v-permission="'subject:delete'"
              text
              circle
              size="small"
              type="danger"
              icon="Delete"
              title="删除学科"
              @click="removeSubject(subject)"
            />
          </div>
        </div>

        <div class="subject-stats">
          <div><b>{{ subject.courseCount }}</b><span>课程数</span></div>
          <div><b>{{ subject.routeCount }}</b><span>路线数</span></div>
          <div><b>{{ subject.questionCount }}</b><span>题目数</span></div>
        </div>

        <div class="stage-list">
          <div v-for="(stage, stageIndex) in subject.stages" :key="stage.id" class="stage-row">
            <span class="stage-icon">{{ stage.icon || '📘' }}</span>
            <span class="stage-name" :class="{ disabled: stage.status === 0 }">{{ stage.name }}</span>
            <span class="stage-count">{{ stage.questionCount }} 题</span>
            <el-switch
              v-permission="'subject:edit'"
              :model-value="stage.status === 1"
              size="small"
              @change="(value) => toggleStage(subject, stage, Boolean(value))"
            />
            <span class="stage-actions">
              <el-button
                v-permission="'subject:edit'"
                text
                circle
                size="small"
                icon="ArrowUp"
                title="上移"
                :disabled="stageIndex === 0"
                @click="handleMoveStage(subject, stage, 'up')"
              />
              <el-button
                v-permission="'subject:edit'"
                text
                circle
                size="small"
                icon="ArrowDown"
                title="下移"
                :disabled="stageIndex === subject.stages.length - 1"
                @click="handleMoveStage(subject, stage, 'down')"
              />
              <el-button
                v-permission="'subject:edit'"
                text
                circle
                size="small"
                icon="Edit"
                title="编辑阶段"
                @click="openStageEdit(subject, stage)"
              />
              <el-button
                v-permission="'subject:delete'"
                text
                circle
                size="small"
                type="danger"
                icon="Delete"
                title="删除阶段"
                @click="removeStage(subject, stage)"
              />
            </span>
          </div>
          <div v-if="!subject.stages.length" class="stage-empty">该学科暂无阶段</div>
          <button
            v-permission="'subject:add'"
            type="button"
            class="add-stage"
            @click="openStageCreate(subject)"
          >
            <el-icon><Plus /></el-icon> 添加阶段
          </button>
        </div>
      </div>

      <div v-if="!loading && !subjects.length" class="subject-empty">
        <el-empty description="暂无学科数据，点击右上角新增学科">
          <el-button v-permission="'subject:add'" type="primary" @click="openSubjectCreate" icon="Plus">新增学科</el-button>
        </el-empty>
      </div>
    </div>

    <el-dialog
      v-model="subjectDialog"
      :title="subjectMode === 'create' ? '新增学科' : '编辑学科'"
      width="560px"
    >
      <el-form ref="subjectFormRef" :model="subjectForm" :rules="subjectRules" label-width="96px">
        <el-form-item label="学科名称" prop="name">
          <el-input v-model="subjectForm.name" maxlength="30" show-word-limit placeholder="如：AI 大模型开发" />
        </el-form-item>
        <el-form-item label="学科图标" prop="icon">
          <el-input v-model="subjectForm.icon" maxlength="4" placeholder="输入一个 Emoji，如：🧠" />
        </el-form-item>
        <el-form-item label="学科描述" prop="description">
          <el-input
            v-model="subjectForm.description"
            type="textarea"
            :rows="3"
            maxlength="120"
            show-word-limit
            placeholder="一句话说明该学科的学习内容与目标"
          />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="subjectForm.sortOrder" :min="0" :max="9999" controls-position="right" />
          <span class="form-hint">数字越小越靠前</span>
        </el-form-item>
        <el-form-item label="主题颜色" prop="themeColor">
          <div class="color-palette">
            <button
              v-for="color in THEME_COLORS"
              :key="color"
              type="button"
              class="color-swatch"
              :class="{ active: subjectForm.themeColor === color }"
              :style="{ background: color }"
              :title="color"
              @click="subjectForm.themeColor = color"
            />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="subjectDialog = false" icon="Close">取消</el-button>
        <el-button type="primary" :loading="subjectSaving" @click="submitSubject" icon="Check">
          {{ subjectMode === 'create' ? '创建学科' : '保存修改' }}
        </el-button>
      </template>
    </el-dialog>

    <el-dialog
      v-model="stageDialog"
      :title="stageMode === 'create' ? '添加阶段' : '编辑阶段'"
      width="480px"
    >
      <p v-if="stageSubject" class="dialog-subtitle">所属学科：{{ stageSubject.name }}</p>
      <el-form ref="stageFormRef" :model="stageForm" :rules="stageRules" label-width="90px">
        <el-form-item label="阶段名称" prop="name">
          <el-input v-model="stageForm.name" maxlength="30" show-word-limit placeholder="如：RAG 与知识库" />
        </el-form-item>
        <el-form-item label="阶段图标">
          <el-input v-model="stageForm.icon" maxlength="4" placeholder="留空默认 📘" />
        </el-form-item>
        <el-form-item label="排序号">
          <el-input-number v-model="stageForm.sortOrder" :min="0" :max="9999" controls-position="right" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="stageDialog = false" icon="Close">取消</el-button>
        <el-button type="primary" :loading="stageSaving" @click="submitStage" icon="Check">
          {{ stageMode === 'create' ? '添加阶段' : '保存修改' }}
        </el-button>
      </template>
    </el-dialog>
  </AdminPage>
</template>

<style scoped>
.subject-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(380px, 1fr));
  gap: 16px;
  min-height: 120px;
}

.subject-card {
  display: flex;
  flex-direction: column;
  padding: 18px;
  border: 1px solid var(--ys-border);
  border-radius: 14px;
  background: #fff;
  transition: box-shadow 0.18s ease, border-color 0.18s ease;
}

.subject-card:hover {
  border-color: #d9ddf5;
  box-shadow: 0 10px 28px rgba(15, 23, 42, 0.06);
}

.subject-head {
  display: flex;
  align-items: flex-start;
  gap: 12px;
}

.subject-icon {
  display: inline-flex;
  flex: none;
  width: 44px;
  height: 44px;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  font-size: 22px;
}

.subject-title {
  min-width: 0;
  flex: 1;
}

.subject-name {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.subject-name b {
  font-size: 15px;
}

.subject-desc {
  margin: 4px 0 0;
  color: var(--ys-text-3);
  font-size: 12px;
  line-height: 1.6;
}

.sort-badge {
  padding: 1px 7px;
  border-radius: 999px;
  background: #eef2ff;
  color: var(--ys-primary);
  font-size: 11px;
}

.subject-tools {
  display: flex;
  flex: none;
  gap: 2px;
  margin: -4px -6px 0 0;
}

.subject-tools .el-button + .el-button,
.stage-actions .el-button + .el-button {
  margin-left: 0;
}

.subject-stats {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 8px;
  margin: 14px 0;
  padding: 10px 0;
  border-top: 1px solid #f1f5f9;
  border-bottom: 1px solid #f1f5f9;
  background: #fafbfd;
}

.subject-stats div {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
}

.subject-stats b {
  font-size: 17px;
}

.subject-stats span {
  color: var(--ys-text-3);
  font-size: 11px;
}

.stage-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.stage-row {
  display: flex;
  min-height: 36px;
  align-items: center;
  gap: 8px;
  padding: 2px 4px;
  border-radius: 8px;
}

.stage-row:hover {
  background: #f8fafc;
}

.stage-icon {
  width: 20px;
  flex: none;
  text-align: center;
  font-size: 14px;
}

.stage-name {
  min-width: 0;
  flex: 1;
  overflow: hidden;
  font-size: 13px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.stage-name.disabled {
  color: var(--ys-text-3);
  text-decoration: line-through;
}

.stage-count {
  flex: none;
  color: var(--ys-text-3);
  font-size: 11px;
}

.stage-actions {
  display: flex;
  flex: none;
  gap: 0;
}

.stage-actions .el-button {
  width: 24px;
  height: 24px;
}

.stage-empty {
  padding: 10px 4px;
  color: var(--ys-text-3);
  font-size: 12px;
}

.add-stage {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
  margin-top: 4px;
  padding: 7px;
  border: 1px dashed #d7dbe5;
  border-radius: 8px;
  background: transparent;
  color: var(--ys-text-3);
  font-size: 12px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.add-stage:hover {
  border-color: var(--ys-primary);
  background: #f5f6ff;
  color: var(--ys-primary);
}

.subject-empty {
  grid-column: 1 / -1;
  padding: 60px 0;
  border: 1px dashed #d7dbe5;
  border-radius: 14px;
}

.color-palette {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.color-swatch {
  width: 26px;
  height: 26px;
  padding: 0;
  border: 2px solid transparent;
  border-radius: 8px;
  cursor: pointer;
  transition: transform 0.15s ease, box-shadow 0.15s ease;
}

.color-swatch:hover {
  transform: translateY(-1px);
}

.color-swatch.active {
  border-color: #fff;
  box-shadow: 0 0 0 2px var(--ys-primary);
}

.form-hint {
  margin-left: 10px;
  color: var(--ys-text-3);
  font-size: 12px;
}

.dialog-subtitle {
  margin: -6px 0 16px;
  color: var(--ys-text-3);
  font-size: 13px;
}

@media (max-width: 520px) {
  .subject-grid {
    grid-template-columns: 1fr;
  }
}
</style>
