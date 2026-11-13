import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// E2E 会把后端指向隔离实例；本地/CI 不设置时仍走默认 8080
const apiTarget = process.env.VITE_API_TARGET ?? 'http://127.0.0.1:8080'

export default defineConfig({
  base: '/',
  plugins: [vue()],
  server: {
    // Windows 下只监听 ::1 会让 127.0.0.1 的连接等待约 2 秒后失败；监听 :: 同时覆盖 IPv4/IPv6 回环
    host: '::',
    port: 5175,
    proxy: {
      '/api': {
        target: apiTarget,
        changeOrigin: true
      },
      '/sitemap.xml': {
        target: apiTarget,
        changeOrigin: true
      },
      '/robots.txt': {
        target: apiTarget,
        changeOrigin: true
      }
    }
  }
})

