<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { guideExamples, helpCommonKeys, helpGuideKey, helpKeys, helpLines, type HelpPage } from '@vane/shared'

/**
 * 页面标题旁的「?」入口：点击打开抽屉，说明这个页面是干什么的、怎么用。
 * 文案来自 @vane/shared 的 help.<page>.what / help.<page>.steps（20 种语言）。
 * 部分页面还有第三板块 help.<page>.guide（接入指南，附语言无关的示例代码块）。
 */
const props = defineProps<{ page: HelpPage; title: string }>()

const { t, te, locale } = useI18n()
const visible = ref(false)
const keys = computed(() => helpKeys(props.page))
const what = computed(() => t(keys.value.what))
const steps = computed(() => helpLines(t(keys.value.steps)))
const openLabel = computed(() => t(helpCommonKeys.open))

const guideKey = computed(() => helpGuideKey(props.page))
// 按当前语言判断存在性（不用全局回退），避免没有指南的页面也渲染板块
const hasGuide = computed(() => te(guideKey.value, locale.value))
const guideLines = computed(() => (hasGuide.value ? helpLines(t(guideKey.value)) : []))
const guideExample = computed(() => (hasGuide.value ? (guideExamples[props.page] ?? '') : ''))
</script>

<template>
  <button class="help-tip" type="button" :title="openLabel" :aria-label="openLabel" @click="visible = true">?</button>
  <el-drawer v-model="visible" :title="t(helpCommonKeys.title, { name: title })" size="420px">
    <section class="help-section">
      <h4>{{ t(helpCommonKeys.what) }}</h4>
      <p>{{ what }}</p>
    </section>
    <section class="help-section">
      <h4>{{ t(helpCommonKeys.steps) }}</h4>
      <ul>
        <li v-for="(line, index) in steps" :key="index">{{ line }}</li>
      </ul>
    </section>
    <section v-if="hasGuide" class="help-section">
      <h4>{{ t(helpCommonKeys.guide) }}</h4>
      <ul>
        <li v-for="(line, index) in guideLines" :key="index">{{ line }}</li>
      </ul>
      <pre v-if="guideExample" class="help-example">{{ guideExample }}</pre>
    </section>
  </el-drawer>
</template>

<style scoped>
.help-tip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  margin-inline-start: 6px;
  padding: 0;
  border: 1px solid var(--vane-color-brand);
  border-radius: 50%;
  background: transparent;
  color: var(--vane-color-brand);
  font-size: 12px;
  line-height: 1;
  cursor: pointer;
  vertical-align: middle;
}

.help-tip:hover,
.help-tip:focus-visible {
  background: var(--vane-color-brand);
  color: #fff;
  outline: none;
}

.help-section + .help-section {
  margin-block-start: 20px;
}

.help-section h4 {
  margin: 0 0 8px;
  font-size: 14px;
  color: #111827;
}

.help-section p {
  margin: 0;
  color: #374151;
  line-height: 1.7;
}

.help-section ul {
  margin: 0;
  padding-inline-start: 18px;
  color: #374151;
  line-height: 1.7;
}

.help-section li + li {
  margin-block-start: 6px;
}

.help-example {
  margin: 10px 0 0;
  padding: 10px 12px;
  border-radius: 6px;
  background: var(--el-fill-color-light, #f5f7fa);
  color: #1f2937;
  font-size: 12px;
  line-height: 1.6;
  overflow-x: auto;
  white-space: pre;
}
</style>
