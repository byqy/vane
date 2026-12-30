import { describe, expect, it } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { createI18n } from 'vue-i18n'
import { messages } from '@vane/shared'
import MailProviderDialog from './MailProviderDialog.vue'

describe('MailProviderDialog', () => {
  it('渲染服务商表单并派发字段更新与保存', async () => {
    const i18n = createI18n({ legacy: false, locale: 'zh-CN', fallbackLocale: 'zh-CN', messages })
    const wrapper = mount(MailProviderDialog, {
      attachTo: document.body,
      global: { plugins: [i18n] },
      props: {
        visible: true,
        editingCode: null,
        form: {
          code: '',
          name: '',
          host: 'smtp.example.com',
          port: 587,
          tlsMode: 'STARTTLS',
          username: '',
          password: '',
          fromAddress: 'no-reply@example.com',
          fromName: 'vane',
          enabled: true,
          isDefault: false,
          dailyLimit: 500,
          timeoutMs: 10000
        }
      }
    })
    await flushPromises()

    const inputs = Array.from(document.querySelectorAll('.el-dialog input')) as HTMLInputElement[]
    inputs[0].value = 'smtp-main'
    inputs[0].dispatchEvent(new Event('input'))
    await flushPromises()

    expect(wrapper.emitted('update:form')?.[0]?.[0]).toMatchObject({ code: 'smtp-main' })

    const buttons = Array.from(document.querySelectorAll('.el-dialog__footer button')) as HTMLButtonElement[]
    buttons.at(-1)!.click()
    await flushPromises()
    expect(wrapper.emitted('submit')).toHaveLength(1)
    wrapper.unmount()
  })
})
