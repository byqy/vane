import { describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { messages } from '@vane/shared'
import SmsCampaignDialogs from './SmsCampaignDialogs.vue'

function mountDialogs(overrides: Partial<InstanceType<typeof SmsCampaignDialogs>['$props']> = {}) {
  const i18n = createI18n({ legacy: false, locale: 'zh-CN', fallbackLocale: 'zh-CN', messages })
  return mount(SmsCampaignDialogs, {
    attachTo: document.body,
    global: { plugins: [i18n] },
    props: {
      campaignDialog: false,
      campaignForm: {
        name: '双十一',
        templateId: 't1',
        providerCode: 'aliyun-cn',
        locale: 'zh-CN',
        throttlePerSecond: 100,
        dailyLimit: undefined,
        budgetAmount: undefined
      },
      templates: [{ id: 't1', code: 'password.reset', channel: 'SMS' }],
      providers: [
        {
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
      ],
      importDialog: false,
      importPreview: null,
      recipientsDialog: false,
      recipientsLoading: false,
      recipients: { items: [], page: { number: 0, size: 20, total: 0 } },
      ...overrides
    }
  })
}

describe('SmsCampaignDialogs', () => {
  it('创建群发对话框渲染表单并派发更新与提交事件', async () => {
    const wrapper = mountDialogs({ campaignDialog: true })
    await flushPromises()

    const input = document.querySelector('.el-dialog input') as HTMLInputElement
    expect(input.value).toBe('双十一')
    input.value = '年末活动'
    input.dispatchEvent(new Event('input'))
    await flushPromises()

    expect(wrapper.emitted('update:campaignForm')?.[0]?.[0]).toMatchObject({ name: '年末活动' })

    const buttons = Array.from(document.querySelectorAll('.el-dialog__footer button')) as HTMLButtonElement[]
    buttons.at(-1)!.click()
    await flushPromises()
    expect(wrapper.emitted('submitCampaign')).toHaveLength(1)
    wrapper.unmount()
  })

  it('导入对话框展示预校验结果与错误行并支持预览/确认', async () => {
    const wrapper = mountDialogs({
      importDialog: true,
      importPreview: {
        total: 3,
        valid: 1,
        invalid: 1,
        duplicates: 0,
        optedOut: 1,
        errors: [{ line: 2, phone: 'bad', errorCode: 'SMS.NUMBER.INVALID' }]
      }
    })
    await flushPromises()

    expect(document.body.textContent).toContain('SMS.NUMBER.INVALID')
    const previewBtn = Array.from(document.querySelectorAll('.el-dialog button')).find((b) =>
      b.textContent?.includes('预校验')
    ) as HTMLButtonElement
    previewBtn.click()
    const footer = Array.from(document.querySelectorAll('.el-dialog__footer button')) as HTMLButtonElement[]
    footer.at(-1)!.click()
    await flushPromises()

    expect(wrapper.emitted('previewImport')).toHaveLength(1)
    expect(wrapper.emitted('confirmImport')).toHaveLength(1)
    wrapper.unmount()
  })

  it('收件人对话框渲染记录与空态', async () => {
    const wrapper = mountDialogs({
      recipientsDialog: true,
      recipients: {
        items: [
          {
            id: 'r1',
            phoneE164: '+8613800138000',
            countryCode: 'CN',
            paramsJson: '{}',
            status: 'SENT',
            errorCode: null,
            attempts: 1,
            sentAt: '2026-10-20T10:00:00Z'
          }
        ],
        page: { number: 0, size: 20, total: 1 }
      }
    })
    await flushPromises()

    expect(document.body.textContent).toContain('+8613800138000')
    expect(document.body.textContent).toContain('SENT')
    wrapper.unmount()
  })
})
