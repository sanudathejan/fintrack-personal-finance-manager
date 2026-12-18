import { useNavigate } from 'react-router-dom'
import toast from 'react-hot-toast'
import { Button } from '../../components/ui/Button'
import { Dialog } from '../../components/ui/Dialog'
import { useAuth } from './authContext'

export function SignOutDialog({ open, onClose }: { open: boolean; onClose: () => void }) {
  const { signOut } = useAuth()
  const navigate = useNavigate()

  return <Dialog open={open} title="Sign out?" onClose={onClose}>
    <p className="text-sm leading-relaxed text-muted">You’ll need to sign in again to open your workspace.</p>
    <div className="mt-6 flex justify-end gap-2">
      <Button variant="secondary" onClick={onClose}>Cancel</Button>
      <Button onClick={() => {
        onClose()
        signOut()
        toast.success('You’ve signed out.')
        navigate('/login', { replace: true })
      }}>Sign out</Button>
    </div>
  </Dialog>
}
