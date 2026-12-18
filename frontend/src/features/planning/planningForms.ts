import { z } from 'zod'
import { ledgerDate, positiveAmount } from '../ledger/ledgerForms'

export const budgetMonth = z.string().regex(/^(?!0000)[0-9]{4}-(?:0[1-9]|1[0-2])$/, 'Choose a valid month.')

export const budgetSchema = z.object({
  categoryId: z.uuid('Choose an expense category.'),
  month: budgetMonth,
  amount: positiveAmount,
})

export const goalSchema = z.object({
  name: z.string().trim().min(1, 'Enter a goal name.').max(120, 'Use at most 120 characters.'),
  targetAmount: positiveAmount,
  deadline: z.union([z.literal(''), ledgerDate]),
})

export const contributionSchema = z.object({
  amount: positiveAmount,
  contributionDate: ledgerDate,
})
