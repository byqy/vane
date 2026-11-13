import { expect, test } from '@playwright/test'
import { LOGIN_PATH } from './helpers'

test('登录页切换语言后文案即时更新，可切回中文', async ({ page }) => {
  await page.goto(LOGIN_PATH)
  const submit = page.locator('button[type="submit"]')
  await expect(submit).toHaveText('登录')

  await page.locator('.language-select').click()
  await page.getByRole('option', { name: 'English' }).click()
  await expect(submit).toHaveText('Sign in')
  await expect(page.getByRole('heading', { name: 'vane Admin' })).toBeVisible()

  await page.locator('.language-select').click()
  await page.getByRole('option', { name: '简体中文' }).click()
  await expect(submit).toHaveText('登录')
})
