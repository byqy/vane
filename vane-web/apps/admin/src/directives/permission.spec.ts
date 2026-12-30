import { beforeEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import { defineComponent } from 'vue'

const canMock = vi.fn<(code: string) => boolean>()

vi.mock('../stores/auth', () => ({
  useAuthStore: () => ({ can: canMock })
}))

import { permissionDirective } from './permission'

describe('v-permission directive', () => {
  beforeEach(() => {
    canMock.mockReset()
  })

  it('有权限时保留元素', () => {
    canMock.mockReturnValue(true)
    const Comp = defineComponent({
      template: '<div><button v-permission="\'system:user:create\'">新建</button></div>'
    })
    const wrapper = mount(Comp, {
      global: { directives: { permission: permissionDirective } }
    })
    expect(wrapper.find('button').exists()).toBe(true)
  })

  it('无权限时移除元素', () => {
    canMock.mockReturnValue(false)
    const Comp = defineComponent({
      template: '<div><button v-permission="\'system:user:delete\'">删除</button></div>'
    })
    const wrapper = mount(Comp, {
      global: { directives: { permission: permissionDirective } }
    })
    expect(wrapper.find('button').exists()).toBe(false)
  })

  it('传入数组时任一权限通过即保留', () => {
    canMock.mockImplementation((code) => code === 'b')
    const Comp = defineComponent({
      template: '<div><button v-permission="[\'a\', \'b\']">操作</button></div>'
    })
    const wrapper = mount(Comp, {
      global: { directives: { permission: permissionDirective } }
    })
    expect(wrapper.find('button').exists()).toBe(true)
  })
})
