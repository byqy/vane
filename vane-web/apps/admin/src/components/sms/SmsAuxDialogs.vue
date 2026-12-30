<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { formatDateTime, languageName, type SmsReceiptView } from '@vane/shared'

export interface SmsOptoutFormState {
  phone: string
  scope: string
  reason: string
}

export interface SmsTemplateTranslationRow {
  locale: string
  subject: string
  body: string
}

const props = defineProps<{
  receiptDialog: boolean
  receiptLoading: boolean
  receipts: SmsReceiptView[]
  optoutDialog: boolean
  optoutForm: SmsOptoutFormState
  templateVisible: boolean
  templateTranslations: SmsTemplateTranslationRow[]
}>()

const emit = defineEmits<{
  'update:receiptDialog': [value: boolean]
  'update:optoutDialog': [value: boolean]
  'update:optoutForm': [value: SmsOptoutFormState]
  'update:templateVisible': [value: boolean]
  submitOptout: []
  submitTemplateEdit: []
}>()

const { t, locale } = useI18n()

function localeName(code: string): string {
  return languageName(code, locale.value)
}

function updateOptout<K extends keyof SmsOptoutFormState>(key: K, value: SmsOptoutFormState[K]): void {
  emit('update:optoutForm', { ...props.optoutForm, [key]: value })
}
</script>

<template>
  <el-dialog
    :model-value="receiptDialog"
    :title="t('sms.receipts')"
    width="720px"
    @update:model-value="emit('update:receiptDialog', $event)"
  >
    <el-table v-loading="receiptLoading" :data="receipts" size="small">
      <el-table-column prop="status" :label="t('sms.receiptStatus')" width="120" />
      <el-table-column prop="providerStatus" :label="t('sms.providerStatus')" min-width="140" />
      <el-table-column :label="t('sms.time')" min-width="170">
        <template #default="{ row }">
          {{ row.occurredAt ? formatDateTime(row.occurredAt, locale) : row.createdAt ? formatDateTime(row.createdAt, locale) : '—' }}
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!receiptLoading && receipts.length === 0" :description="t('sms.noReceipts')" />
  </el-dialog>

  <el-dialog
    :model-value="optoutDialog"
    :title="t('sms.createOptout')"
    width="520px"
    @update:model-value="emit('update:optoutDialog', $event)"
  >
    <el-form label-width="110px">
      <el-form-item :label="t('sms.phone')">
        <el-input :model-value="optoutForm.phone" placeholder="+8613800138000" @update:model-value="updateOptout('phone', $event)" />
      </el-form-item>
      <el-form-item :label="t('sms.scope')">
        <el-select :model-value="optoutForm.scope" style="width: 200px" @update:model-value="updateOptout('scope', $event)">
          <el-option label="MARKETING" value="MARKETING" />
          <el-option label="ALL" value="ALL" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('sms.reason')">
        <el-input :model-value="optoutForm.reason" @update:model-value="updateOptout('reason', $event)" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:optoutDialog', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('submitOptout')">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>

  <el-dialog
    :model-value="templateVisible"
    :title="t('mail.editTemplate')"
    width="680px"
    @update:model-value="emit('update:templateVisible', $event)"
  >
    <p class="meta">{{ t('common.localeHint') }}</p>
    <el-collapse>
      <el-collapse-item v-for="row in templateTranslations" :key="row.locale" :title="localeName(row.locale)">
        <el-form label-position="top">
          <el-form-item :label="t('mail.body')">
            <el-input v-model="row.body" type="textarea" :rows="4" />
          </el-form-item>
        </el-form>
      </el-collapse-item>
    </el-collapse>
    <template #footer>
      <el-button @click="emit('update:templateVisible', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('submitTemplateEdit')">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.meta {
  color: var(--vane-color-text-muted);
  font-size: var(--vane-font-size-sm);
}
</style>
