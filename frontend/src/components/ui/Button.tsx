import { Link } from 'react-router-dom'
import type { LinkProps } from 'react-router-dom'
import type { ComponentProps } from 'react'
import { cn } from '../../utils/cn'

type Variant = 'primary' | 'secondary' | 'quiet' | 'danger'

function buttonStyle(variant: Variant, className?: string) {
  return cn('inline-flex min-h-11 cursor-pointer items-center justify-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold transition-colors disabled:cursor-wait disabled:opacity-60',
    {
      primary: 'bg-accent text-brand-primary hover:bg-[#34d399]',
      secondary: 'border border-line bg-surface text-foreground hover:bg-canvas',
      quiet: 'text-foreground hover:bg-canvas',
      danger: 'bg-red-700 text-white hover:bg-red-800',
    }[variant], className)
}

export function Button({ variant = 'primary', className, type = 'button', ...props }: ComponentProps<'button'> & { variant?: Variant }) {
  return <button type={type} className={buttonStyle(variant, className)} {...props} />
}

export function ButtonLink({ variant = 'primary', className, ...props }: LinkProps & { variant?: Variant }) {
  return <Link className={buttonStyle(variant, className)} {...props} />
}
