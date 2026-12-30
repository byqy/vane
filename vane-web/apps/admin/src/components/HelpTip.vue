<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { guideExamples, helpCommonKeys, helpGuideKey, helpKeys, helpLines, type HelpPage } from '@vane/shared'

/**
 * 页面标题旁的「?」入口。默认只展示简介与编号步骤；
 * 较长的接入指南和示例配置按需展开，避免所有内容一次堆在抽屉里。
 */
const props = defineProps<{ page: HelpPage; title: string }>()

const { t, te, locale } = useI18n()
const visible = ref(false)
const guideOpen = ref(false)
const exampleOpen = ref(false)
const copied = ref(false)

const keys = computed(() => helpKeys(props.page))
const what = computed(() => t(keys.value.what))
const steps = computed(() => helpLines(t(keys.value.steps)))
const openLabel = computed(() => t(helpCommonKeys.open))

const guideKey = computed(() => helpGuideKey(props.page))
// 按当前语言判断存在性（不用全局回退），避免没有指南的页面也渲染板块
const hasGuide = computed(() => te(guideKey.value, locale.value))
const guideLines = computed(() => (hasGuide.value ? helpLines(t(guideKey.value)) : []))
const guideExample = computed(() => (hasGuide.value ? (guideExamples[props.page] ?? '') : ''))

watch(visible, (open) => {
  if (open) {
    guideOpen.value = false
    exampleOpen.value = false
    copied.value = false
  }
})

let copiedTimer: number | null = null

async function copyExample(): Promise<void> {
  try {
    await navigator.clipboard.writeText(guideExample.value)
    copied.value = true
    if (copiedTimer !== null) {
      window.clearTimeout(copiedTimer)
    }
    copiedTimer = window.setTimeout(() => {
      copied.value = false
      copiedTimer = null
    }, 2000)
  } catch {
    // 浏览器不支持剪贴板接口时，代码仍可手动选中复制
  }
}

onBeforeUnmount(() => {
  if (copiedTimer !== null) {
    window.clearTimeout(copiedTimer)
  }
})
</script>

<template>
  <button class="help-tip" type="button" :title="openLabel" :aria-label="openLabel" @click="visible = true">?</button>
  <el-drawer v-model="visible" :title="t(helpCommonKeys.title, { name: title })" size="460px">
    <div class="help-intro">
      <span class="help-intro-label">{{ t(helpCommonKeys.what) }}</span>
      <p class="help-intro-text">{{ what }}</p>
    </div>

    <h4 class="help-section-title">{{ t(helpCommonKeys.steps) }}</h4>
    <ol class="help-steps">
      <li v-for="(line, index) in steps" :key="index">
        <span class="step-no">{{ index + 1 }}</span>
        <span class="step-text">{{ line }}</span>
      </li>
    </ol>

    <div v-if="hasGuide" class="help-guide">
      <button class="disclosure" type="button" :aria-expanded="guideOpen" @click="guideOpen = !guideOpen">
        <span>{{ t(helpCommonKeys.guide) }}</span>
        <svg class="chev" :class="{ open: guideOpen }" viewBox="0 0 12 12" width="12" height="12" aria-hidden="true">
          <path d="M2 4l4 4 4-4" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" />
        </svg>
      </button>

      <div v-if="guideOpen" class="disclosure-body">
        <ul class="guide-list">
          <li v-for="(line, index) in guideLines" :key="index">{{ line }}</li>
        </ul>

        <button class="example-toggle" type="button" :aria-expanded="exampleOpen" @click="exampleOpen = !exampleOpen">
          <span>{{ t('help.example') }}</span>
          <svg class="chev" :class="{ open: exampleOpen }" viewBox="0 0 12 12" width="12" height="12" aria-hidden="true">
            <path d="M2 4l4 4 4-4" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" />
          </svg>
        </button>

        <div v-if="exampleOpen && guideExample" class="code-card">
          <div class="code-toolbar">
            <button class="copy-btn" type="button" :title="t('help.copy')" :aria-label="t('help.copy')" @click="copyExample">
              <svg v-if="!copied" viewBox="0 0 14 14" width="13" height="13" aria-hidden="true">
                <rect x="4.5" y="4.5" width="7" height="8" rx="1.5" fill="none" stroke="currentColor" stroke-width="1.2" />
                <path d="M9.5 3.5V3a1.5 1.5 0 0 0-1.5-1.5H3A1.5 1.5 0 0 0 1.5 3v6A1.5 1.5 0 0 0 3 10.5h.5" fill="none" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" />
              </svg>
              <svg v-else viewBox="0 0 14 14" width="13" height="13" aria-hidden="true">
                <path d="M2.5 7.5l3 3 6-7" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" />
              </svg>
              <span>{{ t('help.copy') }}</span>
            </button>
          </div>
          <pre class="help-example">{{ guideExample }}</pre>
        </div>
      </div>
    </div>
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

.help-intro {
  padding: 12px 14px;
  border-inline-start: 3px solid var(--vane-color-brand);
  border-radius: 8px;
  background: var(--vane-color-bg);
}

.help-intro-label {
  display: block;
  margin-bottom: 6px;
  color: #6b7280;
  font-size: 12px;
}

.help-intro-text {
  margin: 0;
  color: #1f2937;
  font-size: 14px;
  line-height: 1.7;
}

.help-section-title {
  margin: 22px 0 12px;
  color: #111827;
  font-size: 13px;
  font-weight: 500;
}

.help-steps {
  margin: 0;
  padding: 0;
  list-style: none;
}

.help-steps li {
  display: flex;
  align-items: flex-start;
  gap: 10px;
}

.help-steps li + li {
  margin-top: 12px;
}

.step-no {
  flex: none;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  border-radius: 50%;
  background: var(--vane-color-surface-muted);
  color: var(--vane-color-brand);
  font-size: 12px;
}

.step-text {
  color: #374151;
  font-size: 13px;
  line-height: 1.65;
}

.help-guide {
  margin-top: 22px;
  padding-top: 18px;
  border-top: 0.5px solid var(--vane-color-border);
}

.disclosure {
  display: flex;
  width: 100%;
  align-items: center;
  justify-content: space-between;
  padding: 12px 14px;
  border: 0.5px solid var(--vane-color-border);
  border-radius: 8px;
  background: var(--vane-color-surface);
  color: #1f2937;
  font-size: 13px;
  font-weight: 500;
  text-align: start;
  cursor: pointer;
}

.disclosure:hover {
  background: var(--vane-color-bg);
}

.chev {
  flex: none;
  color: #9ca3af;
  transition: transform 0.15s ease;
}

.chev.open {
  transform: rotate(180deg);
}

.disclosure-body {
  padding: 14px 2px 0;
}

.guide-list {
  margin: 0;
  padding-inline-start: 16px;
  color: #4b5563;
  font-size: 12.5px;
  line-height: 1.65;
}

.guide-list li + li {
  margin-top: 8px;
}

.example-toggle {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  margin: 16px 0 0;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--vane-color-brand);
  font-size: 12.5px;
  cursor: pointer;
}

.code-card {
  margin-top: 10px;
  border: 0.5px solid var(--vane-color-border);
  border-radius: 8px;
  background: var(--vane-color-bg);
  overflow: hidden;
}

.code-toolbar {
  display: flex;
  justify-content: flex-end;
  padding: 6px 10px 0;
}

.copy-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 6px;
  border: none;
  border-radius: 5px;
  background: transparent;
  color: #6b7280;
  font-size: 12px;
  cursor: pointer;
}

.copy-btn:hover {
  background: var(--vane-color-surface-muted);
  color: var(--vane-color-brand);
}

.help-example {
  margin: 0;
  padding: 8px 12px 12px;
  color: #1f2937;
  font-family: var(--vane-font-mono);
  font-size: 12px;
  line-height: 1.6;
  overflow-x: auto;
  white-space: pre;
}
</style>
