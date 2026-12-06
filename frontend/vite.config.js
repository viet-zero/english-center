import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';

export default defineConfig({
  server: {
    fs: { allow: ['.', fileURLToPath(new URL('../src/main/resources/study-shifts.json', import.meta.url))] },
    proxy: { '/api': { target: process.env.BACKEND_URL ?? 'http://127.0.0.1:8085', ws: true } },
  },
});
