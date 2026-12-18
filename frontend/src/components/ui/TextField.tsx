import type { ComponentProps, ReactNode } from 'react'

export function TextField({ id, label, error, hint, trailing, ...props }: ComponentProps<'input'> & {
  id: string
  label: string
  error?: string
  hint?: string
  trailing?: ReactNode
}) {
  return (
    <div>
      <label className="mb-2 block text-sm font-semibold" htmlFor={id}>{label}</label>
      <div className="relative">
        <input {...props} id={id} aria-invalid={Boolean(error)} aria-describedby={error ? id + '-error' : hint ? id + '-hint' : undefined}
          className={'min-h-12 w-full rounded-xl border bg-surface px-3.5 text-base text-foreground placeholder:text-muted aria-invalid:border-expense ' +
            (trailing ? 'border-line pr-12' : 'border-line')} />
        {trailing && <div className="absolute inset-y-0 right-1 flex items-center">{trailing}</div>}
      </div>
      {error
        ? <p id={id + '-error'} className="mt-1.5 text-sm text-danger">{error}</p>
        : hint && <p id={id + '-hint'} className="mt-1.5 text-sm text-muted">{hint}</p>}
    </div>
  )
}
