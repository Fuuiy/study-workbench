<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import PageHeader from '../components/PageHeader.vue'
import StatePanel from '../components/StatePanel.vue'
import { api } from '../api/client'
import type { Metrics } from '../api/types'
import { formatChange } from '../utils/labels'

const metrics = ref<Metrics | null>(null)
const loading = ref(true)
const error = ref('')

const maxMinutes = computed(() => {
  if (!metrics.value) {
    return 0
  }
  return Math.max(60, ...metrics.value.weekly.map((day) => day.minutes))
})

const hasWeeklyData = computed(() =>
  Boolean(metrics.value?.weekly.some((day) => day.minutes > 0)),
)

const deviationText = computed(() => {
  if (!metrics.value || metrics.value.estimationDeviation === 0) {
    return '还没有足够数据'
  }
  const deviation = metrics.value.estimationDeviation
  const percent = Math.round(Math.abs(deviation - 1) * 100)
  return deviation > 1 ? `平均低估 ${percent}%` : deviation < 1 ? `平均高估 ${percent}%` : '估时准确'
})

function barHeight(minutes: number): number {
  if (!maxMinutes.value) {
    return 0
  }
  return Math.round((minutes / maxMinutes.value) * 100)
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    metrics.value = await api.get<Metrics>('/api/metrics')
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
    eyebrow="模块 07"
    title="指标"
    subtitle="核心 4 个数字 + 趋势 + 口径解释；取消单列，未到期不进完成率分母。"
  >
    <button class="btn ghost" type="button" :disabled="loading" @click="load">
      {{ loading ? '刷新中…' : '刷新' }}
    </button>
  </PageHeader>

  <StatePanel
    v-if="error"
    kind="error"
    title="指标加载失败"
    :message="error"
    @retry="load"
  />
  <StatePanel v-else-if="loading" kind="loading" title="正在计算指标…" />

  <template v-else-if="metrics">
    <div class="stat-grid core-grid">
      <div class="stat-card">
        <span class="stat-label">今日学习</span>
        <strong class="stat-value">{{ metrics.todayStudyMinutes }}<small> 分钟</small></strong>
        <span class="stat-hint">已完成任务的实际时长</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">本周学习</span>
        <strong class="stat-value">{{ metrics.weekStudyMinutes }}<small> 分钟</small></strong>
        <span class="stat-hint">{{ formatChange(metrics.weekChangePercent) }}</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">承诺完成率</span>
        <strong class="stat-value">{{ metrics.commitmentCompletionRate }}<small>%</small></strong>
        <span class="stat-hint">
          完成 {{ metrics.dueDoneCount }} / 本周到期 {{ metrics.dueCount }}
        </span>
      </div>
      <div class="stat-card">
        <span class="stat-label">习惯坚持率</span>
        <strong class="stat-value">{{ metrics.habitAdherenceRate }}<small>%</small></strong>
        <span class="stat-hint">本周 {{ metrics.habitDone }}/{{ metrics.habitExpected }} 次</span>
      </div>
    </div>

    <section class="card">
      <header class="card-head">
        <div>
          <h3>最近 7 天学习时长</h3>
          <p class="muted">已完成任务的实际时长（分钟）</p>
        </div>
      </header>
      <div v-if="hasWeeklyData" class="bar-chart">
        <div v-for="day in metrics.weekly" :key="day.date" class="bar-item">
          <span class="bar-value">{{ day.minutes }}</span>
          <div class="bar-track">
            <div class="bar-fill" :style="{ height: `${barHeight(day.minutes)}%` }"></div>
          </div>
          <span class="bar-label">{{ day.label }}</span>
        </div>
      </div>
      <StatePanel
        v-else
        kind="empty"
        compact
        title="最近 7 天还没有学习记录"
        message="完成任务时补录实际时长，这里就会出现趋势。"
      />
    </section>

    <div class="dashboard-grid">
      <section class="card">
        <header class="card-head">
          <h3>计划与执行</h3>
        </header>
        <dl class="metric-list">
          <div>
            <dt>计划执行率</dt>
            <dd>{{ metrics.planExecutionRate }}%</dd>
            <p>本周计划任务 {{ metrics.plannedTaskCount }} 个，完成 {{ metrics.plannedDoneCount }} 个</p>
          </div>
          <div>
            <dt>时长完成率</dt>
            <dd>{{ metrics.durationCompletionRate }}%</dd>
            <p>实际时长 / 计划时长，防止拆小任务刷完成数</p>
          </div>
          <div>
            <dt>估时偏差</dt>
            <dd>{{ metrics.estimationDeviation || '—' }}</dd>
            <p>{{ deviationText }}</p>
          </div>
        </dl>
      </section>

      <section class="card">
        <header class="card-head">
          <h3>节奏与债务</h3>
        </header>
        <dl class="metric-list">
          <div>
            <dt>逾期任务</dt>
            <dd>{{ metrics.overdueTasks }} 个</dd>
            <p>截止日期已过、未完成也未取消</p>
          </div>
          <div>
            <dt>进行中 / 待办</dt>
            <dd>{{ metrics.activeTasks }} 个</dd>
            <p>未完成且未取消的任务总数</p>
          </div>
          <div>
            <dt>累计顺延</dt>
            <dd>{{ metrics.postponedTotal }} 次</dd>
            <p>被推后的次数，周复盘时优先看这里</p>
          </div>
        </dl>
      </section>
    </div>

    <section class="card metric-notes">
      <h3>指标口径</h3>
      <ul>
        <li>今日 / 本周学习：已完成任务的「实际时长」汇总，不使用预计时长冒充实际值。</li>
        <li>承诺完成率：本周到期且未取消的任务中已完成的比例；未到期任务不进分母，已取消单独统计。</li>
        <li>计划执行率：计划日期落在本周的任务完成比例，用来看计划是否靠谱。</li>
        <li>习惯坚持率：完成次数 / 应完成次数，跳过不计入分母，不做断签惩罚。</li>
        <li>估时偏差：实际时长 / 预计时长；大于 1 表示低估，周复盘据此调整估时。</li>
      </ul>
    </section>
  </template>

  <StatePanel
    v-else
    kind="empty"
    title="暂时没有指标数据"
    message="新建任务并补录实际时长后，这里会自动统计。"
  />
</template>
