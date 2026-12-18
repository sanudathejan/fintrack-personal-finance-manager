import { useCallback, useState } from 'react'
import { Pencil, Plus, Trash2, WalletCards } from 'lucide-react'
import { Link, useSearchParams } from 'react-router-dom'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { Dialog } from '../../components/ui/Dialog'
import { ErrorNotice, Loading } from '../../components/ui/Feedback'
import { SelectField } from '../../components/ui/SelectField'
import { TextField } from '../../components/ui/TextField'
import { displayMonth, today } from '../ledger/format'
import { categoriesApi } from '../ledger/ledgerApi'
import type { Category } from '../ledger/ledgerApi'
import { FormActions, PageHeading, RemoveDialog } from '../ledger/LedgerUI'
import { notifyLedgerChange } from '../ledger/notifyLedgerChange'
import { useLedgerForm } from '../ledger/useLedgerForm'
import { useResource } from '../ledger/useResource'
import { budgetMonth, budgetSchema } from './planningForms'
import { AmountSummary, ProgressMeter } from './PlanningUI'
import { budgetsApi } from './planningApi'
import type { Budget } from './planningApi'

const conflict = 'A budget already exists for this category and month.'
const statuses = {
  ON_TRACK: { label: 'On track', tone: 'normal' },
  NEAR_LIMIT: { label: 'Near limit', tone: 'warning' },
  LIMIT_REACHED: { label: 'Limit reached', tone: 'warning' },
  OVER_BUDGET: { label: 'Over budget', tone: 'danger' },
} as const

function BudgetEditor({ budget, month, categories, close, onSaved }: {
  budget?: Budget; month: string; categories: Category[]; close: () => void; onSaved: (month: string) => void
}) {
  const { register, submit, failure, formState: { errors, isSubmitting } } = useLedgerForm(
    budgetSchema, { categoryId: budget?.categoryId ?? '', month, amount: budget?.amount ?? '' },
    (values) => budget ? budgetsApi.update(budget.id, values) : budgetsApi.create(values),
    (saved) => onSaved(saved.month), conflict,
  )

  return (
    <Dialog open title={budget ? 'Edit budget' : 'New budget'} onClose={() => { if (!isSubmitting) close() }}>
      <form noValidate onSubmit={submit} className="space-y-4">
        <SelectField label="Expense category" {...register('categoryId')} error={errors.categoryId?.message}>
          <option value="">Choose a category</option>
          {categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}
        </SelectField>
        <TextField id="budget-form-month" label="Month" type="month" min="0001-01" max="9999-12"
          {...register('month')} error={errors.month?.message} />
        <TextField id="budget-limit" label="Budget limit" inputMode="decimal" {...register('amount')} error={errors.amount?.message} />
        {failure && <ErrorNotice message={failure} />}
        <FormActions pending={isSubmitting} close={close} text={budget ? 'Save budget' : 'Create budget'} />
      </form>
    </Dialog>
  )
}

export function BudgetsPage() {
  const [params] = useSearchParams()
  const [month, setMonth] = useState(() => budgetMonth.safeParse(params.get('month')).data ?? today().slice(0, 7))
  const [monthInput, setMonthInput] = useState(month)
  const [editor, setEditor] = useState<Budget | 'new'>()
  const [removing, setRemoving] = useState<Budget>()
  const load = useCallback((signal: AbortSignal) => budgetsApi.list(month, signal), [month])
  const result = useResource(load)
  const categories = useResource(categoriesApi.list)
  const expenses = categories.data?.filter((category) => category.type === 'EXPENSE')
  const names = new Map(expenses?.map(({ id, name }) => [id, name]))
  const retry = () => {
    if (result.failed) result.refresh()
    if (categories.failed) categories.refresh()
  }

  return (
    <div className="space-y-6">
      <PageHeading title="Budgets" subtitle="Plan monthly spending by category and track it against your limits."
        action={Boolean(expenses?.length) && <Button onClick={() => setEditor('new')}><Plus aria-hidden="true" className="size-4" /> Add budget</Button>} />
      <div className="max-w-60">
        <TextField id="budget-month" label="Budget month" type="month" min="0001-01" max="9999-12"
          value={monthInput} onBlur={() => setMonthInput(month)} onChange={(event) => {
            const next = event.target.value
            setMonthInput(next)
            if (budgetMonth.safeParse(next).success) setMonth(next)
          }} />
      </div>
      {(result.loading || categories.loading) && <Card><Loading label="Loading monthly budgets…" /></Card>}
      {(result.failed || categories.failed) && <ErrorNotice message="Budgets or expense categories could not be loaded." retry={retry} />}
      {result.data && expenses && <>
        {!result.data.length && <Card>
          <h2 className="font-semibold">No budgets for {displayMonth(month)}</h2>
          <p className="mt-2 text-sm text-muted">{expenses.length ? 'Add a budget to track spending against a monthly limit.' :
            <>Create an <Link to="/categories" className="font-semibold text-highlight underline">expense category</Link> to set a budget.</>}</p>
        </Card>}
        <div className="grid gap-4 xl:grid-cols-2">
          {result.data.map((budget) => {
            const name = names.get(budget.categoryId) ?? 'Expense category'
            const status = statuses[budget.status]
            return <Card key={budget.id} className="min-w-0 space-y-4">
              <div className="flex items-start gap-3">
                <span className="grid size-11 shrink-0 place-items-center rounded-xl bg-tint text-highlight"><WalletCards aria-hidden="true" className="size-5" /></span>
                <div className="min-w-0 flex-1">
                  <h2 className="break-words text-lg font-semibold tracking-tight">{name}</h2>
                  <p className={'text-sm font-medium ' + (status.tone === 'danger' ? 'text-danger' : status.tone === 'warning' ? 'text-warning-text' : 'text-highlight')}>{status.label}</p>
                </div>
                <Button variant="quiet" className="size-10 shrink-0 px-0" aria-label={'Edit budget ' + name} onClick={() => setEditor(budget)}>
                  <Pencil aria-hidden="true" className="size-4" />
                </Button>
                <Button variant="quiet" className="size-10 shrink-0 px-0 text-danger" aria-label={'Delete budget ' + name} onClick={() => setRemoving(budget)}>
                  <Trash2 aria-hidden="true" className="size-4" />
                </Button>
              </div>
              <ProgressMeter label="Budget used" percent={budget.utilizationPercent} tone={status.tone} />
              <AmountSummary currency={budget.currency} values={[
                { label: 'Limit', amount: budget.amount }, { label: 'Spent', amount: budget.usedAmount },
                { label: 'Remaining', amount: budget.remainingAmount },
              ]} />
            </Card>
          })}
        </div>
      </>}
      {editor && expenses && <BudgetEditor budget={editor === 'new' ? undefined : editor} month={editor === 'new' ? month : editor.month}
        categories={expenses} close={() => setEditor(undefined)} onSaved={(next) => {
          notifyLedgerChange(editor === 'new' ? 'Budget created.' : 'Budget updated.')
          setEditor(undefined)
          setMonth(next)
          setMonthInput(next)
          result.refresh()
        }} />}
      {removing && <RemoveDialog title="Delete budget?" name={names.get(removing.categoryId) ?? 'This budget'}
        message="Your recorded expenses will stay in the ledger." conflict="This budget could not be deleted."
        remove={() => budgetsApi.remove(removing.id)} close={() => setRemoving(undefined)}
        onRemoved={() => { notifyLedgerChange('Budget deleted.'); setRemoving(undefined); result.refresh() }} />}
    </div>
  )
}
