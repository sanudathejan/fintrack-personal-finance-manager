import { AlertCircle, LoaderCircle } from 'lucide-react'
import { Button } from './Button'

export function Loading({ label }: { label: string }) {
  return <div className="flex items-center gap-3 text-sm text-muted" role="status"><LoaderCircle aria-hidden="true" className="size-5 motion-safe:animate-spin" />{label}</div>
}

export function ErrorNotice({ message, retry }: { message: string; retry?: () => void }) {
  return (
    <div className="rounded-xl border border-line bg-surface p-4 text-sm" role="alert">
      <div className="flex items-start gap-2 text-danger"><AlertCircle aria-hidden="true" className="mt-0.5 size-4 shrink-0" />{message}</div>
      {retry && <Button onClick={retry} variant="secondary" className="mt-3">Try again</Button>}
    </div>
  )
}
