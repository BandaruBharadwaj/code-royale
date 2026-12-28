import react from '@vitejs/plugin-react'
import { defineConfig } from 'vitest/config'

import { demo } from './vite.demo.js'

const backend = process.env.BACKEND_URL ?? 'http://127.0.0.1:8080'

export default defineConfig(({ mode }) => {
  const isDemo = mode === 'demo'
  return {
    base: isDemo ? demo.base : '/',
    plugins: [react(), isDemo && demo.plugin],
    server: {
      port: 5173,
      strictPort: true,
      // The browser only ever talks to the website's own address. Vite passes /api and the live
      // connection /ws on to Spring Boot, so no cross-origin (CORS) setup is needed.
      proxy: {
        '/api': backend,
        '/ws': { target: backend, ws: true },
      },
    },
    build: {
      outDir: isDemo ? demo.outDir : 'dist',
      // Only the code editor is that large, and it is loaded on the pages that need it
      chunkSizeWarningLimit: 3500,
    },
    test: {
      environment: 'jsdom',
      setupFiles: './src/test/setup.js',
      restoreMocks: true,
      // Each file loads a whole imitation of a browser. Too many at once do not start in time on a slow computer
      maxWorkers: 4,
    },
  }
})
