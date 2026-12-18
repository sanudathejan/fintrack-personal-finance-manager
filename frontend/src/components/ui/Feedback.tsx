import { AlertCircle, LoaderCircle } from 'lucide-react'
import { Button } from './Button'
import { Card } from './Card'

export function Loading({ label }: { label: string }) {
  return <div className="flex items-center gap-3 text-sm text-muted" role="status"><LoaderCircle aria-hidden="true" className="size-5 motion-safe:animate-spin" />{label}</div>
}

export function LoadingSkeleton({ label, layout = 'list' }: { label: string; layout?: 'list' | 'overview' }) {
  return <div role="status" aria-busy="true">
    <span className="sr-only">{label}</span>
    {layout === 'overview' ? <div aria-hidden="true" className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
      {Array.from({ length: 4 }, (_, index) => <Card key={index} className="space-y-3 motion-safe:animate-pulse">
        <div className="size-10 rounded-xl bg-tint" /><div className="h-3 w-24 rounded bg-line" /><div className="h-6 w-32 max-w-full rounded bg-line" />
      </Card>)}
    </div> : <Card aria-hidden="true" className="space-y-4 motion-safe:animate-pulse">
      {Array.from({ length: 3 }, (_, index) => <div key={index} className="flex items-center gap-3">
        <div className="size-9 shrink-0 rounded-lg bg-tint" />
        <div className="min-w-0 flex-1 space-y-2"><div className="h-3 w-2/5 rounded bg-line" /><div className="h-2 w-1/4 rounded bg-line" /></div>
        <div className="h-3 w-14 rounded bg-line" />
      </div>)}
    </Card>}
  </div>
}

export function ErrorNotice({ message, retry }: { message: string; retry?: () => void }) {
  return (
    <div className="rounded-xl border border-line bg-surface p-4 text-sm" role="alert">
      <div className="flex items-start gap-2 text-danger"><AlertCircle aria-hidden="true" className="mt-0.5 size-4 shrink-0" />
        <span className="min-w-0 [overflow-wrap:anywhere]">{message}</span></div>
      {retry && <Button onClick={retry} variant="secondary" className="mt-3">Try again</Button>}
    </div>
  )
}
