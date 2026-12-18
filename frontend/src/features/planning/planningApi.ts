import { api } from '../../lib/api'
import { resource } from '../ledger/ledgerApi'
import type { Page } from '../ledger/ledgerApi'

type BudgetInput = { categoryId: string; month: string; amount: string }
export type Budget = BudgetInput & {
  id: string; usedAmount: string; remainingAmount: string; utilizationPercent: string; currency: string
  status: 'ON_TRACK' | 'NEAR_LIMIT' | 'LIMIT_REACHED' | 'OVER_BUDGET'
}

type GoalInput = { name: string; targetAmount: string; deadline: string | null }
export type Goal = GoalInput & {
  id: string; savedAmount: string; remainingAmount: string; progressPercent: string; currency: string
  status: 'IN_PROGRESS' | 'COMPLETED' | 'OVERDUE'
}

type ContributionInput = { amount: string; contributionDate: string }
export type Contribution = ContributionInput & { id: string; goalId: string; currency: string }

export const budgetsApi = {
  ...resource<Budget, BudgetInput>('/budgets'),
  list: (month: string, signal: AbortSignal) =>
    api.get<Budget[]>('/budgets', { params: { month }, signal }).then((response) => response.data),
}

export const goalsApi = {
  ...resource<Goal, GoalInput>('/goals'),
  list: (page: number, signal: AbortSignal) =>
    api.get<Page<Goal>>('/goals', { params: { page, size: 12 }, signal }).then((response) => response.data),
  history: (id: string, page: number, signal: AbortSignal) =>
    api.get<Page<Contribution>>('/goals/' + id + '/contributions', { params: { page, size: 10 }, signal })
      .then((response) => response.data),
  contribute: (id: string, input: ContributionInput) => api.post<Contribution>('/goals/' + id + '/contributions', input),
}
