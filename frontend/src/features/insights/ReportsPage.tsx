import { useEffect, useRef, useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { isAxiosError } from 'axios'
import { Download, FileSpreadsheet, FileText } from 'lucide-react'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { ErrorNotice, Loading } from '../../components/ui/Feedback'
import { PageHeading } from '../ledger/LedgerUI'
import { DateRangeFields } from './DateRangeFields'
import { rangeSchema, recentMonths } from './dateRange'
import type { DateRange } from './dateRange'
import { downloadReport, reportType } from './insightsApi'
import type { ReportFormat } from './insightsApi'

const reportRange = rangeSchema(12)

function reportFilename(header: unknown, format: ReportFormat, range: DateRange) {
  const suggested = typeof header === 'string' ? /filename="?([a-z0-9.-]+)"?(?:;|$)/i.exec(header)?.[1] : undefined
  if (suggested && /^fintrack-\d{4}-\d{2}-\d{2}-to-\d{4}-\d{2}-\d{2}\.(csv|pdf)$/.test(suggested) && suggested.endsWith('.' + format)) {
    return suggested
  }
  const last = new Date(range.to + 'T00:00:00Z')
  last.setUTCDate(last.getUTCDate() - 1)
  return 'fintrack-' + range.from + '-to-' + last.toISOString().slice(0, 10) + '.' + format
}

function saveReport(data: Blob, filename: string) {
  const url = URL.createObjectURL(data)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  document.body.append(link)
  link.click()
  link.remove()
  window.setTimeout(() => URL.revokeObjectURL(url), 60_000)
}

export function ReportsPage() {
  const [status, setStatus] = useState<{ format: ReportFormat; percent?: number }>()
  const [error, setError] = useState('')
  const [completed, setCompleted] = useState('')
  const controller = useRef<AbortController>(null)
  const { register, handleSubmit, formState: { errors } } = useForm({
    defaultValues: recentMonths(1),
    resolver: zodResolver(reportRange),
  })
  useEffect(() => () => controller.current?.abort(), [])

  async function run(format: ReportFormat, range: DateRange) {
    if (controller.current) return
    const request = new AbortController()
    controller.current = request
    setError('')
    setCompleted('')
    setStatus({ format })
    try {
      const { data, headers } = await downloadReport(format, range, request.signal, ({ loaded, total }) => {
        if (!request.signal.aborted && total && total > 0) {
          setStatus({ format, percent: Math.min(100, Math.round(loaded / total * 100)) })
        }
      })
      if (request.signal.aborted) return
      if (!data.size || data.type.split(';')[0] !== reportType[format]) throw new Error('Unexpected report format')
      const name = reportFilename(headers['content-disposition'], format, range)
      saveReport(data, name)
      setCompleted(name)
    } catch (failure) {
      if (request.signal.aborted) return
      const code = isAxiosError(failure) ? failure.response?.status : undefined
      setError(code === 422 ? 'This report contains too many transactions. Choose a shorter date range.'
        : code === 400 ? 'Choose a valid report date range.'
          : 'Report download failed. Check your connection and try again.')
    } finally {
      if (!request.signal.aborted) setStatus(undefined)
      controller.current = null
    }
  }

  return <div className="space-y-6">
    <PageHeading title="Reports" subtitle="Download your recorded transactions and period totals." />
    <Card>
      <h2 className="text-lg font-semibold tracking-tight">Report period</h2>
      <form noValidate onSubmit={(event) => void handleSubmit((range) => run('csv', range))(event)} className="mt-4 space-y-5">
        <fieldset disabled={Boolean(status)} className="max-w-2xl"><legend className="sr-only">Report dates</legend>
          <DateRangeFields register={register} errors={errors} />
        </fieldset>
        <div className="grid gap-3 sm:grid-cols-2">
          <div className="flex flex-col items-start gap-3 rounded-xl border border-line p-4">
            <FileSpreadsheet aria-hidden="true" className="size-5 text-highlight" />
            <div><h3 className="font-semibold">Transaction CSV</h3><p className="mt-1 text-sm text-muted">A spreadsheet-ready transaction list.</p></div>
            <Button type="submit" disabled={Boolean(status)} className="mt-auto"><Download aria-hidden="true" className="size-4" /> Download CSV</Button>
          </div>
          <div className="flex flex-col items-start gap-3 rounded-xl border border-line p-4">
            <FileText aria-hidden="true" className="size-5 text-highlight" />
            <div><h3 className="font-semibold">Financial summary PDF</h3><p className="mt-1 text-sm text-muted">A printable summary with totals, category spending, and transactions.</p></div>
            <Button variant="secondary" disabled={Boolean(status)} className="mt-auto"
              onClick={() => void handleSubmit((range) => run('pdf', range))()}><Download aria-hidden="true" className="size-4" /> Download PDF</Button>
          </div>
        </div>
        {status && <div className="space-y-2">
          <Loading label={'Downloading ' + status.format.toUpperCase() + (status.percent === undefined ? '…' : ' · ' + status.percent + '%')} />
          {status.percent !== undefined && <progress className="block w-full accent-highlight" aria-label="Report download progress" value={status.percent} max={100} />}
        </div>}
        {error && <ErrorNotice message={error} />}
        {completed && <p className="break-words text-sm text-highlight" role="status">Download started for {completed}.</p>}
      </form>
    </Card>
  </div>
}
