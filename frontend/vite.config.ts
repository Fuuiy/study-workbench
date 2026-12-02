import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// 与 index.html 中的 meta CSP 保持一致；frame-ancestors 只能通过响应头生效
// script-src 不再允许 'unsafe-inline'，仅 style-src 保留（Vue 动态内联样式需要）
const contentSecurityPolicy = [
  "default-src 'self'",
  "script-src 'self'",
  "script-src-attr 'none'",
  "style-src 'self' 'unsafe-inline'",
  "img-src 'self' data: blob:",
  "font-src 'self' data:",
  "connect-src 'self' ws: wss:",
  "object-src 'none'",
  "base-uri 'self'",
  "form-action 'self'",
  "frame-ancestors 'none'",
].join('; ')

const securityHeaders = {
  'Content-Security-Policy': contentSecurityPolicy,
}

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [vue()],
  server: {
    // 固定 IPv4 回环：Nginx 反代默认解析到 127.0.0.1，避免 Windows 下 localhost 解析为 ::1 导致 502
    host: '127.0.0.1',
    port: 5173,
    headers: securityHeaders,
    // 开发代理：前端请求 /api/** 会被转发到后端 http://localhost:8080
    // 后端 context-path 也是 /api，所以这里不做 rewrite
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
  preview: {
    headers: securityHeaders,
  },
})
