import { describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { messages } from '@vane/shared'

const pushMock = vi.fn()

vi.mock('vue-router', () => ({
  useRouter: () => ({ push: pushMock })
}))

import ForbiddenView from './ForbiddenView.vue'

describe('ForbiddenView', () => {
  it('展示 403 提示并支持返回首页', async () => {
    const i18n = createI18n({ legacy: false, locale: 'zh-CN', fallbackLocale: 'zh-CN', messages })
    const wrapper = mount(ForbiddenView, { global: { plugins: [i18n] } })
    await flushPromises()

    expect(wrapper.text()).toContain('403')
    await wrapper.find('button').trigger('click')
    expect(pushMock).toHaveBeenCalledWith('/')
  })
})
