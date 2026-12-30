import { ref } from 'vue'
import { fetchMe, login, logout, restoreSession, verifyMfa, type SessionUser } from './api'

/** 门户会话：access 只存内存，刷新页面靠 refresh Cookie 恢复（D-07）。 */
const current = ref<SessionUser | null>(null)
let bootstrapPromise: Promise<void> | null = null

/** 并发调用共享同一个在途 Promise，避免刷新 /account 时竞态误判未登录。 */
function bootstrap(): Promise<void> {
  if (!bootstrapPromise) {
    bootstrapPromise = restoreSession()
      .then((user) => {
        current.value = user
      })
      .catch(() => {
        current.value = null
      })
  }
  return bootstrapPromise
}

async function signIn(
  username: string,
  password: string,
  rememberMe = true
): Promise<{ mfaRequired: boolean; mfaToken?: string }> {
  const res = await login(username, password, rememberMe)
  if (res.mfaRequired && res.mfaToken) {
    return { mfaRequired: true, mfaToken: res.mfaToken }
  }
  current.value = res.user ?? null
  return { mfaRequired: false }
}

async function confirmMfa(mfaToken: string, code: string): Promise<void> {
  current.value = await verifyMfa(mfaToken, code)
}

async function signOut(): Promise<void> {
  await logout()
  current.value = null
  bootstrapPromise = null
}

/** 偏好保存后刷新页头与资料卡，避免显示旧语言 / 时区。 */
async function refreshMe(): Promise<void> {
  if (current.value) {
    current.value = await fetchMe()
  }
}

export const portalSession = { current, bootstrap, signIn, confirmMfa, signOut, refreshMe }
