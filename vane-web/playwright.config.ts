import { defineConfig, devices } from '@playwright/test'
import { adminPort, apiUrl, baseUrl } from './e2e/config'

/**
 * E2E 冒烟（docs/09 §2）：登录、刷新、CRUD、权限可见性、i18n 切换。
 *
 * 后端由外部提供（本地隔离实例或 CI job 启动的 jar），这里只负责拉起 admin dev server；
 * globalSetup 会等后端健康并完成「首次登录强制改密」，使后续用例可复用同一账号。
 * 全部环境变量见 e2e/config.ts。
 */
export default defineConfig({
  testDir: './e2e',
  globalSetup: './e2e/global-setup.ts',
  timeout: 45_000,
  expect: { timeout: 10_000 },
  fullyParallel: false,
  workers: 1,
  reporter: process.env.CI ? [['github'], ['html', { open: 'never' }]] : [['list']],
  use: {
    baseURL: baseUrl,
    locale: 'zh-CN',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure'
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
  webServer: [
    {
      command: `pnpm --filter @vane/admin exec vite --port ${adminPort} --strictPort`,
      url: baseUrl,
      reuseExistingServer: !process.env.CI,
      timeout: 120_000,
      env: { VITE_API_TARGET: apiUrl }
    }
  ]
})
