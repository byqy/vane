import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { messages } from '@vane/shared'

const mocks = vi.hoisted(() => ({
  signIn: vi.fn(),
  register: vi.fn(),
  resetPassword: vi.fn(),
  sendSmsCode: vi.fn(),
  push: vi.fn(),
  route: { query: {} as Record<string, string>, params: {} as Record<string, string> }
}))

vi.mock('../api', () => ({
  register: mocks.register,
  resetPassword: mocks.resetPassword,
  sendSmsCode: mocks.sendSmsCode,
  login: vi.fn(),
  logout: vi.fn(),
  restoreSession: vi.fn()
}))

vi.mock('../session', () => ({
  portalSession: {
    current: { value: null },
    bootstrap: vi.fn(),
    signIn: mocks.signIn,
    signOut: vi.fn()
  }
}))

vi.mock('vue-router', () => ({
  useRoute: () => mocks.route,
  useRouter: () => ({ push: mocks.push })
}))

import LoginView from './LoginView.vue'
import RegisterView from './RegisterView.vue'
import ForgotPasswordView from './ForgotPasswordView.vue'
import ErrorView from './ErrorView.vue'

function mountView(component: typeof LoginView) {
  const i18n = createI18n({ legacy: false, locale: 'zh-CN', fallbackLocale: 'zh-CN', messages })
  return mount(component, {
    global: { plugins: [i18n], stubs: { RouterLink: { template: '<a><slot /></a>' } } }
  })
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.route.query = {}
  mocks.route.params = {}
})

describe('门户账号页面', () => {
  it('登录页提交凭据并跳转，会话过期时给出提示', async () => {
    mocks.route.query = { reason: 'expired' }
    const wrapper = mountView(LoginView)
    expect(wrapper.text()).toContain('登录已过期，请重新登录')

    await wrapper.find('#login-user').setValue('alice')
    await wrapper.find('#login-pass').setValue('Secret@123')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(mocks.signIn).toHaveBeenCalledWith('alice', 'Secret@123', true)
    expect(mocks.push).toHaveBeenCalledWith('/zh-CN')
  })

  it('登录失败展示后端返回的 detail', async () => {
    mocks.signIn.mockRejectedValueOnce({
      response: { data: { detail: '用户名或密码错误', code: 'AUTH.LOGIN.FAILED' } },
      isAxiosError: true
    })
    const wrapper = mountView(LoginView)
    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(wrapper.text()).toContain('用户名或密码错误')
  })

  it('注册页发送验证码并提交注册请求', async () => {
    const wrapper = mountView(RegisterView)
    await wrapper.find('#reg-user').setValue('bob')
    await wrapper.find('#reg-pass').setValue('Portal@123')
    await wrapper.find('#reg-phone').setValue('13800138000')
    await wrapper.find('#reg-code').setValue('123456')

    await wrapper.findAll('button')[0].trigger('click')
    await flushPromises()
    expect(mocks.sendSmsCode).toHaveBeenCalledWith('REGISTER', '13800138000', 'zh-CN')
    expect(wrapper.text()).toContain('验证码已发送')

    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(mocks.register).toHaveBeenCalledWith(expect.objectContaining({
      username: 'bob', phone: '13800138000', code: '123456', locale: 'zh-CN'
    }))
    expect(mocks.push).toHaveBeenCalledWith('/zh-CN/login')
  })

  it('注册页标注必填字段，并允许手机号与验证码留空提交', async () => {
    const wrapper = mountView(RegisterView)
    const required = wrapper.findAll('.auth-required')
    expect(required).toHaveLength(2)
    expect(required[0].attributes('aria-label')).toBe('必填')
    expect(wrapper.findAll('.auth-optional')).toHaveLength(2)
    expect((wrapper.find('#reg-user').element as HTMLInputElement).required).toBe(true)
    expect((wrapper.find('#reg-pass').element as HTMLInputElement).required).toBe(true)
    expect((wrapper.find('#reg-phone').element as HTMLInputElement).required).toBe(false)
    expect((wrapper.find('#reg-code').element as HTMLInputElement).disabled).toBe(true)
    expect(wrapper.findAll('button')[0].attributes('disabled')).toBeDefined()

    await wrapper.find('#reg-user').setValue('carol')
    await wrapper.find('#reg-pass').setValue('Portal@123')
    await wrapper.find('form').trigger('submit')
    await flushPromises()

    expect(mocks.register).toHaveBeenCalledWith({
      username: 'carol',
      password: 'Portal@123',
      phone: undefined,
      code: undefined,
      email: undefined,
      locale: 'zh-CN'
    })
    expect(mocks.push).toHaveBeenCalledWith('/zh-CN/login')
  })

  it('填写手机号后验证码输入与发送按钮启用', async () => {
    const wrapper = mountView(RegisterView)
    await wrapper.find('#reg-phone').setValue('13800138000')
    expect((wrapper.find('#reg-code').element as HTMLInputElement).disabled).toBe(false)
    expect(wrapper.findAll('button')[0].attributes('disabled')).toBeUndefined()
  })

  it('找回密码页提交重置请求', async () => {
    const wrapper = mountView(ForgotPasswordView)
    await wrapper.find('#forgot-user').setValue('bob')
    await wrapper.find('#forgot-phone').setValue('13800138000')
    await wrapper.find('#forgot-code').setValue('654321')
    await wrapper.find('#forgot-pass').setValue('NewPass@456')

    await wrapper.find('form').trigger('submit')
    await flushPromises()
    expect(mocks.resetPassword).toHaveBeenCalledWith({
      username: 'bob', phone: '13800138000', code: '654321', newPassword: 'NewPass@456'
    })
    expect(mocks.push).toHaveBeenCalledWith('/zh-CN/login')
  })

  it('错误页按 code 展示不同标题', async () => {
    mocks.route.params = { code: '403' }
    const forbidden = mountView(ErrorView)
    expect(forbidden.text()).toContain('无访问权限')
    expect(forbidden.text()).toContain('403')

    mocks.route.params = { code: 'maintenance' }
    const maintenance = mountView(ErrorView)
    expect(maintenance.text()).toContain('网站维护中')

    mocks.route.params = { code: '404' }
    const notFound = mountView(ErrorView)
    expect(notFound.text()).toContain('页面不存在')
  })
})
