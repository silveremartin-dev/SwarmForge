import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  base: './',
  plugins: [react()],
  server: {
    port: 3000,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/ws': {
        target: 'ws://localhost:8080',
        ws: true,
      },
    },
  },
  build: {
    outDir: 'dist',
    sourcemap: true,
    chunkSizeWarningLimit: 750,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules/three/examples/')) return 'vendor-three-addons'
          if (id.includes('node_modules/three/')) return 'vendor-three-core'
          if (id.includes('node_modules/@react-three/')) return 'vendor-r3f'
          if (id.includes('node_modules/react') || id.includes('node_modules/zustand')) return 'vendor-react'
          if (id.includes('node_modules/lucide-react')) return 'vendor-icons'
          if (id.includes('/src/i18n/locales/')) return 'i18n-locales'
        },
      },
    },
  },
})
