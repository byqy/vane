<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import {
  formatDateTime,
  languageName,
  locales,
  type SmsImportResult,
  type SmsProviderView,
  type SmsRecipientPage
} from '@vane/shared'
import type { SmsTemplateOption } from './SmsConfigDialogs.vue'

export interface SmsCampaignFormState {
  name: string
  templateId: string
  providerCode: string
  locale: string
  throttlePerSecond: number
  dailyLimit: number | undefined
  budgetAmount: number | undefined
}

const props = defineProps<{
  campaignDialog: boolean
  campaignForm: SmsCampaignFormState
  templates: SmsTemplateOption[]
  providers: SmsProviderView[]
  importDialog: boolean
  importPreview: SmsImportResult | null
  recipientsDialog: boolean
  recipientsLoading: boolean
  recipients: SmsRecipientPage
}>()

const emit = defineEmits<{
  'update:campaignDialog': [value: boolean]
  'update:campaignForm': [value: SmsCampaignFormState]
  'update:importDialog': [value: boolean]
  'update:recipientsDialog': [value: boolean]
  submitCampaign: []
  onImportFile: [event: Event]
  previewImport: []
  confirmImport: []
}>()

const { t, locale } = useI18n()

function updateCampaign<K extends keyof SmsCampaignFormState>(key: K, value: SmsCampaignFormState[K]): void {
  emit('update:campaignForm', { ...props.campaignForm, [key]: value })
}
</script>

<template>
  <el-dialog
    :model-value="campaignDialog"
    :title="t('sms.createCampaign')"
    width="580px"
    @update:model-value="emit('update:campaignDialog', $event)"
  >
    <el-form label-width="120px">
      <el-form-item :label="t('sms.campaignName')">
        <el-input :model-value="campaignForm.name" @update:model-value="updateCampaign('name', $event)" />
      </el-form-item>
      <el-form-item :label="t('sms.template')">
        <el-select :model-value="campaignForm.templateId" style="width: 100%" @update:model-value="updateCampaign('templateId', $event)">
          <el-option v-for="item in templates" :key="item.id" :label="item.code" :value="item.id" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('sms.provider')">
        <el-select :model-value="campaignForm.providerCode" style="width: 100%" @update:model-value="updateCampaign('providerCode', $event)">
          <el-option v-for="item in providers" :key="item.code" :label="item.code" :value="item.code" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('sms.locale')">
        <el-select :model-value="campaignForm.locale" style="width: 220px" @update:model-value="updateCampaign('locale', $event)">
          <el-option v-for="item in locales" :key="item" :label="languageName(item, locale)" :value="item" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('sms.throttle')">
        <el-input-number :model-value="campaignForm.throttlePerSecond" :min="1" @update:model-value="updateCampaign('throttlePerSecond', $event ?? 1)" />
      </el-form-item>
      <el-form-item :label="t('sms.dailyLimit')">
        <el-input-number :model-value="campaignForm.dailyLimit" :min="1" @update:model-value="updateCampaign('dailyLimit', $event ?? undefined)" />
      </el-form-item>
      <el-form-item :label="t('sms.budget')">
        <el-input-number :model-value="campaignForm.budgetAmount" :min="0" :precision="2" @update:model-value="updateCampaign('budgetAmount', $event ?? undefined)" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:campaignDialog', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('submitCampaign')">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>

  <el-dialog
    :model-value="importDialog"
    :title="t('sms.import')"
    width="640px"
    @update:model-value="emit('update:importDialog', $event)"
  >
    <div class="import-toolbar">
      <input type="file" accept=".csv,text/csv" :aria-label="t('sms.selectFile')" @change="emit('onImportFile', $event)" />
      <el-button @click="emit('previewImport')">{{ t('sms.preview') }}</el-button>
    </div>
    <div v-if="importPreview" class="import-summary">
      <el-descriptions :column="5" border size="small">
        <el-descriptions-item :label="t('sms.totalRecipients')">{{ importPreview.total }}</el-descriptions-item>
        <el-descriptions-item :label="t('sms.validRecipients')">{{ importPreview.valid }}</el-descriptions-item>
        <el-descriptions-item :label="t('sms.invalidRecipients')">{{ importPreview.invalid }}</el-descriptions-item>
        <el-descriptions-item :label="t('sms.duplicateRecipients')">{{ importPreview.duplicates }}</el-descriptions-item>
        <el-descriptions-item :label="t('sms.optedOutRecipients')">{{ importPreview.optedOut }}</el-descriptions-item>
      </el-descriptions>
      <el-table v-if="importPreview.errors?.length" :data="importPreview.errors" size="small" style="margin-top: 12px" max-height="220">
        <el-table-column prop="line" :label="t('sms.importLine')" width="80" />
        <el-table-column prop="phone" :label="t('sms.phone')" min-width="160" />
        <el-table-column prop="errorCode" :label="t('sms.errorCode')" min-width="180" />
      </el-table>
    </div>
    <template #footer>
      <el-button @click="emit('update:importDialog', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('confirmImport')">{{ t('sms.importConfirm') }}</el-button>
    </template>
  </el-dialog>

  <el-dialog
    :model-value="recipientsDialog"
    :title="t('sms.recipients')"
    width="760px"
    @update:model-value="emit('update:recipientsDialog', $event)"
  >
    <el-table v-loading="recipientsLoading" :data="recipients.items" size="small" max-height="420">
      <el-table-column prop="phoneE164" :label="t('sms.phone')" min-width="150" />
      <el-table-column prop="status" :label="t('sms.status')" width="110" />
      <el-table-column prop="attempts" :label="t('sms.attempts')" width="90" />
      <el-table-column prop="errorCode" :label="t('sms.errorCode')" min-width="150" />
      <el-table-column :label="t('sms.time')" min-width="160">
        <template #default="{ row }">
          {{ row.sentAt ? formatDateTime(row.sentAt, locale) : '—' }}
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!recipientsLoading && recipients.items.length === 0" :description="t('common.empty')" />
  </el-dialog>
</template>

<style scoped>
.import-toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.import-summary {
  margin-top: 8px;
}
</style>
