import { defineConfig } from '@playwright/test'

const requestedChannel = process.env.FINTRACK_E2E_CHANNEL
const channel = requestedChannel === 'chromium' || requestedChannel === 'msedge' ? requestedChannel : 'chrome'

export default defineConfig({
  testDir: './tests/e2e',
  workers: 1,
  retries: 0,
  timeout: 90_000,
  globalTimeout: 180_000,
  reporter: 'list',
  use: {
    baseURL: 'http://localhost:5173',
    actionTimeout: 20_000,
    navigationTimeout: 15_000,
    channel,
    screenshot: 'only-on-failure',
  },
})
