import { expect, test } from '@playwright/test'
import { LOGIN_PATH, login } from './helpers'

test('错误密码给出错误提示，正确密码可登录并退出', async ({ page }) => {
  await page.goto(LOGIN_PATH)
  await expect(page.getByRole('heading', { name: 'vane 管理后台' })).toBeVisible()

  // 用不存在的用户名，避免累计真实账号的登录失败次数触发锁定
  await page.locator('input[autocomplete="username"]').fill('e2e-no-such-user')
  await page.locator('input[autocomplete="current-password"]').fill('definitely-wrong')
  await page.locator('button[type="submit"]').click()
  await expect(page.locator('.el-alert--error')).toBeVisible()
  await expect(page).toHaveURL(/\/admin\/login/)

  await login(page)
  await page.getByRole('button', { name: '退出', exact: true }).click()
  await expect(page).toHaveURL(/\/admin\/login/)
})
