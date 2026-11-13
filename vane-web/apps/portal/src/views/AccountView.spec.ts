import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { messages } from '@vane/shared'

const m = vi.hoisted(() => ({
  fetchSessions: vi.fn(),
  fetchMfaStatus: vi.fn(),
  fetchMe: vi.fn(),
  changePassword: vi.fn(),
  savePreferences: vi.fn(),
  revokeSession: vi.fn(),
  closeAccount: vi.fn(),
  bootstrap: vi.fn(),
  signOut: vi.fn(),
  replace: vi.fn(),
  setLocale: vi.fn(),
  current: {
    value: null as null | { id: string; username: string; roles: string[]; locale: string | null; timezone: string | null }
  }
}))

vi.mock('../api', () => ({
  fetchSessions: m.fetchSessions,
  fetchMfaStatus: m.fetchMfaStatus,
  fetchMe: m.fetchMe,
  changePassword: m.changePassword,
  savePreferences: m.savePreferences,
  revokeSession: m.revokeSession,
  closeAccount: m.closeAccount
}))

vi.mock('../session', () => ({
  portalSession: {
    current: m.current,
    bootstrap: m.bootstrap,
    signOut: m.signOut,
    refreshMe: vi.fn().mockResolvedValue(undefined),
    signIn: vi.fn()
  }
}))

vi.mock('../i18n', () => ({ setLocale: m.setLocale }))
vi.mock('vue-router', () => ({ useRouter: () => ({ replace: m.replace }) }))

import AccountView from './AccountView.vue'

const SESSIONS = [
  {
    familyId: 'f1', clientType: 'WEB', deviceId: 'd1', userAgent: 'Chrome on Windows',
    ip: '127.0.0.1', issuedAt: '2026-11-13T02:00:00Z', expiresAt: '2026-11-20T02:00:00Z', current: true
  },
  {
    familyId: 'f2', clientType: 'WEB', deviceId: 'd2', userAgent: 'Safari on iPhone',
    ip: '10.0.0.2', issuedAt: '2026-11-12T02:00:00Z', expiresAt: '2026-11-19T02:00:00Z', current: false
  }
]

function mountView() {
  const i18n = createI18n({ legacy: false, locale: 'zh-CN', fallbackLocale: 'zh-CN', messages })
  return mount(AccountView, { global: { plugins: [i18n] } })
}

describe('portal AccountView', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    m.current.value = {
      id: 'u1', username: 'portal-demo', roles: ['PORTAL_MEMBER'], locale: 'zh-CN', timezone: 'Asia/Shanghai'
    }
    m.bootstrap.mockResolvedValue(undefined)
    m.fetchSessions.mockResolvedValue(SESSIONS)
    m.fetchMfaStatus.mockResolvedValue(false)
    m.changePassword.mockResolvedValue(undefined)
    m.savePreferences.mockResolvedValue(undefined)
    m.revokeSession.mockResolvedValue(undefined)
    m.closeAccount.mockResolvedValue(undefined)
    m.signOut.mockResolvedValue(undefined)
    m.replace.mockResolvedValue(undefined)
  })

  it('渲染五个板块、账号资料与会话列表', async () => {
    const wrapper = mountView()
    await flushPromises()
    const text = wrapper.text()
    expect(text).toContain('个人中心')
    expect(text).toContain('账号资料')
    expect(text).toContain('安全设置')
    expect(text).toContain('偏好设置')
    expect(text).toContain('会话与设备')
    expect(text).toContain('隐私与数据')
    expect(text).toContain('portal-demo')
    expect(text).toContain('Chrome on Windows')
    expect(text).toContain('当前设备')
    expect(m.fetchSessions).toHaveBeenCalledOnce()
  })

  it('未登录时跳到同语言登录页并保留跳转地址', async () => {
    m.current.value = null
    mountView()
    await flushPromises()
    expect(m.replace).toHaveBeenCalledWith('/zh-CN/login?redirect=%2Fzh-CN%2Faccount')
    expect(m.fetchSessions).not.toHaveBeenCalled()
  })

  it('两次新密码不一致时不调用改密接口', async () => {
    const wrapper = mountView()
    await flushPromises()
    await wrapper.find('#account-current').setValue('Old@123')
    await wrapper.find('#account-new').setValue('New@123')
    await wrapper.find('#account-confirm').setValue('Other@123')
    await wrapper.findAll('form')[0].trigger('submit')
    await flushPromises()
    expect(m.changePassword).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('两次输入的新密码不一致')
  })

  it('改密成功后清空表单并提示已保存', async () => {
    const wrapper = mountView()
    await flushPromises()
    await wrapper.find('#account-current').setValue('Old@123')
    await wrapper.find('#account-new').setValue('New@123')
    await wrapper.find('#account-confirm').setValue('New@123')
    await wrapper.findAll('form')[0].trigger('submit')
    await flushPromises()
    expect(m.changePassword).toHaveBeenCalledWith('Old@123', 'New@123')
    expect(wrapper.text()).toContain('已保存')
    expect((wrapper.find('#account-new').element as HTMLInputElement).value).toBe('')
  })

  it('保存偏好会切换语言并同步 URL', async () => {
    const wrapper = mountView()
    await flushPromises()
    await wrapper.find('#account-locale').setValue('en')
    await wrapper.findAll('form')[1].trigger('submit')
    await flushPromises()
    expect(m.savePreferences).toHaveBeenCalledWith({ locale: 'en', timezone: 'Asia/Shanghai' })
    expect(m.setLocale).toHaveBeenCalledWith('en')
    expect(m.replace).toHaveBeenCalledWith('/en/account')
  })

  it('退出其他设备只从列表移除，退出当前设备会登出', async () => {
    const wrapper = mountView()
    await flushPromises()
    const buttons = wrapper.findAll('.session-revoke')
    await buttons[1].trigger('click')
    await flushPromises()
    expect(m.revokeSession).toHaveBeenCalledWith('f2')
    expect(wrapper.text()).not.toContain('Safari on iPhone')
    expect(m.signOut).not.toHaveBeenCalled()

    await wrapper.findAll('.session-revoke')[0].trigger('click')
    await flushPromises()
    expect(m.revokeSession).toHaveBeenCalledWith('f1')
    expect(m.signOut).toHaveBeenCalled()
    expect(m.replace).toHaveBeenCalledWith('/zh-CN/login')
  })

  it('注销需用户名与密码双重确认，成功后清理登录态', async () => {
    const wrapper = mountView()
    await flushPromises()
    const closeButton = wrapper.find('.auth-button--danger')
    expect((closeButton.element as HTMLButtonElement).disabled).toBe(true)
    await wrapper.find('#account-close-pass').setValue('Portal@123')
    await wrapper.find('#account-close-name').setValue('wrong-name')
    expect((wrapper.find('.auth-button--danger').element as HTMLButtonElement).disabled).toBe(true)
    await wrapper.find('#account-close-name').setValue('portal-demo')
    expect((wrapper.find('.auth-button--danger').element as HTMLButtonElement).disabled).toBe(false)

    await wrapper.find('.close-form').trigger('submit')
    await flushPromises()
    expect(m.closeAccount).toHaveBeenCalledWith('Portal@123')
    expect(m.signOut).toHaveBeenCalled()
    expect(m.replace).toHaveBeenCalledWith('/zh-CN/login')
  })
})
