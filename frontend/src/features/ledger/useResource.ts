import { useEffect, useState } from 'react'

export function useResource<T>(load: (signal: AbortSignal) => Promise<T>, enabled = true) {
  const [revision, setRevision] = useState(0)
  const [result, setResult] = useState<{ load: typeof load; revision: number; data?: T; failed: boolean }>()
  useEffect(() => {
    if (!enabled) return
    const controller = new AbortController()
    void load(controller.signal).then((data) => {
      if (!controller.signal.aborted) setResult({ load, revision, data, failed: false })
    }).catch(() => {
      if (!controller.signal.aborted) setResult({ load, revision, failed: true })
    })
    return () => controller.abort()
  }, [enabled, load, revision])

  const current = enabled && result?.load === load && result.revision === revision ? result : undefined
  return {
    data: current?.data,
    loading: enabled && !current,
    failed: current?.failed ?? false,
    refresh: () => setRevision((value) => value + 1),
  }
}
