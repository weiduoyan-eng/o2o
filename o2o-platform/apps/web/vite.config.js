import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    proxy: {
      '/api/v1/geo': {
        target: 'http://localhost:8082',
        changeOrigin: true
      },
      '/api/v1/warehouses': {
        target: 'http://localhost:8082',
        changeOrigin: true
      },
      '/api/v1/fences': {
        target: 'http://localhost:8082',
        changeOrigin: true
      },
      '/api/v1/admin/warehouses': {
        target: 'http://localhost:8082',
        changeOrigin: true
      },
      '/api/v1/admin/products': {
        target: 'http://localhost:8083',
        changeOrigin: true
      },
      '/api/v1/admin/orders': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/v1/admin/dashboard': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/v1/admin/reports': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/v1/admin/audit-logs': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/v1/voice-calls': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/v1/notifications': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/v1/banners': {
        target: 'http://localhost:8083',
        changeOrigin: true
      },
      '/api/v1/products': {
        target: 'http://localhost:8083',
        changeOrigin: true
      },
      '/api/v1/cart': {
        target: 'http://localhost:8083',
        changeOrigin: true
      },
      '/api/v1/greeting-cards': {
        target: 'http://localhost:8083',
        changeOrigin: true
      },
      '/api/v1/orders': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/v1/callbacks': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/v1/deliveries': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/v1/settlements': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/v2': {
        target: 'http://localhost:8084',
        changeOrigin: true
      },
      '/api/mock/profit-share-callback-state': {
        target: 'http://localhost:8084',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/api/, '')
      },
      '/api': {
        target: 'http://localhost:8081',
        changeOrigin: true
      },
      '/mock': {
        target: 'http://localhost:8081',
        changeOrigin: true
      }
    }
  }
})
