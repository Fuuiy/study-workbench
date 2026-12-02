<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AlertBar from '../components/AlertBar.vue'
import AppModal from '../components/AppModal.vue'
import HabitPanel from '../components/HabitPanel.vue'
import PageHeader from '../components/PageHeader.vue'
import StatePanel from '../components/StatePanel.vue'
import { api } from '../api/client'
import type { Plan, PlanKind, PlanStatus } from '../api/types'
import {
  confirmNotWorkplace,
  formatDate,
  personalCategories,
  planStatusLabels,
  studyCategories,
} from '../utils/labels'

const props = defineProps<{ kind: PlanKind }>()

interface PlanFormState {
  id: number | null
  title: string
  category: string
  description: string
  targetDate: string
  weeklyHours: string
  progress: number
  status: PlanStatus
}

const isStudy = computed(() => props.kind === 'STUDY')
const categories = computed(() => (isStudy.value ? studyCategories : personalCategories))
const eyebrow = computed(() => (isStudy.value ? '模块 02' : '模块 03'))
const pageTitle = computed(() => (isStudy.value ? '学习计划' : '个人计划'))
const pageSubtitle = computed(() =>
  isStudy.value
    ? '课程、考试、技能、阅读、写作、语言、证书、练习项目。'
    : '习惯养成、兴趣项目、创作计划、生活事务、个人挑战，不处理职场任务。',
)
const emptyMessage = computed(() =>
  isStudy.value
    ? '还没有学习计划。先写下一个具体目标，比如「30 天读完一本书」。'
    : '还没有个人计划。可以是「坚持晨读 30 天」或「完成一个小作品」。',
)

const plans = ref<Plan[]>([])
const loading = ref(true)
const loadError = ref('')
const actionError = ref('')
const modalOpen = ref(false)
const saving = ref(false)
const formError = ref('')

function emptyForm(): PlanFormState {
  return {
    id: null,
    title: '',
    category: categories.value[0],
    description: '',
    targetDate: '',
    weeklyHours: '',
    progress: 0,
    status: 'ACTIVE',
  }
}

const form = ref<PlanFormState>(emptyForm())

const activeCount = computed(() => plans.value.filter((plan) => plan.status === 'ACTIVE').length)
const avgProgress = computed(() => {
  if (!plans.value.length) {
    return 0
  }
  return Math.round(plans.value.reduce((sum, plan) => sum + plan.progress, 0) / plans.value.length)
})

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    plans.value = await api.get<Plan[]>(`/api/plans?kind=${props.kind}`)
  } catch (e) {
    loadError.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

function openCreate() {
  form.value = emptyForm()
  formError.value = ''
  modalOpen.value = true
}

function openEdit(plan: Plan) {
  form.value = {
    id: plan.id,
    title: plan.title,
    category: plan.category,
    description: plan.description ?? '',
    targetDate: plan.targetDate ?? '',
    weeklyHours: plan.weeklyHours === null ? '' : String(plan.weeklyHours),
    progress: plan.progress,
    status: plan.status,
  }
  formError.value = ''
  modalOpen.value = true
}

async function submit() {
  if (!form.value.title.trim()) {
    formError.value = '请填写计划标题'
    return
  }
  if (!confirmNotWorkplace(`${form.value.title} ${form.value.description}`)) {
    return
  }
  saving.value = true
  formError.value = ''
  const payload = {
    kind: props.kind,
    category: form.value.category,
    title: form.value.title.trim(),
    description: form.value.description.trim() || null,
    targetDate: form.value.targetDate || null,
    weeklyHours: form.value.weeklyHours === '' ? null : Number(form.value.weeklyHours),
    progress: form.value.progress,
    status: form.value.status,
  }
  try {
    if (form.value.id === null) {
      await api.post<Plan>('/api/plans', payload)
    } else {
      await api.put<Plan>(`/api/plans/${form.value.id}`, payload)
    }
    modalOpen.value = false
    actionError.value = ''
    await load()
  } catch (e) {
    formError.value = e instanceof Error ? e.message : String(e)
  } finally {
    saving.value = false
  }
}

async function remove(plan: Plan) {
  if (!window.confirm(`确定删除计划「${plan.title}」吗？关联任务会保留，但不再关联该计划。`)) {
    return
  }
  try {
    await api.del(`/api/plans/${plan.id}`)
    actionError.value = ''
    await load()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

onMounted(load)
</script>

<template>
  <PageHeader :eyebrow="eyebrow" :title="pageTitle" :subtitle="pageSubtitle">
    <button class="btn ghost" type="button" :disabled="loading" @click="load">
      {{ loading ? '刷新中…' : '刷新' }}
    </button>
    <button class="btn" type="button" @click="openCreate">新建计划</button>
  </PageHeader>

  <AlertBar v-if="actionError" :message="actionError" @dismiss="actionError = ''" />

  <StatePanel
    v-if="loadError"
    kind="error"
    title="计划加载失败"
    :message="loadError"
    @retry="load"
  />
  <StatePanel v-else-if="loading" kind="loading" title="正在加载计划…" />

  <template v-else>
    <div v-if="plans.length" class="mini-stats">
      <span><strong>{{ plans.length }}</strong> 个计划</span>
      <span><strong>{{ activeCount }}</strong> 个进行中</span>
      <span><strong>{{ avgProgress }}%</strong> 平均进度</span>
    </div>

    <div v-if="plans.length" class="plan-grid">
      <article v-for="plan in plans" :key="plan.id" class="plan-card">
        <header class="plan-card-head">
          <span class="chip">{{ plan.category }}</span>
          <span class="chip subtle" :class="`status-${plan.status.toLowerCase()}`">
            {{ planStatusLabels[plan.status] }}
          </span>
        </header>
        <h3>{{ plan.title }}</h3>
        <p class="plan-desc">{{ plan.description || '还没有补充说明' }}</p>
        <dl class="plan-meta">
          <div>
            <dt>目标日期</dt>
            <dd>{{ formatDate(plan.targetDate) }}</dd>
          </div>
          <div>
            <dt>每周投入</dt>
            <dd>{{ plan.weeklyHours === null ? '未设置' : `${plan.weeklyHours} 小时` }}</dd>
          </div>
        </dl>
        <div class="progress">
          <span :style="{ width: `${plan.progress}%` }"></span>
        </div>
        <footer class="plan-card-foot">
          <span class="progress-text">{{ plan.progress }}%</span>
          <div class="row-actions">
            <button class="link-btn" type="button" @click="openEdit(plan)">编辑</button>
            <button class="link-btn danger" type="button" @click="remove(plan)">删除</button>
          </div>
        </footer>
      </article>
    </div>

    <StatePanel
      v-else
      kind="empty"
      :title="`还没有${isStudy ? '学习' : '个人'}计划`"
      :message="emptyMessage"
    >
      <template #action>
        <button class="btn" type="button" @click="openCreate">新建计划</button>
      </template>
    </StatePanel>
  </template>

  <HabitPanel v-if="!isStudy" />

  <AppModal
    v-if="modalOpen"
    :title="form.id === null ? `新建${isStudy ? '学习' : '个人'}计划` : '编辑计划'"
    subtitle="目标越具体，越容易拆成今天能做的任务。"
    @close="modalOpen = false"
  >
    <div class="form-grid">
      <label class="field span-2">
        <span>计划标题</span>
        <input v-model="form.title" class="input" type="text" placeholder="例如：30 天读完《认知觉醒》" />
      </label>
      <label class="field">
        <span>分类</span>
        <select v-model="form.category" class="input">
          <option v-for="category in categories" :key="category" :value="category">{{ category }}</option>
        </select>
      </label>
      <label class="field">
        <span>状态</span>
        <select v-model="form.status" class="input">
          <option v-for="(label, value) in planStatusLabels" :key="value" :value="value">{{ label }}</option>
        </select>
      </label>
      <label class="field">
        <span>目标日期</span>
        <input v-model="form.targetDate" class="input" type="date" />
      </label>
      <label class="field">
        <span>每周投入（小时）</span>
        <input v-model="form.weeklyHours" class="input" type="number" min="0" step="0.5" placeholder="3.5" />
      </label>
      <label class="field span-2">
        <span>说明 / 每周学习安排</span>
        <textarea
          v-model="form.description"
          class="input textarea"
          rows="3"
          placeholder="例如：每周一三五各 45 分钟，周末做一次小结"
        ></textarea>
      </label>
      <label class="field span-2">
        <span>进度：{{ form.progress }}%</span>
        <input v-model.number="form.progress" class="range" type="range" min="0" max="100" step="5" />
      </label>
    </div>
    <p v-if="formError" class="alert error">{{ formError }}</p>
    <template #footer>
      <button class="btn ghost" type="button" @click="modalOpen = false">取消</button>
      <button class="btn" type="button" :disabled="saving" @click="submit">
        {{ saving ? '保存中…' : '保存计划' }}
      </button>
    </template>
  </AppModal>
</template>
