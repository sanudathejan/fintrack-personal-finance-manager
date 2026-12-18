import { useCallback, useState } from 'react'
import { ArrowUpRight, Landmark, Pencil, PiggyBank, Plus, Trash2, Wallet } from 'lucide-react'
import { Button, ButtonLink } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { Dialog } from '../../components/ui/Dialog'
import { ErrorNotice, LoadingSkeleton } from '../../components/ui/Feedback'
import { SelectField } from '../../components/ui/SelectField'
import { TextField } from '../../components/ui/TextField'
import { labelFor, money } from '../ledger/format'
import { FormActions, PageHeading, RemoveDialog } from '../ledger/LedgerUI'
import { notifyLedgerChange } from '../ledger/notifyLedgerChange'
import { accountsApi, accountTypes } from '../ledger/ledgerApi'
import type { Account, AccountType } from '../ledger/ledgerApi'
import { accountSchema } from '../ledger/ledgerForms'
import { useLedgerForm } from '../ledger/useLedgerForm'
import { useResource } from '../ledger/useResource'

const icons = { BANK: Landmark, CASH: Wallet, SAVINGS: PiggyBank }

function AccountEditor({ account, close, onSaved }: { account?: Account; close: () => void; onSaved: () => void }) {
  const { register, submit, failure, formState: { errors, isSubmitting } } = useLedgerForm(
    accountSchema,
    { name: account?.name ?? '', type: account?.type ?? 'BANK', openingBalance: account?.openingBalance ?? '' },
    ({ name, type, openingBalance }) => {
      const request = { name, type, openingBalance: openingBalance || undefined }
      return account ? accountsApi.update(account.id, request) : accountsApi.create(request)
    },
    onSaved,
    'An account with this name already exists. Choose a different name.',
  )

  return (
    <Dialog open title={account ? 'Edit account' : 'New account'} onClose={() => { if (!isSubmitting) close() }}>
      <form noValidate onSubmit={submit} className="space-y-4">
        <TextField id="account-name" label="Account name" autoComplete="off" {...register('name')} error={errors.name?.message} />
        <SelectField label="Account type" {...register('type')} error={errors.type?.message}>
          {accountTypes.map((type) => <option key={type} value={type}>{labelFor(type)}</option>)}
        </SelectField>
        <TextField id="opening-balance" label="Opening balance" inputMode="decimal" autoComplete="off" {...register('openingBalance')}
          hint={account ? 'Leave blank to keep the current opening balance.' : 'Leave blank to start at zero.'} error={errors.openingBalance?.message} />
        {failure && <ErrorNotice message={failure} />}
        <FormActions close={close} pending={isSubmitting} text={account ? 'Save account' : 'Create account'} />
      </form>
    </Dialog>
  )
}

export function AccountsPage() {
  const [type, setType] = useState<AccountType | ''>('')
  const [editor, setEditor] = useState<Account | 'new'>()
  const [removing, setRemoving] = useState<Account>()
  const load = useCallback((signal: AbortSignal) => accountsApi.list(signal, type || undefined), [type])
  const result = useResource(load)

  return (
    <div className="space-y-6">
      <PageHeading title="Accounts" subtitle="Manage where you keep your money and see each account’s current balance."
        action={<Button onClick={() => setEditor('new')}><Plus aria-hidden="true" className="size-4" /> Add account</Button>} />
      <div className="max-w-56">
        <SelectField label="Filter account type" value={type} onChange={(event) => setType(event.target.value as AccountType | '')}>
          <option value="">All account types</option>
          {accountTypes.map((value) => <option key={value} value={value}>{labelFor(value)}</option>)}
        </SelectField>
      </div>
      {result.loading && <LoadingSkeleton label="Loading accounts…" />}
      {result.failed && <ErrorNotice message="Accounts could not be loaded." retry={result.refresh} />}
      {result.data?.length === 0 && <Card><p className="font-semibold">{type ? 'No ' + type.toLowerCase() + ' accounts' : 'No accounts yet'}</p>
        <p className="mt-1 text-sm text-muted">{type ? 'Choose another account type or add an account.' : 'Add a bank, cash, or savings account to start tracking your money.'}</p></Card>}
      <div className="grid gap-4 md:grid-cols-2 2xl:grid-cols-3">
        {result.data?.map((account) => {
          const Icon = icons[account.type]
          return (
            <Card key={account.id} className="min-w-0">
              <div className="flex items-start justify-between gap-3">
                <span className="grid size-11 shrink-0 place-items-center rounded-xl bg-tint text-highlight"><Icon aria-hidden="true" className="size-5" /></span>
                <div className="flex gap-1">
                  <Button variant="quiet" className="size-11 px-0" aria-label={'Edit ' + account.name} onClick={() => setEditor(account)}><Pencil aria-hidden="true" className="size-4" /></Button>
                  <Button variant="quiet" className="size-11 px-0 text-danger" aria-label={'Delete ' + account.name} onClick={() => setRemoving(account)}><Trash2 aria-hidden="true" className="size-4" /></Button>
                </div>
              </div>
              <h2 className="mt-4 break-words text-lg font-semibold">{account.name}</h2>
              <p className="text-sm text-muted">{labelFor(account.type)}</p>
              <dl className="mt-5">
                <dt className="text-sm text-muted">Current balance</dt>
                <dd className="mt-1 text-2xl font-semibold [overflow-wrap:anywhere] tabular-nums">{money(account.balance, account.currency)}</dd>
                <div className="mt-3 flex flex-wrap justify-between gap-1 border-t border-line pt-3 text-sm">
                  <dt className="text-muted">Opening balance</dt><dd className="font-medium [overflow-wrap:anywhere] tabular-nums">{money(account.openingBalance, account.currency)}</dd>
                </div>
              </dl>
              <ButtonLink variant="secondary" className="mt-4 w-full justify-between" to={'/transactions?accountId=' + account.id}>
                View transactions <ArrowUpRight aria-hidden="true" className="size-4" />
              </ButtonLink>
            </Card>
          )
        })}
      </div>
      {editor && <AccountEditor account={editor === 'new' ? undefined : editor} close={() => setEditor(undefined)}
        onSaved={() => { notifyLedgerChange(editor === 'new' ? 'Account created.' : 'Account updated.'); setEditor(undefined); result.refresh() }} />}
      {removing && <RemoveDialog title="Delete account?" name={removing.name} message="Accounts with transactions are kept."
        conflict="This account has transactions and cannot be deleted. Review its transaction history first."
        remove={() => accountsApi.remove(removing.id)} close={() => setRemoving(undefined)}
        onRemoved={() => { notifyLedgerChange('Account deleted.'); setRemoving(undefined); result.refresh() }} />}
    </div>
  )
}
