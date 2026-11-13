import { ref } from 'vue'
import { fetchMe, login, logout, restoreSession, type SessionUser } from './api'

/** 门户会话：access 只存内存，刷新页面靠 refresh Cookie 恢复（D-07）。 */
const current = ref<SessionUser | null>(null)
let bootstrapped = false

async function bootstrap(): Promise<void> {
  if (bootstrapped) {
    return
  }
  bootstrapped = true
  current.value = await restoreSession()
}

async function signIn(username: string, password: string, rememberMe = true): Promise<void> {
  current.value = await login(username, password, rememberMe)
}

async function signOut(): Promise<void> {
  await logout()
  current.value = null
}

/** 偏好保存后刷新页头与资料卡，避免显示旧语言 / 时区。 */
async function refreshMe(): Promise<void> {
  if (current.value) {
    current.value = await fetchMe()
  }
}

export const portalSession = { current, bootstrap, signIn, signOut, refreshMe }
