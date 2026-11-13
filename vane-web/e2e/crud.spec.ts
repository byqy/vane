import { expect, test } from '@playwright/test'
import { login, NOTICES_PATH } from './helpers'

test('公告新建 → 编辑 → 删除（含多语言标题表单）', async ({ page }) => {
  await login(page)
  const title = `E2E 冒烟公告 ${Date.now()}`
  const edited = `${title} 已编辑`

  await page.goto(NOTICES_PATH)
  await page.getByRole('button', { name: '新建公告' }).click()
  const dialog = page.getByRole('dialog')
  await expect(dialog).toBeVisible()

  // TranslationsEditor 默认折叠，先展开 zh-CN 行再填标题（正文是 textarea，不会被 input 选中）
  await dialog.locator('.el-collapse-item__header').first().click()
  await dialog.locator('.el-collapse-item__content input').first().fill(title)
  await dialog.getByRole('button', { name: '新建', exact: true }).click()
  await expect(page.getByRole('cell', { name: title })).toBeVisible()

  await page
    .getByRole('row')
    .filter({ hasText: title })
    .getByRole('button', { name: '编辑' })
    .click()
  const editDialog = page.getByRole('dialog')
  await editDialog.locator('.el-collapse-item__header').first().click()
  await editDialog.locator('.el-collapse-item__content input').first().fill(edited)
  await editDialog.getByRole('button', { name: '保存', exact: true }).click()
  await expect(page.getByRole('cell', { name: edited })).toBeVisible()

  await page
    .getByRole('row')
    .filter({ hasText: edited })
    .getByRole('button', { name: '删除' })
    .click()
  await page.locator('.el-message-box__btns button').last().click()
  await expect(page.getByRole('cell', { name: edited })).toHaveCount(0)
})
