import { z } from 'zod'
import { isAxiosError } from 'axios'
import { accountTypes, directions } from './ledgerApi'

const decimalPattern = /^(?:0|[1-9][0-9]{0,16})(?:\.[0-9]{1,2})?$/

const decimalMessage = 'Use up to 17 whole digits and two decimal places, without separators.'

export const accountSchema = z.object({
  name: z.string().trim().min(1, 'Enter an account name.').max(100, 'Use at most 100 characters.'),
  type: z.enum(accountTypes),
  openingBalance: z.string().refine((value) => value === '' || decimalPattern.test(value.replace(/^-/, '')), decimalMessage),
})

export const categorySchema = z.object({
  name: z.string().trim().min(1, 'Enter a category name.').max(80, 'Use at most 80 characters.'),
  type: z.enum(directions),
  color: z.string().refine((value) => value === '' || /^#[0-9a-fA-F]{6}$/.test(value), 'Choose a valid color.'),
  icon: z.string(),
})

export const ledgerDate = z.iso.date().refine((value) => !value.startsWith('0000-'), 'Choose a year from 0001 to 9999.')
export const positiveAmount = z.string().regex(decimalPattern, decimalMessage)
  .refine((value) => /[1-9]/.test(value), 'Enter an amount greater than zero.')
export const transactionSchema = z.object({
  type: z.enum(directions),
  accountId: z.uuid('Choose an account.'),
  categoryId: z.uuid('Choose a matching category.'),
  amount: positiveAmount,
  transactionDate: ledgerDate,
  description: z.string().max(500, 'Use at most 500 characters.'),
})

type Problem = { violations?: Array<{ field: string; message: string }> }

export function ledgerProblem(error: unknown, conflict: string) {
  if (!isAxiosError<Problem>(error)) return { message: 'The change could not be completed.' }
  const status = error.response?.status
  const fields = error.response?.data?.violations
  if (status === 400) return {
    message: 'Check the details and try again.',
    fields: Array.isArray(fields) ? fields : undefined,
  }
  if (status === 409) return { message: conflict }
  if (status === 404) return { message: 'This item is no longer available. Close the form and refresh the list.' }
  if (status === 403) return { message: 'FinTrack could not authorize this change.' }
  if (!status) return { message: 'FinTrack could not reach the server. Check the list before retrying.' }
  return { message: 'The change could not be completed. Try again.' }
}
