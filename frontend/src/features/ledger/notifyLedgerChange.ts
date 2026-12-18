import toast from 'react-hot-toast'

export function notifyLedgerChange(message: string) {
  toast.success(message, { id: 'ledger-change', position: 'bottom-right' })
}
