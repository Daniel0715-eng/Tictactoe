import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  envDir: '..',
  server: {
    proxy: {
      '/api/auth': 'http://localhost:8081',
      '/api/games': 'http://localhost:8082',
    },
  },
});
