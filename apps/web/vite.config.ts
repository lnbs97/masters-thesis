import { defineConfig } from 'vitest/config';
import react from '@vitejs/plugin-react';

// The backend hard-codes http://localhost:5173 for CORS and the invite link
// base, so the dev port must not drift.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    strictPort: true,
  },
  test: {
    globals: true,
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    css: false,
    // Test suite intentionally deferred for now; drop this once specs land.
    passWithNoTests: true,
  },
});
