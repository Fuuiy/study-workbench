<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import PageHeader from '../components/PageHeader.vue'
import StatePanel from '../components/StatePanel.vue'
import { api } from '../api/client'
import type { Dashboard } from '../api/types'
import {
  formatChange,
  formatDate,
  formatMinutes,
  priorityLabels,
  reviewTypeLabels,
  taskTypeLabels,
} from '../utils/labels'

const router = useRouter()

// 看板快捷入口跳转到对应模块的真实路由
const modulePaths: Record<string, string> = {
  study: '/study',
  personal: '/personal',
  tasks: '/tasks',
  resources: '/resources',
  reviews: '/reviews',
  metrics: '/metrics',
}

function go(key: string) {
  void router.push(modulePaths[key] || '/')
}

const data = ref<Dashboard | null>(null)
const loading = ref(true)
const error = ref('')

const today = new Intl.DateTimeFormat('zh-CN', {
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long',
}).format(new Date())

async function load() {
  loading.value = true
  error.value = ''
  try {
    data.value = await api.get<Dashboard>('/api/dashboard')
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <PageHeader
    eyebrow="模块 01"
    title="总览看板"
    subtitle="今日计划、逾期任务、本周目标与最近复盘的一站式入口。"
  >
    <button class="btn ghost" type="button" :disabled="loading" @click="load">
      {{ loading ? '刷新中…' : '刷新' }}
    </button>
    <button class="btn" type="button" @click="go('reviews')">写今日复盘</button>
  </PageHeader>

  <section class="hero-card">
    <div>
      <p class="hero-date">{{ today }}</p>
      <h2>今天学什么、还有多少时间、从哪开始</h2>
      <p class="hero-sub">早上 3 分钟排程，晚上 3 分钟复盘；今日只放计划今天做的事。</p>
    </div>
    <div class="hero-actions">
      <button class="btn" type="button" @click="go('tasks')">安排今日任务</button>
      <button class="btn ghost" type="button" @click="go('metrics')">查看指标</button>
    </div>
  </section>

  <StatePanel
    v-if="error"
    kind="error"
    title="看板加载失败"
    :message="error"
    @retry="load"
  />
  <StatePanel v-else-if="loading" kind="loading" title="正在加载看板…" />

  <template v-else-if="data">
    <div class="stat-grid">
      <div class="stat-card">
        <span class="stat-label">今日学习</span>
        <strong class="stat-value">{{ data.metrics.todayStudyMinutes }}<small> 分钟</small></strong>
        <span class="stat-hint">按已完成任务的实际时长统计</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">本周学习</span>
        <strong class="stat-value">{{ data.metrics.weekStudyMinutes }}<small> 分钟</small></strong>
        <span class="stat-hint">{{ formatChange(data.metrics.weekChangePercent) }}</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">承诺完成率</span>
        <strong class="stat-value">{{ data.metrics.commitmentCompletionRate }}<small>%</small></strong>
        <span class="stat-hint">
          本周到期 {{ data.metrics.dueCount }} 个，完成 {{ data.metrics.dueDoneCount }} 个
        </span>
      </div>
      <div class="stat-card">
        <span class="stat-label">习惯坚持率</span>
        <strong class="stat-value">{{ data.metrics.habitAdherenceRate }}<small>%</small></strong>
        <span class="stat-hint">
          本周 {{ data.metrics.habitDone }}/{{ data.metrics.habitExpected }} 次，跳过不计入分母
        </span>
      </div>
    </div>

    <div class="dashboard-grid">
      <section class="card">
        <header class="card-head">
          <div>
            <h3>今日计划</h3>
            <p class="muted">计划日期 = 今天，未完成</p>
          </div>
          <button class="link-btn" type="button" @click="go('tasks')">去安排 →</button>
        </header>

        <ul v-if="data.todayTasks.length" class="focus-list">
          <li v-for="task in data.todayTasks.slice(0, 3)" :key="task.id">
            <span class="prio-dot" :class="`prio-${task.priority}`"></span>
            <div class="focus-body">
              <p class="focus-name">
                <span v-if="task.isFocus" class="focus-badge">重点</span>
                {{ task.name }}
              </p>
              <p class="focus-meta">
                {{ task.subject }} · {{ taskTypeLabels[task.type] }} ·
                预计 {{ formatMinutes(task.estimatedMinutes) }}
                <template v-if="task.dueDate"> · 截止 {{ formatDate(task.dueDate) }}</template>
              </p>
            </div>
            <span class="chip">{{ priorityLabels[task.priority] }}优先</span>
          </li>
        </ul>
        <p v-else class="empty">今天还没有计划任务，去任务清单挑 1–3 件。</p>
        <p v-if="data.todayTasks.length > 3" class="muted more-hint">
          另有 {{ data.todayTasks.length - 3 }} 件今日任务
        </p>
      </section>

      <section class="card">
        <header class="card-head">
          <div>
            <h3>逾期任务</h3>
            <p class="muted">不自动顺延，逐件决定：顺延 / 重排 / 放弃</p>
          </div>
          <button class="link-btn" type="button" @click="go('tasks')">去处理 →</button>
        </header>

        <ul v-if="data.overdueTasks.length" class="simple-list">
          <li v-for="task in data.overdueTasks" :key="task.id">
            <div>
              <p class="focus-name">{{ task.name }}</p>
              <p class="focus-meta">
                截止 {{ formatDate(task.dueDate) }} · 已顺延 {{ task.postponedCount }} 次
              </p>
            </div>
            <span class="chip overdue">延期</span>
          </li>
        </ul>
        <p v-else class="empty">没有逾期任务，节奏不错。</p>
      </section>

      <section class="card">
        <header class="card-head">
          <div>
            <h3>本周目标</h3>
            <p class="muted">来自学习计划与个人计划</p>
          </div>
          <button class="link-btn" type="button" @click="go('study')">学习计划 →</button>
        </header>

        <ul v-if="data.weekPlans.length" class="goal-list">
          <li v-for="plan in data.weekPlans" :key="plan.id">
            <div class="goal-head">
              <span class="goal-title">{{ plan.title }}</span>
              <span class="goal-date">{{ formatDate(plan.targetDate) }}</span>
            </div>
            <div class="progress">
              <span :style="{ width: `${plan.progress}%` }"></span>
            </div>
            <p class="goal-meta">
              {{ plan.kind === 'STUDY' ? '学习计划' : '个人计划' }} · {{ plan.category }} ·
              进度 {{ plan.progress }}%
            </p>
          </li>
        </ul>
        <p v-else class="empty">还没有进行中的计划，先去学习计划里定一个目标。</p>
      </section>

      <section class="card">
        <header class="card-head">
          <div>
            <h3>今日习惯</h3>
            <p class="muted">习惯不是任务，完成只记一次</p>
          </div>
          <button class="link-btn" type="button" @click="go('personal')">去打卡 →</button>
        </header>

        <ul v-if="data.habits.length" class="simple-list">
          <li v-for="habit in data.habits.slice(0, 5)" :key="habit.id">
            <div>
              <p class="focus-name">{{ habit.name }}</p>
              <p class="focus-meta">本周 {{ habit.weekDone }}/{{ habit.weekExpected }} · 坚持率 {{ habit.weekAdherence }}%</p>
            </div>
            <span class="chip" :class="{ 'chip-done': habit.todayStatus === 'DONE' }">
              {{ habit.todayStatus === 'DONE' ? '已打卡' : habit.todayStatus === 'SKIPPED' ? '已跳过' : '待打卡' }}
            </span>
          </li>
        </ul>
        <p v-else class="empty">还没有习惯，可以从「晨读 10 分钟」开始。</p>
      </section>

      <section class="card">
        <header class="card-head">
          <div>
            <h3>进行中任务</h3>
            <p class="muted">已经动手、尚未完成</p>
          </div>
        </header>
        <ul v-if="data.inProgress.length" class="simple-list">
          <li v-for="task in data.inProgress" :key="task.id">
            <div>
              <p class="focus-name">{{ task.name }}</p>
              <p class="focus-meta">{{ task.subject }} · {{ taskTypeLabels[task.type] }}</p>
            </div>
            <span class="chip">{{ priorityLabels[task.priority] }}</span>
          </li>
        </ul>
        <p v-else class="empty">暂时没有进行中的任务，开始一件待办后会出现在这里。</p>
      </section>

      <section class="card">
        <header class="card-head">
          <div>
            <h3>最近复盘</h3>
            <p class="muted">日 / 周 / 月</p>
          </div>
          <button class="link-btn" type="button" @click="go('reviews')">去复盘 →</button>
        </header>

        <div v-if="data.latestReview" class="review-preview">
          <p class="review-date">
            {{ reviewTypeLabels[data.latestReview.type] }} · {{ formatDate(data.latestReview.periodStart) }}
          </p>
          <p class="review-q">收获 / 进展</p>
          <p class="review-a">{{ data.latestReview.wins || '—' }}</p>
          <p class="review-q">下一步重点</p>
          <p class="review-a">{{ data.latestReview.nextFocus || '—' }}</p>
        </div>
        <p v-else class="empty">还没有复盘记录，晚上花 3 分钟写一条。</p>
      </section>
    </div>

    <section class="card quick-card">
      <h3>快速入口</h3>
      <div class="quick-actions">
        <button class="quick-btn" type="button" @click="go('personal')">个人计划与习惯</button>
        <button class="quick-btn" type="button" @click="go('resources')">资料库</button>
        <button class="quick-btn" type="button" @click="go('metrics')">查看指标</button>
      </div>
    </section>
  </template>

  <StatePanel
    v-else
    kind="empty"
    title="暂时没有看板数据"
    message="新建计划、任务或习惯后，这里会自动汇总。"
  />
</template>
