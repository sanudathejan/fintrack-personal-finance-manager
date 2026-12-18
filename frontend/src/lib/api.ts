import axios, { isAxiosError } from 'axios'
import { env } from '../config/env'

declare module 'axios' {
  interface AxiosRequestConfig {
    publicRequest?: boolean
  }
}

type Session = { token: string; expiresAt: number }
let session: Session | null = null
let onEnd: (() => void) | undefined

export const api = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: 10_000,
  headers: { Accept: 'application/json' },
})

export function setApiSession(next: Session | null) {
  session = next
}

export function subscribeToSessionEnd(listener: () => void) {
  onEnd = listener
  return () => { onEnd = undefined }
}

api.interceptors.request.use((config) => {
  if (config.publicRequest) return config
  if (session && session.expiresAt <= Date.now()) onEnd?.()
  if (session) config.headers.set('Authorization', 'Bearer ' + session.token)
  return config
})

api.interceptors.response.use(undefined, (error: unknown) => {
  if (isAxiosError(error) && session && error.response?.status === 401 &&
      !error.config?.publicRequest && error.config?.headers.get('Authorization') === 'Bearer ' + session.token) {
    onEnd?.()
  }
  return Promise.reject(error)
})

type Problem = { violations?: { field: string; message: string }[] }

export function describeApiError(error: unknown) {
  if (!isAxiosError<Problem>(error)) return { message: 'Something went wrong. Please try again.', fields: [] }

  const status = error.response?.status
  const fields = Array.isArray(error.response?.data?.violations) ? error.response.data.violations : []
  switch (status) {
    case 400: return { message: 'Check the highlighted fields and try again.', fields }
    case 401: return { message: 'The email or password is incorrect.', fields }
    case 403: return { message: 'You don’t have permission to complete this request.', fields }
    case 409: return { message: 'An account already exists for this email. Try signing in.', fields }
    case 429: return { message: 'Too many attempts. Wait a moment before trying again.', fields }
    case undefined: return { message: 'FinTrack couldn’t reach the server. Check your connection and retry.', fields }
    default: return { message: 'FinTrack couldn’t complete the request. Please try again.', fields }
  }
}
