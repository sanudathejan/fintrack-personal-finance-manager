import { useId } from 'react'
import type { ComponentProps } from 'react'

export function SelectField({ id: idProp, label, error, className, children, ...props }: ComponentProps<'select'> & {
  label: string
  error?: string
}) {
  const generated = useId()
  const id = idProp ?? generated
  const errorId = id + '-error'
  return (
    <div className={'min-w-0 text-sm font-semibold ' + (className ?? '')}>
      <label className="mb-2 block" htmlFor={id}>{label}</label>
      <select {...props} id={id} aria-invalid={Boolean(error)} aria-describedby={error ? errorId : undefined}
        className="min-h-12 w-full truncate rounded-xl border border-line bg-surface px-3 text-base font-normal aria-invalid:border-expense">
        {children}
      </select>
      {error && <span id={errorId} className="mt-1.5 block text-sm font-normal text-danger">{error}</span>}
    </div>
  )
}
