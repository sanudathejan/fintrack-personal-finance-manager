import { useState } from 'react'
import { LogOut } from 'lucide-react'
import { z } from 'zod'
import { Button } from '../../components/ui/Button'
import { Card } from '../../components/ui/Card'
import { ErrorNotice } from '../../components/ui/Feedback'
import { TextField } from '../../components/ui/TextField'
import { useAuth } from '../auth/authContext'
import type { Profile } from '../auth/contracts'
import { SignOutDialog } from '../auth/SignOutDialog'
import { displayDate } from '../ledger/format'
import { PageHeading } from '../ledger/LedgerUI'
import { notifyLedgerChange } from '../ledger/notifyLedgerChange'
import { useLedgerForm } from '../ledger/useLedgerForm'
import { ThemePicker } from './ThemePicker'

const profileSchema = z.object({
  fullName: z.string().trim().min(1, 'Enter your display name.').max(100, 'Use at most 100 characters.'),
})

function ProfileForm({ user }: { user: Profile }) {
  const { updateProfile, profileSaving } = useAuth()
  const { register, submit, failure, formState: { errors, isSubmitting } } = useLedgerForm(
    profileSchema, { fullName: user.fullName }, updateProfile,
    () => notifyLedgerChange('Profile saved.'), 'Your profile could not be saved.',
  )
  return <form noValidate onSubmit={submit} className="space-y-4">
    <TextField id="profile-name" label="Display name" autoComplete="name" {...register('fullName')} error={errors.fullName?.message} />
    {failure && <ErrorNotice message={failure} />}
    <Button type="submit" disabled={isSubmitting || profileSaving}>{isSubmitting ? 'Saving…' : 'Save profile'}</Button>
  </form>
}

export function SettingsPage() {
  const { user } = useAuth()
  const [logout, setLogout] = useState(false)
  if (!user) return null

  return <div className="space-y-6">
    <PageHeading title="Settings" subtitle="Manage your profile, appearance, and session." />
    <div className="grid gap-4 xl:grid-cols-2">
      <Card>
        <h2 className="mb-4 text-lg font-semibold tracking-tight">Profile</h2>
        <ProfileForm key={user.fullName} user={user} />
        <dl className="mt-5 grid gap-3 border-t border-line pt-4 text-sm">
          <div><dt className="text-muted">Email</dt><dd className="break-words font-medium">{user.email}</dd></div>
          <div><dt className="text-muted">Ledger currency</dt><dd><span className="font-medium">{user.currency}</span>
            <p className="mt-1 text-muted">Your ledger currency is fixed to preserve the meaning of historical amounts.</p></dd></div>
          <div><dt className="text-muted">Member since</dt><dd className="font-medium">{displayDate(user.createdAt.slice(0, 10))}</dd></div>
        </dl>
      </Card>
      <div className="grid content-start gap-4">
        <Card>
          <h2 className="text-lg font-semibold tracking-tight">Appearance</h2>
          <p className="mt-2 mb-4 text-sm text-muted">Your selection is saved with your profile. System follows your device setting.</p>
          <ThemePicker />
        </Card>
        <Card>
          <h2 className="text-lg font-semibold tracking-tight">Session</h2>
          <Button variant="secondary" className="mt-4" onClick={() => setLogout(true)}>
            <LogOut aria-hidden="true" className="size-4" /> Sign out
          </Button>
        </Card>
      </div>
    </div>
    <SignOutDialog open={logout} onClose={() => setLogout(false)} />
  </div>
}
