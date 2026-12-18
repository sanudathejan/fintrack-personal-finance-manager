import type { AxiosProgressEvent } from 'axios'
import { api } from '../../lib/api'
import type { CategoryAmount, Direction, MonthPoint } from '../ledger/ledgerApi'
import type { DateRange } from './dateRange'

export function getMonthlyTrend(range: DateRange, signal: AbortSignal) {
  return api.get<{ currency: string; months: MonthPoint[] }>('/analytics/monthly', { params: range, signal })
    .then((response) => response.data)
}

export function getCategoryBreakdown(range: DateRange, type: Direction, signal: AbortSignal) {
  return api.get<{ currency: string; categories: CategoryAmount[] }>('/analytics/categories', { params: { ...range, type }, signal })
    .then((response) => response.data)
}

export type ReportFormat = 'csv' | 'pdf'
export const reportType = { csv: 'text/csv', pdf: 'application/pdf' } as const

export function downloadReport(
  format: ReportFormat, range: DateRange, signal: AbortSignal, onDownloadProgress: (event: AxiosProgressEvent) => void,
) {
  return api.get<Blob>('/reports/' + format, {
    params: range, signal, responseType: 'blob', timeout: 60_000,
    headers: { Accept: reportType[format] + ', application/problem+json' },
    onDownloadProgress,
  })
}
