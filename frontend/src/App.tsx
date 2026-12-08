import { ChartNoAxesColumnIncreasing } from 'lucide-react'
import { env } from './config/env'
import { cn } from './utils/cn'

const previewColors = [
  { name: 'Income', className: 'bg-income' },
  { name: 'Expense', className: 'bg-expense' },
  { name: 'Warning', className: 'bg-warning' },
]

function App() {
  return (
    <div className="mx-auto flex min-h-svh w-full max-w-6xl flex-col px-5 sm:px-8 lg:px-12">
      <header className="flex flex-wrap items-center justify-between gap-x-4 gap-y-3 border-b border-line py-5 sm:py-7">
        <div className="flex items-center gap-3 text-xl font-bold tracking-tight">
          <span aria-hidden="true" className="grid size-9 place-items-center rounded-xl bg-brand-primary">
            <ChartNoAxesColumnIncreasing className="size-5 text-accent" strokeWidth={2.75} />
          </span>
          {env.appName}
        </div>
        <p className="inline-flex items-center gap-2 rounded-full border border-line bg-surface px-3 py-1.5 text-sm font-medium text-muted">
          <span aria-hidden="true" className="size-2 rounded-full bg-accent" />
          In development
        </p>
      </header>

      <main className="grid flex-1 content-center gap-5 py-8 sm:py-12 lg:grid-cols-[minmax(0,2fr)_minmax(0,1fr)]">
        <section className="min-w-0 rounded-3xl bg-brand-primary px-6 py-10 text-white shadow-sm sm:px-10 sm:py-14 lg:px-12 lg:py-16">
          <h1 className="text-4xl font-semibold tracking-tight sm:text-5xl xl:text-6xl">
            Track smarter. <span className="block text-accent">Spend better.</span>
          </h1>
          <p className="mt-5 max-w-md text-base leading-relaxed text-slate-300 sm:text-lg">
            {env.appName} helps you track income and expenses, plan a budget, and work toward savings goals in one place.
          </p>
          <a
            className="mt-8 inline-flex rounded-xl bg-accent px-4 py-2.5 text-sm font-semibold text-brand-primary transition-[background-color] hover:bg-accent-hover focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-white"
            href="https://github.com/sanudathejan/fintrack-personal-finance-manager"
          >
            View project on GitHub
          </a>
        </section>

        <section className="rounded-3xl border border-line bg-surface p-6 shadow-sm sm:p-8" aria-labelledby="palette-heading">
          <h2 id="palette-heading" className="text-lg font-semibold tracking-tight">{env.appName} palette</h2>
          <p className="mt-1 text-sm leading-relaxed text-muted">Colors for financial activity and alerts.</p>
          <ul className="mt-6 divide-y divide-line">
            {previewColors.map(({ name, className }) => (
              <li key={name} className="flex items-center gap-3 py-3 first:pt-0 last:pb-0">
                <span aria-hidden="true" className={cn('size-8 shrink-0 rounded-lg', className)} />
                <span className="text-sm font-medium">{name}</span>
              </li>
            ))}
          </ul>
        </section>
      </main>
    </div>
  )
}

export default App
