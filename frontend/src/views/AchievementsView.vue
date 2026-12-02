<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import AppModal from '../components/AppModal.vue'
import PageHeader from '../components/PageHeader.vue'
import StatePanel from '../components/StatePanel.vue'
import { api } from '../api/client'
import type { Achievements, AchievementItem, ShareLink, ShareType, SkillSummary } from '../api/types'
import {
  formatDate,
  formatDateTime,
  formatMinutes,
  taskTypeLabels,
} from '../utils/labels'
import { buildShareUrl, downloadShareCard, drawShareCard } from '../utils/shareCard'

const data = ref<Achievements | null>(null)
const shares = ref<ShareLink[]>([])
const loading = ref(true)
const error = ref('')

const shareModalOpen = ref(false)
const shareLoading = ref(false)
const shareError = ref('')
const shareNotice = ref('')
const activeShare = ref<ShareLink | null>(null)
const shareUrl = ref('')
const cardReady = ref(false)
const closingId = ref<number | null>(null)
const canvasRef = ref<HTMLCanvasElement | null>(null)

const trendMax = computed(() => {
  if (!data.value) {
    return 0
  }
  return Math.max(60, ...data.value.trend.map((point) => point.minutes))
})

const trendHasData = computed(() => Boolean(data.value?.trend.some((point) => point.minutes > 0)))

const shareTypeLabels: Record<ShareType, string> = {
  SKILL: '正在学习',
  RECORD: '学习记录',
  MONTH: '月度汇总',
}

function barHeight(minutes: number): number {
  if (!trendMax.value) {
    return 0
  }
  return Math.round((minutes / trendMax.value) * 100)
}

async function load() {
  loading.value = true
  error.value = ''
  try {
    const [achievementData, shareList] = await Promise.all([
      api.get<Achievements>('/api/achievements'),
      api.get<ShareLink[]>('/api/shares'),
    ])
    data.value = achievementData
    shares.value = shareList
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

async function createShare(payload: { type: ShareType; planId?: number; taskId?: number; month?: string }) {
  shareModalOpen.value = true
  shareLoading.value = true
  shareError.value = ''
  shareNotice.value = ''
  activeShare.value = null
  shareUrl.value = ''
  cardReady.value = false
  try {
    const share = await api.post<ShareLink>('/api/shares', payload)
    activeShare.value = share
    shares.value = [share, ...shares.value]
    shareUrl.value = buildShareUrl(share.token)
    shareLoading.value = false
    await nextTick()
    if (canvasRef.value) {
      await drawShareCard(canvasRef.value, share, shareUrl.value)
      cardReady.value = true
    }
  } catch (e) {
    shareLoading.value = false
    shareError.value = e instanceof Error ? e.message : String(e)
  }
}

function shareSkill(skill: SkillSummary) {
  void createShare({ type: 'SKILL', planId: skill.planId })
}

function shareRecord(item: AchievementItem) {
  void createShare({ type: 'RECORD', taskId: item.id })
}

function shareMonth(month: string) {
  void createShare({ type: 'MONTH', month })
}

function closeModal() {
  shareModalOpen.value = false
}

function download() {
  if (!canvasRef.value || !activeShare.value) {
    return
  }
  downloadShareCard(canvasRef.value, `学习成果-${activeShare.value.type}-${activeShare.value.shareDate || 'card'}.png`)
}

async function copyLink(url: string) {
  try {
    await navigator.clipboard.writeText(url)
    shareNotice.value = '分享链接已复制'
  } catch {
    shareNotice.value = url
    window.prompt('复制分享链接', url)
  }
}

function copyShare(share: ShareLink) {
  void copyLink(buildShareUrl(share.token))
}

function copyActive() {
  if (shareUrl.value) {
    void copyLink(shareUrl.value)
  }
}

async function closeShare(share: ShareLink) {
  if (!window.confirm(`确定关闭「${share.title}」的分享吗？关闭后链接立即失效。`)) {
    return
  }
  closingId.value = share.id
  shareNotice.value = ''
  try {
    const closed = await api.put<ShareLink>(`/api/shares/${share.id}/close`, {})
    shares.value = shares.value.map((item) => (item.id === closed.id ? closed : item))
    if (activeShare.value?.id === closed.id) {
      activeShare.value = closed
      shareNotice.value = '分享已关闭，链接已失效'
    }
  } catch (e) {
    shareNotice.value = e instanceof Error ? e.message : String(e)
  } finally {
    closingId.value = null
  }
}

function closeActiveShare() {
  if (activeShare.value) {
    void closeShare(activeShare.value)
  }
}

onMounted(load)
</script>

<template>
  <PageHeader
    eyebrow="模块 08"
    title="学习成果"
    subtitle="正在学的技能、每月读完和练完的记录，都可以生成竖版分享卡。"
  >
    <button class="btn ghost" type="button" :disabled="loading" @click="load">
      {{ loading ? '刷新中…' : '刷新' }}
    </button>
  </PageHeader>

  <StatePanel v-if="error" kind="error" title="学习成果加载失败" :message="error" @retry="load" />
  <StatePanel v-else-if="loading" kind="loading" title="正在整理学习成果…" />

  <template v-else-if="data">
    <div class="stat-grid">
      <div class="stat-card">
        <span class="stat-label">累计完成任务</span>
        <strong class="stat-value">{{ data.totalCompletedTasks }}<small> 个</small></strong>
        <span class="stat-hint">所有已补录完成时间的任务</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">累计学习时长</span>
        <strong class="stat-value">{{ formatMinutes(data.totalStudyMinutes) }}</strong>
        <span class="stat-hint">学习类任务的实际时长</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">连续学习</span>
        <strong class="stat-value">{{ data.streakDays }}<small> 天</small></strong>
        <span class="stat-hint">今天还没开始时延续到昨天</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">本月完成</span>
        <strong class="stat-value">{{ data.currentMonthCompleted }}<small> 个</small></strong>
        <span class="stat-hint">本月学习 {{ formatMinutes(data.currentMonthStudyMinutes) }}</span>
      </div>
    </div>

    <section class="card">
      <header class="card-head">
        <div>
          <h3>正在学习</h3>
          <p class="muted">来自进行中的学习计划，可生成「已学时长 + 第几天」分享卡。</p>
        </div>
      </header>
      <ul v-if="data.skills.length" class="skill-list">
        <li v-for="skill in data.skills" :key="skill.planId" class="skill-row">
          <div class="skill-main">
            <div class="skill-title-row">
              <h4>{{ skill.title }}</h4>
              <span class="chip subtle">{{ skill.subject }}</span>
            </div>
            <div class="progress skill-progress">
              <span :style="{ width: `${skill.progress}%` }"></span>
            </div>
            <p class="skill-meta">
              已学 {{ formatMinutes(skill.studyMinutes) }} · 第 {{ skill.dayNumber }} 天 · 进度 {{ skill.progress }}%
              <template v-if="skill.targetDate"> · 目标 {{ formatDate(skill.targetDate) }}</template>
            </p>
          </div>
          <button class="mini-btn solid" type="button" @click="shareSkill(skill)">生成分享卡</button>
        </li>
      </ul>
      <StatePanel
        v-else
        kind="empty"
        compact
        title="还没有进行中的学习计划"
        message="在学习计划里新建一个目标，这里就会出现「正在学习」的技能。"
      />
    </section>

    <div class="dashboard-grid">
      <section class="card">
        <header class="card-head">
          <div>
            <h3>学习时长趋势</h3>
            <p class="muted">近 6 个月已完成学习任务的实际时长</p>
          </div>
        </header>
        <div v-if="trendHasData" class="bar-chart">
          <div v-for="point in data.trend" :key="point.month" class="bar-item">
            <span class="bar-value">{{ point.minutes }}</span>
            <div class="bar-track">
              <div class="bar-fill" :style="{ height: `${barHeight(point.minutes)}%` }"></div>
            </div>
            <span class="bar-label">{{ point.label }}</span>
          </div>
        </div>
        <StatePanel
          v-else
          kind="empty"
          compact
          title="近 6 个月还没有学习记录"
          message="完成任务时补录实际时长，这里就会形成趋势。"
        />
      </section>

      <section class="card">
        <header class="card-head">
          <div>
            <h3>习惯坚持</h3>
            <p class="muted">{{ data.habit.label }} · 跳过不计入分母</p>
          </div>
        </header>
        <template v-if="data.habit.habits.length">
          <div class="habit-summary">
            <strong class="habit-rate">{{ data.habit.adherenceRate }}<small>%</small></strong>
            <p class="muted">本月完成 {{ data.habit.done }} / {{ data.habit.expected }} 次</p>
            <div class="progress">
              <span :style="{ width: `${Math.min(100, data.habit.adherenceRate)}%` }"></span>
            </div>
          </div>
          <ul class="habit-stat-list">
            <li v-for="habit in data.habit.habits" :key="habit.id">
              <span class="habit-dot" :style="{ background: habit.color || '#22d3ee' }"></span>
              <span class="habit-stat-name">{{ habit.name }}</span>
              <span class="habit-stat-value">{{ habit.done }}/{{ habit.expected }} · {{ habit.adherenceRate }}%</span>
            </li>
          </ul>
        </template>
        <StatePanel
          v-else
          kind="empty"
          compact
          title="本月还没有习惯打卡"
          message="在个人计划里开启一个习惯，坚持记录会汇总到这里。"
        />
      </section>
    </div>

    <section v-if="data.months.length" class="achievement-archive">
      <header class="archive-head">
        <div>
          <h3>月度归档</h3>
          <p class="muted">按月份和学科归档，回看每个月读完了什么、练了什么。</p>
        </div>
      </header>

      <section v-for="month in data.months" :key="month.month" class="card achievement-month">
        <header class="card-head">
          <div>
            <h3>{{ month.label }}</h3>
            <p class="muted">完成 {{ month.completedTasks }} 个任务 · 学习 {{ formatMinutes(month.studyMinutes) }}</p>
          </div>
          <button class="mini-btn" type="button" @click="shareMonth(month.month)">分享本月</button>
        </header>

        <div v-for="group in month.subjects" :key="group.subject" class="subject-block">
          <header class="subject-head">
            <h4>{{ group.subject }}</h4>
            <span class="chip subtle">{{ group.completedTasks }} 项 · {{ formatMinutes(group.studyMinutes) }}</span>
          </header>
          <ul class="achievement-list">
            <li v-for="item in group.items" :key="item.id">
              <div class="achievement-main">
                <p class="achievement-name">{{ item.name }}</p>
                <p class="achievement-meta">
                  {{ taskTypeLabels[item.type] || item.type }} · {{ formatDate(item.completedAt) }} ·
                  {{ formatMinutes(item.actualMinutes) }}
                </p>
              </div>
              <button class="mini-btn" type="button" @click="shareRecord(item)">分享</button>
            </li>
          </ul>
        </div>
      </section>
    </section>

    <StatePanel
      v-else
      kind="empty"
      title="还没有已完成的学习记录"
      message="完成任务并补录实际时长后，会按月份和学科自动归档到这里。"
    />

    <section v-if="shares.length" class="card">
      <header class="card-head">
        <div>
          <h3>我的分享</h3>
          <p class="muted">公开链接无需登录即可查看，关闭后立即失效。</p>
        </div>
      </header>
      <ul class="share-list">
        <li v-for="share in shares" :key="share.id">
          <div class="share-list-main">
            <p class="share-list-title">{{ share.title }}</p>
            <p class="share-list-meta">
              {{ shareTypeLabels[share.type] }} · {{ formatDateTime(share.createdAt) }} ·
              <span :class="share.active ? 'share-status-on' : 'share-status-off'">
                {{ share.active ? '公开中' : '已关闭' }}
              </span>
            </p>
          </div>
          <div v-if="share.active" class="row-actions">
            <button class="mini-btn" type="button" @click="copyShare(share)">复制链接</button>
            <button class="mini-btn" type="button" :disabled="closingId === share.id" @click="closeShare(share)">
              {{ closingId === share.id ? '关闭中…' : '关闭分享' }}
            </button>
          </div>
        </li>
      </ul>
    </section>
  </template>

  <AppModal
    v-if="shareModalOpen"
    title="学习成果分享卡"
    subtitle="竖版 PNG，带公开分享页二维码；公开页只展示这一条内容。"
    @close="closeModal"
  >
    <StatePanel v-if="shareLoading" kind="loading" compact title="正在生成分享卡…" />
    <p v-else-if="shareError" class="alert error">{{ shareError }}</p>
    <template v-else-if="activeShare">
      <div class="share-preview">
        <canvas
          ref="canvasRef"
          class="share-canvas"
          :class="{ 'is-closed': !activeShare.active }"
          aria-label="分享卡预览"
        ></canvas>
        <span v-if="!activeShare.active" class="share-closed-badge">分享已关闭</span>
      </div>
      <div class="share-link-box">
        <label class="field">
          <span>公开分享链接（无需登录）</span>
          <input class="input" type="text" :value="shareUrl" readonly />
        </label>
        <p class="muted">任何人都能打开这个链接，但只能看到这一条学习成果；你可以随时关闭。</p>
        <p v-if="shareNotice" class="alert success">{{ shareNotice }}</p>
      </div>
    </template>

    <template #footer>
      <button class="btn ghost" type="button" @click="closeModal">关闭</button>
      <button v-if="activeShare" class="btn ghost" type="button" @click="copyActive">复制链接</button>
      <button
        v-if="activeShare?.active"
        class="btn ghost"
        type="button"
        :disabled="closingId === activeShare?.id"
        @click="closeActiveShare"
      >
        {{ closingId === activeShare?.id ? '关闭中…' : '关闭分享' }}
      </button>
      <button v-if="activeShare?.active" class="btn" type="button" :disabled="!cardReady" @click="download">
        下载 PNG
      </button>
    </template>
  </AppModal>
</template>
