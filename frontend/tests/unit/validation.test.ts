import { describe, expect, it } from 'vitest'
import { authFormSchema } from '../../src/features/auth/contracts'
import { rangeSchema } from '../../src/features/insights/dateRange'
import { money } from '../../src/features/ledger/format'
import { accountSchema, categorySchema, transactionSchema } from '../../src/features/ledger/ledgerForms'
import { budgetSchema, contributionSchema } from '../../src/features/planning/planningForms'

const categoryId = 'c282c08c-dfdf-4e00-a8fa-8d1a94d551d2'
const accountId = 'ac0bca94-dc2f-4edf-9b33-3041d5d8318e'

describe('financial and identity validation', () => {
  it('normalizes identity fields and preserves password code points and spaces', () => {
    const password = ' ' + '😀'.repeat(13) + ' '
    const result = authFormSchema(true).parse({ fullName: ' Riley Example ', email: ' RILEY@EXAMPLE.TEST ', password })
    expect(result).toEqual({ fullName: 'Riley Example', email: 'riley@example.test', password })
    expect(authFormSchema(false).safeParse({ email: result.email, password: '😀'.repeat(14) }).success).toBe(false)
  })

  it.each(['0.00', '1.001', '1e2', '100000000000000000.00', '-0.50'])('rejects invalid positive monetary input %s', (amount) => {
    expect(transactionSchema.safeParse({ type: 'EXPENSE', accountId, categoryId, amount, description: '', transactionDate: '2024-02-29' }).success).toBe(false)
    expect(contributionSchema.safeParse({ amount, contributionDate: '2024-02-29' }).success).toBe(false)
  })

  it('accepts the exact supported decimal ceiling and preserves it unchanged', () => {
    const amount = '99999999999999999.99'
    expect(budgetSchema.parse({ amount, categoryId, month: '2024-02' }).amount).toBe(amount)
    expect(money(amount, 'LKR').replace(/\s/g, ' ')).toBe('LKR 99,999,999,999,999,999.99')
    expect(money('-0.01', 'LKR').replace(/\s/g, ' ')).toBe('-LKR 0.01')
  })

  it('allows a negative opening balance and rejects invalid category colors', () => {
    expect(accountSchema.parse({ name: '  Cash  ', type: 'CASH', openingBalance: '-1.23' })).toEqual({
      name: 'Cash', type: 'CASH', openingBalance: '-1.23',
    })
    expect(categorySchema.safeParse({ name: 'Food', type: 'EXPENSE', color: 'red', icon: '' }).success).toBe(false)
  })

  it('counts calendar months using an exclusive final date', () => {
    const schema = rangeSchema(12)
    expect(schema.safeParse({ from: '2024-01-22', to: '2025-01-01' }).success).toBe(true)
    expect(schema.safeParse({ from: '2024-01-22', to: '2025-01-02' }).success).toBe(false)
    expect(schema.safeParse({ from: '2024-02-29', to: '2024-02-29' }).success).toBe(false)
  })
})
