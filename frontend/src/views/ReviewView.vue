<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import AlertBar from '../components/AlertBar.vue'
import AppModal from '../components/AppModal.vue'
import PageHeader from '../components/PageHeader.vue'
import StatePanel from '../components/StatePanel.vue'
import { api } from '../api/client'
import type { Review, ReviewSummary, ReviewType } from '../api/types'
import { formatDate, formatMinutes, reviewTypeLabels, todayString } from '../utils/labels'

interface ReviewFormState {
  id: number | null
  date: string
  mood: number
  energy: number
  wins: string
  blockers: string
  nextFocus: string
  content: string
}

const fieldLabels: Record<
  ReviewType,
  { wins: string; blockers: string; nextFocus: string; content: string }
> = {
  DAY: {
    wins: '今天最大的收获是什么？',
    blockers: '卡在哪里？（知识 / 注意力 / 情绪 / 时间）',
    nextFocus: '明天最重要的一件事是什么？',
    content: '一句话补充（可选）',
  },
  WEEK: {
    wins: '本周最大的进展是什么？',
    blockers: '最大的阻碍是什么？',
    nextFocus: '下周 3 个重点是什么？',
    content: '哪个习惯 / 计划需要调整？',
  },
  MONTH: {
    wins: '本月最大的变化是什么？',
    blockers: '哪些计划出现了偏差？',
    nextFocus: '下月 1-3 个目标是什么？',
    content: '最该保留的习惯是什么？',
  },
}

const type = ref<ReviewType>('DAY')
const date = ref(todayString())
const reviews = ref<Review[]>([])
const summary = ref<ReviewSummary | null>(null)
const loading = ref(true)
const loadError = ref('')
const summaryLoading = ref(true)
const summaryError = ref('')
const actionError = ref('')
const modalOpen = ref(false)
const saving = ref(false)
const formError = ref('')

const typeTabs: { value: ReviewType; label: string }[] = [
  { value: 'DAY', label: '日复盘' },
  { value: 'WEEK', label: '周复盘' },
  { value: 'MONTH', label: '月复盘' },
]

const labels = computed(() => fieldLabels[type.value])
const writeLabel = computed(() => `写${reviewTypeLabels[type.value]}`)

function emptyForm(): ReviewFormState {
  return {
    id: null,
    date: date.value,
    mood: 0,
    energy: 0,
    wins: '',
    blockers: '',
    nextFocus: '',
    content: '',
  }
}

const form = ref<ReviewFormState>(emptyForm())

async function load() {
  loading.value = true
  loadError.value = ''
  summaryLoading.value = true
  summaryError.value = ''

  const listTask = api
    .get<Review[]>(`/api/reviews?type=${type.value}`)
    .then((list) => {
      reviews.value = list
    })
    .catch((e: unknown) => {
      loadError.value = e instanceof Error ? e.message : String(e)
    })
    .finally(() => {
      loading.value = false
    })

  const summaryTask = api
    .get<ReviewSummary>(`/api/reviews/summary?type=${type.value}&date=${date.value}`)
    .then((value) => {
      summary.value = value
    })
    .catch((e: unknown) => {
      summaryError.value = e instanceof Error ? e.message : String(e)
    })
    .finally(() => {
      summaryLoading.value = false
    })

  await Promise.all([listTask, summaryTask])
}

async function loadSummary() {
  summaryLoading.value = true
  summaryError.value = ''
  try {
    summary.value = await api.get<ReviewSummary>(
      `/api/reviews/summary?type=${type.value}&date=${date.value}`,
    )
  } catch (e) {
    summaryError.value = e instanceof Error ? e.message : String(e)
  } finally {
    summaryLoading.value = false
  }
}

function openCreate() {
  form.value = emptyForm()
  formError.value = ''
  modalOpen.value = true
}

function openEdit(review: Review) {
  form.value = {
    id: review.id,
    date: review.periodStart,
    mood: review.mood ?? 0,
    energy: review.energy ?? 0,
    wins: review.wins ?? '',
    blockers: review.blockers ?? '',
    nextFocus: review.nextFocus ?? '',
    content: review.content ?? '',
  }
  formError.value = ''
  modalOpen.value = true
}

async function submit() {
  if (!form.value.date) {
    formError.value = '请选择复盘日期'
    return
  }
  saving.value = true
  formError.value = ''
  const payload = {
    type: type.value,
    periodStart: form.value.date,
    mood: form.value.mood || null,
    energy: form.value.energy || null,
    wins: form.value.wins.trim() || null,
    blockers: form.value.blockers.trim() || null,
    nextFocus: form.value.nextFocus.trim() || null,
    content: form.value.content.trim() || null,
  }
  try {
    if (form.value.id === null) {
      await api.post<Review>('/api/reviews', payload)
    } else {
      await api.put<Review>(`/api/reviews/${form.value.id}`, payload)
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

async function remove(review: Review) {
  if (!window.confirm(`确定删除 ${formatDate(review.periodStart)} 的${reviewTypeLabels[review.type]}吗？`)) {
    return
  }
  try {
    await api.del(`/api/reviews/${review.id}`)
    actionError.value = ''
    await load()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

watch(type, () => {
  date.value = todayString()
  void load()
})

watch(date, () => {
  if (!loading.value) {
    void loadSummary()
  }
})

onMounted(load)
</script>

<template>
  <PageHeader
    eyebrow="模块 06"
    title="复盘"
    subtitle="自动摘要 + 固定问题 + 心情/精力；同一周期只保留一条记录。"
  >
    <button class="btn ghost" type="button" :disabled="loading" @click="load">
      {{ loading ? '刷新中…' : '刷新' }}
    </button>
    <button class="btn" type="button" @click="openCreate">{{ writeLabel }}</button>
  </PageHeader>

  <div class="tabs" role="tablist" aria-label="复盘类型">
    <button
      v-for="tab in typeTabs"
      :key="tab.value"
      type="button"
      class="tab"
      role="tab"
      :aria-selected="type === tab.value"
      :class="{ active: type === tab.value }"
      @click="type = tab.value"
    >
      {{ tab.label }}
    </button>
  </div>

  <AlertBar v-if="actionError" :message="actionError" @dismiss="actionError = ''" />

  <section class="card summary-card">
    <div class="summary-head">
      <div>
        <h3>自动摘要</h3>
        <p class="muted" v-if="summary">
          周期 {{ formatDate(summary.periodStart) }} – {{ formatDate(summary.periodEnd) }}
        </p>
      </div>
      <label class="summary-date">
        <span>选择日期</span>
        <input v-model="date" class="input" type="date" />
      </label>
    </div>

    <div v-if="summaryLoading" class="summary-loading" role="status" aria-live="polite">
      <span v-for="index in 4" :key="index" class="skeleton sk-pill"></span>
      <span class="visually-hidden">正在加载摘要…</span>
    </div>

    <div v-else-if="summaryError" class="alert error summary-alert" role="alert">
      <span>摘要加载失败：{{ summaryError }}</span>
      <button class="link-btn" type="button" @click="loadSummary">重试</button>
    </div>

    <div v-else-if="summary" class="summary-stats">
      <span>计划 <strong>{{ summary.plannedTasks }}</strong> 个</span>
      <span>完成 <strong>{{ summary.completedTasks }}</strong> 个</span>
      <span>学习 <strong>{{ formatMinutes(summary.studyMinutes) }}</strong></span>
      <span>
        习惯 <strong>{{ summary.habitDone }}<template v-if="summary.habitExpected">/{{ summary.habitExpected }}</template></strong>
      </span>
      <span>逾期 <strong>{{ summary.overdueTasks }}</strong> 个</span>
      <span>已取消 <strong>{{ summary.cancelledTasks }}</strong> 个</span>
    </div>
    <p v-else class="muted">这个周期还没有摘要数据。</p>
  </section>

  <StatePanel
    v-if="loadError"
    kind="error"
    title="复盘加载失败"
    :message="loadError"
    @retry="load"
  />
  <StatePanel v-else-if="loading" kind="loading" title="正在加载复盘…" />

  <div v-else-if="reviews.length" class="review-list">
    <article v-for="review in reviews" :key="review.id" class="card review-card">
      <header class="card-head">
        <div>
          <h3>
            {{ reviewTypeLabels[review.type] }} · {{ formatDate(review.periodStart) }}
            <template v-if="review.periodEnd !== review.periodStart">– {{ formatDate(review.periodEnd) }}</template>
          </h3>
          <p class="muted">
            心情 {{ review.mood ?? '—' }}/5 · 精力 {{ review.energy ?? '—' }}/5
          </p>
        </div>
        <div class="row-actions">
          <button class="link-btn" type="button" @click="openEdit(review)">编辑</button>
          <button class="link-btn danger" type="button" @click="remove(review)">删除</button>
        </div>
      </header>
      <dl class="qa-list">
        <dt>{{ fieldLabels[review.type].wins }}</dt>
        <dd>{{ review.wins || '—' }}</dd>
        <dt>{{ fieldLabels[review.type].blockers }}</dt>
        <dd>{{ review.blockers || '—' }}</dd>
        <dt>{{ fieldLabels[review.type].nextFocus }}</dt>
        <dd>{{ review.nextFocus || '—' }}</dd>
        <template v-if="review.content">
          <dt>{{ fieldLabels[review.type].content }}</dt>
          <dd>{{ review.content }}</dd>
        </template>
      </dl>
    </article>
  </div>

  <StatePanel
    v-else
    kind="empty"
    :title="`还没有${reviewTypeLabels[type]}`"
    message="2 分钟回答 3 个问题，就能留下这一天的学习轨迹。"
  >
    <template #action>
      <button class="btn" type="button" @click="openCreate">{{ writeLabel }}</button>
    </template>
  </StatePanel>

  <AppModal
    v-if="modalOpen"
    :title="form.id === null ? writeLabel : `编辑${reviewTypeLabels[type]}`"
    subtitle="不用写长，真实比完整更重要。"
    @close="modalOpen = false"
  >
    <div class="form-grid">
      <label class="field">
        <span>{{ type === 'DAY' ? '复盘日期' : '所属周期内的任意日期' }}</span>
        <input v-model="form.date" class="input" type="date" />
      </label>
      <div class="field span-2 score-field">
        <span>心情 / 精力（1-5，可不选）</span>
        <div class="score-row">
          <span class="score-label">心情</span>
          <button
            v-for="score in [1, 2, 3, 4, 5]"
            :key="`mood-${score}`"
            type="button"
            class="score-btn"
            :class="{ active: form.mood === score }"
            @click="form.mood = form.mood === score ? 0 : score"
          >
            {{ score }}
          </button>
        </div>
        <div class="score-row">
          <span class="score-label">精力</span>
          <button
            v-for="score in [1, 2, 3, 4, 5]"
            :key="`energy-${score}`"
            type="button"
            class="score-btn"
            :class="{ active: form.energy === score }"
            @click="form.energy = form.energy === score ? 0 : score"
          >
            {{ score }}
          </button>
        </div>
      </div>
      <label class="field span-2">
        <span>{{ labels.wins }}</span>
        <textarea v-model="form.wins" class="input textarea" rows="2"></textarea>
      </label>
      <label class="field span-2">
        <span>{{ labels.blockers }}</span>
        <textarea v-model="form.blockers" class="input textarea" rows="2"></textarea>
      </label>
      <label class="field span-2">
        <span>{{ labels.nextFocus }}</span>
        <textarea v-model="form.nextFocus" class="input textarea" rows="2"></textarea>
      </label>
      <label class="field span-2">
        <span>{{ labels.content }}</span>
        <textarea v-model="form.content" class="input textarea" rows="2"></textarea>
      </label>
    </div>
    <p v-if="formError" class="alert error">{{ formError }}</p>
    <template #footer>
      <button class="btn ghost" type="button" @click="modalOpen = false">取消</button>
      <button class="btn" type="button" :disabled="saving" @click="submit">
        {{ saving ? '保存中…' : '保存复盘' }}
      </button>
    </template>
  </AppModal>
</template>
