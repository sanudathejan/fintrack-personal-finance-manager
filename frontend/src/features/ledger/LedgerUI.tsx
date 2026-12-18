import { useState } from 'react'
import type { ReactNode } from 'react'
import { ArrowDownLeft, ArrowUpRight } from 'lucide-react'
import { Button } from '../../components/ui/Button'
import { Dialog } from '../../components/ui/Dialog'
import { ErrorNotice } from '../../components/ui/Feedback'
import { ledgerProblem } from './ledgerForms'
import type { Direction } from './ledgerApi'

export function PageHeading({ title, subtitle, action }: { title: string; subtitle: string; action?: ReactNode }) {
  return (
    <div className="flex flex-wrap items-end justify-between gap-4">
      <div><h1 className="text-3xl font-semibold tracking-[-.05em] sm:text-4xl">{title}</h1>
        <p className="mt-2 max-w-prose text-sm text-muted sm:text-base">{subtitle}</p></div>
      {action}
    </div>
  )
}

export function DirectionBadge({ type }: { type: Direction }) {
  const income = type === 'INCOME'
  const Icon = income ? ArrowDownLeft : ArrowUpRight
  return <span className={'inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ' +
    (income ? 'bg-tint text-highlight' : 'bg-canvas text-foreground')}>
    <Icon aria-hidden="true" className="size-3.5" />{income ? 'Income' : 'Expense'}
  </span>
}

export function RemoveDialog({ name, title, message, conflict, remove, close, onRemoved }: {
  name: string; title: string; message: string; conflict: string
  remove: () => Promise<unknown>; close: () => void; onRemoved: () => void
}) {
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  async function confirm() {
    setPending(true)
    setError('')
    try {
      await remove()
      onRemoved()
    } catch (failure) {
      setError(ledgerProblem(failure, conflict).message)
    } finally {
      setPending(false)
    }
  }

  return (
    <Dialog open title={title} onClose={() => { if (!pending) close() }}>
      <p className="break-words text-sm text-muted"><strong className="text-foreground">{name}</strong> will be deleted. {message}</p>
      {error && <div className="mt-4"><ErrorNotice message={error} /></div>}
      <div className="mt-5 flex flex-wrap justify-end gap-2">
        <Button variant="secondary" onClick={close} disabled={pending}>Cancel</Button>
        <Button variant="danger" disabled={pending} onClick={() => void confirm()}>{pending ? 'Deleting…' : 'Delete'}</Button>
      </div>
    </Dialog>
  )
}

export function FormActions({ pending, close, text }: { pending: boolean; close: () => void; text: string }) {
  return <div className="flex flex-wrap justify-end gap-2 border-t border-line pt-4">
    <Button variant="secondary" disabled={pending} onClick={close}>Cancel</Button>
    <Button type="submit" disabled={pending}>{pending ? 'Saving…' : text}</Button>
  </div>
}
