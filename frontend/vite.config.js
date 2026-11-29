import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],

  server: {
    proxy: {
      '/events': 'http://localhost:8080',
      '/alerts': 'http://localhost:8084',
      '/notifications': 'http://localhost:8085',
    },
  },
})