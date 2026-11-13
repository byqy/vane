<script setup lang="ts">
defineProps<{ title: string; error?: string | null; success?: string | null }>()
</script>

<template>
  <div class="container auth-card">
    <section class="auth-panel">
      <h1 class="page-title">{{ title }}</h1>
      <p v-if="error" class="auth-message auth-message--error">{{ error }}</p>
      <p v-if="success" class="auth-message auth-message--success">{{ success }}</p>
      <slot />
      <div class="auth-links"><slot name="links" /></div>
    </section>
  </div>
</template>
