<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { localeLabels, locales, problemOf, type Locale } from '@vane/shared'
import {
  changePassword,
  closeAccount,
  fetchMfaStatus,
  fetchSessions,
  revokeSession,
  savePreferences,
  type AccountSession
} from '../api'
import { setLocale } from '../i18n'
import { portalSession } from '../session'

const { t, locale } = useI18n()
const router = useRouter()

const loading = ref(true)
const error = ref<string | null>(null)
const notice = ref<string | null>(null)
const sessions = ref<AccountSession[]>([])
const mfaEnabled = ref(false)

const passwordForm = reactive({ currentPassword: '', newPassword: '', confirm: '' })
const prefs = reactive({ locale: locale.value, timezone: 'Asia/Shanghai' })
const closeForm = reactive({ confirmName: '', password: '' })

const TIMEZONES = [
  'Asia/Shanghai', 'Asia/Tokyo', 'Asia/Seoul', 'Asia/Singapore', 'Asia/Dubai',
  'Europe/London', 'Europe/Paris', 'Europe/Berlin', 'America/New_York',
  'America/Los_Angeles', 'Australia/Sydney', 'UTC'
]

const username = computed(() => portalSession.current.value?.username ?? '')
const canClose = computed(() => closeForm.confirmName === username.value && closeForm.password.length > 0)

function toMessage(e: unknown): string {
  const problem = problemOf(e)
  return problem ? (problem.detail ?? problem.title) : t('portal.common.error')
}

function localTime(value: string): string {
  try {
    return new Date(value).toLocaleString(locale.value)
  } catch {
    return value
  }
}

function initialTimezone(): string {
  const saved = portalSession.current.value?.timezone
  if (saved && TIMEZONES.includes(saved)) {
    return saved
  }
  try {
    const guessed = Intl.DateTimeFormat().resolvedOptions().timeZone
    return TIMEZONES.includes(guessed) ? guessed : 'Asia/Shanghai'
  } catch {
    return 'Asia/Shanghai'
  }
}

onMounted(async () => {
  // 页头会触发 bootstrap；这里再等一次，保证直接打开 /account 也能恢复会话
  await portalSession.bootstrap()
  if (!portalSession.current.value) {
    await router.replace(`/${locale.value}/login?redirect=${encodeURIComponent(`/${locale.value}/account`)}`)
    return
  }
  prefs.locale = locale.value
  prefs.timezone = initialTimezone()
  try {
    sessions.value = await fetchSessions()
    mfaEnabled.value = await fetchMfaStatus()
  } catch (e) {
    error.value = toMessage(e)
  } finally {
    loading.value = false
  }
})

async function run(action: () => Promise<void>, done: () => void): Promise<void> {
  error.value = null
  notice.value = null
  try {
    await action()
    done()
  } catch (e) {
    error.value = toMessage(e)
  }
}

async function submitPassword(): Promise<void> {
  if (passwordForm.newPassword !== passwordForm.confirm) {
    error.value = t('portal.account.passwordMismatch')
    return
  }
  await run(
    () => changePassword(passwordForm.currentPassword, passwordForm.newPassword),
    () => {
      passwordForm.currentPassword = ''
      passwordForm.newPassword = ''
      passwordForm.confirm = ''
      notice.value = t('portal.account.saved')
    }
  )
}

async function submitPreferences(): Promise<void> {
  const next = prefs.locale
  await run(
    async () => {
      await savePreferences({ locale: next, timezone: prefs.timezone })
      await portalSession.refreshMe()
    },
    () => {
      notice.value = t('portal.account.saved')
    }
  )
  // URL 是语言的唯一来源（ADR-017）：切换语言后同步地址，刷新不会退回旧语言
  if (next !== locale.value) {
    setLocale(next as Locale)
    await router.replace(`/${next}/account`)
  }
}

async function revoke(session: AccountSession): Promise<void> {
  await run(
    async () => {
      await revokeSession(session.familyId)
      if (session.current) {
        try {
          await portalSession.signOut()
        } catch {
          // 令牌已被撤销，本地登录态仍需清理
          portalSession.current.value = null
        }
        await router.replace(`/${locale.value}/login`)
      } else {
        sessions.value = sessions.value.filter((item) => item.familyId !== session.familyId)
      }
    },
    () => {
      notice.value = t('portal.account.saved')
    }
  )
}

async function submitClose(): Promise<void> {
  if (!canClose.value) {
    return
  }
  error.value = null
  try {
    await closeAccount(closeForm.password)
    try {
      await portalSession.signOut()
    } catch {
      portalSession.current.value = null
    }
    await router.replace(`/${locale.value}/login`)
  } catch (e) {
    error.value = toMessage(e)
  }
}
</script>

<template>
  <div class="container account-page">
    <h1 class="page-title">{{ t('portal.account.title') }}</h1>
    <p v-if="error" class="auth-message auth-message--error">{{ error }}</p>
    <p v-if="notice" class="auth-message auth-message--success">{{ notice }}</p>
    <p v-if="loading" class="account-loading">···</p>

    <div v-else class="account-grid">
      <section class="account-panel">
        <h2>{{ t('portal.account.profile') }}</h2>
        <dl class="account-facts">
          <div><dt>{{ t('login.username') }}</dt><dd>{{ username }}</dd></div>
          <div><dt>{{ t('portal.account.role') }}</dt><dd>{{ portalSession.current.value?.roles?.join(', ') || '—' }}</dd></div>
          <div>
            <dt>MFA</dt>
            <dd>{{ mfaEnabled ? t('portal.account.mfaOn') : t('portal.account.mfaOff') }}</dd>
          </div>
        </dl>
      </section>

      <section class="account-panel">
        <h2>{{ t('portal.account.security') }}</h2>
        <form @submit.prevent="submitPassword">
          <div class="auth-field">
            <label for="account-current">{{ t('portal.account.currentPassword') }}</label>
            <input
              id="account-current"
              v-model="passwordForm.currentPassword"
              class="auth-input"
              type="password"
              autocomplete="current-password"
              required
            />
          </div>
          <div class="auth-field">
            <label for="account-new">{{ t('portal.auth.newPassword') }}</label>
            <input
              id="account-new"
              v-model="passwordForm.newPassword"
              class="auth-input"
              type="password"
              autocomplete="new-password"
              required
            />
          </div>
          <div class="auth-field">
            <label for="account-confirm">{{ t('portal.account.confirmPassword') }}</label>
            <input
              id="account-confirm"
              v-model="passwordForm.confirm"
              class="auth-input"
              type="password"
              autocomplete="new-password"
              required
            />
          </div>
          <button class="auth-button" type="submit">{{ t('portal.account.changePassword') }}</button>
        </form>
      </section>

      <section class="account-panel">
        <h2>{{ t('portal.account.preferences') }}</h2>
        <form @submit.prevent="submitPreferences">
          <div class="auth-field">
            <label for="account-locale">{{ t('portal.account.language') }}</label>
            <select id="account-locale" v-model="prefs.locale" class="auth-input">
              <option v-for="item in locales" :key="item" :value="item">{{ localeLabels[item] }}</option>
            </select>
          </div>
          <div class="auth-field">
            <label for="account-timezone">{{ t('portal.account.timezone') }}</label>
            <select id="account-timezone" v-model="prefs.timezone" class="auth-input">
              <option v-for="item in TIMEZONES" :key="item" :value="item">{{ item }}</option>
            </select>
          </div>
          <button class="auth-button" type="submit">{{ t('common.save') }}</button>
        </form>
      </section>

      <section class="account-panel account-panel--wide">
        <h2>{{ t('portal.account.sessions') }}</h2>
        <p class="account-hint">{{ t('portal.account.sessionsHint') }}</p>
        <p v-if="sessions.length === 0" class="account-hint">{{ t('portal.account.noSessions') }}</p>
        <ul v-else class="session-list">
          <li v-for="session in sessions" :key="session.familyId" class="session-item">
            <div class="session-meta">
              <strong>{{ session.userAgent || t('portal.account.unknownDevice') }}</strong>
              <span v-if="session.current" class="session-badge">{{ t('portal.account.currentDevice') }}</span>
              <small>{{ session.ip || '—' }} · {{ localTime(session.issuedAt) }}</small>
            </div>
            <button class="auth-button auth-button--secondary session-revoke" type="button" @click="revoke(session)">
              {{ t('portal.account.revoke') }}
            </button>
          </li>
        </ul>
      </section>

      <section class="account-panel account-panel--wide account-panel--danger">
        <h2>{{ t('portal.account.privacy') }}</h2>
        <p class="account-hint">{{ t('portal.account.privacyHint') }}</p>
        <form class="close-form" @submit.prevent="submitClose">
          <div class="auth-field">
            <label for="account-close-name">{{ t('portal.account.closeConfirmLabel') }}</label>
            <input
              id="account-close-name"
              v-model="closeForm.confirmName"
              class="auth-input"
              :placeholder="username"
              autocomplete="off"
              required
            />
          </div>
          <div class="auth-field">
            <label for="account-close-pass">{{ t('portal.account.currentPassword') }}</label>
            <input
              id="account-close-pass"
              v-model="closeForm.password"
              class="auth-input"
              type="password"
              autocomplete="current-password"
              required
            />
          </div>
          <p class="account-warning">{{ t('portal.account.closeHint', { username }) }}</p>
          <button class="auth-button auth-button--danger" type="submit" :disabled="!canClose">
            {{ t('portal.account.closeAccount') }}
          </button>
        </form>
      </section>
    </div>
  </div>
</template>
