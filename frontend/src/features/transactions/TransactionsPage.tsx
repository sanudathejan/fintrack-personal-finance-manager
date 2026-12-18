import { useCallback, useId, useState } from 'react'
import { ArrowDownUp, Pencil, Plus, SlidersHorizontal, Trash2 } from 'lucide-react'
import { Link, useSearchParams } from 'react-router-dom'
import { z } from 'zod'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { Dialog } from '../../components/ui/Dialog'
import { ErrorNotice, LoadingSkeleton } from '../../components/ui/Feedback'
import { SelectField } from '../../components/ui/SelectField'
import { TextField } from '../../components/ui/TextField'
import { displayDate, labelFor, money, today } from '../ledger/format'
import { DirectionBadge, FormActions, PageHeading, RemoveDialog } from '../ledger/LedgerUI'
import { notifyLedgerChange } from '../ledger/notifyLedgerChange'
import { accountsApi, categoriesApi, directions, transactionsApi, transactionSorts } from '../ledger/ledgerApi'
import type { Account, Category, Direction, Transaction, TransactionQuery, TransactionSort } from '../ledger/ledgerApi'
import { ledgerDate, transactionSchema } from '../ledger/ledgerForms'
import { useLedgerForm } from '../ledger/useLedgerForm'
import { useResource } from '../ledger/useResource'

const sortLabels: Record<TransactionSort, string> = {
  'transactionDate,desc': 'Newest first',
  'transactionDate,asc': 'Oldest first',
  'amount,desc': 'Highest amount',
  'amount,asc': 'Lowest amount',
}

function TransactionEditor({ value, accounts, categories, accountId, close, onSaved }: {
  value?: Transaction; accounts: Account[]; categories: Category[]; accountId?: string
  close: () => void; onSaved: () => void
}) {
  const { register, watch, submit, failure, setValue, formState: { errors, isSubmitting } } = useLedgerForm(
    transactionSchema,
    { type: value?.type ?? 'EXPENSE', accountId: value?.accountId ?? accountId ?? '', categoryId: value?.categoryId ?? '',
      transactionDate: value?.transactionDate ?? today(), amount: value?.amount ?? '', description: value?.description ?? '' },
    (form) => {
      const input = { ...form, description: form.description.trim() || null }
      return value ? transactionsApi.update(value.id, input) : transactionsApi.create(input)
    },
    onSaved,
    'This transaction conflicts with an existing record. Refresh the list and try again.',
  )
  const type = watch('type')
  const typeField = register('type')

  return (
    <Dialog open title={value ? 'Edit transaction' : 'New transaction'} onClose={() => { if (!isSubmitting) close() }}>
      <form noValidate onSubmit={submit} className="space-y-4">
        <SelectField label="Transaction type" {...typeField} error={errors.type?.message} onChange={(event) => {
          void typeField.onChange(event)
          setValue('categoryId', '', { shouldValidate: Boolean(errors.categoryId) })
        }}>
          {['EXPENSE', 'INCOME'].map((direction) => <option key={direction} value={direction}>{labelFor(direction)}</option>)}
        </SelectField>
        <SelectField label="Account" {...register('accountId')} error={errors.accountId?.message}>
          <option value="">Choose an account</option>
          {accounts.map((account) => <option key={account.id} value={account.id}>{account.name}</option>)}
        </SelectField>
        <SelectField label="Category" {...register('categoryId')} error={errors.categoryId?.message}>
          <option value="">Choose a category</option>
          {categories.filter((category) => category.type === type).map((category) =>
            <option key={category.id} value={category.id}>{category.name}</option>)}
        </SelectField>
        <div className="grid gap-3 sm:grid-cols-2">
          <TextField id="transaction-amount" label="Amount" inputMode="decimal" {...register('amount')} error={errors.amount?.message} />
          <TextField id="transaction-date" label="Date" type="date" min="0001-01-01" max="9999-12-31"
            {...register('transactionDate')} error={errors.transactionDate?.message} />
        </div>
        <TextField id="transaction-description" label="Description (optional)" maxLength={500}
          {...register('description')} error={errors.description?.message} />
        {failure && <ErrorNotice message={failure} />}
        <FormActions close={close} pending={isSubmitting} text={value ? 'Save transaction' : 'Create transaction'} />
      </form>
    </Dialog>
  )
}

function TransactionFilters({ query, accounts, categories, apply }: {
  query: TransactionQuery; accounts: Account[]; categories: Category[]
  apply: (values: URLSearchParams) => void
}) {
  const [type, setType] = useState<Direction | ''>(query.type ?? '')
  const [category, setCategory] = useState(query.categoryId ?? '')
  const [invalid, setInvalid] = useState(false)
  const [expanded, setExpanded] = useState(false)
  const formId = useId()
  const filterCount = [query.accountId, query.categoryId, query.type, query.from, query.to, query.q].filter(Boolean).length
  return (
    <Card>
      <div className="flex flex-wrap items-center justify-between gap-2 xl:hidden">
        <Button variant="secondary" aria-expanded={expanded} aria-controls={formId} onClick={() => setExpanded((open) => !open)}>
          <SlidersHorizontal aria-hidden="true" className="size-4" /> {expanded ? 'Hide filters' : 'Show filters'}
        </Button>
        <span className="text-sm text-muted">{filterCount ? filterCount + ' active' : sortLabels[query.sort]}</span>
      </div>
      <form id={formId} aria-label="Transaction filters" className={expanded ? 'mt-4 xl:mt-0' : 'hidden xl:block'} onSubmit={(event) => {
        event.preventDefault()
        const data = new FormData(event.currentTarget)
        const from = String(data.get('from') ?? '')
        const to = String(data.get('to') ?? '')
        if ((from && !ledgerDate.safeParse(from).success) || (to && !ledgerDate.safeParse(to).success) || (from && to && from >= to)) {
          setInvalid(true)
          return
        }
        setInvalid(false)
        const next = new URLSearchParams()
        for (const [key, value] of data) {
          if (typeof value === 'string' && value.trim()) next.set(key, value.trim())
        }
        setExpanded(false)
        apply(next)
      }}>
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <TextField label="Search descriptions" id="transaction-search" name="q" type="search" defaultValue={query.q} maxLength={100} />
          <SelectField label="Account filter" name="accountId" defaultValue={query.accountId ?? ''}>
            <option value="">All accounts</option>
            {accounts.map((account) => <option key={account.id} value={account.id}>{account.name}</option>)}
          </SelectField>
          <SelectField label="Type filter" name="type" value={type} onChange={(event) => {
            const next = event.target.value as Direction | ''
            setType(next)
            if (next && !categories.some((item) => item.type === next && item.id === category)) setCategory('')
          }}>
            <option value="">All types</option>
            {directions.map((direction) => <option key={direction} value={direction}>{labelFor(direction)}</option>)}
          </SelectField>
          <SelectField label="Category filter" name="categoryId" value={category} onChange={(event) => setCategory(event.target.value)}>
            <option value="">All categories</option>
            {categories.filter((item) => !type || item.type === type).map((item) =>
              <option key={item.id} value={item.id}>{item.name} · {labelFor(item.type)}</option>)}
          </SelectField>
          <TextField label="From date" id="transaction-from" name="from" type="date" defaultValue={query.from} min="0001-01-01" max="9999-12-31" />
          <TextField label="Before date" id="transaction-to" name="to" type="date" defaultValue={query.to} min="0001-01-01" max="9999-12-31" />
          <SelectField label="Sort by" name="sort" defaultValue={query.sort}>
            {transactionSorts.map((sort) => <option key={sort} value={sort}>{sortLabels[sort]}</option>)}
          </SelectField>
          <SelectField label="Rows per page" name="size" defaultValue={query.size}>
            {[10, 20, 50].map((size) => <option key={size} value={size}>{size}</option>)}
          </SelectField>
        </div>
        {invalid && <div className="mt-3"><ErrorNotice message="Choose valid dates with the From date before the exclusive Before date." /></div>}
        <div className="mt-4 flex flex-wrap justify-end gap-2">
          <Button variant="secondary" onClick={(event) => {
            event.currentTarget.form?.reset()
            setType('')
            setCategory('')
            setInvalid(false)
            apply(new URLSearchParams())
          }}>Clear filters</Button>
          <Button type="submit"><ArrowDownUp aria-hidden="true" className="size-4" /> Apply filters</Button>
        </div>
      </form>
    </Card>
  )
}

function parseQuery(params: URLSearchParams, accounts?: Account[], categories?: Category[]): TransactionQuery {
  const uuid = z.uuid()
  const account = uuid.safeParse(params.get('accountId')).data
  const category = uuid.safeParse(params.get('categoryId')).data
  const type = z.enum(directions).safeParse(params.get('type')).data
  const from = ledgerDate.safeParse(params.get('from')).data
  const to = ledgerDate.safeParse(params.get('to')).data
  const page = Number(params.get('page'))
  const size = Number(params.get('size'))
  return {
    accountId: accounts?.some((item) => item.id === account) ? account : undefined,
    categoryId: categories?.some((item) => item.id === category && (!type || item.type === type)) ? category : undefined,
    type, from, to: from && to && from >= to ? undefined : to,
    q: params.get('q')?.trim().slice(0, 100) || undefined,
    page: Number.isInteger(page) && page >= 0 && page <= 10000 ? page : 0,
    size: [10, 20, 50].includes(size) ? size : 20,
    sort: z.enum(transactionSorts).safeParse(params.get('sort')).data ?? 'transactionDate,desc',
  }
}

function TransactionRows({ rows, accounts, categories, edit, remove }: {
  rows: Transaction[]; accounts: Account[]; categories: Category[]
  edit: (value: Transaction) => void; remove: (value: Transaction) => void
}) {
  const accountNames = new Map(accounts.map(({ id, name }) => [id, name]))
  const categoryNames = new Map(categories.map(({ id, name }) => [id, name]))
  const actions = (row: Transaction) => (
    <div className="flex gap-1">
      <Button variant="quiet" className="size-11 px-0" aria-label={'Edit transaction ' + (row.description || displayDate(row.transactionDate))} onClick={() => edit(row)}>
        <Pencil aria-hidden="true" className="size-4" />
      </Button>
      <Button variant="quiet" className="size-11 px-0 text-danger" aria-label={'Delete transaction ' + (row.description || displayDate(row.transactionDate))} onClick={() => remove(row)}>
        <Trash2 aria-hidden="true" className="size-4" />
      </Button>
    </div>
  )
  const amount = (row: Transaction) => money(row.type === 'EXPENSE' ? '-' + row.amount : row.amount, row.currency)

  return (
    <>
      <div className="hidden overflow-x-auto xl:block">
        <table className="w-full text-left text-sm">
          <caption className="sr-only">Transaction history</caption>
          <thead className="border-b border-line bg-canvas text-muted">
            <tr>{['Transaction', 'Account', 'Category', 'Type', 'Date', 'Amount', 'Actions'].map((column) =>
              <th key={column} scope="col" className="px-4 py-3 font-medium">{column}</th>)}</tr>
          </thead>
          <tbody className="divide-y divide-line">
            {rows.map((row) => <tr key={row.id} className="align-middle hover:bg-canvas">
              <th scope="row" className="max-w-56 break-words px-4 py-2 font-medium">{row.description || labelFor(row.type)}</th>
              <td className="max-w-36 break-words px-4 py-2">{accountNames.get(row.accountId) ?? 'Account'}</td>
              <td className="max-w-36 break-words px-4 py-2">{categoryNames.get(row.categoryId) ?? 'Category'}</td>
              <td className="px-4 py-2"><DirectionBadge type={row.type} /></td>
              <td className="px-4 py-2 whitespace-nowrap">{displayDate(row.transactionDate)}</td>
              <td className="px-4 py-2 font-semibold tabular-nums">{amount(row)}</td>
              <td className="px-4 py-2">{actions(row)}</td>
            </tr>)}
          </tbody>
        </table>
      </div>
      <ul className="divide-y divide-line xl:hidden" aria-label="Transaction history">
        {rows.map((row) => (
          <li key={row.id} className="px-4 py-3 sm:px-5">
            <div className="flex items-start justify-between gap-3">
              <p className="min-w-0 flex-1 break-words font-semibold">{row.description || labelFor(row.type)}</p>
              <p className="max-w-[52%] text-right text-sm font-semibold [overflow-wrap:anywhere] tabular-nums">{amount(row)}</p>
            </div>
            <p className="mt-1 break-words text-sm text-muted">{accountNames.get(row.accountId) ?? 'Account'} · {categoryNames.get(row.categoryId) ?? 'Category'}</p>
            <div className="mt-2 flex flex-wrap items-center justify-between gap-x-3">
              <div className="flex flex-wrap items-center gap-2"><DirectionBadge type={row.type} /><time dateTime={row.transactionDate} className="text-xs text-muted">{displayDate(row.transactionDate)}</time></div>
              {actions(row)}
            </div>
          </li>
        ))}
      </ul>
    </>
  )
}

export function TransactionsPage() {
  const [params, setParams] = useSearchParams()
  const [editor, setEditor] = useState<Transaction | 'new'>()
  const [removing, setRemoving] = useState<Transaction>()
  const accounts = useResource(accountsApi.list)
  const categories = useResource(categoriesApi.list)
  const query = parseQuery(params, accounts.data, categories.data)
  const { accountId, categoryId, type, from, to, q, page, size, sort } = query
  const load = useCallback((signal: AbortSignal) => transactionsApi.list(
    { accountId, categoryId, type, from, to, q, page, size, sort }, signal,
  ), [accountId, categoryId, type, from, to, q, page, size, sort])
  const ready = Boolean(accounts.data && categories.data)
  const result = useResource(load, ready)
  const canCreate = Boolean(accounts.data?.length && categories.data?.length)
  const setPage = (next: number) => {
    const updated = new URLSearchParams(params)
    if (next === 0) updated.delete('page')
    else updated.set('page', String(next))
    setParams(updated)
  }
  const filterKey = new URLSearchParams(params)
  filterKey.delete('page')

  return (
    <div className="space-y-6">
      <PageHeading title="Transactions" subtitle="Review your ledger and record income or expenses."
        action={canCreate && <Button onClick={() => setEditor('new')}><Plus aria-hidden="true" className="size-4" /> Add transaction</Button>} />
      {(accounts.loading || categories.loading) && <LoadingSkeleton label="Loading accounts and categories…" />}
      {(accounts.failed || categories.failed) && <ErrorNotice message="Accounts or categories could not be loaded." retry={() => {
        if (accounts.failed) accounts.refresh()
        if (categories.failed) categories.refresh()
      }} />}
      {accounts.data && categories.data && <>
        {!canCreate && <Card><p className="text-sm text-muted">To record a transaction, add an <Link className="font-semibold text-highlight underline" to="/accounts">account</Link> and a matching <Link className="font-semibold text-highlight underline" to="/categories">category</Link>.</p></Card>}
        <TransactionFilters key={filterKey.toString()} query={query} accounts={accounts.data} categories={categories.data}
          apply={(values) => setParams(values)} />
        {result.loading && <LoadingSkeleton label="Loading transactions…" />}
        {result.failed && <ErrorNotice message="Transactions could not be loaded." retry={result.refresh} />}
        {result.data && <Card className="overflow-hidden !p-0" aria-label="Transaction results">
          {result.data.items.length
            ? <TransactionRows rows={result.data.items} accounts={accounts.data} categories={categories.data} edit={setEditor} remove={setRemoving} />
            : <div className="p-5"><p className="font-semibold">{result.data.totalItems ? 'This page is empty' : 'No transactions found'}</p>
              <p className="mt-1 text-sm text-muted">{result.data.totalItems ? 'Go back to the first page.' : filterKey.size ? 'No entries match the selected filters.' : 'Record income or an expense to start your ledger.'}</p>
              {!result.data.totalItems && filterKey.size > 0 && <Button variant="secondary" className="mt-3" onClick={() => setParams(new URLSearchParams())}>Show all transactions</Button>}
              {page > 0 && <Button variant="secondary" className="mt-3" onClick={() => setPage(0)}>First page</Button>}</div>}
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-3 text-sm sm:px-5">
            <p className="text-muted" aria-live="polite">{result.data.totalItems} {result.data.totalItems === 1 ? 'transaction' : 'transactions'}
              {result.data.items.length > 0 && ' · Page ' + (page + 1) + ' of ' + result.data.totalPages}</p>
            <div className="flex gap-2">
              <Button variant="secondary" disabled={page <= 0} onClick={() => setPage(page - 1)}>Previous</Button>
              <Button variant="secondary" disabled={page + 1 >= result.data.totalPages || page === 10000} onClick={() => setPage(page + 1)}>Next</Button>
            </div>
          </div>
        </Card>}
        {editor && <TransactionEditor value={editor === 'new' ? undefined : editor} accountId={accountId} accounts={accounts.data} categories={categories.data}
          close={() => setEditor(undefined)} onSaved={() => {
            notifyLedgerChange(editor === 'new' ? 'Transaction created.' : 'Transaction updated.')
            setEditor(undefined)
            result.refresh()
          }} />}
      </>}
      {removing && <RemoveDialog title="Delete transaction?" name={removing.description || labelFor(removing.type)} message="FinTrack will update the account balance."
        conflict="This transaction cannot be deleted right now. Refresh the list and try again."
        remove={() => transactionsApi.remove(removing.id)} close={() => setRemoving(undefined)} onRemoved={() => {
          setRemoving(undefined)
          if (page > 0 && result.data?.items.length === 1) setPage(page - 1)
          else result.refresh()
          notifyLedgerChange('Transaction deleted.')
        }} />}
    </div>
  )
}
