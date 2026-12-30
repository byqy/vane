<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { languageName } from '@vane/shared'

export interface ProductFeature {
  title: string
  description: string
}

export interface ProductTranslation {
  locale: string
  name: string
  summary: string
  body: string
  features: ProductFeature[]
}

export interface ProductMedia {
  fileId: string
  kind: 'IMAGE' | 'VIDEO'
  sortNo: number
  caption: string
}

export interface ProductFormState {
  code: string
  slug: string
  group: string
  status: string
  sortNo: number
  coverFileId: string
  videoFileId: string
}

const STATUSES = ['DRAFT', 'PUBLISHED', 'ARCHIVED'] as const

const props = defineProps<{
  visible: boolean
  editingId: string | null
  saving: boolean
  canMedia: boolean
  form: ProductFormState
  translations: ProductTranslation[]
  media: ProductMedia[]
}>()

const emit = defineEmits<{
  'update:visible': [value: boolean]
  'update:form': [value: ProductFormState]
  submit: []
  openFilePicker: [target: string, kind: 'IMAGE' | 'VIDEO']
  uploadTo: [target: string, event: Event]
  addFeature: [translation: ProductTranslation]
  removeFeature: [translation: ProductTranslation, index: number]
  addMedia: []
  removeMedia: [index: number]
  moveMedia: [index: number, delta: number]
}>()

const { t, locale } = useI18n()

function update<K extends keyof ProductFormState>(key: K, value: ProductFormState[K]): void {
  emit('update:form', { ...props.form, [key]: value })
}

function localeName(code: string): string {
  return languageName(code, locale.value)
}

function statusText(status: string): string {
  return t(`product.status.${status}`)
}

function coverUrl(fileId: string | null | undefined): string {
  return fileId ? `/api/v1/public/files/${fileId}` : ''
}
</script>

<template>
  <el-dialog
    :model-value="visible"
    :title="editingId ? t('product.edit') : t('product.create')"
    width="900px"
    @update:model-value="emit('update:visible', $event)"
  >
    <div class="dialog-body">
      <el-form label-width="120px">
        <el-form-item :label="t('product.code')">
          <el-input :model-value="form.code" class="f-code" @update:model-value="update('code', $event)" />
        </el-form-item>
        <el-form-item :label="t('product.slug')">
          <el-input :model-value="form.slug" class="f-slug" @update:model-value="update('slug', $event)" />
        </el-form-item>
        <el-form-item :label="t('product.group')">
          <el-input :model-value="form.group" class="f-group" @update:model-value="update('group', $event)" />
        </el-form-item>
        <el-form-item :label="t('product.sortNo')">
          <el-input-number :model-value="form.sortNo" :min="0" class="f-sort" @update:model-value="update('sortNo', $event ?? 0)" />
        </el-form-item>
        <el-form-item :label="t('product.status')">
          <el-select :model-value="form.status" class="f-status" style="width: 100%" @update:model-value="update('status', $event)">
            <el-option v-for="status in STATUSES" :key="status" :label="statusText(status)" :value="status" />
          </el-select>
        </el-form-item>
        <el-form-item :label="t('product.cover')">
          <div class="media-row">
            <img v-if="form.coverFileId" class="thumb" :src="coverUrl(form.coverFileId)" :alt="t('product.cover')" />
            <span v-else>—</span>
            <el-button @click="emit('openFilePicker', 'cover', 'IMAGE')">{{ t('product.chooseFile') }}</el-button>
            <label v-if="canMedia" class="upload-label">
              {{ t('product.uploadImage') }}
              <input type="file" accept="image/*" @change="emit('uploadTo', 'cover', $event)" />
            </label>
          </div>
        </el-form-item>
        <el-form-item :label="t('product.video')">
          <div class="media-row">
            <span>{{ form.videoFileId || '—' }}</span>
            <el-button @click="emit('openFilePicker', 'video', 'VIDEO')">{{ t('product.chooseFile') }}</el-button>
            <label v-if="canMedia" class="upload-label">
              {{ t('product.uploadVideo') }}
              <input type="file" accept="video/*" @change="emit('uploadTo', 'video', $event)" />
            </label>
          </div>
        </el-form-item>
      </el-form>

      <el-divider content-position="left">{{ t('product.translations') }}</el-divider>
      <p class="meta">{{ t('common.localeHint') }}</p>
      <div
        v-for="row in translations"
        :key="row.locale"
        class="lang-row"
        :data-locale="row.locale"
      >
        <div class="lang-head">{{ localeName(row.locale) }}</div>
        <el-form label-width="120px">
          <el-form-item :label="t('product.name')">
            <el-input v-model="row.name" class="f-name" />
          </el-form-item>
          <el-form-item :label="t('product.summary')">
            <el-input v-model="row.summary" class="f-summary" />
          </el-form-item>
          <el-form-item :label="t('product.body')">
            <el-input v-model="row.body" type="textarea" :rows="3" class="f-body" />
          </el-form-item>
          <el-form-item :label="t('product.features')">
            <div class="features">
              <div v-for="(feature, index) in row.features" :key="index" class="feature-row">
                <el-input v-model="feature.title" :placeholder="t('product.featureTitle')" class="f-feature-title" />
                <el-input v-model="feature.description" :placeholder="t('product.featureDescription')" class="f-feature-desc" />
                <el-button link type="danger" @click="emit('removeFeature', row, index)">
                  {{ t('product.featureRemove') }}
                </el-button>
              </div>
              <el-button size="small" class="f-feature-add" @click="emit('addFeature', row)">
                {{ t('product.addFeature') }}
              </el-button>
            </div>
          </el-form-item>
        </el-form>
      </div>

      <el-divider content-position="left">{{ t('product.media') }}</el-divider>
      <div v-if="canMedia">
        <div v-for="(entry, index) in media" :key="index" class="media-entry">
          <el-input v-model="entry.fileId" class="f-media-file" style="width: 260px" />
          <el-select v-model="entry.kind" style="width: 130px">
            <el-option :label="t('product.mediaImage')" value="IMAGE" />
            <el-option :label="t('product.mediaVideo')" value="VIDEO" />
          </el-select>
          <el-input v-model="entry.caption" :placeholder="t('product.caption')" class="f-media-caption" style="width: 220px" />
          <el-button @click="emit('openFilePicker', `media:${index}`, 'IMAGE')">{{ t('product.chooseFile') }}</el-button>
          <el-button link @click="emit('moveMedia', index, -1)">↑</el-button>
          <el-button link @click="emit('moveMedia', index, 1)">↓</el-button>
          <el-button link type="danger" @click="emit('removeMedia', index)">{{ t('product.mediaRemove') }}</el-button>
        </div>
        <el-button size="small" class="f-media-add" @click="emit('addMedia')">{{ t('product.addMedia') }}</el-button>
      </div>
      <p v-else class="meta">{{ t('product.media') }}</p>
    </div>
    <template #footer>
      <el-button @click="emit('update:visible', false)">{{ t('common.cancel') }}</el-button>
      <el-button type="primary" class="btn-submit" :loading="saving" @click="emit('submit')">
        {{ editingId ? t('common.save') : t('common.create') }}
      </el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.meta {
  color: var(--vane-color-text-muted);
  font-size: var(--vane-font-size-sm);
}

.dialog-body {
  max-height: 60vh;
  overflow-y: auto;
  padding-inline-end: 8px;
}

.thumb {
  width: 56px;
  height: 40px;
  object-fit: cover;
  border-radius: 4px;
  border: 1px solid var(--vane-color-border);
}

.lang-row {
  border: 1px solid var(--vane-color-border);
  border-radius: var(--vane-radius-sm);
  padding: 10px 12px;
  margin-bottom: 10px;
}

.lang-head {
  font-weight: 600;
  margin-bottom: 8px;
}

.features {
  width: 100%;
}

.feature-row {
  display: flex;
  gap: 8px;
  margin-bottom: 8px;
}

.media-row {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}

.media-entry {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-bottom: 8px;
  flex-wrap: wrap;
}

.upload-label {
  font-size: var(--vane-font-size-sm);
  color: var(--vane-color-brand);
  cursor: pointer;
}
</style>
