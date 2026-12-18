import { createContext, useContext } from 'react'
import type { Credentials, Profile, ProfileUpdate } from './contracts'

export const AuthContext = createContext<{
  user: Profile | null
  sessionEnded: boolean
  signIn: (credentials: Credentials) => Promise<void>
  signOut: () => void
  profileSaving: boolean
  updateProfile: (updates: ProfileUpdate) => Promise<Profile>
} | null>(null)

export function useAuth() {
  const auth = useContext(AuthContext)
  if (!auth) throw new Error('AuthProvider is required')
  return auth
}
