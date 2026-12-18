import { AxiosError } from 'axios'
import type { AxiosAdapter, AxiosResponse } from 'axios'
import { act, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import App from '../../src/App'
import { AuthProvider } from '../../src/features/auth/AuthProvider'
import { useAuth } from '../../src/features/auth/authContext'
import { api, setApiSession } from '../../src/lib/api'

const originalAdapter = api.defaults.adapter
const password = ' synthetic password with spaces '
const profile = {
  id: '7c0413ac-72b0-4e65-810f-7aec20885647', fullName: 'Riley Example',
  email: 'riley@example.test', currency: 'LKR', theme: 'SYSTEM', createdAt: '2025-01-01T00:00:00Z',
}

function intercept(handler: (config: Parameters<AxiosAdapter>[0]) => { status: number; data?: unknown }) {
  api.defaults.adapter = async (config) => {
    const { status, data } = handler(config)
    const response: AxiosResponse = { status, data, config, headers: {}, statusText: '' }
    if (status >= 400) throw new AxiosError('HTTP request failed', undefined, config, undefined, response)
    return response
  }
}

afterEach(() => {
  api.defaults.adapter = originalAdapter
  setApiSession(null)
  history.replaceState({}, '', '/')
})

describe('authentication and routing', () => {
  it('expires the in-memory identity when a background tab returns after the deadline', async () => {
    intercept(({ url }) => ({ status: 200, data: url === '/users/me' ? profile : {
      accessToken: 'synthetic-expiring-session', tokenType: 'Bearer', expiresIn: 90,
    } }))
    function Probe() {
      const { user, sessionEnded, signIn } = useAuth()
      return <><button onClick={() => void signIn({ email: profile.email, password })}>Start session</button>
        <span>{user?.fullName ?? (sessionEnded ? 'Session ended' : 'Guest')}</span></>
    }
    render(<AuthProvider><Probe /></AuthProvider>)
    await userEvent.click(screen.getByRole('button', { name: 'Start session' }))
    expect(await screen.findByText(profile.fullName)).toBeVisible()
    vi.spyOn(Date, 'now').mockReturnValue(Date.now() + 91_000)
    act(() => document.dispatchEvent(new Event('visibilitychange')))
    expect(screen.getByText('Session ended')).toBeVisible()
  })

  it('redirects a missing session without requesting the protected resource', async () => {
    const requests: string[] = []
    intercept(({ url }) => { requests.push(url ?? ''); return { status: 401 } })
    history.replaceState({}, '', '/reports')
    render(<App />)
    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeVisible()
    expect(requests).toEqual([])
  })

  it('registers only supported fields and sends a user to sign-in', async () => {
    const registrations: unknown[] = []
    intercept(({ url, data, headers }) => {
      expect(url).toBe('/auth/register')
      expect(headers.has('Authorization')).toBe(false)
      registrations.push(JSON.parse(data))
      return { status: 201, data: profile }
    })
    history.replaceState({}, '', '/register')
    render(<App />)
    const user = userEvent.setup()
    await user.type(await screen.findByRole('textbox', { name: 'Full name' }), 'Riley Example')
    await user.type(screen.getByLabelText('Email'), 'RILEY@EXAMPLE.TEST')
    await user.type(screen.getByLabelText('Password'), password)
    await user.click(screen.getByRole('button', { name: 'Create account' }))
    expect(await screen.findByRole('heading', { name: 'Welcome back' })).toBeVisible()
    expect(registrations).toEqual([{ fullName: 'Riley Example', email: profile.email, password }])
  })

  it('shows invalid login feedback and clears a successful in-memory session on a protected 401', async () => {
    let authorized = false
    const requests: string[] = []
    intercept(({ url, headers }) => {
      requests.push(url ?? '')
      if (url === '/auth/login') {
        expect(headers.has('Authorization')).toBe(false)
        return authorized
          ? { status: 200, data: { accessToken: 'synthetic-session', tokenType: 'Bearer', expiresIn: 90 } }
          : { status: 401 }
      }
      expect(headers.get('Authorization')).toBe('Bearer synthetic-session')
      return url === '/users/me' ? { status: 200, data: profile } : { status: 401 }
    })
    history.replaceState({}, '', '/login')
    render(<App />)
    const user = userEvent.setup()
    await user.type(await screen.findByLabelText('Email'), profile.email)
    await user.type(screen.getByLabelText('Password'), password)
    await user.click(screen.getByRole('button', { name: 'Sign in', exact: true }))
    expect(await screen.findByRole('alert')).toHaveTextContent('incorrect')
    authorized = true
    await user.click(screen.getByRole('button', { name: 'Sign in', exact: true }))
    expect(await screen.findByText('Your session has ended. Sign in to continue.')).toBeVisible()
    await waitFor(() => expect(location.pathname).toBe('/login'))
    expect(requests).toContain('/users/me')
    expect(requests).toContain('/dashboard')
    expect(localStorage.length).toBe(0)
    expect(sessionStorage.length).toBe(0)
  })
})
