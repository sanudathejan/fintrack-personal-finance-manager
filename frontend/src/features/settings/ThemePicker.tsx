import { useState } from 'react'
import { useAuth } from '../auth/authContext'
import type { Theme } from '../auth/contracts'
import { SelectField } from '../../components/ui/SelectField'

export function ThemePicker({ compact = false }: { compact?: boolean }) {
  const { user, profileSaving, updateProfile } = useAuth()
  const [error, setError] = useState(false)
  if (!user) return null

  async function choose(theme: Theme) {
    setError(false)
    try {
      await updateProfile({ theme })
    } catch {
      setError(true)
    }
  }
  const options = <>
    <option value="SYSTEM">System</option>
    <option value="LIGHT">Light</option>
    <option value="DARK">Dark</option>
  </>

  if (compact) return <div className="relative">
    <select aria-label="Color theme" value={user.theme} disabled={profileSaving} onChange={(event) => void choose(event.target.value as Theme)}
      className="min-h-11 rounded-xl border border-line bg-surface px-2.5 text-sm font-medium">
      {options}
    </select>
    {error && <span className="absolute top-full right-0 mt-2 w-48 rounded-lg border border-line bg-surface p-2 text-xs text-danger shadow" role="alert">Theme could not be saved.</span>}
  </div>

  return <div className="max-w-64">
    <SelectField label="Theme preference" value={user.theme} disabled={profileSaving}
      onChange={(event) => void choose(event.target.value as Theme)}>{options}</SelectField>
    {profileSaving && <p className="mt-2 text-sm text-muted" role="status">Saving preferences…</p>}
    {error && <p className="mt-2 text-sm text-danger" role="alert">Theme could not be saved. Try again.</p>}
  </div>
}
