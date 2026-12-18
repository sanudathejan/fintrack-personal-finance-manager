import { ChartNoAxesColumnIncreasing } from 'lucide-react'
import { Link } from 'react-router-dom'
import { env } from '../../config/env'

export function Brand({ to = '/' }: { to?: string }) {
  return (
    <Link to={to} className="inline-flex w-fit items-center gap-2.5 rounded-lg text-[1.3rem] font-bold tracking-tight">
      <span className="grid size-9 place-items-center rounded-xl bg-brand-primary text-accent shadow-sm">
        <ChartNoAxesColumnIncreasing aria-hidden="true" className="size-5" strokeWidth={2.6} />
      </span>
      {env.appName}
    </Link>
  )
}
