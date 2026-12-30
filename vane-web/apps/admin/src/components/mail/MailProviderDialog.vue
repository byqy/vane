<script setup lang="ts">
import { useI18n } from 'vue-i18n'

export interface MailProviderFormState {
  code: string
  name: string
  host: string
  port: number
  tlsMode: string
  username: string
  password: string
  fromAddress: string
  fromName: string
  enabled: boolean
  isDefault: boolean
  dailyLimit: number
  timeoutMs: number
}

const props = defineProps<{
  visible: boolean
  editingCode: string | null
  form: MailProviderFormState
}>()

const emit = defineEmits<{
  'update:visible': [value: boolean]
  'update:form': [value: MailProviderFormState]
  submit: []
}>()

const { t } = useI18n()

function update<K extends keyof MailProviderFormState>(key: K, value: MailProviderFormState[K]): void {
  emit('update:form', { ...props.form, [key]: value })
}
</script>

<template>
  <el-dialog
    :model-value="visible"
    :title="editingCode ? t('mail.provider.name') : t('common.create')"
    width="680px"
    @update:model-value="emit('update:visible', $event)"
  >
    <el-form label-position="top">
      <el-form-item :label="t('mail.provider.code')">
        <el-input :model-value="form.code" :disabled="!!editingCode" @update:model-value="update('code', $event)" />
      </el-form-item>
      <el-form-item :label="t('mail.provider.name')">
        <el-input :model-value="form.name" @update:model-value="update('name', $event)" />
      </el-form-item>
      <el-form-item :label="t('mail.provider.host')">
        <el-input :model-value="form.host" @update:model-value="update('host', $event)" />
      </el-form-item>
      <el-form-item :label="t('mail.provider.port')">
        <el-input-number :model-value="form.port" :min="1" :max="65535" @update:model-value="update('port', $event ?? 587)" />
      </el-form-item>
      <el-form-item :label="t('mail.provider.tls')">
        <el-select :model-value="form.tlsMode" @update:model-value="update('tlsMode', $event)">
          <el-option label="STARTTLS" value="STARTTLS" />
          <el-option label="SSL" value="SSL" />
          <el-option label="NONE" value="NONE" />
        </el-select>
      </el-form-item>
      <el-form-item :label="t('mail.provider.username')">
        <el-input :model-value="form.username" @update:model-value="update('username', $event)" />
      </el-form-item>
      <el-form-item :label="t('mail.provider.password')">
        <el-input
          :model-value="form.password"
          type="password"
          show-password
          :placeholder="editingCode ? t('mail.provider.passwordKeep') : ''"
          @update:model-value="update('password', $event)"
        />
      </el-form-item>
      <el-form-item :label="t('mail.provider.fromAddress')">
        <el-input :model-value="form.fromAddress" @update:model-value="update('fromAddress', $event)" />
      </el-form-item>
      <el-form-item :label="t('mail.provider.fromName')">
        <el-input :model-value="form.fromName" @update:model-value="update('fromName', $event)" />
      </el-form-item>
      <el-form-item :label="t('mail.provider.dailyLimit')">
        <el-input-number :model-value="form.dailyLimit" :min="1" @update:model-value="update('dailyLimit', $event ?? 1)" />
      </el-form-item>
      <el-form-item :label="t('mail.provider.timeout')">
        <el-input-number :model-value="form.timeoutMs" :min="1000" :max="120000" @update:model-value="update('timeoutMs', $event ?? 10000)" />
      </el-form-item>
      <el-form-item :label="t('mail.provider.isDefault')">
        <el-switch :model-value="form.isDefault" @update:model-value="update('isDefault', Boolean($event))" />
      </el-form-item>
      <el-form-item :label="t('common.enabled')">
        <el-switch :model-value="form.enabled" @update:model-value="update('enabled', Boolean($event))" />
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="emit('update:visible', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" @click="emit('submit')">{{ t('common.save') }}</el-button>
    </template>
  </el-dialog>
</template>
