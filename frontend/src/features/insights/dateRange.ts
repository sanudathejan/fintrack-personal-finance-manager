import { z } from 'zod'
import { shiftMonth, today } from '../ledger/format'
import { ledgerDate } from '../ledger/ledgerForms'

export type DateRange = { from: string; to: string }

function monthIndex(date: string) {
  return Number(date.slice(0, 4)) * 12 + Number(date.slice(5, 7)) - 1
}

export function rangeSchema(maxMonths: number) {
  return z.object({ from: ledgerDate, to: ledgerDate }).superRefine(({ from, to }, context) => {
    if (from >= to) {
      context.addIssue({ code: 'custom', path: ['to'], message: 'Choose a date after the start date.' })
      return
    }
    const finalMonth = monthIndex(to) - (to.endsWith('-01') ? 1 : 0)
    if (finalMonth - monthIndex(from) >= maxMonths) {
      context.addIssue({ code: 'custom', path: ['to'], message: 'Choose a range spanning at most ' + maxMonths + ' calendar months.' })
    }
  })
}

export function recentMonths(count: number): DateRange {
  const month = today().slice(0, 7)
  return { from: shiftMonth(month, 1 - count) + '-01', to: shiftMonth(month, 1) + '-01' }
}
