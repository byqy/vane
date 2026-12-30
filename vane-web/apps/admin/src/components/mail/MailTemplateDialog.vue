<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { languageName } from '@vane/shared'

export interface MailTranslationRow {
  locale: string
  subject: string
  body: string
}

defineProps<{
  visible: boolean
  translations: MailTranslationRow[]
}>()

const emit = defineEmits<{
  'update:visible': [value: boolean]
  submit: []
}>()

const { t, locale } = useI18n()

const translationFields = [
  { key: 'subject', labelKey: 'mail.subject' },
  { key: 'body', labelKey: 'mail.body', textarea: true }
]

function localeName(code: string): string {
  return languageName(code, locale.value)
}
</script>

<template>
  <el-dialog
    :model-value="visible"
    :title="t('mail.editTemplate')"
    width="680px"
    @update:model-value="emit('update:visible', $event)"
  >
    <p class="meta">{{ t('common.localeHint') }}</p>
    <el-collapse>
      <el-collapse-item v-for="row in translations" :key="row.locale" :title="localeName(row.locale)">
        <el-form label-position="top">
          <el-form-item v-for="field in translationFields" :key="field.key" :label="t(field.labelKey)">
            <el-input v-if="field.textarea" v-model="row.body" type="textarea" :rows="4" />
            <el-input v-else v-model="row.subject" />
          </el-form-item>
        </el-form>
      </el-collapse-item>
    </el-collapse>
    <template #footer>
      <el-button @click="emit('update:visible', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('submit')">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.meta {
  color: var(--vane-color-text-muted);
  font-size: var(--vane-font-size-sm);
}
</style>
