<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted } from 'vue'
import { RouterLink, RouterView, useRoute, useRouter } from 'vue-router'
import UserAvatar from './components/UserAvatar.vue'
import { authState, handleUnauthorized, logout } from './api/auth'
import { UNAUTHORIZED_EVENT } from './api/session'

interface NavItem {
  name: string
  path: string
  index: string
  label: string
  hint: string
}

const navItems: NavItem[] = [
  { name: 'dashboard', path: '/', index: '01', label: '总览看板', hint: '今日重点与本周目标' },
  { name: 'study', path: '/study', index: '02', label: '学习计划', hint: '课程、考试、技能、阅读' },
  { name: 'personal', path: '/personal', index: '03', label: '个人计划', hint: '习惯、兴趣、创作、生活' },
  { name: 'tasks', path: '/tasks', index: '04', label: '任务清单', hint: '今日、本周、看板' },
  { name: 'resources', path: '/resources', index: '05', label: '资料库', hint: '链接、笔记、书单、灵感' },
  { name: 'reviews', path: '/reviews', index: '06', label: '复盘', hint: '日、周、月' },
  { name: 'metrics', path: '/metrics', index: '07', label: '指标', hint: '时长、完成率、坚持率' },
  { name: 'achievements', path: '/achievements', index: '08', label: '学习成果', hint: '按月归档与成果分享' },
  { name: 'plaza', path: '/plaza', index: '09', label: '学习广场', hint: '分享过程、互动与收藏' },
]

const route = useRoute()
const router = useRouter()

// 登录页与公开分享页不套工作台外壳
const blank = computed(() => route.meta.blank === true)
const displayName = computed(
  () => authState.user?.displayName || authState.user?.username || '学习',
)
const isActive = (name: string) => route.name === name

async function handleLogout() {
  await logout()
  await router.push({ name: 'login' })
}

// 接口返回 401 时退出登录并回到登录页，登录成功后回到原页面
function onUnauthorized() {
  handleUnauthorized()
  const current = router.currentRoute.value
  if (current.meta.public) {
    return
  }
  void router.push({ name: 'login', query: { redirect: current.fullPath } })
}

onMounted(() => {
  window.addEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
})

onBeforeUnmount(() => {
  window.removeEventListener(UNAUTHORIZED_EVENT, onUnauthorized)
})
</script>

<template>
  <RouterView v-if="blank" />

  <div v-else class="app-shell">
    <aside class="sidebar">
      <div class="brand">
        <span class="brand-mark">学</span>
        <div>
          <strong>个人学习工作台</strong>
          <p>学习 · 成长 · 复盘</p>
        </div>
      </div>

      <nav class="nav" aria-label="模块导航">
        <RouterLink
          v-for="item in navItems"
          :key="item.name"
          :to="item.path"
          class="nav-item"
          :class="{ active: isActive(item.name) }"
        >
          <span class="nav-index">{{ item.index }}</span>
          <span class="nav-text">
            <span class="nav-label">{{ item.label }}</span>
            <span class="nav-hint">{{ item.hint }}</span>
          </span>
        </RouterLink>

        <RouterLink
          v-if="authState.user?.isAdmin"
          to="/admin"
          class="nav-item nav-item-admin"
          :class="{ active: isActive('admin') }"
        >
          <span class="nav-index">10</span>
          <span class="nav-text">
            <span class="nav-label">后台管理</span>
            <span class="nav-hint">账号、广场内容与状态</span>
          </span>
        </RouterLink>
      </nav>

      <footer class="sidebar-foot">
        <div class="sidebar-user">
          <RouterLink
            to="/profile"
            class="sidebar-profile"
            :class="{ active: isActive('profile') }"
          >
            <UserAvatar :name="displayName" :size="36" />
            <span class="sidebar-profile-text">
              <strong>{{ displayName }}</strong>
              <small>个人资料</small>
            </span>
          </RouterLink>
          <button class="link-btn" type="button" @click="handleLogout">退出登录</button>
        </div>
        <p>只服务个人学习与成长</p>
        <p>不处理职场任务与公司项目</p>
      </footer>
    </aside>

    <main class="main" aria-label="内容区域">
      <RouterView />
    </main>
  </div>
</template>
