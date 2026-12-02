import { clearStoredToken, getStoredToken, notifyUnauthorized } from './session'

interface ApiResult<T> {
  code: number
  message: string
  data: T
}

async function request<T>(url: string, options: RequestInit = {}): Promise<T> {
  const token = getStoredToken()
  const isFormData = options.body instanceof FormData
  let response: Response
  try {
    response = await fetch(url, {
      ...options,
      headers: {
        Accept: 'application/json',
        ...(options.body && !isFormData ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...options.headers,
      },
    })
  } catch {
    throw new Error('无法连接后端服务，请确认后端已启动（默认 http://localhost:8080）')
  }

  let body: ApiResult<T> | null = null
  try {
    body = (await response.json()) as ApiResult<T>
  } catch {
    body = null
  }

  // 登录态失效：清掉本地 Token 并通知应用回到登录页
  if (response.status === 401) {
    clearStoredToken()
    notifyUnauthorized()
    throw new Error(body?.message || '登录已过期，请重新登录')
  }
  if (!response.ok) {
    throw new Error(body?.message || `请求失败（HTTP ${response.status}）`)
  }
  if (!body) {
    throw new Error('返回数据格式异常，请稍后重试')
  }
  if (body.code !== 0) {
    throw new Error(body.message || '请求失败')
  }
  return body.data
}

async function requestBlob(url: string): Promise<Blob> {
  const token = getStoredToken()
  let response: Response
  try {
    response = await fetch(url, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    })
  } catch {
    throw new Error('图片加载失败')
  }
  if (response.status === 401) {
    clearStoredToken()
    notifyUnauthorized()
    throw new Error('登录已过期，请重新登录')
  }
  if (!response.ok) {
    throw new Error('图片加载失败')
  }
  return response.blob()
}

export const api = {
  get: <T>(url: string) => request<T>(url),
  post: <T>(url: string, data: unknown) =>
    request<T>(url, { method: 'POST', body: JSON.stringify(data) }),
  postForm: <T>(url: string, form: FormData) =>
    request<T>(url, { method: 'POST', body: form }),
  put: <T>(url: string, data: unknown) =>
    request<T>(url, { method: 'PUT', body: JSON.stringify(data) }),
  del: <T = null>(url: string) => request<T>(url, { method: 'DELETE' }),
  blob: (url: string) => requestBlob(url),
}
