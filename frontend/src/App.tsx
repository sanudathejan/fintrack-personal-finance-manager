import { lazy, Suspense, useEffect } from 'react'
import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { Toaster } from 'react-hot-toast'
import { AppShell } from './components/layout/AppShell'
import { ButtonLink } from './components/ui/Button'
import { Loading } from './components/ui/Feedback'
import { AuthProvider } from './features/auth/AuthProvider'
import { useAuth } from './features/auth/authContext'
import { LandingPage } from './features/landing/LandingPage'
import { useTheme } from './features/theme/useTheme'
import { env } from './config/env'

const AuthPage = lazy(() => import('./features/auth/AuthPage').then(({ AuthPage }) => ({ default: AuthPage })))
const DashboardPage = lazy(() => import('./features/dashboard/DashboardPage').then(({ DashboardPage }) => ({ default: DashboardPage })))
const TransactionsPage = lazy(() => import('./features/transactions/TransactionsPage').then(({ TransactionsPage }) => ({ default: TransactionsPage })))
const AccountsPage = lazy(() => import('./features/accounts/AccountsPage').then(({ AccountsPage }) => ({ default: AccountsPage })))
const CategoriesPage = lazy(() => import('./features/categories/CategoriesPage').then(({ CategoriesPage }) => ({ default: CategoriesPage })))
const BudgetsPage = lazy(() => import('./features/planning/BudgetsPage').then(({ BudgetsPage }) => ({ default: BudgetsPage })))
const GoalsPage = lazy(() => import('./features/planning/GoalsPage').then(({ GoalsPage }) => ({ default: GoalsPage })))
const AnalyticsPage = lazy(() => import('./features/insights/AnalyticsPage').then(({ AnalyticsPage }) => ({ default: AnalyticsPage })))
const ReportsPage = lazy(() => import('./features/insights/ReportsPage').then(({ ReportsPage }) => ({ default: ReportsPage })))
const SettingsPage = lazy(() => import('./features/settings/SettingsPage').then(({ SettingsPage }) => ({ default: SettingsPage })))

function AppRoutes() {
  const { user } = useAuth()
  useTheme(user?.theme)
  const { pathname } = useLocation()
  useEffect(() => {
    const titles: Record<string, string> = {
      '/login': 'Sign in', '/register': 'Create an account', '/dashboard': 'Dashboard',
      '/transactions': 'Transactions', '/accounts': 'Accounts', '/categories': 'Categories',
      '/budgets': 'Budgets', '/goals': 'Savings goals', '/analytics': 'Analytics', '/reports': 'Reports', '/settings': 'Settings',
    }
    document.title = pathname === '/' ? env.appName + ' — Track smarter. Spend better.' : (titles[pathname] ?? 'Page not found') + ' | ' + env.appName
    window.scrollTo(0, 0)
  }, [pathname])

  return (
    <>
      <a className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded-lg focus:bg-surface focus:p-3" href="#main-content">Skip to content</a>
      <Suspense fallback={<div className="mx-auto max-w-lg p-8"><Loading label="Loading page…" /></div>}>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={user ? <Navigate to="/dashboard" replace /> : <AuthPage key="login" mode="login" />} />
          <Route path="/register" element={user ? <Navigate to="/dashboard" replace /> : <AuthPage key="register" mode="register" />} />
          <Route element={user ? <AppShell /> : <Navigate to="/login" replace />}>
            <Route path="/dashboard" element={<DashboardPage />} />
            <Route path="/transactions" element={<TransactionsPage />} />
            <Route path="/accounts" element={<AccountsPage />} />
            <Route path="/categories" element={<CategoriesPage />} />
            <Route path="/budgets" element={<BudgetsPage />} />
            <Route path="/goals" element={<GoalsPage />} />
            <Route path="/analytics" element={<AnalyticsPage />} />
            <Route path="/reports" element={<ReportsPage />} />
            <Route path="/settings" element={<SettingsPage />} />
          </Route>
          <Route path="*" element={<main id="main-content" tabIndex={-1} className="mx-auto max-w-lg space-y-4 px-5 py-20">
            <h1 className="text-3xl font-semibold">Page not found</h1>
            <ButtonLink to={user ? '/dashboard' : '/'}>Go to {user ? 'dashboard' : 'home'}</ButtonLink>
          </main>} />
        </Routes>
      </Suspense>
      <Toaster position="top-center" toastOptions={{
        style: { background: 'var(--fintrack-surface)', color: 'var(--fintrack-text)', maxWidth: 'min(24rem, calc(100vw - 2rem))', overflowWrap: 'anywhere' },
      }} />
    </>
  )
}

export default function App() {
  return <BrowserRouter><AuthProvider><AppRoutes /></AuthProvider></BrowserRouter>
}
