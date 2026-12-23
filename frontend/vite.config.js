import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';

export default defineConfig({
  plugins: [react()],
  // In development Vite serves the pages and forwards API calls to Spring Boot.
  server: { proxy: { '/api': 'http://localhost:8080' } },
  // The app's Content-Security-Policy does not allow fonts or scripts from data: URLs.
  build: { assetsInlineLimit: 0 },
  test: { environment: 'jsdom', globals: true, setupFiles: './src/test-setup.js' },
});
