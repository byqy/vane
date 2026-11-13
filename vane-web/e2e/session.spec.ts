import { expect, test } from '@playwright/test'
import { login } from './helpers'

test('刷新页面后靠 refresh Cookie 免密恢复会话', async ({ page }) => {
  await login(page)
  await expect(page.getByRole('button', { name: '退出', exact: true })).toBeVisible()

  // access 只存内存；整页刷新必须靠 HttpOnly Refresh Cookie 静默续期
  await page.reload()
  await expect(page).not.toHaveURL(/\/admin\/login/, { timeout: 20_000 })
  await expect(page.getByRole('button', { name: '退出', exact: true })).toBeVisible()
  await expect(page.getByText('用户管理', { exact: true }).first()).toBeAttached()
})
