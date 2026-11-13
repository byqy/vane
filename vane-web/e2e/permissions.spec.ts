import { expect, test } from '@playwright/test'
import { login, NOTICES_PATH } from './helpers'

test('未登录访问受保护页被送回登录页并保留原跳转地址', async ({ page }) => {
  await page.goto(NOTICES_PATH)
  await expect(page).toHaveURL(/\/admin\/login\?redirect=/)
  await expect(page).toHaveURL(/content%2Fnotice|content\/notice/)
})

test('管理员登录后菜单按权限渲染，退出后会话不可恢复', async ({ page }) => {
  await login(page)
  // 菜单由 /auth/me 返回的权限项生成；超级管理员应包含系统管理下的用户管理
  await expect(page.locator('.el-menu--vertical').first()).toContainText('用户管理')

  await page.getByRole('button', { name: '退出', exact: true }).click()
  await expect(page).toHaveURL(/\/admin\/login/)
  await page.goto(NOTICES_PATH)
  await expect(page).toHaveURL(/\/admin\/login/)
})
