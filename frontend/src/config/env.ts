import { z } from 'zod'

const schema = z.object({
  VITE_APP_NAME: z.string().trim().min(1, 'Use a non-empty application name.').default('FinTrack'),
  VITE_API_BASE_URL: z.string().trim().refine((value) => {
    if (!/^https?:\/\//i.test(value)) return false

    try {
      const url = new URL(value)
      return Boolean(url.hostname) && !url.username && !url.password && !url.search && !url.hash
    } catch {
      return false
    }
  }, 'Use an absolute HTTP(S) URL without credentials, a query, or a fragment.').optional(),
  VITE_APP_CURRENCY: z.string().trim().regex(/^[A-Z]{3}$/, 'Use a three-letter uppercase currency code.').default('LKR'),
})

const config = schema.safeParse({
  VITE_APP_NAME: import.meta.env.VITE_APP_NAME,
  VITE_API_BASE_URL: import.meta.env.VITE_API_BASE_URL,
  VITE_APP_CURRENCY: import.meta.env.VITE_APP_CURRENCY,
})

if (!config.success) {
  const details = config.error.issues.map(({ path, message }) => `${path.join('.')}: ${message}`)
  throw new Error(`Invalid frontend environment configuration. ${details.join(' ')}`)
}

export const env = {
  appName: config.data.VITE_APP_NAME,
  apiBaseUrl: config.data.VITE_API_BASE_URL ?? (import.meta.env.DEV ? 'http://localhost:8080/api/v1' : '/api/v1'),
  currency: config.data.VITE_APP_CURRENCY,
} as const
