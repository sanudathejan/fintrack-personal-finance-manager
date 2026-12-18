import { useEffect } from 'react'
import type { Theme } from '../auth/contracts'

const preferenceKey = 'fintrack.theme'

function readPreference(): Theme | null {
  try {
    const value = localStorage.getItem(preferenceKey)
    return value === 'LIGHT' || value === 'DARK' || value === 'SYSTEM' ? value : null
  } catch {
    return null
  }
}

export function useTheme(profileTheme?: Theme) {
  const theme = profileTheme ?? readPreference() ?? 'SYSTEM'

  useEffect(() => {
    if (theme === 'SYSTEM') delete document.documentElement.dataset.theme
    else document.documentElement.dataset.theme = theme.toLowerCase()
  }, [theme])
}
