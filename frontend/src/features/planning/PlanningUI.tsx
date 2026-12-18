import { Button } from '../../components/ui/Button'
import type { Page } from '../ledger/ledgerApi'
import { money } from '../ledger/format'

export function ProgressMeter({ label, percent, tone = 'normal' }: {
  label: string; percent: string; tone?: 'normal' | 'warning' | 'danger'
}) {
  const value = Math.min(100, Number(percent))
  return (
    <div>
      <div className="mb-2 flex flex-wrap items-baseline justify-between gap-2 text-sm">
        <span className="text-muted">{label}</span>
        <span className="font-semibold tabular-nums">{percent}%</span>
      </div>
      <div className="h-2.5 overflow-hidden rounded-full bg-line" role="progressbar" aria-label={label}
        aria-valuemin={0} aria-valuemax={100} aria-valuenow={value} aria-valuetext={percent + '%'}>
        <div className={'h-full rounded-full ' + {
          normal: 'bg-highlight', warning: 'bg-amber-500', danger: 'bg-expense',
        }[tone]} style={{ width: value + '%' }} />
      </div>
    </div>
  )
}

export function AmountSummary({ values, currency }: { values: { label: string; amount: string }[]; currency: string }) {
  return <dl className="grid grid-cols-2 gap-4 border-t border-line pt-4 sm:grid-cols-3">
    {values.map(({ label, amount }) => <div key={label} className="min-w-0">
      <dt className="text-xs font-medium text-muted">{label}</dt>
      <dd className={'mt-1 text-sm font-semibold [overflow-wrap:anywhere] tabular-nums ' + (amount.startsWith('-') ? 'text-danger' : '')}>
        {money(amount, currency)}
      </dd>
    </div>)}
  </dl>
}

export function PlanningPagination({ result, label, onChange }: {
  result: Page<unknown>; label: string; onChange: (page: number) => void
}) {
  const { page, totalPages, totalItems } = result
  if (totalPages < 2 && page === 0) return null
  return (
    <nav className="flex flex-wrap items-center justify-between gap-3 border-t border-line pt-3" aria-label={label + ' pagination'}>
      <p className="text-sm text-muted" aria-live="polite">
        {page < totalPages ? 'Page ' + (page + 1) + ' of ' + totalPages : 'Page unavailable'} · {totalItems} {label.toLowerCase()}
      </p>
      <div className="flex flex-wrap gap-2">
        <Button variant="secondary" disabled={page === 0} onClick={() => onChange(page - 1)}>Previous</Button>
        <Button variant="secondary" disabled={page + 1 >= totalPages || page >= 10000} onClick={() => onChange(page + 1)}>Next</Button>
      </div>
    </nav>
  )
}
