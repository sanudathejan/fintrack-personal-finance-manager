import { defineConfig } from '@playwright/test'

export default defineConfig({
  testDir: './tests/e2e',
  workers: 1,
  retries: 0,
  timeout: 90_000,
  globalTimeout: 180_000,
  reporter: 'list',
  use: {
    baseURL: 'http://localhost:5173',
    actionTimeout: 10_000,
    channel: process.env.FINTRACK_E2E_CHANNEL === 'chromium' ? 'chromium' : 'chrome',
    screenshot: 'only-on-failure',
  },
})
