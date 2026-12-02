import { createRouter, createWebHistory } from 'vue-router'
import AchievementsView from './views/AchievementsView.vue'
import AdminView from './views/AdminView.vue'
import DashboardView from './views/DashboardView.vue'
import LoginView from './views/LoginView.vue'
import MetricsView from './views/MetricsView.vue'
import PlanView from './views/PlanView.vue'
import PlazaView from './views/PlazaView.vue'
import ProfileView from './views/ProfileView.vue'
import ResourceView from './views/ResourceView.vue'
import ReviewView from './views/ReviewView.vue'
import ShareView from './views/ShareView.vue'
import TaskView from './views/TaskView.vue'
import { authState, bootstrap } from './api/auth'

declare module 'vue-router' {
  interface RouteMeta {
    /** 无需登录即可访问 */
    public?: boolean
    /** 不套工作台外壳（登录页、公开分享页） */
    blank?: boolean
    /** 仅管理员可访问 */
    requiresAdmin?: boolean
  }
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: LoginView,
      meta: { public: true, blank: true },
    },
    {
      path: '/share/:token',
      name: 'share',
      component: ShareView,
      props: true,
      meta: { public: true, blank: true },
    },
    { path: '/', name: 'dashboard', component: DashboardView },
    { path: '/dashboard', redirect: { name: 'dashboard' } },
    { path: '/study', name: 'study', component: PlanView, props: { kind: 'STUDY' } },
    { path: '/personal', name: 'personal', component: PlanView, props: { kind: 'PERSONAL' } },
    { path: '/tasks', name: 'tasks', component: TaskView },
    { path: '/resources', name: 'resources', component: ResourceView },
    { path: '/reviews', name: 'reviews', component: ReviewView },
    { path: '/metrics', name: 'metrics', component: MetricsView },
    { path: '/achievements', name: 'achievements', component: AchievementsView },
    { path: '/plaza', name: 'plaza', component: PlazaView },
    { path: '/profile', name: 'profile', component: ProfileView },
    {
      path: '/admin',
      name: 'admin',
      component: AdminView,
      meta: { requiresAdmin: true },
    },
    { path: '/:pathMatch(.*)*', redirect: { name: 'dashboard' } },
  ],
})

function safeRedirect(value: unknown): string {
  if (typeof value === 'string' && value.startsWith('/') && !value.startsWith('/login')) {
    return value
  }
  return '/'
}

// 统一登录与管理员校验：未登录跳登录页并记录来源，非管理员访问 /admin 回工作台
router.beforeEach(async (to) => {
  if (to.meta.public) {
    if (to.name === 'login') {
      await bootstrap()
      if (authState.user) {
        return safeRedirect(to.query.redirect)
      }
    }
    return true
  }

  await bootstrap()
  if (!authState.user) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if (to.meta.requiresAdmin && !authState.user.isAdmin) {
    return { name: 'dashboard' }
  }
  return true
})

export default router
