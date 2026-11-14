import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { messages } from '@vane/shared'

const { getMock, postMock, patchMock, deleteMock } = vi.hoisted(() => ({
  getMock: vi.fn(),
  postMock: vi.fn(),
  patchMock: vi.fn(),
  deleteMock: vi.fn()
}))

vi.mock('@vane/shared', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@vane/shared')>()
  return {
    ...actual,
    http: { get: getMock, post: postMock, patch: patchMock, delete: deleteMock }
  }
})

vi.mock('../stores/auth', () => ({
  useAuthStore: () => ({ can: () => true })
}))

import SerialRulesView from './SerialRulesView.vue'

const RULES = [
  {
    id: 'r1',
    ruleCode: 'page.code',
    pattern: 'PG{YYYY}{MM}{seq:4}',
    resetPeriod: 'MONTH',
    lastValue: 3,
    lastResetAt: null,
    version: 1,
    updatedAt: '2026-11-14T00:00:00Z'
  }
]

function mountView() {
  const i18n = createI18n({ legacy: false, locale: 'zh-CN', fallbackLocale: 'zh-CN', messages })
  return mount(SerialRulesView, { attachTo: document.body, global: { plugins: [i18n] } })
}

function buttonByText(wrapper: ReturnType<typeof mountView>, text: string) {
  return wrapper.findAll('button').find((button) => button.text().includes(text))
}

function footerButtons(): HTMLButtonElement[] {
  return Array.from(document.querySelectorAll('.el-dialog__footer button')) as HTMLButtonElement[]
}

describe('SerialRulesView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('渲染规则列表并把重置周期翻译成中文', async () => {
    getMock.mockResolvedValue({ data: RULES })
    const wrapper = mountView()
    await flushPromises()

    expect(getMock).toHaveBeenCalledWith('/admin/serial-rules')
    expect(wrapper.text()).toContain('page.code')
    expect(wrapper.text()).toContain('PG{YYYY}{MM}{seq:4}')
    expect(wrapper.text()).toContain('每月')
    wrapper.unmount()
  })

  it('预览只读不消耗序列，取号调用 next 并刷新列表', async () => {
    getMock.mockImplementation((url: string) => {
      if (url.endsWith('/preview')) {
        return Promise.resolve({ data: { value: 'PG2026110004' } })
      }
      return Promise.resolve({ data: RULES })
    })
    postMock.mockResolvedValue({ data: { value: 'PG2026110004' } })
    const wrapper = mountView()
    await flushPromises()

    await buttonByText(wrapper, '预览')!.trigger('click')
    await flushPromises()
    expect(getMock).toHaveBeenCalledWith('/admin/serial-rules/page.code/preview')
    expect(wrapper.text()).toContain('结果：PG2026110004')

    await buttonByText(wrapper, '取号')!.trigger('click')
    await flushPromises()
    expect(postMock).toHaveBeenCalledWith('/admin/serial-rules/page.code/next', {})
    wrapper.unmount()
  })

  it('新建规则提交编码、模板与重置周期', async () => {
    getMock.mockResolvedValue({ data: RULES })
    postMock.mockResolvedValue({ data: {} })
    const wrapper = mountView()
    await flushPromises()

    await buttonByText(wrapper, '新建')!.trigger('click')
    await flushPromises()

    const inputs = document.querySelectorAll('.el-dialog input') as NodeListOf<HTMLInputElement>
    inputs[0].value = 'order.code'
    inputs[0].dispatchEvent(new Event('input'))
    inputs[1].value = 'SO{YYYY}{seq:6}'
    inputs[1].dispatchEvent(new Event('input'))
    await flushPromises()
    footerButtons().at(-1)!.click()
    await flushPromises()

    expect(postMock).toHaveBeenCalledWith('/admin/serial-rules', {
      ruleCode: 'order.code',
      pattern: 'SO{YYYY}{seq:6}',
      resetPeriod: 'NONE'
    })
    wrapper.unmount()
  })
})
