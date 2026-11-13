import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'

// E2E 会把后端指向隔离实例；本地/CI 不设置时仍走默认 8080
const apiTarget = process.env.VITE_API_TARGET ?? 'http://127.0.0.1:8080'

export default defineConfig({
  base: '/admin/',
  plugins: [
    vue(),
    // 按需引入 Element Plus（ADR-016）：模板里的 el-* 与 resolver 提供的 API 自动解析
    AutoImport({ resolvers: [ElementPlusResolver()], dts: false }),
    Components({ resolvers: [ElementPlusResolver()], dts: false })
  ],
  server: {
    // Windows 下只监听 ::1 会让 127.0.0.1 的连接等待约 2 秒后失败；监听 :: 同时覆盖 IPv4/IPv6 回环
    host: "::",
    port: 5174,
    // 启动即预转换入口与页面/组件，避免首次进入某个页面时才触发依赖发现与整页重载
    warmup: {
      clientFiles: [
        './src/main.ts',
        './src/App.vue',
        './src/router.ts',
        './src/views/*.vue',
        './src/components/*.vue'
      ]
    },
    proxy: {
      '/api': {
        target: apiTarget,
        changeOrigin: true
      }
    }
  }
})
