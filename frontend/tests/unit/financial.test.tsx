import { AxiosError, AxiosHeaders } from 'axios'
import type { AxiosResponse } from 'axios'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { expect, it, vi } from 'vitest'
import { AccountsPage } from '../../src/features/accounts/AccountsPage'
import { CategoriesPage } from '../../src/features/categories/CategoriesPage'
import { ReportsPage } from '../../src/features/insights/ReportsPage'
import { BudgetsPage } from '../../src/features/planning/BudgetsPage'
import { GoalsPage } from '../../src/features/planning/GoalsPage'
import { api } from '../../src/lib/api'

const config = { headers: new AxiosHeaders() }
const response = (data: unknown, status = 200): AxiosResponse => ({ data, status, statusText: '', config, headers: {} })
const failed = (status: number) => new AxiosError('Synthetic error', undefined, config, undefined, response({}, status))
const category = { id: '7c0413ac-72b0-4e65-810f-7aec20885647', type: 'EXPENSE', name: 'Synthetic food', icon: 'utensils', color: null }

it('shows duplicate-name feedback while preserving the exact account opening balance', async () => {
  vi.spyOn(api, 'get').mockResolvedValue(response([]))
  const create = vi.spyOn(api, 'post').mockRejectedValue(failed(409))
  render(<MemoryRouter><AccountsPage /></MemoryRouter>)
  const user = userEvent.setup()
  await user.click(await screen.findByRole('button', { name: 'Add account' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByLabelText('Account name'), 'Cash wallet')
  await user.type(within(dialog).getByLabelText('Opening balance'), '-0.01')
  await user.click(within(dialog).getByRole('button', { name: 'Create account' }))
  expect(create).toHaveBeenCalledWith('/accounts', { name: 'Cash wallet', type: 'BANK', openingBalance: '-0.01' })
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('already exists')
})

it('uses only supported category icons and colors from the form', async () => {
  vi.spyOn(api, 'get').mockResolvedValue(response([category]))
  const create = vi.spyOn(api, 'post').mockResolvedValue(response(category, 201))
  render(<MemoryRouter><CategoriesPage /></MemoryRouter>)
  expect(await screen.findByText(category.name)).toBeVisible()
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: 'Add category' }))
  const dialog = screen.getByRole('dialog')
  await user.type(within(dialog).getByLabelText('Category name'), 'Weekend');
  await user.selectOptions(within(dialog).getByLabelText('Icon'), 'film')
  await user.click(within(dialog).getByRole('button', { name: 'Violet' }))
  await user.click(within(dialog).getByRole('button', { name: 'Create category' }))
  await waitFor(() => expect(create).toHaveBeenCalledWith('/categories', { name: 'Weekend', type: 'EXPENSE', color: '#8B5CF6', icon: 'film' }))
})

it('preserves signed backend budget values and announces usage above 100%', async () => {
  vi.spyOn(api, 'get').mockImplementation(async (path) => response(path === '/categories' ? [category] : [{
    id: 'budget', categoryId: category.id, amount: '10.00', usedAmount: '12.25',
    remainingAmount: '-2.25', utilizationPercent: '122.50', currency: 'LKR', status: 'OVER_BUDGET',
  }]))
  render(<MemoryRouter><BudgetsPage /></MemoryRouter>)
  expect(await screen.findByText('Over budget')).toBeVisible()
  expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuetext', '122.50%')
  expect(screen.getByRole('progressbar')).toHaveAttribute('aria-valuenow', '100')
  expect(screen.getByText(/-LKR\s2\.25/)).toBeVisible()
})

it('records an above-target goal contribution with a date and no account transfer fields', async () => {
  const goal = { id: 'fixture-goal', name: 'Synthetic goal', status: 'IN_PROGRESS', deadline: null, targetAmount: '20.00', savedAmount: '0.00',
    remainingAmount: '20.00', progressPercent: '0.00', currency: 'LKR' }
  vi.spyOn(api, 'get').mockImplementation(async (path) => response({
    items: path === '/goals' ? [goal] : [], totalItems: 1, page: 0, size: 10, totalPages: 1,
  }))
  const add = vi.spyOn(api, 'post').mockResolvedValue(response({}, 201))
  render(<MemoryRouter><GoalsPage /></MemoryRouter>)
  const user = userEvent.setup()
  await user.click(await screen.findByRole('button', { name: 'Add contribution to Synthetic goal' }))
  const dialog = screen.getByRole('dialog')
  expect(dialog).toHaveTextContent('do not withdraw from an account')
  await user.type(within(dialog).getByLabelText('Contribution amount'), '25.01')
  await user.click(within(dialog).getByRole('button', { name: 'Record contribution' }))
  await waitFor(() => expect(add).toHaveBeenCalledWith('/goals/fixture-goal/contributions', {
    amount: '25.01', contributionDate: expect.stringMatching(/^\d{4}-\d{2}-\d{2}$/),
  }))
})

it('shows actionable feedback for an oversized report', async () => {
  const get = vi.spyOn(api, 'get').mockRejectedValue(failed(422))
  render(<MemoryRouter><ReportsPage /></MemoryRouter>)
  const user = userEvent.setup()
  await user.click(screen.getByRole('button', { name: 'Download PDF' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('Choose a shorter date range')
  expect(get).toHaveBeenCalledWith('/reports/pdf', expect.objectContaining({ responseType: 'blob' }))
})
