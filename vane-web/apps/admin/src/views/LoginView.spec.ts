import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { messages } from '@vane/shared'

const { loginMock, replaceMock, routeQuery } = vi.hoisted(() => ({
  loginMock: vi.fn(),
  replaceMock: vi.fn(),
  routeQuery: {} as Record<string, string>
}))

vi.mock('../stores/auth', () => ({
  useAuthStore: () => ({ login: loginMock })
}))

vi.mock('vue-router', () => ({
  useRoute: () => ({ query: routeQuery }),
  useRouter: () => ({ replace: replaceMock })
}))

import LoginView from './LoginView.vue'

function mountLogin(locale: 'zh-CN' | 'en' = 'zh-CN') {
  const i18n = createI18n({ legacy: false, locale, fallbackLocale: 'zh-CN', messages })
  return mount(LoginView, { global: { plugins: [i18n] } })
}

describe('LoginView', () => {
  beforeEach(() => {
    localStorage.clear()
    for (const key of Object.keys(routeQuery)) {
      delete routeQuery[key]
    }
    loginMock.mockReset()
    replaceMock.mockReset()
  })

  it('按语言渲染标题与按钮文案', () => {
    expect(mountLogin('zh-CN').text()).toContain('vane 管理后台')
    expect(mountLogin('en').text()).toContain('vane Admin')
  })

  it('登录前可切换语言：渲染语言下拉并随 i18n 更新', async () => {
    const i18n = createI18n({ legacy: false, locale: 'zh-CN', fallbackLocale: 'zh-CN', messages })
    const wrapper = mount(LoginView, { global: { plugins: [i18n] } })
    expect(wrapper.find('.el-select').exists()).toBe(true)

    i18n.global.locale.value = 'ja'
    await flushPromises()
    expect(wrapper.text()).toContain('vane 管理画面')
  })

  it('登录按钮是原生 submit，表单提交可触发登录（回车生效）', async () => {
    loginMock.mockResolvedValue(undefined)
    const wrapper = mountLogin()
    const submitButton = wrapper.findAll('button').find((button) => button.text().includes('登'))
    expect(submitButton!.attributes('type')).toBe('submit')

    await wrapper.find('input[autocomplete="username"]').setValue('admin')
    await wrapper.find('input[autocomplete="current-password"]').setValue('Secret@123')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(loginMock).toHaveBeenCalledWith('admin', 'Secret@123', true)
  })

  it('提交成功后跳转', async () => {
    loginMock.mockResolvedValue(undefined)
    const wrapper = mountLogin()
    await wrapper.find('input[autocomplete="username"]').setValue('admin')
      await wrapper.find('input[autocomplete="current-password"]').setValue('Secret@123')
    await wrapper.find('button').trigger('click')
    await flushPromises()

    expect(loginMock).toHaveBeenCalledWith('admin', 'Secret@123', true)
    expect(replaceMock).toHaveBeenCalled()
  })

  it('失败时展示 Problem Details 与错误码', async () => {
    loginMock.mockRejectedValue({
      isAxiosError: true,
      response: {
        data: { type: '/problems/auth-required', title: '需要登录', status: 401, detail: '用户名或密码错误', code: 'AUTH.LOGIN.FAILED' }
      }
    })
    const wrapper = mountLogin()
    await wrapper.find('button').trigger('click')
    await flushPromises()

    const text = wrapper.text()
    expect(text).toContain('用户名或密码错误')
    expect(text).toContain('AUTH.LOGIN.FAILED')
  })

  it('取消保持登录时提交 false 且不记住用户名', async () => {
    loginMock.mockResolvedValue(undefined)
    const wrapper = mountLogin()
    await wrapper.find('input[autocomplete="username"]').setValue('ops')
    await wrapper.find('input[autocomplete="current-password"]').setValue('Secret@123')
    await wrapper.find('input[type="checkbox"]').setValue(false)
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(loginMock).toHaveBeenCalledWith('ops', 'Secret@123', false)
    expect(localStorage.getItem('vane.lastUsername')).toBeNull()
    wrapper.unmount()
  })

  it('保持登录时记住用户名，下次自动填充并支持切换账号', async () => {
    loginMock.mockResolvedValue(undefined)
    const first = mountLogin()
    await first.find('input[autocomplete="current-password"]').setValue('Secret@123')
    await first.find('form').trigger('submit')
    await flushPromises()
    expect(localStorage.getItem('vane.lastUsername')).toBe('admin')
    first.unmount()

    const second = mountLogin()
    expect((second.find('input[autocomplete="username"]').element as HTMLInputElement).value).toBe('admin')
    expect(second.text()).toContain('上次登录：admin')
    await second.find('.login-link').trigger('click')
    expect((second.find('input[autocomplete="username"]').element as HTMLInputElement).value).toBe('')
    expect(localStorage.getItem('vane.lastUsername')).toBeNull()
    second.unmount()
  })

  it('会话过期时显示提示', () => {
    routeQuery.reason = 'expired'
    expect(mountLogin().text()).toContain('登录已过期，请重新登录')
  })
})







