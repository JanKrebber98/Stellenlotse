import { fileURLToPath, URL } from 'node:url'

import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

import { removeOwnOrigin } from './dev-proxy.js'

// Proxy: Das Frontend ruft /api/... auf seinem eigenen Origin auf, Vite leitet an die
// Spring-API weiter. Für den Browser ist alles ein Origin, deshalb braucht es hier kein CORS.
const apiProxy = {
  '/api': {
    target: process.env.API_URL ?? 'http://localhost:8080',
    changeOrigin: true,
    rewrite: (path) => path.replace(/^\/api/, ''),
    configure: (proxy) => proxy.on('proxyReq', removeOwnOrigin),
  },
}

// https://vite.dev/config/
export default defineConfig({
  // Die Vue-Devtools nur im Browser während der Entwicklung, nicht in den Tests (process.env.VITEST)
  plugins: [vue(), ...(process.env.VITEST ? [] : [vueDevTools()])],
  resolve: {
    alias: {
      '@': fileURLToPath(new URL('./src', import.meta.url)),
    },
  },
  server: { port: 5173, strictPort: true, proxy: apiProxy },
  preview: { port: 4173, strictPort: true, proxy: apiProxy },
})
