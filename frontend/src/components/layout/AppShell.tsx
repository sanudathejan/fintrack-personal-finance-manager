import { useEffect, useState } from 'react'
import { ArrowLeftRight, ChartNoAxesCombined, ExternalLink, FileText, LayoutDashboard, LogOut, Menu, Settings, Tags, Target, Wallet, WalletCards } from 'lucide-react'
import { Link, NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../../features/auth/authContext'
import { SignOutDialog } from '../../features/auth/SignOutDialog'
import { ThemePicker } from '../../features/settings/ThemePicker'
import { Button } from '../ui/Button'
import { Dialog } from '../ui/Dialog'
import { Brand } from './Brand'

const pages = [
  { path: '/dashboard', label: 'Dashboard', icon: LayoutDashboard },
  { path: '/transactions', label: 'Transactions', icon: ArrowLeftRight },
  { path: '/accounts', label: 'Accounts', icon: Wallet },
  { path: '/categories', label: 'Categories', icon: Tags },
  { path: '/budgets', label: 'Budgets', icon: WalletCards },
  { path: '/goals', label: 'Savings goals', icon: Target },
  { path: '/analytics', label: 'Analytics', icon: ChartNoAxesCombined },
  { path: '/reports', label: 'Reports', icon: FileText },
  { path: '/settings', label: 'Settings', icon: Settings },
]

function SidebarLinks({ close }: { close?: () => void }) {
  return (
    <nav aria-label="Workspace" className="grid gap-2">
      {pages.map(({ path, label, icon: Icon }) => <NavLink key={path} to={path} onClick={close}
        className={({ isActive }) => 'flex min-h-11 items-center gap-3 rounded-xl px-3 text-sm font-semibold ' +
          (isActive ? 'bg-tint text-highlight' : 'text-muted hover:bg-canvas')}>
        <Icon aria-hidden="true" className="size-[1.15rem]" /> {label}
      </NavLink>)}
      <Link to="/" onClick={close} className="flex min-h-11 items-center gap-3 rounded-xl px-3 text-sm font-medium text-muted hover:bg-canvas">
        <ExternalLink aria-hidden="true" className="size-[1.15rem]" /> FinTrack home
      </Link>
    </nav>
  )
}

export function AppShell() {
  const { user } = useAuth()
  const [drawer, setDrawer] = useState(false)
  const [confirmLogout, setConfirmLogout] = useState(false)

  useEffect(() => {
    const desktop = window.matchMedia('(min-width: 64rem)')
    const closeOnDesktop = () => { if (desktop.matches) setDrawer(false) }
    desktop.addEventListener('change', closeOnDesktop)
    return () => desktop.removeEventListener('change', closeOnDesktop)
  }, [])

  if (!user) return null

  return (
    <div className="min-h-svh lg:grid lg:grid-cols-[15rem_minmax(0,1fr)]">
      <aside className="sticky top-0 hidden h-svh flex-col border-r border-line bg-surface p-5 lg:flex">
        <Brand to="/dashboard" />
        <div className="mt-6 min-h-0 overflow-y-auto py-1"><SidebarLinks /></div>
        <button onClick={() => setConfirmLogout(true)} className="mt-auto flex min-h-11 cursor-pointer items-center gap-3 rounded-xl px-3 text-sm font-medium text-muted hover:bg-canvas">
          <LogOut className="size-[1.15rem]" aria-hidden="true" /> Sign out
        </button>
      </aside>
      <div className="min-w-0">
        <header className="sticky top-0 z-10 flex min-h-[4.35rem] items-center justify-between gap-2 border-b border-line bg-surface px-4 sm:gap-4 sm:px-7">
          <div className="flex min-w-0 items-center gap-2">
            <Button variant="quiet" className="size-11 px-0 lg:hidden" aria-label="Open navigation" aria-expanded={drawer} onClick={() => setDrawer(true)}>
              <Menu aria-hidden="true" className="size-5" />
            </Button>
            <span className="truncate text-sm font-semibold">Workspace</span>
          </div>
          <div className="flex shrink-0 items-center gap-2 sm:gap-4">
            <ThemePicker compact />
            <div className="grid size-9 place-items-center rounded-full bg-tint text-sm font-semibold text-highlight" aria-hidden="true">
              {Array.from(user.fullName)[0]?.toLocaleUpperCase()}
            </div>
            <span className="hidden max-w-40 truncate text-sm font-medium md:block">{user.fullName}</span>
          </div>
        </header>
        <main id="main-content" tabIndex={-1} className="mx-auto max-w-[1440px] px-4 py-7 sm:px-7 sm:py-9 xl:px-10">
          <Outlet />
        </main>
      </div>
      <Dialog open={drawer} title="Navigation" drawer onClose={() => setDrawer(false)}>
        <SidebarLinks close={() => setDrawer(false)} />
        <Button variant="quiet" className="mt-4 w-full justify-start" onClick={() => { setDrawer(false); setConfirmLogout(true) }}>
          <LogOut aria-hidden="true" className="size-4" /> Sign out
        </Button>
      </Dialog>
      <SignOutDialog open={confirmLogout} onClose={() => setConfirmLogout(false)} />
    </div>
  )
}
