<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import AlertBar from '../components/AlertBar.vue'
import AppModal from '../components/AppModal.vue'
import PageHeader from '../components/PageHeader.vue'
import StatePanel from '../components/StatePanel.vue'
import TaskLine from '../components/TaskLine.vue'
import { api } from '../api/client'
import type { Plan, Task, TaskEnergy, TaskPriority, TaskStatus, TaskType } from '../api/types'
import {
  confirmNotWorkplace,
  energyOptions,
  formatDate,
  formatMinutes,
  priorityLabels,
  priorityOptions,
  subjectOptions,
  taskStatusLabels,
  taskStatusOptions,
  taskTypeLabels,
  taskTypeOptions,
  todayString,
  weekdayLabel,
} from '../utils/labels'

type ViewKey = 'today' | 'week' | 'inbox' | 'all' | 'board'

interface TaskFormState {
  id: number | null
  name: string
  type: TaskType
  subject: string
  planId: string
  target: string
  priority: TaskPriority
  isFocus: boolean
  plannedDate: string
  dueDate: string
  estimatedMinutes: number
  actualMinutes: number
  status: TaskStatus
  energy: TaskEnergy
  notes: string
}

const CAPACITY_MINUTES = 240

const view = ref<ViewKey>('today')
const tasks = ref<Task[]>([])
const overdueTasks = ref<Task[]>([])
const plans = ref<Plan[]>([])
const loading = ref(true)
const loadError = ref('')
const actionError = ref('')
const modalOpen = ref(false)
const saving = ref(false)
const formError = ref('')

const viewTabs: { value: ViewKey; label: string }[] = [
  { value: 'today', label: '今日' },
  { value: 'week', label: '本周' },
  { value: 'inbox', label: '收集箱' },
  { value: 'all', label: '全部' },
  { value: 'board', label: '看板' },
]

function emptyForm(): TaskFormState {
  return {
    id: null,
    name: '',
    type: 'STUDY',
    subject: '未分类',
    planId: '',
    target: '',
    priority: 'MEDIUM',
    isFocus: false,
    plannedDate: todayString(),
    dueDate: '',
    estimatedMinutes: 25,
    actualMinutes: 0,
    status: 'TODO',
    energy: 'MEDIUM',
    notes: '',
  }
}

const form = ref<TaskFormState>(emptyForm())

const capacityMinutes = computed(() => tasks.value.reduce((sum, task) => sum + task.estimatedMinutes, 0))
const capacityPercent = computed(() =>
  Math.round((capacityMinutes.value * 100) / CAPACITY_MINUTES),
)

const focusTasks = computed(() => {
  const focus = tasks.value.filter((task) => task.isFocus)
  return focus.length ? focus.slice(0, 3) : tasks.value.slice(0, 3)
})

const otherTasks = computed(() =>
  tasks.value.filter((task) => !focusTasks.value.some((focus) => focus.id === task.id)),
)

function dateString(date: Date): string {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60000)
  return local.toISOString().slice(0, 10)
}

const weekDays = computed(() => {
  const now = new Date()
  const offset = (now.getDay() + 6) % 7
  const monday = new Date(now.getFullYear(), now.getMonth(), now.getDate() - offset)
  return Array.from({ length: 7 }, (_, index) => {
    const date = new Date(monday.getFullYear(), monday.getMonth(), monday.getDate() + index)
    const dateKey = dateString(date)
    const dayTasks = tasks.value.filter((task) => task.plannedDate === dateKey)
    return {
      date: dateKey,
      label: `${weekdayLabel(dateKey)} ${dateKey.slice(5).replace('-', '/')}`,
      tasks: dayTasks,
      minutes: dayTasks.reduce((sum, task) => sum + task.estimatedMinutes, 0),
    }
  })
})

const weekFocus = computed(() => tasks.value.filter((task) => task.isFocus))

const weekTaskCount = computed(() =>
  weekDays.value.reduce((sum, day) => sum + day.tasks.length, 0),
)

const boardColumns = computed(() => [
  { key: 'TODO', label: '待办', items: tasks.value.filter((task) => task.status === 'TODO' && !task.overdue) },
  { key: 'DOING', label: '进行中', items: tasks.value.filter((task) => task.status === 'DOING' && !task.overdue) },
  { key: 'OVERDUE', label: '延期', items: tasks.value.filter((task) => task.overdue) },
  { key: 'DONE', label: '已完成', items: tasks.value.filter((task) => task.status === 'DONE') },
  { key: 'CANCELLED', label: '已取消', items: tasks.value.filter((task) => task.status === 'CANCELLED') },
])

const boardTotal = computed(() =>
  boardColumns.value.reduce((sum, column) => sum + column.items.length, 0),
)

async function loadTasks() {
  loading.value = true
  loadError.value = ''
  actionError.value = ''
  try {
    const query = view.value === 'board' ? 'all' : view.value
    tasks.value = await api.get<Task[]>(`/api/tasks?view=${query}`)
    overdueTasks.value = view.value === 'today' ? await api.get<Task[]>('/api/tasks?view=overdue') : []
  } catch (e) {
    loadError.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

async function loadPlans() {
  try {
    plans.value = await api.get<Plan[]>('/api/plans')
  } catch {
    plans.value = []
  }
}

function openCreate() {
  form.value = emptyForm()
  formError.value = ''
  modalOpen.value = true
}

function openEdit(task: Task) {
  form.value = {
    id: task.id,
    name: task.name,
    type: task.type,
    subject: task.subject,
    planId: task.planId === null ? '' : String(task.planId),
    target: task.target ?? '',
    priority: task.priority,
    isFocus: task.isFocus,
    plannedDate: task.plannedDate ?? '',
    dueDate: task.dueDate ?? '',
    estimatedMinutes: task.estimatedMinutes,
    actualMinutes: task.actualMinutes,
    status: task.status,
    energy: task.energy,
    notes: task.notes ?? '',
  }
  formError.value = ''
  modalOpen.value = true
}

function onPlanChange() {
  const plan = plans.value.find((item) => String(item.id) === form.value.planId)
  if (plan) {
    form.value.target = plan.title
  }
}

async function submit() {
  if (!form.value.name.trim()) {
    formError.value = '请填写任务名称'
    return
  }
  if (!confirmNotWorkplace(`${form.value.name} ${form.value.notes}`)) {
    return
  }
  saving.value = true
  formError.value = ''
  const payload = {
    name: form.value.name.trim(),
    type: form.value.type,
    subject: form.value.subject.trim() || '未分类',
    planId: form.value.planId === '' ? null : Number(form.value.planId),
    target: form.value.target.trim() || null,
    priority: form.value.priority,
    isFocus: form.value.isFocus,
    plannedDate: form.value.plannedDate || null,
    dueDate: form.value.dueDate || null,
    estimatedMinutes: Number(form.value.estimatedMinutes) || 25,
    actualMinutes: Number(form.value.actualMinutes) || 0,
    status: form.value.status,
    energy: form.value.energy,
    notes: form.value.notes.trim() || null,
  }
  try {
    if (form.value.id === null) {
      await api.post<Task>('/api/tasks', payload)
    } else {
      await api.put<Task>(`/api/tasks/${form.value.id}`, payload)
    }
    modalOpen.value = false
    await loadTasks()
  } catch (e) {
    formError.value = e instanceof Error ? e.message : String(e)
  } finally {
    saving.value = false
  }
}

async function complete(task: Task) {
  const input = window.prompt(
    `「${task.name}」实际用了多少分钟？`,
    String(task.actualMinutes || task.estimatedMinutes),
  )
  if (input === null) {
    return
  }
  const actual = Number(input)
  try {
    await api.put<Task>(`/api/tasks/${task.id}`, {
      ...task,
      status: 'DONE',
      actualMinutes: Number.isFinite(actual) && actual >= 0 ? actual : task.actualMinutes,
    })
    await loadTasks()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

async function start(task: Task) {
  try {
    await api.put<Task>(`/api/tasks/${task.id}`, { ...task, status: 'DOING' })
    await loadTasks()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

async function cancelTask(task: Task) {
  if (!window.confirm(`确定放弃任务「${task.name}」吗？任务会标记为已取消，不会删除。`)) {
    return
  }
  try {
    await api.put<Task>(`/api/tasks/${task.id}`, { ...task, status: 'CANCELLED' })
    await loadTasks()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

async function postpone(task: Task) {
  try {
    await api.post<Task>(`/api/tasks/${task.id}/postpone`, {})
    await loadTasks()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

async function scheduleToday(task: Task) {
  try {
    await api.put<Task>(`/api/tasks/${task.id}`, {
      ...task,
      plannedDate: todayString(),
      status: task.status === 'CANCELLED' ? 'TODO' : task.status,
    })
    await loadTasks()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

async function remove(task: Task) {
  if (!window.confirm(`确定永久删除任务「${task.name}」吗？推荐用「放弃」保留记录。`)) {
    return
  }
  try {
    await api.del(`/api/tasks/${task.id}`)
    await loadTasks()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

watch(view, loadTasks)
onMounted(() => {
  void loadTasks()
  void loadPlans()
})
</script>

<template>
  <PageHeader
    eyebrow="模块 04"
    title="任务清单"
    subtitle="今日只放计划今天做的；收集箱先收集，再计划。"
  >
    <button class="btn ghost" type="button" :disabled="loading" @click="loadTasks">
      {{ loading ? '刷新中…' : '刷新' }}
    </button>
    <button class="btn" type="button" @click="openCreate">新建任务</button>
  </PageHeader>

  <div class="tabs" role="tablist" aria-label="任务视图">
    <button
      v-for="tab in viewTabs"
      :key="tab.value"
      type="button"
      class="tab"
      role="tab"
      :aria-selected="view === tab.value"
      :class="{ active: view === tab.value }"
      @click="view = tab.value"
    >
      {{ tab.label }}
    </button>
  </div>

  <AlertBar v-if="actionError" :message="actionError" @dismiss="actionError = ''" />

  <StatePanel
    v-if="loadError"
    kind="error"
    title="任务加载失败"
    :message="loadError"
    @retry="loadTasks"
  />
  <StatePanel v-else-if="loading" kind="loading" title="正在加载任务…" />

  <template v-else>
    <template v-if="view === 'today'">
      <section class="card capacity-card">
        <div class="capacity-head">
          <div>
            <h3>今日容量</h3>
            <p class="muted">已排 {{ formatMinutes(capacityMinutes) }} / 容量 {{ formatMinutes(CAPACITY_MINUTES) }}</p>
          </div>
          <span class="capacity-percent" :class="{ over: capacityPercent > 100 }">{{ capacityPercent }}%</span>
        </div>
        <div class="progress" :class="{ over: capacityPercent > 100 }">
          <span :style="{ width: `${Math.min(100, capacityPercent)}%` }"></span>
        </div>
        <p v-if="capacityPercent > 100" class="capacity-warn">已超过容量，建议顺延一件到本周其他天。</p>
      </section>

      <section class="card">
        <header class="card-head">
          <div>
            <h3>今日重点</h3>
            <p class="muted">最多 3 件，来自计划日期为今天的任务</p>
          </div>
        </header>
        <ul v-if="focusTasks.length" class="task-list">
          <TaskLine
            v-for="task in focusTasks"
            :key="task.id"
            :task="task"
            @start="start(task)"
            @complete="complete(task)"
            @edit="openEdit(task)"
            @cancel="cancelTask(task)"
          />
        </ul>
        <StatePanel
          v-else
          kind="empty"
          compact
          title="今天还没有计划任务"
          message="也可以从收集箱挑 1–3 件拉进今天，先完成最重要的。"
        >
          <template #action>
            <button class="btn ghost" type="button" @click="openCreate">新建任务</button>
          </template>
        </StatePanel>
      </section>

      <section v-if="otherTasks.length" class="card">
        <header class="card-head">
          <h3>今天其他任务</h3>
          <span class="muted">{{ otherTasks.length }} 件</span>
        </header>
        <ul class="task-list">
          <TaskLine
            v-for="task in otherTasks"
            :key="task.id"
            :task="task"
            @start="start(task)"
            @complete="complete(task)"
            @edit="openEdit(task)"
            @cancel="cancelTask(task)"
          />
        </ul>
      </section>

      <details v-if="overdueTasks.length" class="card overdue-card">
        <summary>
          <span class="overdue-title">逾期任务 {{ overdueTasks.length }} 个</span>
          <span class="muted">展开后逐件决策：顺延 / 重排 / 放弃</span>
        </summary>
        <ul class="task-list">
          <TaskLine
            v-for="task in overdueTasks"
            :key="task.id"
            :task="task"
            show-postpone
            @postpone="postpone(task)"
            @start="start(task)"
            @complete="complete(task)"
            @edit="openEdit(task)"
            @cancel="cancelTask(task)"
          />
        </ul>
      </details>
    </template>

    <template v-else-if="view === 'week'">
      <StatePanel
        v-if="!weekFocus.length && !weekTaskCount"
        kind="empty"
        title="本周还没有排任务"
        message="把想做的事放进本周，按天分配，比堆在今日更可持续。"
      >
        <template #action>
          <button class="btn" type="button" @click="openCreate">新建任务</button>
        </template>
      </StatePanel>

      <section v-if="weekFocus.length" class="card">
        <header class="card-head">
          <div>
            <h3>本周重点</h3>
            <p class="muted">在任务里勾选「今日重点」即可出现在这里</p>
          </div>
        </header>
        <ul class="simple-list">
          <li v-for="task in weekFocus" :key="task.id">
            <div>
              <p class="focus-name">{{ task.name }}</p>
              <p class="focus-meta">{{ task.subject }} · 计划 {{ formatDate(task.plannedDate) }}</p>
            </div>
            <span class="chip">{{ priorityLabels[task.priority] }}</span>
          </li>
        </ul>
      </section>

      <template v-if="weekTaskCount">
        <section v-for="day in weekDays" :key="day.date" class="card">
          <header class="card-head">
            <h3>{{ day.label }}<span v-if="day.date === todayString()" class="chip today-chip">今天</span></h3>
            <span class="muted">{{ day.tasks.length }} 件 · 预计 {{ formatMinutes(day.minutes) }}</span>
          </header>
          <ul v-if="day.tasks.length" class="task-list">
            <TaskLine
              v-for="task in day.tasks"
              :key="task.id"
              :task="task"
              @start="start(task)"
              @complete="complete(task)"
              @edit="openEdit(task)"
              @cancel="cancelTask(task)"
            />
          </ul>
          <p v-else class="week-empty">空闲</p>
        </section>
      </template>
    </template>

    <template v-else-if="view === 'inbox'">
      <section class="card">
        <header class="card-head">
          <div>
            <h3>收集箱</h3>
            <p class="muted">先收集，再计划；不要让收集箱变成第二个今日。</p>
          </div>
          <span class="muted">{{ tasks.length }} 件</span>
        </header>
        <ul v-if="tasks.length" class="task-list">
          <TaskLine
            v-for="task in tasks"
            :key="task.id"
            :task="task"
            show-schedule
            @schedule="scheduleToday(task)"
            @start="start(task)"
            @complete="complete(task)"
            @edit="openEdit(task)"
            @cancel="cancelTask(task)"
          />
        </ul>
        <StatePanel
          v-else
          kind="empty"
          compact
          title="收集箱是空的"
          message="想到什么先放进来，不必马上决定哪天做。"
        >
          <template #action>
            <button class="btn ghost" type="button" @click="openCreate">新建任务</button>
          </template>
        </StatePanel>
      </section>
    </template>

    <template v-else-if="view === 'all'">
      <section v-if="tasks.length" class="card table-card">
        <table class="table">
          <thead>
            <tr>
              <th>任务</th>
              <th>学科</th>
              <th>类型</th>
              <th>计划日期</th>
              <th>截止</th>
              <th>预计</th>
              <th>实际</th>
              <th>状态</th>
              <th>顺延</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="task in tasks" :key="task.id">
              <td class="cell-strong">
                <span v-if="task.isFocus" class="focus-badge">重点</span>
                {{ task.name }}
                <span v-if="task.overdue" class="chip overdue">延期</span>
              </td>
              <td>{{ task.subject }}</td>
              <td>{{ taskTypeLabels[task.type] }}</td>
              <td>{{ formatDate(task.plannedDate) }}</td>
              <td>{{ task.dueDate ? formatDate(task.dueDate) : '—' }}</td>
              <td>{{ formatMinutes(task.estimatedMinutes) }}</td>
              <td>{{ task.actualMinutes ? formatMinutes(task.actualMinutes) : '—' }}</td>
              <td>{{ taskStatusLabels[task.status] }}</td>
              <td>{{ task.postponedCount || '—' }}</td>
              <td>
                <div class="row-actions">
                  <button class="link-btn" type="button" @click="openEdit(task)">编辑</button>
                  <button class="link-btn danger" type="button" @click="remove(task)">删除</button>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </section>
      <StatePanel
        v-else
        kind="empty"
        title="还没有任务"
        message="先记下一件最想完成的小事，再决定哪天做。"
      >
        <template #action>
          <button class="btn" type="button" @click="openCreate">新建任务</button>
        </template>
      </StatePanel>
    </template>

    <template v-else>
      <StatePanel
        v-if="!boardTotal"
        kind="empty"
        title="看板还是空的"
        message="新建任务后，会按待办 / 进行中 / 延期 / 已完成 / 已取消自动分列。"
      >
        <template #action>
          <button class="btn" type="button" @click="openCreate">新建任务</button>
        </template>
      </StatePanel>

      <div v-else class="kanban">
        <section v-for="column in boardColumns" :key="column.key" class="kanban-col">
          <header class="kanban-head">
            <h3>{{ column.label }}</h3>
            <span class="chip subtle">{{ column.items.length }}</span>
          </header>
          <article v-for="task in column.items" :key="task.id" class="kanban-card">
            <p class="focus-name">
              <span v-if="task.isFocus" class="focus-badge">重点</span>
              {{ task.name }}
            </p>
            <p class="focus-meta">
              {{ task.subject }} · {{ formatMinutes(task.estimatedMinutes) }}
              <template v-if="task.actualMinutes"> · 实际 {{ formatMinutes(task.actualMinutes) }}</template>
            </p>
            <div class="kanban-foot">
              <span class="chip" :class="`prio-chip-${task.priority}`">{{ priorityLabels[task.priority] }}</span>
              <div class="row-actions">
                <button v-if="task.status !== 'DONE'" class="mini-btn" type="button" @click="complete(task)">
                  完成
                </button>
                <button class="mini-btn" type="button" @click="openEdit(task)">编辑</button>
              </div>
            </div>
          </article>
          <p v-if="!column.items.length" class="kanban-empty">暂无</p>
        </section>
      </div>
    </template>
  </template>

  <AppModal
    v-if="modalOpen"
    :title="form.id === null ? '新建任务' : '编辑任务'"
    subtitle="先填标题、类型、学科、计划日期和预计时长；其他可选。"
    @close="modalOpen = false"
  >
    <div class="form-grid">
      <label class="field span-2">
        <span>任务名称</span>
        <input v-model="form.name" class="input" type="text" placeholder="例如：背 50 个英语单词" />
      </label>
      <label class="field">
        <span>类型</span>
        <select v-model="form.type" class="input">
          <option v-for="option in taskTypeOptions" :key="option.value" :value="option.value">
            {{ option.label }}
          </option>
        </select>
      </label>
      <label class="field">
        <span>学科 / 领域</span>
        <input v-model="form.subject" class="input" type="text" list="subject-options" placeholder="编程" />
        <datalist id="subject-options">
          <option v-for="subject in subjectOptions" :key="subject" :value="subject" />
        </datalist>
      </label>
      <label class="field">
        <span>计划日期（为空则进收集箱）</span>
        <input v-model="form.plannedDate" class="input" type="date" />
      </label>
      <label class="field">
        <span>预计时长（分钟）</span>
        <input v-model.number="form.estimatedMinutes" class="input" type="number" min="0" step="5" />
      </label>
      <div class="field span-2">
        <span>快捷时长</span>
        <div class="quick-minute-row">
          <button
            v-for="minutes in [15, 25, 45, 60, 90]"
            :key="minutes"
            type="button"
            class="chip-btn"
            :class="{ active: form.estimatedMinutes === minutes }"
            @click="form.estimatedMinutes = minutes"
          >
            {{ minutes }} 分钟
          </button>
        </div>
      </div>
      <label class="field span-2 checkbox-field">
        <input v-model="form.isFocus" type="checkbox" />
        <span>标记为今日重点（最多 3 个）</span>
      </label>

      <details class="span-2 more-fields">
        <summary>更多设置（截止日期、实际时长、优先级等）</summary>
        <div class="form-grid inner">
          <label class="field">
            <span>优先级</span>
            <select v-model="form.priority" class="input">
              <option v-for="option in priorityOptions" :key="option.value" :value="option.value">
                {{ option.label }}
              </option>
            </select>
          </label>
          <label class="field">
            <span>截止日期（可选）</span>
            <input v-model="form.dueDate" class="input" type="date" />
          </label>
          <label class="field">
            <span>实际时长（分钟）</span>
            <input v-model.number="form.actualMinutes" class="input" type="number" min="0" step="5" />
          </label>
          <label class="field">
            <span>状态</span>
            <select v-model="form.status" class="input">
              <option v-for="option in taskStatusOptions" :key="option.value" :value="option.value">
                {{ option.label }}
              </option>
            </select>
          </label>
          <label class="field">
            <span>能量需求</span>
            <select v-model="form.energy" class="input">
              <option v-for="option in energyOptions" :key="option.value" :value="option.value">
                {{ option.label }}
              </option>
            </select>
          </label>
          <label class="field">
            <span>关联计划</span>
            <select v-model="form.planId" class="input" @change="onPlanChange">
              <option value="">不关联</option>
              <option v-for="plan in plans" :key="plan.id" :value="String(plan.id)">{{ plan.title }}</option>
            </select>
          </label>
          <label class="field span-2">
            <span>关联目标</span>
            <input v-model="form.target" class="input" type="text" placeholder="可手动填写" />
          </label>
          <label class="field span-2">
            <span>备注</span>
            <textarea v-model="form.notes" class="input textarea" rows="3"></textarea>
          </label>
        </div>
      </details>
    </div>
    <p v-if="formError" class="alert error">{{ formError }}</p>
    <template #footer>
      <button class="btn ghost" type="button" @click="modalOpen = false">取消</button>
      <button class="btn" type="button" :disabled="saving" @click="submit">
        {{ saving ? '保存中…' : '保存任务' }}
      </button>
    </template>
  </AppModal>
</template>
