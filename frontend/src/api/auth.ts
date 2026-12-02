import { reactive } from 'vue'
import { api } from './client'
import {
  TOKEN_KEY,
  clearStoredToken,
  getStoredToken,
  notifyUnauthorized,
  storeToken,
} from './session'

export interface AuthUser {
  id: number
  username: string
  displayName: string
  isAdmin: boolean
}

export interface AuthResponse {
  token: string
  user: AuthUser
}

export const authState = reactive<{
  user: AuthUser | null
  ready: boolean
}>({
  user: null,
  ready: false,
})

export async function login(username: string, password: string) {
  const result = await api.post<AuthResponse>('/api/auth/login', { username, password })
  storeToken(result.token)
  authState.user = result.user
  authState.ready = true
}

export async function register(
  username: string,
  password: string,
  displayName: string,
  applyNote: string,
) {
  // 注册后账号处于待审核状态，不会直接签发 Token，也不进入登录态
  return api.post<AuthUser>('/api/auth/register', {
    username,
    password,
    displayName,
    applyNote,
  })
}

let bootstrapPromise: Promise<void> | null = null

export function bootstrap(): Promise<void> {
  if (authState.ready) {
    return Promise.resolve()
  }
  if (!bootstrapPromise) {
    bootstrapPromise = doBootstrap()
  }
  return bootstrapPromise
}

async function doBootstrap() {
  if (!getStoredToken()) {
    authState.ready = true
    return
  }
  try {
    authState.user = await api.get<AuthUser>('/api/auth/me')
  } catch {
    clearStoredToken()
    authState.user = null
  } finally {
    authState.ready = true
  }
}

export async function logout() {
  try {
    await api.post('/api/auth/logout', {})
  } catch {
    // 即使请求失败也要清掉本地登录态
  } finally {
    clearStoredToken()
    authState.user = null
  }
}

export function handleUnauthorized() {
  clearStoredToken()
  authState.user = null
}

/**
 * 同一浏览器的多个标签页共用 localStorage 中的 Token。
 * 其他标签页退出或切换账号会改写 Token；本页必须同步当前用户，
 * 否则会出现「界面仍显示 A，但后续请求实际以 B 的身份发出」。
 */
async function syncSessionFromStorage() {
  if (!getStoredToken()) {
    authState.user = null
    notifyUnauthorized()
    return
  }
  try {
    authState.user = await api.get<AuthUser>('/api/auth/me')
    authState.ready = true
  } catch {
    clearStoredToken()
    authState.user = null
    notifyUnauthorized()
  }
}

if (typeof window !== 'undefined') {
  window.addEventListener('storage', (event) => {
    if (event.key === TOKEN_KEY) {
      void syncSessionFromStorage()
    }
  })
}
