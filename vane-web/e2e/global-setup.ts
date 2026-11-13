import { request, type APIRequestContext } from '@playwright/test'
import {
  apiUrl,
  finalPassword,
  initialPassword,
  username,
  writeRuntime
} from './config'

async function waitForBackend(): Promise<void> {
  const deadline = Date.now() + 120_000
  let last = '未发起请求'
  while (Date.now() < deadline) {
    try {
      const response = await fetch(`${apiUrl}/actuator/health`)
      if (response.ok) {
        return
      }
      last = `HTTP ${response.status}`
    } catch (error) {
      last = String(error)
    }
    await new Promise((resolve) => setTimeout(resolve, 1000))
  }
  throw new Error(`后端未在 120 秒内就绪（${apiUrl}）：${last}`)
}

async function login(ctx: APIRequestContext, password: string): Promise<string | null> {
  const response = await ctx.post('/api/v1/auth/login', {
    data: { username, password, rememberMe: true }
  })
  if (!response.ok()) {
    return null
  }
  const body = (await response.json()) as { accessToken?: string }
  return body.accessToken ?? null
}

/**
 * 让 E2E 账号处于「可直接登录」状态，且可重复执行：
 * 1. 等后端健康（jar 启动 + Flyway 迁移需要时间）；
 * 2. 用引导密码登录；若已改过密则用目标密码登录；
 * 3. 若 /auth/me 报 mustChangePassword，走接口改密（浏览器守卫会拦截业务页）；
 * 4. 把实际可用密码写入运行时文件，供各 worker 读取。
 */
export default async function globalSetup(): Promise<void> {
  await waitForBackend()
  const ctx = await request.newContext({ baseURL: apiUrl })
  try {
    let password = initialPassword
    let token = await login(ctx, password)
    if (!token) {
      password = finalPassword
      token = await login(ctx, password)
    }
    if (!token) {
      throw new Error(
        `E2E 账号 ${username} 用引导密码和目标密码均无法登录；` +
          '请使用全新数据库，或设置 E2E_ADMIN_INITIAL_PASSWORD / E2E_ADMIN_PASSWORD'
      )
    }

    const headers = { Authorization: `Bearer ${token}` }
    const me = await ctx.get('/api/v1/auth/me', { headers })
    if (!me.ok()) {
      throw new Error(`读取 /auth/me 失败：HTTP ${me.status()} ${await me.text()}`)
    }
    const profile = (await me.json()) as { mustChangePassword?: boolean }
    if (profile.mustChangePassword) {
      if (password === finalPassword) {
        throw new Error('账号仍需强制改密，但当前密码已是目标密码；请用全新数据库重跑')
      }
      const changed = await ctx.post('/api/v1/auth/password', {
        headers,
        data: { currentPassword: password, newPassword: finalPassword }
      })
      if (!changed.ok()) {
        throw new Error(`首登改密失败：HTTP ${changed.status()} ${await changed.text()}`)
      }
      password = finalPassword
    }
    writeRuntime({ username, password })
  } finally {
    await ctx.dispose()
  }
}
