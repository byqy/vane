<script setup lang="ts">
import { useI18n } from 'vue-i18n'

export interface ProductAdminFileView {
  id: string
  name: string
  mime: string
  size: number
  visibility: string
  createdAt: string
}

defineProps<{
  visible: boolean
  loading: boolean
  files: ProductAdminFileView[]
  keyword: string
  fileKind: 'IMAGE' | 'VIDEO'
}>()

const emit = defineEmits<{
  'update:visible': [value: boolean]
  'update:keyword': [value: string]
  refresh: []
  pick: [file: ProductAdminFileView]
  upload: [event: Event]
}>()

const { t } = useI18n()
</script>

<template>
  <el-dialog
    :model-value="visible"
    :title="t('files.title')"
    width="720px"
    @update:model-value="emit('update:visible', $event)"
  >
    <div class="media-row">
      <el-input
        :model-value="keyword"
        :placeholder="t('common.search')"
        style="width: 220px"
        @update:model-value="emit('update:keyword', $event)"
      />
      <el-button @click="emit('refresh')">{{ t('common.refresh') }}</el-button>
      <label class="upload-label">
        {{ t('files.upload') }}
        <input type="file" :accept="fileKind === 'VIDEO' ? 'video/*' : 'image/*'" @change="emit('upload', $event)" />
      </label>
    </div>
    <el-table v-loading="loading" :data="files" stripe height="320">
      <el-table-column prop="name" :label="t('files.name')" min-width="200" />
      <el-table-column prop="mime" :label="t('files.mime')" width="180" />
      <el-table-column :label="t('common.actions')" width="120">
        <template #default="{ row }">
          <el-button link type="primary" @click="emit('pick', row)">{{ t('product.chooseFile') }}</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-if="!loading && files.length === 0" :description="t('common.empty')" />
  </el-dialog>
</template>

<style scoped>
.media-row {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}

.upload-label {
  font-size: var(--vane-font-size-sm);
  color: var(--vane-color-brand);
  cursor: pointer;
}
</style>
