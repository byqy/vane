<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { problemOf, safeRedirectPath } from '@vane/shared'
import { useAuthStore } from '../stores/auth'
import LanguageSelect from '../components/LanguageSelect.vue'

const LAST_USERNAME_KEY = 'vane.lastUsername'

function readRememberedUsername(): string {
  try {
    return localStorage.getItem(LAST_USERNAME_KEY) ?? ''
  } catch {
    return ''
  }
}

function storeRememberedUsername(username: string | null): void {
  try {
    if (username) {
      localStorage.setItem(LAST_USERNAME_KEY, username)
    } else {
      localStorage.removeItem(LAST_USERNAME_KEY)
    }
  } catch {
    // 隐私模式下 localStorage 不可用；记住用户名只是便利功能，忽略即可
  }
}

const { t } = useI18n()
const auth = useAuthStore()
const router = useRouter()
const route = useRoute()

const rememberedUsername = ref(readRememberedUsername())
const form = reactive({ username: rememberedUsername.value || 'admin', password: '', rememberMe: true, mfaCode: '' })
const mfaToken = ref<string | null>(null)
const submitting = ref(false)
const error = ref<string | null>(null)
const sessionExpired = computed(() => route.query.reason === 'expired')

async function submit(): Promise<void> {
  if (submitting.value) {
    return
  }
  submitting.value = true
  error.value = null
  try {
    if (mfaToken.value) {
      await auth.verifyMfa(mfaToken.value, form.mfaCode.trim())
      mfaToken.value = null
    } else {
      const result = await auth.login(form.username, form.password, form.rememberMe)
      if (result?.mfaRequired && result.mfaToken) {
        mfaToken.value = result.mfaToken
        form.mfaCode = ''
        return
      }
    }
    if (form.rememberMe) {
      storeRememberedUsername(form.username)
      rememberedUsername.value = form.username
    } else {
      storeRememberedUsername(null)
      rememberedUsername.value = ''
    }
    if (auth.me?.mustChangePassword) {
      await router.replace({ name: 'changePassword' })
      return
    }
    const rawRedirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    const redirect = safeRedirectPath(rawRedirect, '/')
    await router.replace(redirect.startsWith('/login') ? '/' : redirect)
  } catch (e) {
    const problem = problemOf(e)
    error.value = problem
      ? `${problem.detail ?? problem.title} (${problem.code ?? problem.status})`
      : t('login.failed')
    ElMessage.error(error.value)
  } finally {
    submitting.value = false
  }
}

function switchAccount(): void {
  storeRememberedUsername(null)
  rememberedUsername.value = ''
  form.username = ''
}
</script>

<template>
  <div class="login-wrap">
    <div class="lang-bar">
      <LanguageSelect />
    </div>
    <el-card class="login-card">
      <h2>{{ t('app.title') }}</h2>
      <p class="hint">{{ t('app.hint') }}</p>
      <el-alert
        v-if="sessionExpired"
        :title="t('login.sessionExpired')"
        type="warning"
        :closable="false"
        style="margin-bottom: 12px"
      />
      <el-form label-position="top" @submit.prevent="submit">
        <template v-if="!mfaToken">
          <el-form-item :label="t('login.username')">
            <el-input v-model="form.username" autocomplete="username" />
            <div v-if="rememberedUsername" class="login-hint">
              {{ t('login.rememberedAs', { username: rememberedUsername }) }}
              <button type="button" class="login-link" style="background:none;border:0;padding:0;cursor:pointer" @click="switchAccount">{{ t('login.switchAccount') }}</button>
            </div>
          </el-form-item>
          <el-form-item :label="t('login.password')">
            <el-input v-model="form.password" type="password" show-password autocomplete="current-password" />
          </el-form-item>
          <el-form-item class="remember-item">
            <el-checkbox v-model="form.rememberMe">{{ t('login.rememberMe') }}</el-checkbox>
            <div class="login-hint">{{ t('login.rememberHint') }}</div>
          </el-form-item>
        </template>
        <el-form-item v-else :label="t('login.mfaCode')">
          <el-input v-model="form.mfaCode" autocomplete="one-time-code" />
        </el-form-item>
        <el-button type="primary" native-type="submit" :loading="submitting" style="width: 100%" @click="submit">
          {{ t('login.submit') }}
        </el-button>
      </el-form>
      <el-alert v-if="error" :title="error" type="error" :closable="false" style="margin-top: 12px" />
    </el-card>
  </div>
</template>

<style scoped>
.login-wrap {
  display: flex;
  min-height: 100vh;
  align-items: center;
  justify-content: center;
}

.login-card {
  width: 360px;
}

.hint {
  color: #6b7280;
  font-size: 13px;
  margin-top: -8px;
}

.lang-bar {
  position: absolute;
  inset-block-start: 20px;
  inset-inline-end: 24px;
}

.login-hint {
  margin-top: 4px;
  color: #6b7280;
  font-size: 12px;
  line-height: 1.6;
}

.login-link {
  margin-inline-start: 6px;
  color: var(--vane-color-brand);
  text-decoration: none;
}

.remember-item {
  margin-bottom: 10px;
}
</style>
