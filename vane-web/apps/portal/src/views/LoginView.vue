<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { problemOf } from '@vane/shared'
import { portalSession } from '../session'
import AuthCard from '../components/AuthCard.vue'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()

const form = reactive({ username: '', password: '', rememberMe: true })
const submitting = ref(false)
const error = ref<string | null>(null)
const expired = computed(() => route.query.reason === 'expired')

function toMessage(e: unknown): string {
  const problem = problemOf(e)
  return problem ? (problem.detail ?? problem.title) : t('portal.common.error')
}

async function submit(): Promise<void> {
  if (submitting.value) {
    return
  }
  submitting.value = true
  error.value = null
  try {
    await portalSession.signIn(form.username, form.password, form.rememberMe)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : `/${locale.value}`
    await router.push(redirect)
  } catch (e) {
    error.value = toMessage(e)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthCard
    :title="t('portal.auth.loginTitle')"
    :error="error"
    :success="expired ? t('portal.auth.afterExpired') : null"
  >
    <form @submit.prevent="submit">
      <div class="auth-field">
        <label for="login-user">{{ t('login.username') }}</label>
        <input id="login-user" v-model="form.username" class="auth-input" autocomplete="username" required />
      </div>
      <div class="auth-field">
        <label for="login-pass">{{ t('login.password') }}</label>
        <input
          id="login-pass"
          v-model="form.password"
          class="auth-input"
          type="password"
          autocomplete="current-password"
          required
        />
      </div>
      <label class="auth-checkbox">
        <input v-model="form.rememberMe" type="checkbox" />
        {{ t('login.rememberMe') }}
      </label>
      <button class="auth-button" type="submit" :disabled="submitting">{{ t('login.submit') }}</button>
    </form>
    <template #links>
      <router-link :to="`/${locale}/register`">{{ t('portal.auth.goRegister') }}</router-link>
      <router-link :to="`/${locale}/forgot-password`">{{ t('portal.auth.forgotLink') }}</router-link>
    </template>
  </AuthCard>
</template>
