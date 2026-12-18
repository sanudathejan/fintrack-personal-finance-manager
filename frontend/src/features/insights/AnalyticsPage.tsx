import { useCallback, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { ErrorNotice, Loading } from '../../components/ui/Feedback'
import { SelectField } from '../../components/ui/SelectField'
import { PageHeading } from '../ledger/LedgerUI'
import type { Direction } from '../ledger/ledgerApi'
import { useResource } from '../ledger/useResource'
import { CategoryChart, TrendCharts } from './AnalyticsCharts'
import { DateRangeFields } from './DateRangeFields'
import { rangeSchema, recentMonths } from './dateRange'
import { getCategoryBreakdown, getMonthlyTrend } from './insightsApi'

const schema = rangeSchema(24)

export function AnalyticsPage() {
  const [range, setRange] = useState(() => recentMonths(12))
  const [type, setType] = useState<Direction>('EXPENSE')
  const { register, handleSubmit, formState: { errors } } = useForm({
    defaultValues: range,
    resolver: zodResolver(schema),
  })
  const trend = useResource(useCallback((signal: AbortSignal) => getMonthlyTrend(range, signal), [range]))
  const breakdown = useResource(useCallback((signal: AbortSignal) => getCategoryBreakdown(range, type, signal), [range, type]))

  return <div className="space-y-6">
    <PageHeading title="Analytics" subtitle="Explore recorded income, spending, and cash flow over time." />
    <Card>
      <form noValidate onSubmit={handleSubmit(setRange)} className="space-y-3">
        <div className="max-w-2xl"><DateRangeFields register={register} errors={errors} /></div>
        <Button type="submit">Apply date range</Button>
      </form>
    </Card>
    {trend.loading && <Card><Loading label="Loading monthly trends…" /></Card>}
    {trend.failed && <ErrorNotice message="Monthly trends could not be loaded." retry={trend.refresh} />}
    {trend.data && <TrendCharts months={trend.data.months} currency={trend.data.currency} />}
    <div className="space-y-3">
      <SelectField label="Category breakdown type" className="max-w-60" value={type}
        onChange={(event) => setType(event.target.value === 'INCOME' ? 'INCOME' : 'EXPENSE')}>
        <option value="EXPENSE">Expenses</option><option value="INCOME">Income</option>
      </SelectField>
      {breakdown.loading && <Card><Loading label="Loading category breakdown…" /></Card>}
      {breakdown.failed && <ErrorNotice message="The category breakdown could not be loaded." retry={breakdown.refresh} />}
      {breakdown.data && <CategoryChart rows={breakdown.data.categories} currency={breakdown.data.currency} type={type} />}
    </div>
  </div>
}
