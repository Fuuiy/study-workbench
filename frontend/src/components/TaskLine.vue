<script setup lang="ts">
import type { Task } from '../api/types'
import {
  energyLabels,
  formatDate,
  formatMinutes,
  priorityLabels,
  taskStatusLabels,
  taskTypeLabels,
} from '../utils/labels'

defineProps<{ task: Task; showPostpone?: boolean; showSchedule?: boolean }>()

const emit = defineEmits<{
  (e: 'complete'): void
  (e: 'start'): void
  (e: 'edit'): void
  (e: 'cancel'): void
  (e: 'postpone'): void
  (e: 'schedule'): void
}>()
</script>

<template>
  <li class="task-line">
    <button
      class="check"
      :class="{ done: task.status === 'DONE' }"
      type="button"
      aria-label="标记完成"
      @click="emit('complete')"
    >
      ✓
    </button>
    <div class="task-main">
      <p class="task-name">
        <span v-if="task.isFocus" class="focus-badge">重点</span>
        {{ task.name }}
        <span v-if="task.overdue" class="chip overdue">
          延期<span v-if="task.postponedCount > 0"> · 顺延 {{ task.postponedCount }} 次</span>
        </span>
      </p>
      <p class="task-meta">
        <span class="subject-dot"></span>{{ task.subject }} · {{ taskTypeLabels[task.type] }}
        <template v-if="task.target"> · {{ task.target }}</template>
        · 预计 {{ formatMinutes(task.estimatedMinutes) }}
        <template v-if="task.actualMinutes"> · 实际 {{ formatMinutes(task.actualMinutes) }}</template>
        <template v-if="task.dueDate"> · 截止 {{ formatDate(task.dueDate) }}</template>
        · 能量{{ energyLabels[task.energy] }}
      </p>
    </div>
    <div class="task-chips">
      <span class="chip subtle">{{ priorityLabels[task.priority] }}优先</span>
      <span class="chip subtle">{{ taskStatusLabels[task.status] }}</span>
    </div>
    <div class="task-actions">
      <button v-if="showPostpone" class="mini-btn" type="button" @click="emit('postpone')">顺延今天</button>
      <button v-if="showSchedule" class="mini-btn" type="button" @click="emit('schedule')">安排今天</button>
      <button v-if="task.status === 'TODO'" class="mini-btn" type="button" @click="emit('start')">开始</button>
      <button
        v-if="task.status !== 'DONE' && task.status !== 'CANCELLED'"
        class="mini-btn solid"
        type="button"
        @click="emit('complete')"
      >
        完成
      </button>
      <button class="link-btn" type="button" @click="emit('edit')">编辑</button>
      <button
        v-if="task.status !== 'CANCELLED'"
        class="link-btn danger"
        type="button"
        @click="emit('cancel')"
      >
        放弃
      </button>
    </div>
  </li>
</template>
