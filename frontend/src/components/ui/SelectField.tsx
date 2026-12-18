import { useId } from 'react'
import type { ComponentProps } from 'react'

export function SelectField({ label, error, className, children, ...props }: ComponentProps<'select'> & {
  label: string
  error?: string
}) {
  const id = useId()
  return (
    <label className={'block min-w-0 text-sm font-semibold ' + (className ?? '')}>
      <span className="mb-2 block">{label}</span>
      <select {...props} aria-invalid={Boolean(error)} aria-describedby={error ? id : undefined}
        className="min-h-12 w-full truncate rounded-xl border border-line bg-surface px-3 text-base font-normal aria-invalid:border-expense">
        {children}
      </select>
      {error && <span id={id} className="mt-1.5 block text-sm font-normal text-danger">{error}</span>}
    </label>
  )
}
