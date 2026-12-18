import { useCallback, useState } from 'react'
import { Pencil, Plus, Target, Trash2 } from 'lucide-react'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { Dialog } from '../../components/ui/Dialog'
import { ErrorNotice, Loading } from '../../components/ui/Feedback'
import { TextField } from '../../components/ui/TextField'
import { displayDate, money, today } from '../ledger/format'
import { FormActions, PageHeading, RemoveDialog } from '../ledger/LedgerUI'
import { notifyLedgerChange } from '../ledger/notifyLedgerChange'
import { useLedgerForm } from '../ledger/useLedgerForm'
import { useResource } from '../ledger/useResource'
import { contributionSchema, goalSchema } from './planningForms'
import { AmountSummary, PlanningPagination, ProgressMeter } from './PlanningUI'
import { goalsApi } from './planningApi'
import type { Goal } from './planningApi'

const statuses = { IN_PROGRESS: 'In progress', COMPLETED: 'Completed', OVERDUE: 'Overdue' }

function GoalEditor({ goal, close, onSaved }: { goal?: Goal; close: () => void; onSaved: () => void }) {
  const { register, submit, failure, formState: { errors, isSubmitting } } = useLedgerForm(
    goalSchema, { name: goal?.name ?? '', targetAmount: goal?.targetAmount ?? '', deadline: goal?.deadline ?? '' },
    (values) => {
      const input = { ...values, deadline: values.deadline || null }
      return goal ? goalsApi.update(goal.id, input) : goalsApi.create(input)
    }, onSaved, 'This goal could not be saved.',
  )
  return <Dialog open title={goal ? 'Edit savings goal' : 'New savings goal'} onClose={() => { if (!isSubmitting) close() }}>
    <form noValidate onSubmit={submit} className="space-y-4">
      <TextField id="goal-name" label="Goal name" {...register('name')} error={errors.name?.message} />
      <TextField id="goal-target" label="Target amount" inputMode="decimal" {...register('targetAmount')} error={errors.targetAmount?.message} />
      <TextField id="goal-deadline" label="Deadline (optional)" type="date" min="0001-01-01" max="9999-12-31"
        {...register('deadline')} error={errors.deadline?.message} />
      {failure && <ErrorNotice message={failure} />}
      <FormActions close={close} pending={isSubmitting} text={goal ? 'Save goal' : 'Create goal'} />
    </form>
  </Dialog>
}

function Contributions({ goal, startAdding, close, onContribution }: {
  goal: Goal; startAdding: boolean; close: () => void; onContribution: () => void
}) {
  const [page, setPage] = useState(0)
  const [adding, setAdding] = useState(startAdding)
  const load = useCallback((signal: AbortSignal) => goalsApi.history(goal.id, page, signal), [goal.id, page])
  const history = useResource(load)
  const { register, reset, submit, failure, formState: { errors, isSubmitting } } = useLedgerForm(
    contributionSchema, { amount: '', contributionDate: today() },
    (values) => goalsApi.contribute(goal.id, values),
    () => {
      notifyLedgerChange('Contribution recorded.')
      setAdding(false)
      if (page === 0) history.refresh()
      else setPage(0)
      onContribution()
    }, 'This contribution could not be recorded.',
  )

  return <Dialog open title="Contributions" onClose={() => { if (!isSubmitting) close() }}>
    <p className="break-words font-semibold">{goal.name}</p>
    <p className="mt-1 text-sm leading-relaxed text-muted">Contributions record money set aside. They do not withdraw from an account or create a transaction.</p>
    {adding ? <form noValidate onSubmit={submit} className="mt-4 space-y-4 rounded-xl border border-line p-4">
      <TextField id="contribution-amount" label="Contribution amount" inputMode="decimal" {...register('amount')} error={errors.amount?.message} />
      <TextField id="contribution-date" label="Contribution date" type="date" min="0001-01-01" max="9999-12-31"
        {...register('contributionDate')} error={errors.contributionDate?.message} />
      {failure && <ErrorNotice message={failure} />}
      <FormActions close={() => { reset(); setAdding(false) }} pending={isSubmitting} text="Record contribution" />
    </form> : <Button className="mt-4" onClick={() => {
      reset({ amount: '', contributionDate: today() })
      setAdding(true)
    }}><Plus aria-hidden="true" className="size-4" /> Add contribution</Button>}
    <section className="mt-6 space-y-3" aria-label="Contribution history">
      <h3 className="text-base font-semibold">Contribution history</h3>
      {history.loading && <Loading label="Loading contributions…" />}
      {history.failed && <ErrorNotice message="Contribution history could not be loaded." retry={history.refresh} />}
      {history.data && <>
        {!history.data.items.length && <p className="text-sm text-muted">No contributions on this page.</p>}
        <ul className="divide-y divide-line">{history.data.items.map((entry) =>
          <li key={entry.id} className="flex flex-wrap justify-between gap-2 py-2 text-sm">
            <time dateTime={entry.contributionDate} className="text-muted">{displayDate(entry.contributionDate)}</time>
            <span className="font-semibold [overflow-wrap:anywhere] tabular-nums">{money(entry.amount, entry.currency)}</span>
          </li>)}</ul>
        <PlanningPagination result={history.data} onChange={setPage} label="Contributions" />
      </>}
    </section>
  </Dialog>
}

export function GoalsPage() {
  const [page, setPage] = useState(0)
  const [editor, setEditor] = useState<Goal | 'new'>()
  const [removing, setRemoving] = useState<Goal>()
  const [contributions, setContributions] = useState<{ goal: Goal; adding: boolean }>()
  const load = useCallback((signal: AbortSignal) => goalsApi.list(page, signal), [page])
  const result = useResource(load)

  return (
    <div className="space-y-6">
      <PageHeading title="Savings goals" subtitle="Set a target and record what you put aside as you work toward it."
        action={<Button onClick={() => setEditor('new')}><Plus aria-hidden="true" className="size-4" /> Add goal</Button>} />
      {result.loading && <Card><Loading label="Loading savings goals…" /></Card>}
      {result.failed && <ErrorNotice message="Savings goals could not be loaded." retry={result.refresh} />}
      {result.data && <>
        {!result.data.items.length && <Card><h2 className="font-semibold">{result.data.totalItems ? 'No goals on this page' : 'No savings goals yet'}</h2>
          <p className="mt-2 text-sm text-muted">{result.data.totalItems ? 'Go back to see earlier goals.' : 'Add a goal to start recording your progress.'}</p></Card>}
        <div className="grid gap-4 xl:grid-cols-2">
          {result.data.items.map((goal) => <Card key={goal.id} className="min-w-0 space-y-4">
            <div className="flex items-start gap-3">
              <span className="grid size-11 shrink-0 place-items-center rounded-xl bg-tint text-highlight"><Target aria-hidden="true" className="size-5" /></span>
              <div className="min-w-0 flex-1">
                <h2 className="break-words text-lg font-semibold tracking-tight">{goal.name}</h2>
                <p className={'text-sm font-medium ' + (goal.status === 'OVERDUE' ? 'text-danger' : 'text-highlight')}>{statuses[goal.status]}</p>
              </div>
              <Button variant="quiet" className="size-10 shrink-0 px-0" aria-label={'Edit goal ' + goal.name} onClick={() => setEditor(goal)}>
                <Pencil aria-hidden="true" className="size-4" />
              </Button>
              <Button variant="quiet" className="size-10 shrink-0 px-0 text-danger" aria-label={'Delete goal ' + goal.name} onClick={() => setRemoving(goal)}>
                <Trash2 aria-hidden="true" className="size-4" />
              </Button>
            </div>
            <p className="text-sm text-muted">{goal.deadline ? 'Deadline ' + displayDate(goal.deadline) : 'No deadline'}</p>
            <ProgressMeter label="Goal progress" percent={goal.progressPercent} tone={goal.status === 'OVERDUE' ? 'warning' : 'normal'} />
            <AmountSummary currency={goal.currency} values={[
              { label: 'Target', amount: goal.targetAmount }, { label: 'Saved', amount: goal.savedAmount },
              { label: 'Remaining', amount: goal.remainingAmount },
            ]} />
            <div className="flex flex-wrap gap-2 border-t border-line pt-4">
              <Button variant="secondary" onClick={() => setContributions({ goal, adding: false })} aria-label={'View contributions for ' + goal.name}>View contributions</Button>
              <Button onClick={() => setContributions({ goal, adding: true })} aria-label={'Add contribution to ' + goal.name}><Plus aria-hidden="true" className="size-4" /> Add contribution</Button>
            </div>
          </Card>)}
        </div>
        <PlanningPagination result={result.data} label="Goals" onChange={setPage} />
      </>}
      {editor && <GoalEditor goal={editor === 'new' ? undefined : editor} close={() => setEditor(undefined)} onSaved={() => {
        notifyLedgerChange(editor === 'new' ? 'Goal created.' : 'Goal updated.')
        if (editor === 'new') setPage(0)
        setEditor(undefined)
        result.refresh()
      }} />}
      {contributions && <Contributions goal={contributions.goal} startAdding={contributions.adding}
        close={() => setContributions(undefined)} onContribution={result.refresh} />}
      {removing && <RemoveDialog title="Delete savings goal?" name={removing.name} message="Goals with contributions are kept."
        close={() => setRemoving(undefined)} remove={() => goalsApi.remove(removing.id)}
        conflict="This goal has contributions and cannot be deleted." onRemoved={() => {
          notifyLedgerChange('Goal deleted.')
          setRemoving(undefined)
          if (page > 0 && result.data?.items.length === 1) setPage(page - 1)
          else result.refresh()
        }} />}
    </div>
  )
}
