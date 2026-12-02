<script setup lang="ts">
import { onMounted, ref } from 'vue'
import AlertBar from './AlertBar.vue'
import AppModal from './AppModal.vue'
import StatePanel from './StatePanel.vue'
import { api } from '../api/client'
import type { Habit, HabitFrequency, HabitType } from '../api/types'
import {
  habitFrequencyLabels,
  habitFrequencyOptions,
  habitTypeLabels,
  todayString,
  weekdayOptions,
} from '../utils/labels'

interface HabitFormState {
  id: number | null
  name: string
  type: HabitType
  targetValue: string
  unit: string
  frequencyType: HabitFrequency
  weekdays: number[]
  times: string
  interval: string
  color: string
}

const habits = ref<Habit[]>([])
const loading = ref(true)
const loadError = ref('')
const actionError = ref('')
const modalOpen = ref(false)
const saving = ref(false)
const formError = ref('')

function emptyForm(): HabitFormState {
  return {
    id: null,
    name: '',
    type: 'BINARY',
    targetValue: '',
    unit: '',
    frequencyType: 'DAILY',
    weekdays: [1, 3, 5],
    times: '3',
    interval: '2',
    color: '#2f6f5e',
  }
}

const form = ref<HabitFormState>(emptyForm())

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    habits.value = await api.get<Habit[]>('/api/habits')
  } catch (e) {
    loadError.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

function frequencyText(habit: Habit): string {
  switch (habit.frequencyType) {
    case 'WEEKLY_DAYS': {
      const names = (habit.frequencyConfig ?? '')
        .split(',')
        .map((value) => weekdayOptions.find((day) => day.value === Number(value))?.label)
        .filter((label): label is string => Boolean(label))
      return names.length ? `每周 ${names.join('、')}` : '指定星期几'
    }
    case 'WEEKLY_COUNT':
      return `每周 ${habit.frequencyConfig || '3'} 次`
    case 'INTERVAL':
      return `每 ${habit.frequencyConfig || '2'} 天`
    default:
      return '每天'
  }
}

function todayStatusText(habit: Habit): string {
  if (habit.todayStatus === 'DONE') {
    return habit.todayValue ? `今日已打卡 ${habit.todayValue}${habit.unit ?? ''}` : '今日已打卡'
  }
  if (habit.todayStatus === 'SKIPPED') {
    return '今日已跳过（不计入分母）'
  }
  return '今天还没打卡'
}

async function checkIn(habit: Habit) {
  let value: number | null = null
  if (habit.type !== 'BINARY') {
    const defaultValue = habit.targetValue ?? (habit.type === 'DURATION' ? 30 : 1)
    const input = window.prompt(
      `今天完成多少${habit.unit ?? ''}？`,
      String(defaultValue),
    )
    if (input === null) {
      return
    }
    value = Number(input)
    if (!Number.isFinite(value) || value <= 0) {
      actionError.value = '请输入大于 0 的数值'
      return
    }
  }
  try {
    await api.post(`/api/habits/${habit.id}/logs`, {
      logDate: todayString(),
      status: 'DONE',
      value,
    })
    await load()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

async function skip(habit: Habit) {
  try {
    await api.post(`/api/habits/${habit.id}/logs`, {
      logDate: todayString(),
      status: 'SKIPPED',
      value: null,
    })
    await load()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

async function undo(habit: Habit) {
  try {
    await api.del(`/api/habits/${habit.id}/logs?date=${todayString()}`)
    await load()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

function openCreate() {
  form.value = emptyForm()
  formError.value = ''
  modalOpen.value = true
}

function openEdit(habit: Habit) {
  const config = habit.frequencyConfig ?? ''
  form.value = {
    id: habit.id,
    name: habit.name,
    type: habit.type,
    targetValue: habit.targetValue === null ? '' : String(habit.targetValue),
    unit: habit.unit ?? '',
    frequencyType: habit.frequencyType,
    weekdays: config
      .split(',')
      .map((value) => Number(value))
      .filter((value) => Number.isFinite(value)),
    times: habit.frequencyType === 'WEEKLY_COUNT' ? config : '3',
    interval: habit.frequencyType === 'INTERVAL' ? config : '2',
    color: habit.color ?? '#2f6f5e',
  }
  formError.value = ''
  modalOpen.value = true
}

function buildConfig(): string | null {
  switch (form.value.frequencyType) {
    case 'WEEKLY_DAYS':
      return form.value.weekdays.length ? form.value.weekdays.join(',') : null
    case 'WEEKLY_COUNT':
      return form.value.times
    case 'INTERVAL':
      return form.value.interval
    default:
      return null
  }
}

async function submit() {
  if (!form.value.name.trim()) {
    formError.value = '请填写习惯名称'
    return
  }
  if (form.value.frequencyType === 'WEEKLY_DAYS' && form.value.weekdays.length === 0) {
    formError.value = '请至少选择一个星期几'
    return
  }
  saving.value = true
  formError.value = ''
  const payload = {
    name: form.value.name.trim(),
    type: form.value.type,
    targetValue: form.value.type === 'BINARY' ? null : Number(form.value.targetValue) || null,
    unit: form.value.type === 'BINARY' ? null : form.value.unit.trim() || null,
    frequencyType: form.value.frequencyType,
    frequencyConfig: buildConfig(),
    color: form.value.color,
  }
  try {
    if (form.value.id === null) {
      await api.post<Habit>('/api/habits', payload)
    } else {
      await api.put<Habit>(`/api/habits/${form.value.id}`, payload)
    }
    modalOpen.value = false
    await load()
  } catch (e) {
    formError.value = e instanceof Error ? e.message : String(e)
  } finally {
    saving.value = false
  }
}

async function archive(habit: Habit) {
  if (!window.confirm(`确定归档习惯「${habit.name}」吗？历史打卡会保留。`)) {
    return
  }
  try {
    await api.del(`/api/habits/${habit.id}`)
    await load()
  } catch (e) {
    actionError.value = e instanceof Error ? e.message : String(e)
  }
}

function toggleWeekday(value: number) {
  const index = form.value.weekdays.indexOf(value)
  if (index >= 0) {
    form.value.weekdays.splice(index, 1)
  } else {
    form.value.weekdays.push(value)
  }
}

onMounted(load)
</script>

<template>
  <section class="habit-section">
    <header class="card-head">
      <div>
        <h3>习惯打卡</h3>
        <p class="muted">习惯不是任务：按频率计算坚持率，跳过不计入分母，不断签清零。</p>
      </div>
      <button class="btn ghost" type="button" @click="openCreate">新建习惯</button>
    </header>

    <AlertBar v-if="actionError" :message="actionError" @dismiss="actionError = ''" />

    <StatePanel
      v-if="loadError"
      kind="error"
      title="习惯加载失败"
      :message="loadError"
      compact
      @retry="load"
    />
    <StatePanel v-else-if="loading" kind="loading" title="正在加载习惯…" compact />

    <div v-else-if="habits.length" class="habit-grid">
      <article v-for="habit in habits" :key="habit.id" class="habit-card">
        <header class="habit-head">
          <span class="habit-icon" :style="{ background: habit.color ?? '#2f6f5e' }">{{ habit.icon || '习' }}</span>
          <div>
            <h4>{{ habit.name }}</h4>
            <p class="muted">{{ frequencyText(habit) }} · {{ habitTypeLabels[habit.type] }}</p>
          </div>
        </header>

        <p class="habit-today" :class="{ ok: habit.todayStatus === 'DONE' }">{{ todayStatusText(habit) }}</p>

        <div class="progress">
          <span :style="{ width: `${Math.min(100, habit.weekAdherence)}%`, background: habit.color ?? '#2f6f5e' }"></span>
        </div>
        <p class="habit-stat">
          本周 {{ habit.weekDone }}/{{ habit.weekExpected }} · 坚持率 {{ habit.weekAdherence }}%
        </p>

        <footer class="habit-actions">
          <template v-if="habit.todayStatus === null">
            <button class="mini-btn solid" type="button" @click="checkIn(habit)">打卡</button>
            <button class="mini-btn" type="button" @click="skip(habit)">跳过</button>
          </template>
          <button v-else class="mini-btn" type="button" @click="undo(habit)">撤销今日记录</button>
          <button class="link-btn" type="button" @click="openEdit(habit)">编辑</button>
          <button class="link-btn danger" type="button" @click="archive(habit)">归档</button>
        </footer>
      </article>
    </div>
    <StatePanel
      v-else
      kind="empty"
      compact
      title="还没有习惯"
      message="先建 1–3 个最容易坚持的，比如「晨读 10 分钟」。"
    >
      <template #action>
        <button class="btn ghost" type="button" @click="openCreate">新建习惯</button>
      </template>
    </StatePanel>

    <AppModal
      v-if="modalOpen"
      :title="form.id === null ? '新建习惯' : '编辑习惯'"
      subtitle="先坚持 3 个，稳定后再加。"
      @close="modalOpen = false"
    >
      <div class="form-grid">
        <label class="field span-2">
          <span>习惯名称</span>
          <input v-model="form.name" class="input" type="text" placeholder="例如：晨读 20 分钟" />
        </label>
        <label class="field">
          <span>打卡类型</span>
          <select v-model="form.type" class="input">
            <option v-for="(label, value) in habitTypeLabels" :key="value" :value="value">{{ label }}</option>
          </select>
        </label>
        <label class="field">
          <span>颜色</span>
          <input v-model="form.color" class="input color-input" type="color" />
        </label>
        <template v-if="form.type !== 'BINARY'">
          <label class="field">
            <span>目标值</span>
            <input v-model="form.targetValue" class="input" type="number" min="0" step="1" placeholder="30" />
          </label>
          <label class="field">
            <span>单位</span>
            <input v-model="form.unit" class="input" type="text" placeholder="页 / 个 / 分钟" />
          </label>
        </template>
        <label class="field span-2">
          <span>频率</span>
          <select v-model="form.frequencyType" class="input">
            <option v-for="option in habitFrequencyOptions" :key="option.value" :value="option.value">
              {{ habitFrequencyLabels[option.value] }}
            </option>
          </select>
        </label>
        <div v-if="form.frequencyType === 'WEEKLY_DAYS'" class="field span-2">
          <span>选择星期</span>
          <div class="weekday-row">
            <button
              v-for="day in weekdayOptions"
              :key="day.value"
              type="button"
              class="chip-btn"
              :class="{ active: form.weekdays.includes(day.value) }"
              @click="toggleWeekday(day.value)"
            >
              {{ day.label }}
            </button>
          </div>
        </div>
        <label v-if="form.frequencyType === 'WEEKLY_COUNT'" class="field">
          <span>每周次数</span>
          <input v-model="form.times" class="input" type="number" min="1" max="7" />
        </label>
        <label v-if="form.frequencyType === 'INTERVAL'" class="field">
          <span>间隔天数</span>
          <input v-model="form.interval" class="input" type="number" min="1" />
        </label>
      </div>
      <p v-if="formError" class="alert error">{{ formError }}</p>
      <template #footer>
        <button class="btn ghost" type="button" @click="modalOpen = false">取消</button>
        <button class="btn" type="button" :disabled="saving" @click="submit">
          {{ saving ? '保存中…' : '保存习惯' }}
        </button>
      </template>
    </AppModal>
  </section>
</template>
