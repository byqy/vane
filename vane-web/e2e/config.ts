import fs from 'node:fs'
import path from 'node:path'

/** E2E 环境变量集中在此：CI job 与本地隔离实例用同一套默认值。 */
export const apiUrl = process.env.E2E_API_URL ?? 'http://127.0.0.1:8080'
export const baseUrl = process.env.E2E_BASE_URL ?? 'http://127.0.0.1:5174/admin/'
export const adminPort = new URL(baseUrl).port || '5174'

export const username = process.env.E2E_ADMIN_USERNAME ?? 'admin'
/** 全新库的引导密码：CI 用 --vane.iam.bootstrap-admin.password 注入同值。 */
export const initialPassword = process.env.E2E_ADMIN_INITIAL_PASSWORD ?? 'E2e@12345'
/** 首登强制改密后的目标密码；用例统一用它登录。 */
export const finalPassword = process.env.E2E_ADMIN_PASSWORD ?? 'E2eAfter@12345'

/** globalSetup 与 worker 是不同进程，可用密码通过文件传递（已 gitignore）。 */
const runtimeFile = path.resolve(process.cwd(), 'e2e/.runtime.json')

export interface RuntimeCredentials {
  username: string
  password: string
}

export function writeRuntime(value: RuntimeCredentials): void {
  fs.writeFileSync(runtimeFile, JSON.stringify(value), 'utf8')
}

export function readRuntime(): RuntimeCredentials {
  if (!fs.existsSync(runtimeFile)) {
    throw new Error('缺少 globalSetup 产物 e2e/.runtime.json，请先跑 pnpm e2e（不要单独跑 --no-setup）')
  }
  return JSON.parse(fs.readFileSync(runtimeFile, 'utf8')) as RuntimeCredentials
}
