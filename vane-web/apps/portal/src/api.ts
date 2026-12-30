import {
  http,
  tokenStore,
  type PageResult,
  type PublicArticleView,
  type PublicProductDetail,
  type PublicProductView,
  type TokenResponse
} from '@vane/shared'

/**
 * 门户公开接口的视图模型与请求函数。
 * 共享包已提供产品类型；导航、轮播、站点、内容页的公开 DTO 目前只在门户消费，
 * 因此在这里声明（不是后端契约的重复定义，而是门户侧的读取视图）。
 */

/** 公开导航节点（ADR-025 起同时可能带本地化 `label`，`labelKey` 保留兼容）。 */
export interface PublicNavNode {
  id: string
  labelKey?: string | null
  label?: string | null
  target: string | null
  openInNewTab: boolean
  children?: PublicNavNode[]
}

/** 公开轮播（ADR-025 起同时可能带本地化 `title`）。 */
export interface PublicBanner {
  id: string
  position?: string
  imageFileId: string
  titleKey?: string | null
  title?: string | null
  linkUrl: string | null
  sortNo?: number
}

/** 公开内容页（公司介绍等）。 */
export interface PublicPageContent {
  id: string
  slug: string
  title: string | null
  summary: string | null
  body: string | null
  coverFileId: string | null
  publishedAt: string | null
}

/** 公开站点信息；联系方式由系统参数下发，未配置时为空串，页面降级展示。 */
export interface PublicSiteInfo {
  siteName: string
  description: string
  baseUrl: string
  ogImage: string
  locales: string[]
  defaultLocale: string
  contactEmail?: string | null
  contactPhone?: string | null
  contactAddress?: string | null
  contactHours?: string | null
  sameAs?: string[] | null
}

/** 列表接口单页上限（03 §5）。 */
export const PAGE_SIZE_MAX = 100

export async function fetchSite(): Promise<PublicSiteInfo> {
  const { data } = await http.get<PublicSiteInfo>('/public/site')
  return data
}

export async function fetchNavs(position: 'HEADER' | 'FOOTER'): Promise<PublicNavNode[]> {
  const { data } = await http.get<PublicNavNode[]>('/public/navs', { params: { position } })
  return data
}

export async function fetchBanners(position: string): Promise<PublicBanner[]> {
  const { data } = await http.get<PublicBanner[]>('/public/banners', { params: { position } })
  return data
}

export async function fetchPage(slug: string): Promise<PublicPageContent> {
  const { data } = await http.get<PublicPageContent>(`/public/pages/${slug}`)
  return data
}

export async function fetchArticles(size: number): Promise<PublicArticleView[]> {
  const { data } = await http.get<PageResult<PublicArticleView>>('/public/articles', {
    params: { 'page[number]': 0, 'page[size]': size }
  })
  return data.items
}

export interface ProductQuery {
  page?: number
  size?: number
  group?: string | null
}

export async function fetchProducts(query: ProductQuery = {}): Promise<PageResult<PublicProductView>> {
  const params: Record<string, unknown> = {
    'page[number]': Math.max(0, (query.page ?? 1) - 1),
    'page[size]': query.size ?? 9
  }
  if (query.group) {
    params.group = query.group
  }
  const { data } = await http.get<PageResult<PublicProductView>>('/public/products', { params })
  return data
}

export async function fetchProduct(slug: string): Promise<PublicProductDetail> {
  const { data } = await http.get<PublicProductDetail>(`/public/products/${slug}`)
  return data
}

/** 公开公告（首页展示用）。 */
export interface PublicNotice {
  id: string
  level: string
  pinned: boolean
  title: string
  body: string | null
  publishAt: string | null
}

export async function fetchNotices(size = 20): Promise<PublicNotice[]> {
  const { data } = await http.get<PageResult<PublicNotice>>('/public/notices', {
    params: { 'page[number]': 0, 'page[size]': size }
  })
  return data.items
}

/** 公开文件地址（图片与视频统一走这个前缀，要求文件 visibility=PUBLIC）。 */
export function fileUrl(fileId: string): string {
  return `/api/v1/public/files/${fileId}`
}

// ---------- 门户公开账号（ADR-031） ----------

export interface SessionUser {
  id: string
  username: string
  mustChangePassword: boolean
  roles: string[]
  locale: string | null
  timezone?: string | null
}

export interface RegisterPayload {
  username: string
  password: string
  /** 手机号与验证码为选填；填了手机号就必须带验证码（后端校验）。 */
  phone?: string
  code?: string
  email?: string
  locale?: string
}

export interface ResetPayload {
  username: string
  phone: string
  code: string
  newPassword: string
}

/** 发送短信验证码；scene 为 REGISTER 或 RESET_PASSWORD（03 §14）。 */
export async function sendSmsCode(scene: 'REGISTER' | 'RESET_PASSWORD', phone: string, locale: string): Promise<void> {
  await http.post('/auth/sms-code/send', { scene, phone, locale })
}

export async function register(payload: RegisterPayload): Promise<void> {
  await http.post('/auth/register', payload)
}

export async function resetPassword(payload: ResetPayload): Promise<void> {
  await http.post('/auth/password/reset', payload)
}

export interface LoginOutcome {
  user?: SessionUser
  mfaRequired?: boolean
  mfaToken?: string
}

export async function login(username: string, password: string, rememberMe = true): Promise<LoginOutcome> {
  const { data } = await http.post<TokenResponse>('/auth/login', { username, password, rememberMe })
  if (data.mfaToken && !data.accessToken) {
    return { mfaRequired: true, mfaToken: data.mfaToken }
  }
  if (!data.accessToken) {
    throw new Error('Missing accessToken')
  }
  tokenStore.set(data.accessToken)
  const { data: me } = await http.get<SessionUser>('/auth/me')
  return { user: me }
}

export async function verifyMfa(mfaToken: string, code: string): Promise<SessionUser> {
  const { data } = await http.post<TokenResponse>('/auth/mfa/verify', { mfaToken, code })
  if (!data.accessToken) {
    throw new Error('Missing accessToken')
  }
  tokenStore.set(data.accessToken)
  const { data: me } = await http.get<SessionUser>('/auth/me')
  return me
}

export async function logout(): Promise<void> {
  try {
    await http.post('/auth/logout', null)
  } finally {
    tokenStore.set(null)
  }
}

// ---------- 个人中心（ADR-031 评审结论 4、PTL-05/06） ----------

/** 一次登录对应一个会话族；refresh 轮换不会改变 familyId。 */
export interface AccountSession {
  familyId: string
  clientType: string
  deviceId: string | null
  userAgent: string | null
  ip: string | null
  issuedAt: string
  expiresAt: string
  current: boolean
}

export interface AccountPreferences {
  locale: string
  timezone: string
}

/** 重新读取当前用户资料（偏好保存后刷新页头与资料卡）。 */
export async function fetchMe(): Promise<SessionUser> {
  const { data } = await http.get<SessionUser>('/auth/me')
  return data
}

export async function fetchSessions(): Promise<AccountSession[]> {
  const { data } = await http.get<AccountSession[]>('/auth/sessions')
  return data
}

export async function revokeSession(familyId: string): Promise<void> {
  await http.delete(`/auth/sessions/${familyId}`)
}

export async function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  await http.post('/auth/password', { currentPassword, newPassword })
}

export async function savePreferences(preferences: AccountPreferences): Promise<void> {
  await http.patch('/auth/me/preferences', preferences)
}

export async function fetchMfaStatus(): Promise<boolean> {
  const { data } = await http.get<{ enabled: boolean }>('/auth/mfa/status')
  return data.enabled
}

/** 注销后服务端已撤销全部会话，调用方随后清理本地登录态。 */
export async function closeAccount(password: string): Promise<void> {
  await http.post('/auth/account/close', { password })
}

/** 刷新页面后靠 refresh Cookie 静默恢复会话；失败视为游客，不报错。 */
export async function restoreSession(): Promise<SessionUser | null> {
  if (tokenStore.get()) {
    try {
      const { data } = await http.get<SessionUser>('/auth/me')
      return data
    } catch {
      tokenStore.set(null)
    }
  }
  try {
    const { data } = await http.post<TokenResponse>('/auth/refresh', null)
    if (!data.accessToken) {
      tokenStore.set(null)
      return null
    }
    tokenStore.set(data.accessToken)
    const { data: me } = await http.get<SessionUser>('/auth/me')
    return me
  } catch {
    tokenStore.set(null)
    return null
  }
}
