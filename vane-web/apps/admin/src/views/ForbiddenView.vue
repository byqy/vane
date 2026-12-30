<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'

const { t } = useI18n()
const router = useRouter()
</script>

<template>
  <el-card class="forbidden-card">
    <el-result icon="warning" title="403" :sub-title="t('errors.forbidden')">
      <template #extra>
        <el-button type="primary" @click="router.push('/')">{{ t('common.back') }}</el-button>
      </template>
    </el-result>
  </el-card>
</template>

<style scoped>
.forbidden-card {
  max-width: 560px;
  margin: 48px auto;
}
</style>
