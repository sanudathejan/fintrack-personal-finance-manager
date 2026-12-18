import { useCallback, useState } from 'react'
import { ArrowDownLeft, ArrowLeftRight, ArrowUpRight, Wallet } from 'lucide-react'
import { Link } from 'react-router-dom'
import { CartesianGrid, Line, LineChart, ResponsiveContainer, XAxis, YAxis } from 'recharts'
import { Card } from '../../components/ui/Card'
import { ErrorNotice, LoadingSkeleton } from '../../components/ui/Feedback'
import { TextField } from '../../components/ui/TextField'
import { displayDate, displayMonth, displayShortMonth, money, shiftMonth, today } from '../ledger/format'
import { DirectionBadge, PageHeading } from '../ledger/LedgerUI'
import { loadDashboard } from '../ledger/ledgerApi'
import type { CategoryAmount, MonthPoint } from '../ledger/ledgerApi'
import { useResource } from '../ledger/useResource'

function MonthlyTrend({ points, currency }: { points: MonthPoint[]; currency: string }) {
  if (!points.some(({ income, expenses }) => /[1-9]/.test(income) || /[1-9]/.test(expenses))) return (
    <Card className="min-w-0">
      <h2 className="text-lg font-semibold tracking-tight">Income and expenses</h2>
      <p className="mt-2 text-sm text-muted">No income or expenses were recorded in this period.</p>
      <Link to="/transactions" className="mt-4 inline-block text-sm font-semibold text-highlight hover:underline">View transactions</Link>
    </Card>
  )
  const series = points.map((value) => ({
    label: displayShortMonth(value.month),
    income: Number(value.income),
    expenses: Number(value.expenses),
  }))

  return (
    <Card className="min-w-0" aria-label="Monthly cash-flow trend">
      <h2 className="text-lg font-semibold tracking-tight">Income and expenses</h2>
      <p className="mt-1 text-sm text-muted">{points.length} {points.length === 1 ? 'month' : 'months'} ending in {displayMonth(points.at(-1)?.month ?? today().slice(0, 7))} · {currency}</p>
      <div className="mt-4 flex flex-wrap gap-4 text-xs font-medium text-muted">
        <span className="flex items-center gap-2"><i className="h-0.5 w-4 bg-highlight" />Income</span>
        <span className="flex items-center gap-2"><i className="w-4 border-t-2 border-dashed border-[var(--fintrack-chart-expense)]" />Expenses</span>
      </div>
      <div className="mt-3 h-52 min-w-0 sm:h-60">
        <ResponsiveContainer width="100%" height="100%" minWidth={0}>
          <LineChart data={series} margin={{ top: 9, right: 14, bottom: 3, left: 0 }}>
            <CartesianGrid stroke="var(--fintrack-border)" vertical={false} />
            <XAxis dataKey="label" tickLine={false} axisLine={false} tick={{ fill: 'var(--fintrack-muted)', fontSize: 11 }} />
            <YAxis width={46} tickLine={false} axisLine={false} tick={{ fill: 'var(--fintrack-muted)', fontSize: 11 }}
              tickFormatter={(value: number) => new Intl.NumberFormat('en', { notation: 'compact', maximumFractionDigits: 1 }).format(value)} />
            <Line type="monotone" dataKey="income" name="Income" stroke="var(--fintrack-highlight)" strokeWidth={2.5} dot={{ r: 2 }} isAnimationActive={false} />
            <Line type="monotone" dataKey="expenses" name="Expenses" stroke="var(--fintrack-chart-expense)" strokeDasharray="5 3" strokeWidth={2.5} dot={{ r: 2 }} isAnimationActive={false} />
          </LineChart>
        </ResponsiveContainer>
      </div>
      <details className="mt-3 border-t border-line pt-3">
        <summary className="cursor-pointer text-sm font-semibold text-highlight">View exact chart values</summary>
        <div className="overflow-x-auto">
          <table className="mt-2 w-full text-left text-sm">
            <thead><tr>{['Month', 'Income', 'Expenses'].map((label) => <th key={label} scope="col" className="pr-2 pb-2">{label}</th>)}</tr></thead>
            <tbody className="divide-y divide-line">{points.map((point) => <tr key={point.month}>
              <th scope="row" className="py-2 pr-2 font-medium">{displayMonth(point.month)}</th>
              <td className="py-2 pr-2 tabular-nums">{money(point.income, currency)}</td>
              <td className="py-2 tabular-nums">{money(point.expenses, currency)}</td>
            </tr>)}</tbody>
          </table>
        </div>
      </details>
    </Card>
  )
}

function ExpenseBreakdown({ rows, currency }: { rows: CategoryAmount[]; currency: string }) {
  const maximum = rows.reduce((largest, row) => Math.max(largest, Number(row.amount)), 0)
  return (
    <Card className="min-w-0">
      <h2 className="text-lg font-semibold tracking-tight">Expense breakdown</h2>
      {rows.length === 0 ? <p className="mt-4 text-sm text-muted">No expenses in the selected month.</p> :
        <ul className="mt-4 max-h-72 space-y-4 overflow-y-auto">{rows.map((row) =>
          <li key={row.categoryId} className="min-w-0">
            <div className="flex flex-wrap justify-between gap-x-3 gap-y-1 text-sm">
              <span className="break-words font-medium">{row.categoryName}</span>
              <span className="font-semibold [overflow-wrap:anywhere] tabular-nums">{money(row.amount, currency)}</span>
            </div>
            <div className="mt-2 h-2 overflow-hidden rounded-full bg-tint" aria-hidden="true">
              <div className="h-full rounded-full bg-highlight" style={{ width: (maximum ? Number(row.amount) / maximum * 100 : 0) + '%' }} />
            </div>
          </li>)}</ul>}
    </Card>
  )
}

const firstMonth = '0001-01'
const lastMonth = '9999-11'

export function DashboardPage() {
  const [month, setMonth] = useState(today().slice(0, 7))
  const [monthInput, setMonthInput] = useState(month)
  const from = month < '0001-06' ? firstMonth : shiftMonth(month, -5)
  const next = shiftMonth(month, 1)
  const load = useCallback((signal: AbortSignal) => loadDashboard(month, from + '-01', next + '-01', signal), [month, from, next])
  const result = useResource(load)
  const data = result.data
  const overview = data?.overview
  const categoryNames = new Map(data?.categories.map(({ id, name }) => [id, name]))
  const accountNames = new Map(overview?.accounts.map(({ id, name }) => [id, name]))
  const totals = overview ? [
    { label: 'Total account balance', period: 'All accounts', amount: overview.totalAccountBalance, icon: Wallet },
    { label: 'Monthly income', period: displayMonth(month), amount: overview.period.income, icon: ArrowDownLeft },
    { label: 'Monthly expenses', period: displayMonth(month), amount: overview.period.expenses, icon: ArrowUpRight },
    { label: 'Net cash flow', period: displayMonth(month), amount: overview.period.netCashFlow, icon: ArrowLeftRight },
  ] : []

  return (
    <div className="space-y-6">
      <PageHeading title="Dashboard" subtitle="See where your money stands and how it moved this month."
        action={<TextField id="dashboard-month" label="Reporting month" type="month" min={firstMonth} max={lastMonth} value={monthInput}
          onChange={(event) => {
            const value = event.target.value
            setMonthInput(value)
            if (/^[0-9]{4}-(?:0[1-9]|1[0-2])$/.test(value) && value >= firstMonth && value <= lastMonth) setMonth(value)
          }} onBlur={() => setMonthInput(month)} />} />
      {result.loading && <LoadingSkeleton label="Loading financial overview…" layout="overview" />}
      {result.failed && <ErrorNotice message="Your dashboard could not be loaded." retry={result.refresh} />}
      {data && overview && <>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          {totals.map(({ label, period, amount, icon: Icon }, index) => (
            <Card key={label} className={'min-w-0 ' + (index === 0 ? 'border-brand-primary bg-brand-primary text-slate-50' : '')}>
              <span className={'grid size-10 place-items-center rounded-xl ' + (index === 0 ? 'bg-emerald-400/15 text-emerald-300' : 'bg-tint text-highlight')}>
                <Icon aria-hidden="true" className="size-5" />
              </span>
              <h2 className={'mt-4 text-sm font-medium ' + (index === 0 ? 'text-slate-200' : 'text-muted')}>{label}</h2>
              <p className="mt-1 text-2xl font-semibold tracking-tight [overflow-wrap:anywhere] tabular-nums">{money(amount, overview.currency)}</p>
              <p className={'mt-2 text-xs ' + (index === 0 ? 'text-slate-300' : 'text-muted')}>{period}</p>
            </Card>
          ))}
        </div>
        <div className="grid gap-4 xl:grid-cols-[minmax(0,1.45fr)_minmax(0,1fr)]">
          <MonthlyTrend points={data.trend} currency={overview.currency} />
          <ExpenseBreakdown rows={data.breakdown} currency={overview.currency} />
        </div>
        <div className="grid gap-4 xl:grid-cols-[minmax(0,1.45fr)_minmax(0,1fr)]">
          <Card>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-lg font-semibold tracking-tight">Recent transactions</h2>
              <Link to={'/transactions?from=' + month + '-01&to=' + next + '-01'} className="text-sm font-semibold text-highlight hover:underline">View month’s transactions</Link>
            </div>
            {!overview.recentTransactions.length ? <p className="mt-4 text-sm text-muted">No transactions in the selected month.</p> :
              <ul className="mt-2 divide-y divide-line">{overview.recentTransactions.map((item) => (
                <li key={item.id} className="flex items-start justify-between gap-3 py-3">
                  <div className="min-w-0 space-y-1">
                    <p className="break-words text-sm font-medium">{item.description || categoryNames.get(item.categoryId) || 'Transaction'}</p>
                    <p className="break-words text-xs text-muted">{accountNames.get(item.accountId) ?? 'Account'} · {displayDate(item.transactionDate)}</p>
                  </div>
                  <div className="max-w-[52%] space-y-1 text-right">
                    <p className="text-sm font-semibold [overflow-wrap:anywhere] tabular-nums">{money(item.type === 'EXPENSE' ? '-' + item.amount : item.amount, item.currency)}</p>
                    <DirectionBadge type={item.type} />
                  </div>
                </li>
              ))}</ul>}
          </Card>
          <Card>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-lg font-semibold tracking-tight">Accounts</h2>
              <Link to="/accounts" className="text-sm font-semibold text-highlight hover:underline">Manage accounts</Link>
            </div>
            {!overview.accounts.length ? <p className="mt-4 text-sm text-muted">No accounts yet.</p> :
              <ul className="mt-2 divide-y divide-line">{overview.accounts.map((account) => <li key={account.id} className="flex justify-between gap-3 py-3 text-sm">
                <Link to={'/transactions?accountId=' + account.id} className="min-w-0 break-words font-medium hover:underline">{account.name}</Link>
                <span className="max-w-[52%] text-right font-semibold [overflow-wrap:anywhere] tabular-nums">{money(account.balance, account.currency)}</span>
              </li>)}</ul>}
          </Card>
        </div>
        <div className="grid gap-4 lg:grid-cols-2">
          <Card>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-lg font-semibold tracking-tight">Monthly budgets</h2>
              <Link to={'/budgets?month=' + month} className="text-sm font-semibold text-highlight hover:underline">Manage budgets</Link>
            </div>
            {!overview.budgets.length ? <p className="mt-4 text-sm text-muted">No budgets for {displayMonth(month)}.</p> :
              <ul className="mt-2 divide-y divide-line">{overview.budgets.map((budget) =>
                <li key={budget.id} className="py-3 text-sm">
                  <div className="flex flex-wrap justify-between gap-2">
                    <span className="break-words font-semibold">{categoryNames.get(budget.categoryId) ?? 'Budget'}</span>
                    <span className={budget.status === 'OVER_BUDGET' ? 'font-medium text-danger' : 'text-muted'}>
                      {{ ON_TRACK: 'On track', NEAR_LIMIT: 'Near limit', LIMIT_REACHED: 'Limit reached', OVER_BUDGET: 'Over budget' }[budget.status]}
                    </span>
                  </div>
                  <p className="mt-1 text-muted [overflow-wrap:anywhere] tabular-nums">{money(budget.usedAmount, overview.currency)} spent of {money(budget.amount, overview.currency)}</p>
                </li>)}</ul>}
          </Card>
          <Card>
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-lg font-semibold tracking-tight">Savings goals</h2>
              <Link to="/goals" className="text-sm font-semibold text-highlight hover:underline">Manage goals</Link>
            </div>
            {!overview.goals.items.length ? <p className="mt-4 text-sm text-muted">No savings goals yet.</p> :
              <ul className="mt-2 divide-y divide-line">{overview.goals.items.slice(0, 5).map((goal) =>
                <li key={goal.id} className="py-3 text-sm">
                  <div className="flex flex-wrap justify-between gap-2"><span className="break-words font-semibold">{goal.name}</span>
                    <span className="text-muted tabular-nums">{goal.progressPercent}%</span></div>
                  <p className="mt-1 text-muted [overflow-wrap:anywhere] tabular-nums">{money(goal.savedAmount, overview.currency)} saved of {money(goal.targetAmount, overview.currency)}</p>
                </li>)}</ul>}
            {overview.goals.totalItems > 5 && <p className="mt-3 text-sm text-muted">Showing 5 of {overview.goals.totalItems} goals.</p>}
          </Card>
        </div>
      </>}
    </div>
  )
}
