import axios, { AxiosError, type AxiosRequestConfig } from 'axios'
import type { ProblemDetails, TokenResponse } from './types'

const API_BASE = '/api/v1'

/** access 令牌只存内存（D-07）：刷新页面靠 refresh Cookie 恢复。 */
let accessToken: string | null = null

export const tokenStore = {
  get: (): string | null => accessToken,
  set: (token: string | null): void => {
    accessToken = token
  }
}

let currentLocale = 'zh-CN'
export function setLocale(locale: string): void {
  currentLocale = locale
}

export const http = axios.create({
  baseURL: API_BASE,
  withCredentials: true,
  timeout: 20_000
})

http.interceptors.request.use((config) => {
  if (accessToken) {
    config.headers.Authorization = `Bearer ${accessToken}`
  }
  config.headers['Accept-Language'] = currentLocale
  if (!config.headers['X-Request-Id']) {
    config.headers['X-Request-Id'] = crypto.randomUUID().replace(/-/g, '')
  }
  return config
})

/** 401 单飞刷新：同一时刻只发起一次 refresh，其余请求排队等待。 */
let refreshing: Promise<void> | null = null
let redirecting = false

async function refreshSession(): Promise<void> {
  const { data } = await axios.post<TokenResponse>(`${API_BASE}/auth/refresh`, null, {
    withCredentials: true,
    timeout: 15_000,
    headers: {
      'Accept-Language': currentLocale,
      'X-Request-Id': crypto.randomUUID().replace(/-/g, '')
    }
  })
  if (!data.accessToken) {
    throw new Error('Refresh response missing accessToken')
  }
  accessToken = data.accessToken
}

/** 校验跳转目标为安全的站内相对路径，防止开放重定向。 */
export function safeRedirectPath(raw: string | null | undefined, fallback = '/'): string {
  if (!raw || typeof raw !== 'string') return fallback
  const trimmed = raw.trim()
  if (!trimmed.startsWith('/') || trimmed.startsWith('//') || trimmed.includes('\\')) {
    return fallback
  }
  return trimmed
}

http.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<ProblemDetails>) => {
    const config = error.config as (AxiosRequestConfig & { __retried?: boolean }) | undefined
    const status = error.response?.status
    const url = config?.url ?? ''
    const isAuthCall =
      url.includes('/auth/login') ||
      url.includes('/auth/refresh') ||
      url.includes('/auth/logout') ||
      url.includes('/auth/mfa/')

    if (status === 401 && config && !config.__retried && !isAuthCall) {
      config.__retried = true
      try {
        refreshing = refreshing ?? refreshSession().finally(() => {
          refreshing = null
        })
        await refreshing
        return http.request(config)
      } catch {
        accessToken = null
        if (typeof window !== 'undefined' && !redirecting) {
          const pathname = window.location.pathname
          const isAdmin = pathname.startsWith('/admin')
          const firstSegment = pathname.split('/')[1] ?? ''
          // 门户 URL 形如 /{locale}/…；过期时跳回同语言的登录页，避免被路由兜底重定向
          const portalLocale = /^[a-z]{2}(-[A-Za-z]{2})?$/.test(firstSegment) ? firstSegment : null
          const loginPath = isAdmin
            ? '/admin/login'
            : portalLocale ? `/${portalLocale}/login` : '/login'
          // 已经在登录页时不再重复跳转，避免 redirect 嵌套循环
          if (pathname !== loginPath) {
            redirecting = true
            // 后台 Router 使用 createWebHistory('/admin/')，redirect 需剥离 /admin 前缀
            const targetPath = isAdmin ? (pathname.slice('/admin'.length) || '/') : pathname
            const redirect = encodeURIComponent(targetPath + window.location.search)
            window.location.href = `${loginPath}?reason=expired&redirect=${redirect}`
          }
        }
      }
    }
    return Promise.reject(error)
  }
)

/** 从任意错误中取出 Problem Details，过滤非 JSON/Blob 错误体。 */
export function problemOf(error: unknown): ProblemDetails | null {
  if (!axios.isAxiosError(error)) {
    return null
  }
  const data = error.response?.data as unknown
  if (!data || typeof data !== 'object' || (typeof Blob !== 'undefined' && data instanceof Blob)) {
    return null
  }
  const candidate = data as Partial<ProblemDetails>
  if (typeof candidate.status !== 'number' && typeof candidate.title !== 'string' && typeof candidate.detail !== 'string') {
    return null
  }
  return candidate as ProblemDetails
}

export function newIdempotencyKey(): string {
  return crypto.randomUUID()
}

export async function downloadFile(path: string, filename: string, params?: Record<string, unknown>): Promise<void> {
  const response = await http.get<Blob>(path, { params, responseType: 'blob' })
  const url = URL.createObjectURL(response.data)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = filename
  anchor.click()
  // 延迟释放对象 URL，避免部分浏览器在点击触发下载前提前失效
  setTimeout(() => URL.revokeObjectURL(url), 1000)
}
