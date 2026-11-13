import { expect, type Page } from '@playwright/test'
import { readRuntime } from './config'

export const LOGIN_PATH = '/admin/login'
export const NOTICES_PATH = '/admin/content/notice'

/** 用 globalSetup 产出的凭据登录，并确认已进入业务页（不依赖具体落地路由）。 */
export async function login(page: Page): Promise<void> {
  const { username, password } = readRuntime()
  await page.goto(LOGIN_PATH)
  await page.locator('input[autocomplete="username"]').fill(username)
  await page.locator('input[autocomplete="current-password"]').fill(password)
  await page.locator('button[type="submit"]').click()
  await expect(page).not.toHaveURL(/\/admin\/login/, { timeout: 20_000 })
  await expect(page.getByRole('button', { name: '退出', exact: true })).toBeVisible()
}
