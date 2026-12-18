import { api } from '../../lib/api'

export const accountTypes = ['BANK', 'CASH', 'SAVINGS'] as const
export const directions = ['INCOME', 'EXPENSE'] as const
export const transactionSorts = ['transactionDate,desc', 'transactionDate,asc', 'amount,desc', 'amount,asc'] as const

export type AccountType = typeof accountTypes[number]
export type Direction = typeof directions[number]
export type TransactionSort = typeof transactionSorts[number]

export type AccountInput = { name: string; type: AccountType; openingBalance?: string }
export type Account = Omit<AccountInput, 'openingBalance'> & {
  id: string; openingBalance: string; balance: string; currency: string; createdAt: string
}
export type CategoryInput = { name: string; type: Direction; color: string | null; icon: string | null }
export type Category = CategoryInput & { id: string }
export type TransactionInput = {
  type: Direction; accountId: string; categoryId: string; amount: string; transactionDate: string
  description: string | null
}
export type Transaction = TransactionInput & { id: string; currency: string; createdAt: string }
export type Page<T> = { items: T[]; page: number; size: number; totalItems: number; totalPages: number }
export type TransactionQuery = {
  type?: Direction; accountId?: string; categoryId?: string; from?: string; to?: string; q?: string
  sort: TransactionSort; page: number; size: number
}

type Totals = { income: string; expenses: string; netCashFlow: string }
export type MonthPoint = Totals & { month: string }
export type CategoryAmount = { categoryId: string; categoryName: string; amount: string }
export type Dashboard = {
  month: string
  currency: string
  totalAccountBalance: string
  period: Totals
  recentTransactions: Transaction[]
  accounts: Account[]
  budgets: {
    id: string; categoryId: string; amount: string; usedAmount: string
    status: 'ON_TRACK' | 'NEAR_LIMIT' | 'LIMIT_REACHED' | 'OVER_BUDGET'
  }[]
  goals: Page<{ id: string; name: string; savedAmount: string; targetAmount: string; progressPercent: string }>
}

export function resource<View, Input>(path: string) {
  return {
    create: (data: Input) => api.post<View>(path, data).then((response) => response.data),
    update: (id: string, data: Input) => api.put<View>(path + '/' + id, data).then((response) => response.data),
    remove: (id: string) => api.delete<void>(path + '/' + id),
  }
}

export const accountsApi = {
  ...resource<Account, AccountInput>('/accounts'),
  list: (signal: AbortSignal, type?: AccountType) =>
    api.get<Account[]>('/accounts', { params: { type }, signal }).then((response) => response.data),
}
export const categoriesApi = {
  ...resource<Category, CategoryInput>('/categories'),
  list: (signal: AbortSignal) => api.get<Category[]>('/categories', { signal }).then((response) => response.data),
}
export const transactionsApi = {
  ...resource<Transaction, TransactionInput>('/transactions'),
  list: (query: TransactionQuery, signal: AbortSignal) =>
    api.get<Page<Transaction>>('/transactions', { params: query, signal }).then((response) => response.data),
}

export async function loadDashboard(month: string, from: string, to: string, signal: AbortSignal) {
  const [overview, trend, breakdown, categories] = await Promise.all([
    api.get<Dashboard>('/dashboard', { params: { month }, signal }),
    api.get<{ months: MonthPoint[] }>('/analytics/monthly', { params: { from, to }, signal }),
    api.get<{ categories: CategoryAmount[] }>('/analytics/categories', { params: { from: month + '-01', to, type: 'EXPENSE' }, signal }),
    categoriesApi.list(signal),
  ])
  return { overview: overview.data, trend: trend.data.months, breakdown: breakdown.data.categories, categories }
}
