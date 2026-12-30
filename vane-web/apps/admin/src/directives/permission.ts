import type { Directive } from 'vue'
import { useAuthStore } from '../stores/auth'

/**
 * 按钮级权限指令（docs/08 §3）：无权时移除 DOM 节点。
 * 用法：v-permission="'system:user:create'" 或 v-permission="['a', 'b']"（满足任一即可）。
 */
export const permissionDirective: Directive<HTMLElement, string | string[]> = {
  mounted(el, binding) {
    apply(el, binding.value)
  },
  updated(el, binding) {
    apply(el, binding.value)
  }
}

function apply(el: HTMLElement, value: string | string[] | undefined): void {
  if (!value) return
  const auth = useAuthStore()
  const required = Array.isArray(value) ? value : [value]
  const allowed = required.some((code) => auth.can(code))
  if (!allowed && el.parentNode) {
    el.parentNode.removeChild(el)
  }
}
