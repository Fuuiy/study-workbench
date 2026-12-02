<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import AppModal from '../components/AppModal.vue'
import AuthImage from '../components/AuthImage.vue'
import PageHeader from '../components/PageHeader.vue'
import StatePanel from '../components/StatePanel.vue'
import UserAvatar from '../components/UserAvatar.vue'
import { api } from '../api/client'
import { authState, logout } from '../api/auth'
import type { PostInteraction, PostItem, Profile } from '../api/types'
import { formatDateTime, formatMinutes } from '../utils/labels'

const profile = ref<Profile | null>(null)
const loading = ref(true)
const error = ref('')

const favorites = ref<PostItem[]>([])
const favoritesLoading = ref(true)
const favoritesError = ref('')
const favoriteBusyId = ref<number | null>(null)

const passwordOpen = ref(false)
const currentPassword = ref('')
const newPassword = ref('')
const confirmPassword = ref('')
const passwordBusy = ref(false)
const passwordError = ref('')

const displayName = computed(
  () => profile.value?.displayName || authState.user?.displayName || profile.value?.username || '学习',
)
const joinedAt = computed(() => formatDateTime(profile.value?.createdAt))

async function load() {
  loading.value = true
  error.value = ''
  try {
    profile.value = await api.get<Profile>('/api/profile')
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

function openPassword() {
  currentPassword.value = ''
  newPassword.value = ''
  confirmPassword.value = ''
  passwordError.value = ''
  passwordOpen.value = true
}

async function changePassword() {
  passwordError.value = ''
  if (!currentPassword.value) {
    passwordError.value = '请输入当前密码'
    return
  }
  const password = newPassword.value.trim()
  if (password.length < 8 || password.length > 64) {
    passwordError.value = '新密码长度需为 8-64 位'
    return
  }
  if (!/\p{L}/u.test(password) || !/\d/.test(password)) {
    passwordError.value = '新密码需同时包含字母和数字'
    return
  }
  if (newPassword.value !== confirmPassword.value) {
    passwordError.value = '两次输入的新密码不一致'
    return
  }
  passwordBusy.value = true
  try {
    await api.put('/api/auth/password', {
      currentPassword: currentPassword.value,
      newPassword: newPassword.value,
    })
    passwordOpen.value = false
    await logout()
  } catch (e) {
    passwordError.value = e instanceof Error ? e.message : String(e)
  } finally {
    passwordBusy.value = false
  }
}

onMounted(() => {
  void load()
  void loadFavorites()
})

async function loadFavorites() {
  favoritesLoading.value = true
  favoritesError.value = ''
  try {
    favorites.value = await api.get<PostItem[]>('/api/posts/favorites')
  } catch (e) {
    favoritesError.value = e instanceof Error ? e.message : String(e)
  } finally {
    favoritesLoading.value = false
  }
}

async function unfavorite(post: PostItem) {
  favoriteBusyId.value = post.id
  try {
    const state = await api.post<PostInteraction>(`/api/posts/${post.id}/favorite`, {})
    if (!state.favorited) {
      favorites.value = favorites.value.filter((item) => item.id !== post.id)
    }
  } catch (e) {
    favoritesError.value = e instanceof Error ? e.message : String(e)
  } finally {
    favoriteBusyId.value = null
  }
}
</script>

<template>
  <PageHeader
    eyebrow="账号"
    title="个人资料"
    subtitle="头像由昵称首字母生成；学习数据按已完成任务的实际时长统计。"
  >
    <button class="btn ghost" type="button" :disabled="loading" @click="load">
      {{ loading ? '刷新中…' : '刷新' }}
    </button>
  </PageHeader>

  <StatePanel v-if="error" kind="error" title="个人资料加载失败" :message="error" @retry="load" />
  <StatePanel v-else-if="loading" kind="loading" title="正在加载个人资料…" />

  <template v-else-if="profile">
    <section class="card profile-hero">
      <UserAvatar :name="displayName" :size="96" />
      <div class="profile-identity">
        <div class="profile-name-row">
          <h2>{{ displayName }}</h2>
          <span v-if="profile.isAdmin" class="chip">管理员</span>
        </div>
        <p class="profile-username">@{{ profile.username }}</p>
        <p class="profile-meta">
          注册于 {{ joinedAt }} · 已连续学习 {{ profile.streakDays }} 天
        </p>
      </div>
      <p class="profile-avatar-note">彩色头像块由昵称首字母生成</p>
    </section>

    <div class="profile-stat-grid">
      <div class="stat-card">
        <span class="stat-label">累计学习时长</span>
        <strong class="stat-value">{{ formatMinutes(profile.totalStudyMinutes) }}</strong>
        <span class="stat-hint">只统计学习类任务的实际时长</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">完成任务数</span>
        <strong class="stat-value">{{ profile.completedTasks }}<small> 个</small></strong>
        <span class="stat-hint">含学习与个人计划任务</span>
      </div>
      <div class="stat-card">
        <span class="stat-label">连续学习天数</span>
        <strong class="stat-value">{{ profile.streakDays }}<small> 天</small></strong>
        <span class="stat-hint">今天尚未学习时延续到昨天</span>
      </div>
    </div>

    <section class="card profile-security">
      <header class="card-head">
        <div>
          <h3>账号与安全</h3>
          <p class="muted">修改密码需要验证当前密码，成功后所有设备需要重新登录。</p>
        </div>
        <button class="btn" type="button" @click="openPassword">修改密码</button>
      </header>
      <dl class="profile-info-list">
        <div>
          <dt>登录用户名</dt>
          <dd>{{ profile.username }}</dd>
        </div>
        <div>
          <dt>昵称</dt>
          <dd>{{ profile.displayName || '—' }}</dd>
        </div>
        <div>
          <dt>注册时间</dt>
          <dd>{{ joinedAt }}</dd>
        </div>
      </dl>
    </section>

    <section class="card">
      <header class="card-head">
        <div>
          <h3>我的收藏</h3>
          <p class="muted">在学习广场收藏的帖子会汇总在这里。</p>
        </div>
        <button class="btn ghost" type="button" :disabled="favoritesLoading" @click="loadFavorites">
          {{ favoritesLoading ? '加载中…' : '刷新' }}
        </button>
      </header>

      <StatePanel
        v-if="favoritesError"
        kind="error"
        compact
        title="收藏加载失败"
        :message="favoritesError"
        @retry="loadFavorites"
      />
      <StatePanel v-else-if="favoritesLoading" kind="loading" compact title="正在加载收藏…" />
      <ul v-else-if="favorites.length" class="favorite-list">
        <li v-for="post in favorites" :key="post.id">
          <AuthImage
            v-if="post.images.length"
            :src="post.images[0].url"
            :alt="`${post.authorName} 的收藏帖子图片`"
            class="favorite-thumb"
          />
          <div class="favorite-main">
            <p class="favorite-content">{{ post.content }}</p>
            <p class="favorite-meta">
              {{ post.authorName }} · {{ formatDateTime(post.createdAt) }} ·
              {{ post.likeCount }} 赞 · {{ post.commentCount }} 评论
            </p>
          </div>
          <button
            class="mini-btn"
            type="button"
            :disabled="favoriteBusyId === post.id"
            @click="unfavorite(post)"
          >
            {{ favoriteBusyId === post.id ? '处理中…' : '取消收藏' }}
          </button>
        </li>
      </ul>
      <StatePanel
        v-else
        kind="empty"
        compact
        title="还没有收藏帖子"
        message="去学习广场看到有用的分享，点一下收藏就会出现在这里。"
      />
    </section>

    <section class="card metric-notes">
      <h3>数据口径</h3>
      <ul>
        <li>累计学习时长：学习类任务（学习计划 / 资料整理等）已完成并补录的实际时长。</li>
        <li>完成任务数：所有状态为已完成、且有完成时间的任务。</li>
        <li>连续学习天数：从今天或昨天开始，向前连续有学习记录的天数。</li>
      </ul>
    </section>
  </template>

  <AppModal
    v-if="passwordOpen"
    title="修改密码"
    subtitle="需要先验证当前密码；修改成功后所有设备需要重新登录。"
    @close="passwordOpen = false"
  >
    <form id="profile-password-form" class="form-grid" @submit.prevent="changePassword">
      <label class="field span-2">
        <span>当前密码</span>
        <input v-model="currentPassword" class="input" type="password" autocomplete="current-password" />
      </label>
      <label class="field">
        <span>新密码</span>
        <input v-model="newPassword" class="input" type="password" autocomplete="new-password" placeholder="8-64 位，含字母和数字" />
      </label>
      <label class="field">
        <span>确认新密码</span>
        <input v-model="confirmPassword" class="input" type="password" autocomplete="new-password" />
      </label>
      <p v-if="passwordError" class="alert error span-2">{{ passwordError }}</p>
    </form>
    <template #footer>
      <button class="btn ghost" type="button" @click="passwordOpen = false">取消</button>
      <button class="btn" type="submit" form="profile-password-form" :disabled="passwordBusy">
        {{ passwordBusy ? '提交中…' : '确认修改' }}
      </button>
    </template>
  </AppModal>
</template>
