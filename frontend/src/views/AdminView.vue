<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import PageHeader from '../components/PageHeader.vue'
import { api } from '../api/client'
import { authState, logout } from '../api/auth'
import type { AdminAuditLog, AdminUser, PageResult, PostItem } from '../api/types'

const router = useRouter()

const PAGE_SIZE = 10

const users = ref<AdminUser[]>([])
const usersPage = ref(1)
const usersTotal = ref(0)
const usersHasMore = ref(false)
const usersLoadingMore = ref(false)
const pendingUsers = ref<AdminUser[]>([])
const pendingPage = ref(1)
const pendingTotal = ref(0)
const pendingHasMore = ref(false)
const pendingLoadingMore = ref(false)
const auditLogs = ref<AdminAuditLog[]>([])
const posts = ref<PostItem[]>([])
const postsPage = ref(1)
const postsTotal = ref(0)
const postsHasMore = ref(false)
const postsLoadingMore = ref(false)
const loading = ref(false)
const pendingLoading = ref(false)
const postsLoading = ref(false)
const error = ref('')
const notice = ref('')
const busyId = ref<number | null>(null)
const pendingBusyId = ref<number | null>(null)
const postBusyId = ref<number | null>(null)

const currentId = computed(() => authState.user?.id)

const currentPassword = ref('')
const newPassword = ref('')
const confirmPassword = ref('')
const passwordBusy = ref(false)

async function loadUsers(page = 1) {
  loading.value = true
  error.value = ''
  try {
    const result = await api.get<PageResult<AdminUser>>(
      `/api/admin/users?page=${page}&size=${PAGE_SIZE}`,
    )
    users.value = page === 1 ? result.items : [...users.value, ...result.items]
    usersPage.value = result.page
    usersTotal.value = result.total
    usersHasMore.value = result.hasMore
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    loading.value = false
  }
}

async function loadMoreUsers() {
  if (usersLoadingMore.value || !usersHasMore.value) {
    return
  }
  usersLoadingMore.value = true
  try {
    await loadUsers(usersPage.value + 1)
  } finally {
    usersLoadingMore.value = false
  }
}

async function loadAuditLogs() {
  try {
    auditLogs.value = await api.get<AdminAuditLog[]>('/api/admin/audit-logs?limit=50')
  } catch {
    // 审计日志加载失败不影响账号管理主流程
  }
}

async function loadPending(page = 1) {
  pendingLoading.value = true
  try {
    const result = await api.get<PageResult<AdminUser>>(
      `/api/admin/users/pending?page=${page}&size=${PAGE_SIZE}`,
    )
    pendingUsers.value = page === 1 ? result.items : [...pendingUsers.value, ...result.items]
    pendingPage.value = result.page
    pendingTotal.value = result.total
    pendingHasMore.value = result.hasMore
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    pendingLoading.value = false
  }
}

async function loadMorePending() {
  if (pendingLoadingMore.value || !pendingHasMore.value) {
    return
  }
  pendingLoadingMore.value = true
  try {
    await loadPending(pendingPage.value + 1)
  } finally {
    pendingLoadingMore.value = false
  }
}

async function refreshAll() {
  await Promise.all([loadUsers(1), loadPending(1), loadAuditLogs()])
}

function reviewLabel(status: AdminUser['reviewStatus']) {
  if (status === 'PENDING') {
    return '待审核'
  }
  if (status === 'REJECTED') {
    return '已拒绝'
  }
  return '已通过'
}

function reviewClass(status: AdminUser['reviewStatus']) {
  if (status === 'PENDING') {
    return 'is-pending'
  }
  if (status === 'REJECTED') {
    return 'is-disabled'
  }
  return 'is-active'
}

async function approveUser(user: AdminUser) {
  const name = user.displayName || user.username
  if (!window.confirm(`确定通过「${name}」的注册申请吗？通过后该账号即可登录。`)) {
    return
  }
  pendingBusyId.value = user.id
  error.value = ''
  notice.value = ''
  try {
    await api.put(`/api/admin/users/${user.id}/review`, { approved: true })
    notice.value = `已通过「${name}」的注册申请`
    await refreshAll()
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    pendingBusyId.value = null
  }
}

async function rejectUser(user: AdminUser) {
  const name = user.displayName || user.username
  const reason = window.prompt(
    `拒绝「${name}」的注册申请。理由选填（最多 200 字），留空可直接拒绝；填写的内容对方登录时也会看到。`,
  )
  if (reason === null) {
    return
  }
  if (reason.trim().length > 200) {
    error.value = '拒绝原因不能超过 200 个字符'
    return
  }
  pendingBusyId.value = user.id
  error.value = ''
  notice.value = ''
  try {
    await api.put(`/api/admin/users/${user.id}/review`, {
      approved: false,
      reason: reason.trim() || undefined,
    })
    notice.value = `已拒绝「${name}」的注册申请`
    await refreshAll()
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    pendingBusyId.value = null
  }
}

async function loadPosts(page = 1) {
  postsLoading.value = true
  try {
    const result = await api.get<PageResult<PostItem>>(
      `/api/admin/posts?page=${page}&size=${PAGE_SIZE}`,
    )
    posts.value = page === 1 ? result.items : [...posts.value, ...result.items]
    postsPage.value = result.page
    postsTotal.value = result.total
    postsHasMore.value = result.hasMore
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    postsLoading.value = false
  }
}

async function loadMorePosts() {
  if (postsLoadingMore.value || !postsHasMore.value) {
    return
  }
  postsLoadingMore.value = true
  try {
    await loadPosts(postsPage.value + 1)
  } finally {
    postsLoadingMore.value = false
  }
}

async function takeDownPost(post: PostItem) {
  if (!window.confirm(`确定下架「${post.authorName}」的这条帖子吗？下架后广场不再展示，但数据保留。`)) {
    return
  }
  postBusyId.value = post.id
  error.value = ''
  notice.value = ''
  try {
    await api.put(`/api/admin/posts/${post.id}/take-down`, {})
    post.status = 'REMOVED'
    notice.value = '帖子已下架，广场不再展示'
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    postBusyId.value = null
  }
}

function isStrongPassword(value: string) {
  return /^(?=.*[A-Za-z])(?=.*\d).{8,64}$/.test(value)
}

function actionLabel(action: AdminAuditLog['action']) {
  if (action === 'RESET_PASSWORD') {
    return '重置密码'
  }
  if (action === 'DISABLE_USER') {
    return '停用账号'
  }
  if (action === 'TAKE_DOWN_POST') {
    return '下架帖子'
  }
  if (action === 'APPROVE_USER') {
    return '通过注册'
  }
  if (action === 'REJECT_USER') {
    return '拒绝注册'
  }
  return '启用账号'
}

async function toggleDisabled(user: AdminUser) {
  const next = !user.disabled
  if (next) {
    const name = user.displayName || user.username
    const confirmed = window.confirm(
      `确定停用「${name}」吗？\n停用后该账号无法登录，已登录会话立即失效，但全部业务数据保留，可随时重新启用。`,
    )
    if (!confirmed) {
      return
    }
  }
  busyId.value = user.id
  error.value = ''
  notice.value = ''
  try {
    await api.put(`/api/admin/users/${user.id}/status`, { disabled: next })
    notice.value = next ? '账号已停用，数据已完整保留' : '账号已启用'
    await Promise.all([loadUsers(), loadAuditLogs()])
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    busyId.value = null
  }
}

async function resetPassword(user: AdminUser) {
  const name = user.displayName || user.username
  const value = window.prompt(`为「${name}」设置新密码（8-64 位，需同时包含字母和数字）`)
  if (value === null) {
    return
  }
  if (!isStrongPassword(value.trim())) {
    error.value = '密码需为 8-64 位，且同时包含字母和数字'
    return
  }
  busyId.value = user.id
  error.value = ''
  notice.value = ''
  try {
    await api.put(`/api/admin/users/${user.id}/password`, { password: value.trim() })
    notice.value = `已重置「${name}」的密码，对方原有登录态已失效`
    await loadAuditLogs()
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    busyId.value = null
  }
}

async function changeOwnPassword() {
  error.value = ''
  notice.value = ''
  if (!currentPassword.value) {
    error.value = '请输入当前密码'
    return
  }
  if (!isStrongPassword(newPassword.value.trim())) {
    error.value = '新密码需为 8-64 位，且同时包含字母和数字'
    return
  }
  if (newPassword.value !== confirmPassword.value) {
    error.value = '两次输入的新密码不一致'
    return
  }
  passwordBusy.value = true
  try {
    await api.put('/api/auth/password', {
      currentPassword: currentPassword.value,
      newPassword: newPassword.value,
    })
    notice.value = '密码已修改，请重新登录'
    await logout()
    await router.push({ name: 'login' })
  } catch (e) {
    error.value = e instanceof Error ? e.message : String(e)
  } finally {
    passwordBusy.value = false
  }
}

function formatDate(value: string) {
  if (!value) {
    return '—'
  }
  return value.replace('T', ' ').slice(0, 16)
}

onMounted(() => {
  void loadUsers()
  void loadPending()
  void loadAuditLogs()
  void loadPosts()
})
</script>

<template>
  <PageHeader
    eyebrow="模块 10"
    title="后台管理"
    subtitle="审批新注册账号、管理账号与广场帖子、重置密码与启停账号。停用不会删除任何业务数据。"
  >
    <button class="btn ghost" type="button" :disabled="loading || pendingLoading" @click="refreshAll">
      {{ loading || pendingLoading ? '刷新中…' : '刷新' }}
    </button>
    <button class="btn ghost" type="button" @click="router.push('/')">返回工作台</button>
  </PageHeader>

  <p v-if="error" class="alert error">{{ error }}</p>
  <p v-if="notice" class="alert success">{{ notice }}</p>

  <section class="card admin-card">
    <header class="admin-card-head">
      <div>
        <h2>注册审批</h2>
        <p class="muted">
          新注册账号需通过审核才能登录。当前有 {{ pendingTotal }} 个待审核申请；可查看用户填写的申请说明，拒绝理由选填。
        </p>
      </div>
      <button class="btn ghost" type="button" :disabled="pendingLoading" @click="loadPending(1)">
        {{ pendingLoading ? '刷新中…' : '刷新申请' }}
      </button>
    </header>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>用户名</th>
            <th>昵称</th>
            <th>申请说明</th>
            <th>注册时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="user in pendingUsers" :key="user.id">
            <td><span class="admin-username">{{ user.username }}</span></td>
            <td>{{ user.displayName || '—' }}</td>
            <td class="admin-apply-note" :title="user.applyNote || undefined">
              {{ user.applyNote || '—' }}
            </td>
            <td class="admin-date">{{ formatDate(user.createdAt) }}</td>
            <td>
              <div class="admin-actions">
                <button
                  class="btn admin-btn"
                  type="button"
                  :disabled="pendingBusyId === user.id"
                  @click="approveUser(user)"
                >
                  {{ pendingBusyId === user.id ? '处理中…' : '通过' }}
                </button>
                <button
                  class="btn danger admin-btn"
                  type="button"
                  :disabled="pendingBusyId === user.id"
                  @click="rejectUser(user)"
                >
                  拒绝
                </button>
              </div>
            </td>
          </tr>
          <tr v-if="!pendingLoading && pendingUsers.length === 0">
            <td colspan="5" class="admin-empty">暂无待审核注册申请</td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-if="pendingHasMore" class="feed-more">
      <button class="btn ghost" type="button" :disabled="pendingLoadingMore" @click="loadMorePending">
        {{ pendingLoadingMore ? '加载中…' : '加载更多申请' }}
      </button>
    </div>
  </section>

  <section class="card admin-card">
    <header class="admin-card-head">
      <div>
        <h2>账号列表</h2>
        <p class="muted">共 {{ usersTotal }} 个账号。停用后无法登录，数据保留；不能停用自己或最后一个管理员。</p>
      </div>
    </header>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>用户名</th>
            <th>昵称</th>
            <th>角色</th>
            <th>状态</th>
            <th>审核</th>
            <th>注册时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="user in users" :key="user.id" :class="{ 'admin-row-self': user.id === currentId }">
            <td>
              <span class="admin-username">{{ user.username }}</span>
              <span v-if="user.id === currentId" class="admin-self-tag">当前账号</span>
            </td>
            <td>{{ user.displayName || '—' }}</td>
            <td>
              <span class="admin-badge" :class="{ 'admin-badge-admin': user.isAdmin }">
                {{ user.isAdmin ? '管理员' : '成员' }}
              </span>
            </td>
            <td>
              <span class="admin-status" :class="user.disabled ? 'is-disabled' : 'is-active'">
                {{ user.disabled ? '已停用' : '正常' }}
              </span>
            </td>
            <td>
              <span
                class="admin-status"
                :class="reviewClass(user.reviewStatus)"
                :title="user.reviewNote || undefined"
              >
                {{ reviewLabel(user.reviewStatus) }}
              </span>
            </td>
            <td class="admin-date">{{ formatDate(user.createdAt) }}</td>
            <td>
              <div class="admin-actions">
                <button class="btn ghost admin-btn" type="button" :disabled="busyId === user.id" @click="resetPassword(user)">
                  重置密码
                </button>
                <button
                  class="btn admin-btn"
                  :class="{ danger: !user.disabled }"
                  type="button"
                  :disabled="busyId === user.id || user.id === currentId"
                  :title="user.id === currentId ? '不能停用当前登录账号' : undefined"
                  @click="toggleDisabled(user)"
                >
                  {{ user.disabled ? '启用' : '停用' }}
                </button>
              </div>
            </td>
          </tr>
          <tr v-if="!loading && users.length === 0">
            <td colspan="7" class="admin-empty">暂无账号</td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-if="usersHasMore" class="feed-more">
      <button class="btn ghost" type="button" :disabled="usersLoadingMore" @click="loadMoreUsers">
        {{ usersLoadingMore ? '加载中…' : '加载更多账号' }}
      </button>
    </div>
  </section>

  <section class="card admin-card">
    <header class="admin-card-head">
      <div>
        <h2>广场帖子管理</h2>
        <p class="muted">共 {{ postsTotal }} 条帖子。下架后不再出现在学习广场，图片、评论和互动数据保留。</p>
      </div>
      <button class="btn ghost" type="button" :disabled="postsLoading" @click="loadPosts(1)">
        {{ postsLoading ? '刷新中…' : '刷新帖子' }}
      </button>
    </header>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>作者</th>
            <th>内容</th>
            <th>状态</th>
            <th>互动</th>
            <th>发布时间</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="post in posts" :key="post.id">
            <td>{{ post.authorName }}</td>
            <td class="admin-post-content">{{ post.content }}</td>
            <td>
              <span class="admin-status" :class="post.status === 'ACTIVE' ? 'is-active' : 'is-disabled'">
                {{ post.status === 'ACTIVE' ? '展示中' : '已下架' }}
              </span>
            </td>
            <td class="admin-date">{{ post.likeCount }} 赞 · {{ post.favoriteCount }} 藏 · {{ post.commentCount }} 评</td>
            <td class="admin-date">{{ formatDate(post.createdAt) }}</td>
            <td>
              <button
                v-if="post.status === 'ACTIVE'"
                class="btn danger admin-btn"
                type="button"
                :disabled="postBusyId === post.id"
                @click="takeDownPost(post)"
              >
                {{ postBusyId === post.id ? '下架中…' : '下架' }}
              </button>
              <span v-else class="muted">已下架</span>
            </td>
          </tr>
          <tr v-if="!postsLoading && posts.length === 0">
            <td colspan="6" class="admin-empty">暂无广场帖子</td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-if="postsHasMore" class="feed-more">
      <button class="btn ghost" type="button" :disabled="postsLoadingMore" @click="loadMorePosts">
        {{ postsLoadingMore ? '加载中…' : '加载更多帖子' }}
      </button>
    </div>
  </section>

  <section class="card admin-card">
    <header class="admin-card-head">
      <div>
        <h2>最近管理员操作</h2>
        <p class="muted">注册审批、重置密码、启用 / 停用账号都会在这里留下审计记录，最多展示最近 50 条。</p>
      </div>
    </header>

    <div class="admin-table-wrap">
      <table class="admin-table">
        <thead>
          <tr>
            <th>时间</th>
            <th>操作人</th>
            <th>动作</th>
            <th>对象</th>
            <th>说明</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="log in auditLogs" :key="log.id">
            <td class="admin-date">{{ formatDate(log.createdAt) }}</td>
            <td>{{ log.operatorUsername }}</td>
            <td>{{ actionLabel(log.action) }}</td>
            <td>{{ log.targetUsername }}</td>
            <td class="muted">{{ log.detail }}</td>
          </tr>
          <tr v-if="auditLogs.length === 0">
            <td colspan="5" class="admin-empty">暂无审计记录</td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>

  <section class="card admin-card">
    <header class="admin-card-head">
      <div>
        <h2>修改我的密码</h2>
        <p class="muted">需要先验证当前密码；修改成功后所有设备需要重新登录。</p>
      </div>
    </header>

    <form class="admin-password-form" @submit.prevent="changeOwnPassword">
      <label class="field">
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
      <button class="btn" type="submit" :disabled="passwordBusy">
        {{ passwordBusy ? '提交中…' : '修改密码' }}
      </button>
    </form>
  </section>
</template>
