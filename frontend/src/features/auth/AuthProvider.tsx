import { useCallback, useEffect, useRef, useState } from 'react'
import type { PropsWithChildren } from 'react'
import { api, setApiSession, subscribeToSessionEnd } from '../../lib/api'
import { AuthContext } from './authContext'
import type { Credentials, LoginResponse, Profile, ProfileUpdate } from './contracts'

export function AuthProvider({ children }: PropsWithChildren) {
  const [identity, setIdentity] = useState<{ user: Profile; expiresAt: number; token: string } | null>(null)
  const [sessionEnded, setSessionEnded] = useState(false)
  const [profileSaving, setProfileSaving] = useState(false)
  const saving = useRef(false)

  const clear = useCallback((expired: boolean) => {
    setApiSession(null)
    setIdentity(null)
    setSessionEnded(expired)
  }, [])

  useEffect(() => subscribeToSessionEnd(() => clear(true)), [clear])

  useEffect(() => {
    if (!identity) return
    const checkExpiry = () => {
      if (identity.expiresAt <= Date.now()) clear(true)
    }
    const timer = window.setTimeout(checkExpiry, Math.max(0, identity.expiresAt - Date.now()))
    document.addEventListener('visibilitychange', checkExpiry)
    return () => {
      window.clearTimeout(timer)
      document.removeEventListener('visibilitychange', checkExpiry)
    }
  }, [clear, identity])

  async function signIn(credentials: Credentials) {
    setSessionEnded(false)
    const startedAt = Date.now()
    const { data } = await api.post<LoginResponse>('/auth/login', credentials, { publicRequest: true })
    const expiresAt = startedAt + data.expiresIn * 1000
    if (data.tokenType !== 'Bearer' || !data.accessToken || !Number.isFinite(expiresAt) || expiresAt <= Date.now()) {
      throw new Error('Invalid or expired session')
    }
    setApiSession({ token: data.accessToken, expiresAt })
    try {
      const { data: user } = await api.get<Profile>('/users/me')
      if (expiresAt <= Date.now()) throw new Error('Expired session')
      setIdentity({ user, expiresAt, token: data.accessToken })
    } catch {
      setApiSession(null)
      throw new Error('The profile could not be loaded')
    }
  }

  function signOut() {
    const token = identity?.token
    clear(false)
    if (token) {
      void api.post('/auth/logout', undefined, {
        publicRequest: true,
        headers: { Authorization: 'Bearer ' + token },
      }).catch(() => {
        // Local sign-out takes effect even if the request fails.
      })
    }
  }

  async function updateProfile(updates: ProfileUpdate) {
    if (!identity || saving.current) throw new Error('Profile cannot be updated right now')
    saving.current = true
    setProfileSaving(true)
    try {
      const { data } = await api.patch<Profile>('/users/me', updates)
      setIdentity((current) => current?.token === identity.token ? { ...current, user: data } : current)
      return data
    } finally {
      saving.current = false
      setProfileSaving(false)
    }
  }

  return (
    <AuthContext.Provider value={{ user: identity?.user ?? null, sessionEnded, signIn, signOut, profileSaving, updateProfile }}>
      {children}
    </AuthContext.Provider>
  )
}
