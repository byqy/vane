<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'

const { t, locale } = useI18n()
const route = useRoute()

const code = computed(() => String(route.params.code ?? '404'))
const numeric = computed(() => (/^\d+$/.test(code.value) ? code.value : ''))
const title = computed(() => {
  switch (code.value) {
    case '403':
      return t('portal.auth.error403')
    case '500':
      return t('portal.auth.error500')
    case 'maintenance':
      return t('portal.auth.errorMaintenance')
    default:
      return t('portal.pageNotFound')
  }
})
</script>

<template>
  <div class="container auth-card">
    <section class="auth-panel">
      <p v-if="numeric" class="auth-error-code">{{ numeric }}</p>
      <h1 class="page-title">{{ title }}</h1>
      <p class="state">{{ t('portal.auth.errorHint') }}</p>
      <div class="auth-links">
        <router-link :to="`/${locale}`">{{ t('portal.backHome') }}</router-link>
        <router-link :to="`/${locale}/login`">{{ t('portal.auth.backToLogin') }}</router-link>
      </div>
    </section>
  </div>
</template>
