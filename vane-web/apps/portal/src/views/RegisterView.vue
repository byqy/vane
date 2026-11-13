<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { problemOf } from '@vane/shared'
import { register, sendSmsCode } from '../api'
import AuthCard from '../components/AuthCard.vue'

const { t, locale } = useI18n()
const router = useRouter()

const form = reactive({ username: '', password: '', phone: '', code: '', email: '' })
const submitting = ref(false)
const sending = ref(false)
const error = ref<string | null>(null)
const success = ref<string | null>(null)

function toMessage(e: unknown): string {
  const problem = problemOf(e)
  return problem ? (problem.detail ?? problem.title) : t('portal.common.error')
}

async function sendCode(): Promise<void> {
  if (sending.value || !form.phone) {
    return
  }
  sending.value = true
  error.value = null
  try {
    await sendSmsCode('REGISTER', form.phone, locale.value)
    success.value = t('portal.auth.afterSend')
  } catch (e) {
    error.value = toMessage(e)
  } finally {
    sending.value = false
  }
}

async function submit(): Promise<void> {
  if (submitting.value) {
    return
  }
  submitting.value = true
  error.value = null
  try {
    await register({
      username: form.username,
      password: form.password,
      phone: form.phone,
      code: form.code,
      email: form.email || undefined,
      locale: locale.value
    })
    await router.push(`/${locale.value}/login`)
  } catch (e) {
    error.value = toMessage(e)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <AuthCard :title="t('portal.auth.registerTitle')" :error="error" :success="success">
    <form @submit.prevent="submit">
      <div class="auth-field">
        <label for="reg-user">{{ t('login.username') }}</label>
        <input id="reg-user" v-model="form.username" class="auth-input" autocomplete="username" required />
      </div>
      <div class="auth-field">
        <label for="reg-pass">{{ t('login.password') }}</label>
        <input
          id="reg-pass"
          v-model="form.password"
          class="auth-input"
          type="password"
          autocomplete="new-password"
          required
        />
      </div>
      <div class="auth-field">
        <label for="reg-phone">{{ t('portal.auth.phone') }}</label>
        <input id="reg-phone" v-model="form.phone" class="auth-input" type="tel" autocomplete="tel" required />
      </div>
      <div class="auth-field">
        <label for="reg-code">{{ t('portal.auth.code') }}</label>
        <div class="auth-row">
          <input id="reg-code" v-model="form.code" class="auth-input" inputmode="numeric" required />
          <button class="auth-button auth-button--secondary" type="button" :disabled="sending" @click="sendCode">
            {{ t('portal.auth.sendCode') }}
          </button>
        </div>
      </div>
      <div class="auth-field">
        <label for="reg-email">{{ t('portal.auth.emailOptional') }}</label>
        <input id="reg-email" v-model="form.email" class="auth-input" type="email" autocomplete="email" />
      </div>
      <button class="auth-button" type="submit" :disabled="submitting">{{ t('portal.auth.registerSubmit') }}</button>
    </form>
    <template #links>
      <span>{{ t('portal.auth.hasAccount') }}</span>
      <router-link :to="`/${locale}/login`">{{ t('portal.auth.backToLogin') }}</router-link>
    </template>
  </AuthCard>
</template>
