import { ArrowDownRight, ArrowRight, ArrowUpRight, ChartPie, LayoutDashboard, Target, Wallet } from 'lucide-react'
import { Brand } from '../../components/layout/Brand'
import { ButtonLink } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { useAuth } from '../auth/authContext'

const features = [
  { icon: LayoutDashboard, title: 'See your money clearly', text: 'Bring your balances, income, and expenses into one view.' },
  { icon: ChartPie, title: 'Plan your spending', text: 'Follow your spending by category and see how it compares with your monthly budget.' },
  { icon: Target, title: 'Save with purpose', text: 'Set a target and see how each contribution moves you closer to it.' },
]

const activity = [[29, 20], [48, 29], [36, 22], [67, 39], [54, 33], [81, 51], [71, 39], [93, 58]]

function ProductIllustration() {
  return (
    <figure className="hero-art grid min-w-0 place-items-center p-5 sm:p-9" aria-label="Illustration of a FinTrack cash-flow dashboard">
      <div aria-hidden="true" className="hero-preview w-full max-w-[485px] rounded-[1.45rem] border border-white/12 bg-[#142537] p-4 text-slate-100 sm:p-6">
        <div className="flex items-center justify-between border-b border-white/10 pb-4">
          <div className="flex items-center gap-2 text-xs font-medium text-slate-300">
            <span className="grid size-8 place-items-center rounded-lg bg-[#224339] text-[#6ee7b7]"><Wallet className="size-4" /></span>
            Your overview
          </div>
          <ArrowUpRight className="size-4 text-slate-400" />
        </div>
        <div className="flex items-center justify-between gap-2 pt-5">
          <strong className="text-lg font-semibold tracking-tight sm:text-2xl">Cash flow</strong>
          <span className="rounded-md bg-white/8 px-2 py-1 text-[.65rem] text-slate-300 sm:text-xs">This month</span>
        </div>
        <div className="hero-chart mt-5 grid h-28 grid-cols-8 items-end gap-2 border-b border-white/15 px-2 sm:h-40 sm:gap-3 sm:px-4">
          {activity.map(([income, expense]) => (
            <div key={income} className="flex h-full items-end gap-0.5 sm:gap-1">
              <i className="flex-1 rounded-t-sm bg-[#45ce9c]" style={{ height: income + '%' }} />
              <i className="flex-1 rounded-t-sm bg-[#466277]" style={{ height: expense + '%' }} />
            </div>
          ))}
        </div>
        <div className="mt-5 grid grid-cols-2 gap-2 sm:gap-3">
          <div className="flex items-center gap-2 rounded-lg bg-white/5 px-2 py-2.5 text-xs text-slate-200 sm:px-3"><ArrowDownRight className="size-4 text-[#6ee7b7]" /> Income</div>
          <div className="flex items-center gap-2 rounded-lg bg-white/5 px-2 py-2.5 text-xs text-slate-200 sm:px-3"><ArrowUpRight className="size-4 text-[#a0b9cc]" /> Expenses</div>
        </div>
      </div>
    </figure>
  )
}

export function LandingPage() {
  const { user } = useAuth()

  return (
    <div className="mx-auto flex min-h-svh max-w-[1320px] flex-col px-4 min-[360px]:px-5 sm:px-9 lg:px-14">
      <header className="flex min-h-20 items-center justify-between gap-2 border-b border-line sm:min-h-[5.5rem] sm:gap-3">
        <Brand />
        <nav aria-label="Public navigation" className="flex items-center gap-1 sm:gap-3">
          {!user && <ButtonLink to="/login" variant="quiet" className="px-1.5 whitespace-nowrap min-[360px]:px-2.5 sm:px-4">Sign in</ButtonLink>}
          <ButtonLink to={user ? '/dashboard' : '/register'} className="px-2.5 whitespace-nowrap min-[360px]:px-4">{user ? 'Dashboard' : 'Get started'}<ArrowRight aria-hidden="true" className="hidden size-4 sm:block" /></ButtonLink>
        </nav>
      </header>
      <main id="main-content" tabIndex={-1} className="flex-1">
        <section className="grid items-center gap-8 py-12 sm:gap-10 sm:py-16 lg:grid-cols-[.95fr_1.05fr] lg:gap-12 lg:py-[5.25rem]">
          <div className="min-w-0">
            <h1 className="text-[2.7rem] font-semibold leading-[.98] tracking-[-.075em] min-[360px]:text-[clamp(3.1rem,6vw,5.65rem)]">
              Track smarter.<br /><span className="text-highlight">Spend better.</span>
            </h1>
            <p className="mt-6 max-w-[30rem] text-[1.05rem] leading-relaxed text-muted sm:text-lg">
              Know where your money goes. Build a budget that fits your life and make steady progress toward what matters.
            </p>
            <div className="mt-7 flex flex-wrap gap-3">
              <ButtonLink className="min-h-12 px-5" to={user ? '/dashboard' : '/register'}>
                {user ? 'Open your dashboard' : 'Create your account'} <ArrowRight aria-hidden="true" className="size-4" />
              </ButtonLink>
              <a href="#features" className="inline-flex min-h-12 items-center rounded-xl border border-line bg-surface px-4 text-sm font-semibold hover:bg-canvas">Explore features</a>
            </div>
          </div>
          <ProductIllustration />
        </section>
        <section id="features" aria-labelledby="features-heading" className="border-t border-line pt-9 pb-12 sm:pt-12 sm:pb-16">
          <h2 id="features-heading" className="text-2xl font-semibold tracking-[-.04em] sm:text-3xl">Make room for your priorities.</h2>
          <div className="mt-5 grid gap-3 sm:grid-cols-3 sm:gap-4">
            {features.map(({ icon: Icon, title, text }) => (
              <Card key={title}>
                <span className="grid size-10 place-items-center rounded-xl bg-tint text-highlight"><Icon aria-hidden="true" className="size-5" /></span>
                <h3 className="mt-4 font-semibold tracking-tight">{title}</h3>
                <p className="mt-2 text-sm leading-relaxed text-muted">{text}</p>
              </Card>
            ))}
          </div>
        </section>
      </main>
      <footer className="flex flex-wrap items-center justify-between gap-4 border-t border-line py-6 text-sm text-muted">
        <Brand /><span>Personal finance management</span>
      </footer>
    </div>
  )
}
