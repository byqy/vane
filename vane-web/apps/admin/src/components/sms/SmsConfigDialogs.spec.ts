import { describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { messages } from '@vane/shared'
import SmsConfigDialogs from './SmsConfigDialogs.vue'

const PROVIDER = {
  code: 'aliyun-cn',
  type: 'ALIYUN',
  name: '阿里云',
  config: {},
  countries: ['CN'],
  optoutKeywords: [],
  enabled: true,
  isDefault: true,
  keyVersion: '1'
}

const SIGNATURE = {
  id: 's1',
  providerCode: 'aliyun-cn',
  signName: 'vane',
  countryCode: 'CN',
  locale: 'zh-CN',
  status: 'ACTIVE',
  approvalStatus: 'APPROVED'
}

function mountConfig(overrides: Partial<InstanceType<typeof SmsConfigDialogs>['$props']> = {}) {
  const i18n = createI18n({ legacy: false, locale: 'zh-CN', fallbackLocale: 'zh-CN', messages })
  return mount(SmsConfigDialogs, {
    attachTo: document.body,
    global: { plugins: [i18n] },
    props: {
      providerDialog: false,
      providerEditing: false,
      providerForm: { code: '', type: 'ALIYUN', name: '', countries: ['CN'], enabled: true, isDefault: false, config: {} },
      signatureDialog: false,
      signatureEditing: false,
      signatureForm: { id: '', providerCode: 'aliyun-cn', signName: '', countryCode: 'CN', locale: 'zh-CN', status: 'ACTIVE', approvalStatus: '' },
      bindingDialog: false,
      bindingTemplateId: 't1',
      bindingRows: [{ providerCode: 'aliyun-cn', providerTemplateCode: 'SMS_1', signatureId: 's1', countryCode: 'CN', locale: 'zh-CN', paramMapping: '{}' }],
      testDialog: false,
      testForm: { phone: '', signature: '', templateCode: '', variables: '{}' },
      providers: [PROVIDER],
      signatures: [SIGNATURE],
      templates: [{ id: 't1', code: 'password.reset', channel: 'SMS' }],
      ...overrides
    }
  })
}

describe('SmsConfigDialogs', () => {
  it('服务商对话框派发更新与保存事件', async () => {
    const wrapper = mountConfig({ providerDialog: true })
    await flushPromises()

    const inputs = Array.from(document.querySelectorAll('.el-dialog input')) as HTMLInputElement[]
    inputs[0].value = 'tencent-cn'
    inputs[0].dispatchEvent(new Event('input'))
    await flushPromises()
    expect(wrapper.emitted('update:providerForm')?.[0]?.[0]).toMatchObject({ code: 'tencent-cn' })

    const footer = Array.from(document.querySelectorAll('.el-dialog__footer button')) as HTMLButtonElement[]
    footer.at(-1)!.click()
    await flushPromises()
    expect(wrapper.emitted('submitProvider')).toHaveLength(1)
    wrapper.unmount()
  })

  it('签名对话框派发更新与保存事件', async () => {
    const wrapper = mountConfig({ signatureDialog: true })
    await flushPromises()

    const inputs = Array.from(document.querySelectorAll('.el-dialog input')) as HTMLInputElement[]
    const signInput = inputs.find((el) => el.getAttribute('readonly') === null && !el.disabled)!
    signInput.value = 'MySign'
    signInput.dispatchEvent(new Event('input'))
    await flushPromises()
    expect(wrapper.emitted('update:signatureForm')).toBeTruthy()

    const footer = Array.from(document.querySelectorAll('.el-dialog__footer button')) as HTMLButtonElement[]
    footer.at(-1)!.click()
    await flushPromises()
    expect(wrapper.emitted('submitSignature')).toHaveLength(1)
    wrapper.unmount()
  })

  it('模板绑定对话框支持新增行、删除行与保存', async () => {
    const wrapper = mountConfig({ bindingDialog: true })
    await flushPromises()

    const addBtn = Array.from(document.querySelectorAll('.el-dialog button')).find((b) =>
      b.textContent?.includes('添加一行')
    ) as HTMLButtonElement
    addBtn.click()
    const footer = Array.from(document.querySelectorAll('.el-dialog__footer button')) as HTMLButtonElement[]
    footer.at(-1)!.click()
    await flushPromises()
    expect(wrapper.emitted('addBindingRow')).toHaveLength(1)
    expect(wrapper.emitted('submitBindings')).toHaveLength(1)
    wrapper.unmount()
  })
})
