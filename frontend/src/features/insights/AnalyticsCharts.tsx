import { Bar, BarChart, CartesianGrid, Line, LineChart, ReferenceLine, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { Card } from '../../components/ui/Card'
import { displayMonth, displayShortMonth, money } from '../ledger/format'
import type { CategoryAmount, Direction, MonthPoint } from '../ledger/ledgerApi'

const axis = { tickLine: false, axisLine: false, tick: { fill: 'var(--fintrack-muted)', fontSize: 11 } }
const grid = 'var(--fintrack-border)'
const compact = new Intl.NumberFormat('en', { notation: 'compact', maximumFractionDigits: 1 })
const tickNumber = (value: number) => compact.format(value)
const shortLabel = (value: string, length: number) => {
  const characters = Array.from(value)
  return characters.length > length ? characters.slice(0, length - 1).join('') + '…' : value
}

function MoneyTip({ title, values, currency }: {
  title: string; values: { label: string; amount: string }[]; currency: string
}) {
  return <div className="max-w-60 rounded-xl border border-line bg-surface p-3 text-sm shadow-lg">
    <p className="mb-1 break-words font-semibold">{title}</p>
    {values.map(({ label, amount }) => <p key={label} className="text-muted">
      {label} <strong className="font-semibold text-foreground [overflow-wrap:anywhere]">{money(amount, currency)}</strong>
    </p>)}
  </div>
}

export function TrendCharts({ months, currency }: { months: MonthPoint[]; currency: string }) {
  if (!months.some((month) => /[1-9]/.test(month.income) || /[1-9]/.test(month.expenses))) {
    return <Card><h2 className="font-semibold">No activity in this range</h2><p className="mt-2 text-sm text-muted">Choose dates containing recorded income or expenses.</p></Card>
  }
  const byMonth = new Map(months.map((month) => [month.month, month]))
  const points = months.map((month) => ({
    month: month.month, income: Number(month.income), expenses: Number(month.expenses), netCashFlow: Number(month.netCashFlow),
  }))

  function tooltip(label: unknown, net: boolean) {
    const month = typeof label === 'string' ? byMonth.get(label) : undefined
    if (!month) return null
    const values = net ? [{ label: 'Net cash flow', amount: month.netCashFlow }] : [
      { label: 'Income', amount: month.income }, { label: 'Expenses', amount: month.expenses },
    ]
    return <MoneyTip title={displayMonth(month.month)} values={values} currency={currency} />
  }

  return (
    <>
      <div className="grid gap-4 xl:grid-cols-2">
        <Card className="min-w-0" aria-label="Income and expense chart">
          <h2 className="text-lg font-semibold tracking-tight">Income and expenses</h2>
          <div className="mt-3 flex flex-wrap gap-4 text-xs font-medium text-muted">
            <span className="flex items-center gap-2"><i className="h-0.5 w-5 bg-highlight" /> Income</span>
            <span className="flex items-center gap-2"><i className="w-5 border-t-2 border-dashed border-[var(--fintrack-chart-expense)]" /> Expenses</span>
          </div>
          <div className="mt-3 h-60 min-w-0">
            <ResponsiveContainer width="100%" height="100%" minWidth={0}>
              <LineChart data={points} margin={{ top: 8, right: 16, left: 0, bottom: 0 }}>
                <CartesianGrid stroke={grid} vertical={false} />
                <XAxis dataKey="month" {...axis} tickFormatter={displayShortMonth} minTickGap={14} />
                <YAxis {...axis} width={43} tickFormatter={tickNumber} />
                <Tooltip content={({ active, label }) => active ? tooltip(label, false) : null} />
                <Line dataKey="income" name="Income" stroke="var(--fintrack-highlight)" strokeWidth={2.5} dot={{ r: 2 }} isAnimationActive={false} />
                <Line dataKey="expenses" name="Expenses" stroke="var(--fintrack-chart-expense)" strokeDasharray="5 3" strokeWidth={2.5}
                  dot={{ r: 2 }} isAnimationActive={false} />
              </LineChart>
            </ResponsiveContainer>
          </div>
        </Card>
        <Card className="min-w-0" aria-label="Net cash flow chart">
          <h2 className="text-lg font-semibold tracking-tight">Net cash flow</h2>
          <p className="mt-3 text-xs text-muted">Monthly income minus expenses · {currency}</p>
          <div className="mt-3 h-60 min-w-0">
            <ResponsiveContainer width="100%" height="100%" minWidth={0}>
              <BarChart data={points} margin={{ top: 8, right: 16, left: 0, bottom: 0 }}>
                <CartesianGrid stroke={grid} vertical={false} />
                <XAxis dataKey="month" {...axis} tickFormatter={displayShortMonth} minTickGap={14} />
                <YAxis {...axis} width={43} tickFormatter={tickNumber} />
                <ReferenceLine y={0} stroke="var(--fintrack-muted)" />
                <Tooltip cursor={{ fill: 'var(--fintrack-tint)' }} content={({ active, label }) => active ? tooltip(label, true) : null} />
                <Bar dataKey="netCashFlow" name="Net cash flow" fill="var(--fintrack-highlight)" maxBarSize={32} isAnimationActive={false} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>
      </div>
      <Card>
        <details>
          <summary className="cursor-pointer text-sm font-semibold text-highlight">View exact monthly values</summary>
          <div className="mt-3 overflow-x-auto">
            <table className="w-full min-w-[26rem] text-left text-sm">
              <thead><tr>{['Month', 'Income', 'Expenses', 'Net cash flow'].map((name) =>
                <th key={name} scope="col" className="p-2 font-semibold">{name}</th>)}</tr></thead>
              <tbody className="divide-y divide-line">{months.map((month) => <tr key={month.month}>
                <th scope="row" className="p-2 text-left font-medium">{displayMonth(month.month)}</th>
                {[month.income, month.expenses, month.netCashFlow].map((amount, index) =>
                  <td key={index} className="p-2 tabular-nums">{money(amount, currency)}</td>)}
              </tr>)}</tbody>
            </table>
          </div>
        </details>
      </Card>
    </>
  )
}

export function CategoryChart({ rows, currency, type }: { rows: CategoryAmount[]; currency: string; type: Direction }) {
  const direction = type === 'INCOME' ? 'Income' : 'Expenses'
  const byId = new Map(rows.map((item) => [item.categoryId, item]))
  const points = rows.map((item) => ({ id: item.categoryId, amount: Number(item.amount) }))
  return <Card className="min-w-0">
    <h2 className="text-lg font-semibold tracking-tight">Category breakdown</h2>
    <p className="mt-1 text-sm text-muted">{direction} by category · {currency}</p>
    {!rows.length ? <p className="mt-4 text-sm text-muted">No category activity for this selection.</p> : <>
      <div className="mt-4 max-h-[24rem] overflow-y-auto">
        <div style={{ height: Math.max(148, rows.length * 34 + 35) }}>
          <ResponsiveContainer width="100%" height="100%" minWidth={0}>
            <BarChart layout="vertical" data={points} margin={{ top: 5, right: 12, left: 1, bottom: 0 }}>
              <CartesianGrid stroke={grid} horizontal={false} />
              <XAxis type="number" {...axis} tickFormatter={tickNumber} />
              <YAxis type="category" dataKey="id" {...axis} width={100} interval={0}
                tickFormatter={(id: string) => shortLabel(byId.get(id)?.categoryName ?? '', 15)} />
              <Tooltip cursor={{ fill: 'var(--fintrack-tint)' }} content={({ active, label }) => {
                const row = typeof label === 'string' ? byId.get(label) : undefined
                return active && row ? <MoneyTip title={row.categoryName} values={[{ label: direction, amount: row.amount }]} currency={currency} /> : null
              }} />
              <Bar dataKey="amount" name={direction} fill={type === 'INCOME' ? 'var(--fintrack-highlight)' : 'var(--fintrack-chart-expense)'}
                maxBarSize={17} radius={[0, 4, 4, 0]} isAnimationActive={false} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>
      <details className="mt-4 border-t border-line pt-3">
        <summary className="cursor-pointer text-sm font-semibold text-highlight">View exact category values</summary>
        <dl className="mt-2 divide-y divide-line">{rows.map((row) => <div key={row.categoryId} className="flex flex-wrap justify-between gap-2 py-2 text-sm">
          <dt className="break-words font-medium">{row.categoryName}</dt><dd className="tabular-nums">{money(row.amount, currency)}</dd>
        </div>)}</dl>
      </details>
    </>}
  </Card>
}
