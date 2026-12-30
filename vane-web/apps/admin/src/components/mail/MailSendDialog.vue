<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { languageName, locales } from '@vane/shared'

export interface MailSendFormState {
  to: string
  locale: string
  variables: string
}

export interface MailRenderedState {
  subject: string
  body: string
  error: string
}

const props = defineProps<{
  visible: boolean
  form: MailSendFormState
  rendered: MailRenderedState
}>()

const emit = defineEmits<{
  'update:visible': [value: boolean]
  'update:form': [value: MailSendFormState]
  submit: []
}>()

const { t, locale } = useI18n()

function localeName(code: string): string {
  return languageName(code, locale.value)
}

function update<K extends keyof MailSendFormState>(key: K, value: MailSendFormState[K]): void {
  emit('update:form', { ...props.form, [key]: value })
}
</script>

<template>
  <el-dialog
    :model-value="visible"
    :title="t('mail.sendTitle')"
    width="620px"
    @update:model-value="emit('update:visible', $event)"
  >
    <el-form label-position="top">
      <el-form-item :label="t('mail.to')">
        <el-input :model-value="form.to" @update:model-value="update('to', $event)" />
      </el-form-item>
      <el-form-item :label="t('mail.locale')">
        <el-select :model-value="form.locale" filterable style="width: 260px" @update:model-value="update('locale', $event)">
          <el-option v-for="code in locales" :key="code" :label="localeName(code)" :value="code" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('mail.variables')">
        <el-input :model-value="form.variables" type="textarea" :rows="3" @update:model-value="update('variables', $event)" />
      </el-form-item>
    </el-form>
    <el-alert v-if="rendered.error" type="error" :closable="false" :title="rendered.error" />
    <template v-if="rendered.body">
      <h4>{{ t('mail.rendered') }}</h4>
      <p>{{ rendered.subject }}</p>
      <pre class="body">{{ rendered.body }}</pre>
    </template>
    <template #footer>
      <el-button @click="emit('update:visible', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('submit')">{{ t('mail.send') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.body {
  margin: 0;
  padding: 10px;
  background: var(--vane-color-bg);
  border: 1px solid var(--vane-color-border);
  border-radius: var(--vane-radius-sm);
  white-space: pre-wrap;
  word-break: break-all;
}
</style>
