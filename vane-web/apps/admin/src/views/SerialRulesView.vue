<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage, ElMessageBox } from 'element-plus'
import { http, problemOf } from '@vane/shared'
import FieldHelp from '../components/FieldHelp.vue'
import HelpTip from '../components/HelpTip.vue'
import { useAuthStore } from '../stores/auth'

interface SerialRule {
  id: string
  ruleCode: string
  pattern: string
  resetPeriod: 'NONE' | 'DAY' | 'MONTH' | 'YEAR'
  lastValue: number
  lastResetAt: string | null
  version: number
  updatedAt: string
}

interface NumberResult {
  value: string
}

const { t } = useI18n()
const auth = useAuthStore()
const items = ref<SerialRule[]>([])
const loading = ref(false)
const dialogVisible = ref(false)
const editing = ref<string | null>(null)
const busy = ref(false)
const result = ref<string | null>(null)
const periods: SerialRule['resetPeriod'][] = ['NONE', 'DAY', 'MONTH', 'YEAR']
const defaultPattern = 'PG{YYYY}{MM}{seq:4}'
const form = reactive({
  ruleCode: '',
  pattern: defaultPattern,
  resetPeriod: 'NONE' as SerialRule['resetPeriod']
})

async function load(): Promise<void> {
  loading.value = true
  try {
    const { data } = await http.get<SerialRule[]>('/admin/serial-rules')
    items.value = data
  } catch (e) {
    ElMessage.error(problemOf(e)?.detail ?? t('common.loadFailed'))
  } finally {
    loading.value = false
  }
}

function openCreate(): void {
  editing.value = null
  form.ruleCode = ''
  form.pattern = defaultPattern
  form.resetPeriod = 'NONE'
  dialogVisible.value = true
}

function openEdit(row: SerialRule): void {
  editing.value = row.ruleCode
  form.ruleCode = row.ruleCode
  form.pattern = row.pattern
  form.resetPeriod = row.resetPeriod
  dialogVisible.value = true
}

async function submit(): Promise<void> {
  if (busy.value) {
    return
  }
  busy.value = true
  try {
    if (editing.value) {
      await http.patch(`/admin/serial-rules/${encodeURIComponent(editing.value)}`, {
        pattern: form.pattern,
        resetPeriod: form.resetPeriod
      })
      ElMessage.success(t('common.saveSuccess'))
    } else {
      await http.post('/admin/serial-rules', {
        ruleCode: form.ruleCode,
        pattern: form.pattern,
        resetPeriod: form.resetPeriod
      })
      ElMessage.success(t('common.createSuccess'))
    }
    dialogVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(problemOf(e)?.detail ?? t('common.saveFailed'))
  } finally {
    busy.value = false
  }
}

async function remove(row: SerialRule): Promise<void> {
  try {
    await ElMessageBox.confirm(
      t('common.deleteConfirm', { name: row.ruleCode }),
      t('common.confirmTitle')
    )
  } catch {
    return
  }
  try {
    await http.delete(`/admin/serial-rules/${encodeURIComponent(row.ruleCode)}`)
    ElMessage.success(t('common.deleteSuccess'))
    await load()
  } catch (e) {
    ElMessage.error(problemOf(e)?.detail ?? t('common.deleteFailed'))
  }
}

function showError(e: unknown): void {
  ElMessage.error(problemOf(e)?.detail ?? t('common.requestFailed', { traceId: '-' }))
}

async function preview(row: SerialRule): Promise<void> {
  try {
    const { data } = await http.get<NumberResult>(
      `/admin/serial-rules/${encodeURIComponent(row.ruleCode)}/preview`
    )
    result.value = t('serials.result', { value: data.value })
  } catch (e) {
    showError(e)
  }
}

async function generate(row: SerialRule): Promise<void> {
  try {
    const { data } = await http.post<NumberResult>(
      `/admin/serial-rules/${encodeURIComponent(row.ruleCode)}/next`,
      {}
    )
    result.value = t('serials.result', { value: data.value })
    await load()
  } catch (e) {
    showError(e)
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="page-header">
      <h3 style="margin: 0">
        {{ t('serials.title') }}<HelpTip page="serials" :title="t('serials.title')" />
      </h3>
      <span class="meta">{{ t('common.total') }} {{ items.length }}</span>
    </div>

    <div v-if="result" class="card serials-result">
      <strong>{{ result }}</strong>
      <el-button link type="primary" @click="result = null">{{ t('common.cancel') }}</el-button>
    </div>

    <div class="card">
      <div class="toolbar">
        <el-button v-if="auth.can('system:serial:create')" type="primary" @click="openCreate">
          {{ t('common.create') }}
        </el-button>
        <el-button @click="load">{{ t('common.refresh') }}</el-button>
      </div>

      <el-table v-loading="loading" :data="items" stripe>
        <el-table-column prop="ruleCode" :label="t('serials.code')" min-width="180" />
        <el-table-column prop="pattern" :label="t('serials.pattern')" min-width="220" />
        <el-table-column :label="t('serials.resetPeriod')" width="130">
          <template #default="{ row }">{{ t(`serials.period.${row.resetPeriod}`) }}</template>
        </el-table-column>
        <el-table-column prop="lastValue" :label="t('serials.lastValue')" width="120" />
        <el-table-column :label="t('common.actions')" width="300">
          <template #default="{ row }">
            <el-button link type="primary" @click="preview(row)">{{ t('serials.preview') }}</el-button>
            <el-button
              v-if="auth.can('system:serial:generate')"
              link
              type="primary"
              @click="generate(row)"
            >
              {{ t('serials.generate') }}
            </el-button>
            <el-button
              v-if="auth.can('system:serial:update')"
              link
              type="primary"
              @click="openEdit(row)"
            >
              {{ t('common.edit') }}
            </el-button>
            <el-button
              v-if="auth.can('system:serial:delete')"
              link
              type="danger"
              @click="remove(row)"
            >
              {{ t('common.delete') }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog
      v-model="dialogVisible"
      :title="editing ? t('common.edit') : t('common.create')"
      width="540px"
    >
      <el-form label-width="110px">
        <el-form-item>
          <template #label>
            {{ t('serials.code') }}<FieldHelp help="field.serials.code.help" />
          </template>
          <el-input v-model="form.ruleCode" :disabled="!!editing" />
        </el-form-item>
        <el-form-item>
          <template #label>
            {{ t('serials.pattern') }}<FieldHelp help="field.serials.pattern.help" />
          </template>
          <el-input v-model="form.pattern" />
          <div class="meta">{{ t('serials.patternHint') }}</div>
        </el-form-item>
        <el-form-item>
          <template #label>
            {{ t('serials.resetPeriod') }}<FieldHelp help="field.serials.resetPeriod.help" />
          </template>
          <el-select v-model="form.resetPeriod" style="width: 100%">
            <el-option
              v-for="period in periods"
              :key="period"
              :label="t(`serials.period.${period}`)"
              :value="period"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">{{ t('common.cancel') }}</el-button>
        <el-button type="primary" :loading="busy" @click="submit">{{ t('common.save') }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.serials-result {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: var(--vane-space-md);
}
</style>
