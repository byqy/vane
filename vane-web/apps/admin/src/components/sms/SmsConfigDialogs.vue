<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { languageName, locales, type SmsProviderView, type SmsSignatureView } from '@vane/shared'

export interface SmsTemplateOption {
  id: string
  code: string
  channel: string
}

export interface SmsProviderFormState {
  code: string
  type: string
  name: string
  countries: string[]
  enabled: boolean
  isDefault: boolean
  config: Record<string, string>
}

export interface SmsSignatureFormState {
  id: string
  providerCode: string
  signName: string
  countryCode: string
  locale: string
  status: string
  approvalStatus: string
}

export interface SmsTestFormState {
  phone: string
  signature: string
  templateCode: string
  variables: string
}

const countries = ['CN', 'HK', 'MO', 'TW', 'SG', 'MY', 'TH', 'VN', 'ID', 'PH']
const providerTypes = ['ALIYUN', 'TENCENT', 'GENERIC_HTTP']
const providerFields: Record<string, string[]> = {
  ALIYUN: ['accessKeyId', 'accessKeySecret', 'regionId'],
  TENCENT: ['secretId', 'secretKey', 'sdkAppId', 'region'],
  GENERIC_HTTP: ['url']
}
const statuses = ['ACTIVE', 'DISABLED']

const props = defineProps<{
  providerDialog: boolean
  providerEditing: boolean
  providerForm: SmsProviderFormState
  signatureDialog: boolean
  signatureEditing: boolean
  signatureForm: SmsSignatureFormState
  bindingDialog: boolean
  bindingTemplateId: string
  bindingRows: Array<Record<string, string>>
  testDialog: boolean
  testForm: SmsTestFormState
  providers: SmsProviderView[]
  signatures: SmsSignatureView[]
  templates: SmsTemplateOption[]
}>()

const emit = defineEmits<{
  'update:providerDialog': [value: boolean]
  'update:providerForm': [value: SmsProviderFormState]
  'update:signatureDialog': [value: boolean]
  'update:signatureForm': [value: SmsSignatureFormState]
  'update:bindingDialog': [value: boolean]
  'update:bindingTemplateId': [value: string]
  'update:testDialog': [value: boolean]
  'update:testForm': [value: SmsTestFormState]
  submitProvider: []
  submitSignature: []
  loadBindingRows: [templateId: string]
  addBindingRow: []
  removeBindingRow: [index: number]
  submitBindings: []
  submitTest: []
}>()

const { t, locale } = useI18n()

function updateProvider<K extends keyof SmsProviderFormState>(key: K, value: SmsProviderFormState[K]): void {
  emit('update:providerForm', { ...props.providerForm, [key]: value })
}

function updateProviderConfig(field: string, value: string): void {
  emit('update:providerForm', {
    ...props.providerForm,
    config: { ...props.providerForm.config, [field]: value }
  })
}

function updateSignature<K extends keyof SmsSignatureFormState>(key: K, value: SmsSignatureFormState[K]): void {
  emit('update:signatureForm', { ...props.signatureForm, [key]: value })
}

function updateTest<K extends keyof SmsTestFormState>(key: K, value: SmsTestFormState[K]): void {
  emit('update:testForm', { ...props.testForm, [key]: value })
}
</script>

<template>
  <el-dialog
    :model-value="providerDialog"
    :title="providerEditing ? t('sms.editProvider') : t('sms.createProvider')"
    width="620px"
    @update:model-value="emit('update:providerDialog', $event)"
  >
    <el-form label-width="130px">
      <el-form-item :label="t('sms.code')">
        <el-input :model-value="providerForm.code" :disabled="providerEditing" placeholder="aliyun-cn" @update:model-value="updateProvider('code', $event)" />
      </el-form-item>
      <el-form-item :label="t('sms.type')">
        <el-select :model-value="providerForm.type" :disabled="providerEditing" style="width: 220px" @update:model-value="updateProvider('type', $event)">
          <el-option v-for="item in providerTypes" :key="item" :label="item" :value="item" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('sms.name')">
        <el-input :model-value="providerForm.name" @update:model-value="updateProvider('name', $event)" />
      </el-form-item>
      <el-form-item :label="t('sms.countries')">
        <el-select :model-value="providerForm.countries" multiple style="width: 100%" @update:model-value="updateProvider('countries', $event)">
          <el-option v-for="item in countries" :key="item" :label="item" :value="item" />
        </el-select>
      </el-form-item>
      <el-form-item v-for="field in providerFields[providerForm.type] ?? []" :key="field" :label="field">
        <el-input :model-value="providerForm.config[field]" :placeholder="t('sms.secretHint')" show-password @update:model-value="updateProviderConfig(field, $event)" />
      </el-form-item>
      <el-form-item :label="t('sms.enabled')">
        <el-switch :model-value="providerForm.enabled" @update:model-value="updateProvider('enabled', Boolean($event))" />
      </el-form-item>
      <el-form-item :label="t('sms.default')">
        <el-switch :model-value="providerForm.isDefault" @update:model-value="updateProvider('isDefault', Boolean($event))" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:providerDialog', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('submitProvider')">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>

  <el-dialog
    :model-value="signatureDialog"
    :title="signatureEditing ? t('sms.editSignature') : t('sms.createSignature')"
    width="560px"
    @update:model-value="emit('update:signatureDialog', $event)"
  >
    <el-form label-width="130px">
      <el-form-item :label="t('sms.provider')">
        <el-select :model-value="signatureForm.providerCode" :disabled="signatureEditing" style="width: 240px" @update:model-value="updateSignature('providerCode', $event)">
          <el-option v-for="item in providers" :key="item.code" :label="item.code" :value="item.code" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('sms.signName')">
        <el-input :model-value="signatureForm.signName" @update:model-value="updateSignature('signName', $event)" />
      </el-form-item>
      <el-form-item :label="t('sms.country')">
        <el-select :model-value="signatureForm.countryCode" style="width: 200px" @update:model-value="updateSignature('countryCode', $event)">
          <el-option v-for="item in countries" :key="item" :label="item" :value="item" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('sms.locale')">
        <el-select :model-value="signatureForm.locale" style="width: 200px" @update:model-value="updateSignature('locale', $event)">
          <el-option v-for="item in locales" :key="item" :label="languageName(item, locale)" :value="item" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('sms.status')">
        <el-select :model-value="signatureForm.status" style="width: 200px" @update:model-value="updateSignature('status', $event)">
          <el-option v-for="item in statuses" :key="item" :label="item" :value="item" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('sms.approvalStatus')">
        <el-input :model-value="signatureForm.approvalStatus" @update:model-value="updateSignature('approvalStatus', $event)" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:signatureDialog', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('submitSignature')">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>

  <el-dialog
    :model-value="bindingDialog"
    :title="t('sms.bindings')"
    width="900px"
    @update:model-value="emit('update:bindingDialog', $event)"
  >
    <el-form label-width="110px">
      <el-form-item :label="t('sms.template')">
        <el-select
          :model-value="bindingTemplateId"
          style="width: 320px"
          @update:model-value="emit('update:bindingTemplateId', $event)"
          @change="emit('loadBindingRows', $event)"
        >
          <el-option v-for="item in templates" :key="item.id" :label="item.code" :value="item.id" />
        </el-select>
      </el-form-item>
    </el-form>
    <el-table :data="bindingRows" size="small">
      <el-table-column :label="t('sms.provider')" min-width="140">
        <template #default="{ row }">
          <el-select v-model="row.providerCode" size="small">
            <el-option v-for="item in providers" :key="item.code" :label="item.code" :value="item.code" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column :label="t('sms.providerTemplateCode')" min-width="150">
        <template #default="{ row }"><el-input v-model="row.providerTemplateCode" size="small" /></template>
      </el-table-column>
      <el-table-column :label="t('sms.signature')" min-width="140">
        <template #default="{ row }">
          <el-select v-model="row.signatureId" size="small" clearable>
            <el-option v-for="item in signatures" :key="item.id" :label="item.signName" :value="item.id" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column :label="t('sms.country')" width="110">
        <template #default="{ row }">
          <el-select v-model="row.countryCode" size="small">
            <el-option v-for="item in countries" :key="item" :label="item" :value="item" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column :label="t('sms.locale')" width="120">
        <template #default="{ row }">
          <el-select v-model="row.locale" size="small">
            <el-option v-for="item in locales" :key="item" :label="languageName(item, locale)" :value="item" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column :label="t('sms.paramMapping')" min-width="150">
        <template #default="{ row }"><el-input v-model="row.paramMapping" size="small" /></template>
      </el-table-column>
      <el-table-column width="70">
        <template #default="{ $index }">
          <el-button link type="danger" @click="emit('removeBindingRow', $index)">×</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-button style="margin-top: 8px" @click="emit('addBindingRow')">+ {{ t('sms.addRow') }}</el-button>
    <template #footer>
      <el-button @click="emit('update:bindingDialog', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('submitBindings')">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>

  <el-dialog
    :model-value="testDialog"
    :title="t('sms.testTitle')"
    width="560px"
    @update:model-value="emit('update:testDialog', $event)"
  >
    <el-form label-width="120px">
      <el-form-item :label="t('sms.phone')">
        <el-input :model-value="testForm.phone" placeholder="+8613800138000" @update:model-value="updateTest('phone', $event)" />
      </el-form-item>
      <el-form-item :label="t('sms.signature')">
        <el-input :model-value="testForm.signature" @update:model-value="updateTest('signature', $event)" />
      </el-form-item>
      <el-form-item :label="t('sms.templateCode')">
        <el-input :model-value="testForm.templateCode" placeholder="SMS_123456" @update:model-value="updateTest('templateCode', $event)" />
      </el-form-item>
      <el-form-item :label="t('sms.variables')">
        <el-input :model-value="testForm.variables" type="textarea" :rows="3" @update:model-value="updateTest('variables', $event)" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:testDialog', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('submitTest')">{{ t('sms.testTitle') }}</el-button>
    </template>
  </el-dialog>
</template>
