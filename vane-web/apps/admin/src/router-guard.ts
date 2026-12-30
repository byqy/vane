import type { RouteLocationNormalized, RouteLocationRaw } from 'vue-router'

export interface GuardDeps {
  /** access 令牌（只存内存，刷新页面靠 refresh Cookie 恢复）。 */
  tokenStore: {
    get: () => string | null
    set: (token: string | null) => void
  }
  /** 用 refresh Cookie 换新 access；失败表示会话不存在。 */
  refresh: () => Promise<string>
  /** 当前用户信息（含 mustChangePassword、permissions、menus）。 */
  getMe: () => {
    mustChangePassword?: boolean
    permissions?: string[]
    menus?: Array<{ path: string | null }>
  } | null
  loadMe: () => Promise<unknown>
}

function firstAuthorizedPath(me: ReturnType<GuardDeps['getMe']>): string | null {
  const menu = me?.menus?.find((m) => m.path && m.path.startsWith('/'))
  return menu?.path ?? null
}

/**
 * 路由守卫：
 * 1. 公开页直接放行；
 * 2. 首次导航尝试用 refresh Cookie 恢复会话；
 * 3. 无令牌 → 登录页（带 redirect）；
 * 4. 首登/重置后强制改密：其他页面一律跳改密页；
 * 5. 访问根路径 `/` 时自动跳转到首个有权限菜单；
 * 6. 校验路由 `meta.permission`，无权跳转 403 页。
 */
export function createAuthGuard(deps: GuardDeps) {
  let bootstrapped = false

  return async (to: RouteLocationNormalized): Promise<boolean | RouteLocationRaw> => {
    if (to.meta.public) {
      if (to.name === 'login' && deps.tokenStore.get()) {
        return firstAuthorizedPath(deps.getMe()) ?? { name: 'users' }
      }
      return true
    }

    if (!bootstrapped) {
      bootstrapped = true
      if (!deps.tokenStore.get()) {
        try {
          deps.tokenStore.set(await deps.refresh())
        } catch {
          return { name: 'login', query: { redirect: to.fullPath } }
        }
      }
    }

    if (!deps.tokenStore.get()) {
      return { name: 'login', query: { redirect: to.fullPath } }
    }

    if (!deps.getMe()) {
      try {
        await deps.loadMe()
      } catch {
        deps.tokenStore.set(null)
        return { name: 'login', query: { redirect: to.fullPath } }
      }
    }

    const me = deps.getMe()
    const mustChange = me?.mustChangePassword === true
    if (mustChange && to.name !== 'changePassword') {
      return { name: 'changePassword' }
    }
    if (!mustChange && to.name === 'changePassword') {
      return firstAuthorizedPath(me) ?? { name: 'users' }
    }
    if (to.path === '/' && !to.name) {
      const target = firstAuthorizedPath(me)
      if (target) {
        return target
      }
    }
    const required = to.meta.permission as string | undefined
    if (required && Array.isArray(me?.permissions) && !me.permissions.includes(required)) {
      return { name: 'forbidden' }
    }
    return true
  }
}
