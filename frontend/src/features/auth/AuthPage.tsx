import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { ArrowLeft, ArrowRight, Eye, EyeOff } from 'lucide-react'
import { Link, useNavigate } from 'react-router-dom'
import toast from 'react-hot-toast'
import { Brand } from '../../components/layout/Brand'
import { Button } from '../../components/ui/Button'
import { ErrorNotice } from '../../components/ui/Feedback'
import { TextField } from '../../components/ui/TextField'
import { api, describeApiError } from '../../lib/api'
import { useAuth } from './authContext'
import { authFormSchema } from './contracts'

export function AuthPage({ mode }: { mode: 'login' | 'register' }) {
  const joining = mode === 'register'
  const { signIn, sessionEnded } = useAuth()
  const navigate = useNavigate()
  const [showPassword, setShowPassword] = useState(false)
  const [failure, setFailure] = useState<string>()
  const { register, handleSubmit, setError, formState: { errors, isSubmitting } } = useForm({
    resolver: zodResolver(authFormSchema(joining)),
  })

  const submit = handleSubmit(async ({ fullName, email, password }) => {
    setFailure(undefined)
    try {
      if (joining) {
        await api.post('/auth/register', { fullName, email, password }, { publicRequest: true })
        toast.success('Account created. You can now sign in.')
        navigate('/login', { replace: true })
        return
      }
      await signIn({ email, password })
      navigate('/dashboard', { replace: true })
    } catch (error) {
      const { fields, message } = describeApiError(error)
      let recognized = false
      for (const { field } of fields) {
        if (field === 'email' || field === 'password' || (joining && field === 'fullName')) {
          setError(field, { type: 'server', message: 'Check this field and try again.' }, { shouldFocus: !recognized })
          recognized = true
        }
      }
      setFailure(recognized ? undefined : message)
    }
  })

  return (
    <div className="mx-auto grid min-h-svh max-w-[1480px] lg:grid-cols-[1fr_.8fr]">
      <main id="main-content" tabIndex={-1} className="flex min-w-0 flex-col px-5 pt-6 pb-10 sm:px-12 lg:px-16">
        <div className="flex items-center justify-between gap-4">
          <Brand />
          <Link to="/" className="inline-flex min-h-11 items-center gap-2 rounded-lg text-sm font-medium text-muted hover:text-foreground">
            <ArrowLeft aria-hidden="true" className="size-4" /> <span>Back to home</span>
          </Link>
        </div>
        <div className="mx-auto w-full max-w-[420px] pt-14 sm:pt-20 lg:my-auto lg:py-16">
          <h1 className="text-4xl font-semibold tracking-[-.055em] sm:text-[2.75rem]">{joining ? 'Create your account' : 'Welcome back'}</h1>
          <p className="mt-3 text-muted">{joining ? 'Start building a clearer picture of your money.' : 'Sign in to your FinTrack workspace.'}</p>
          {!joining && sessionEnded && <p className="mt-5 rounded-xl border border-line bg-surface p-3 text-sm" role="status">Your session has ended. Sign in to continue.</p>}
          <form noValidate onSubmit={submit} className="mt-7 space-y-5">
            {joining && <TextField {...register('fullName')} id="fullName" label="Full name" autoComplete="name" placeholder="Riley Jordan" error={errors.fullName?.message} />}
            <TextField {...register('email')} id="email" label="Email" type="email" autoComplete="email" placeholder="you@example.com" error={errors.email?.message} />
            <TextField {...register('password')} id="password" label="Password" type={showPassword ? 'text' : 'password'}
              autoComplete={joining ? 'new-password' : 'current-password'} error={errors.password?.message}
              hint={joining ? 'Use 15 to 128 characters. Spaces and Unicode are welcome.' : undefined}
              trailing={<button type="button" className="grid size-10 cursor-pointer place-items-center rounded-lg text-muted hover:text-foreground"
                aria-label={showPassword ? 'Hide password' : 'Show password'} onClick={() => setShowPassword((shown) => !shown)}>
                {showPassword ? <EyeOff aria-hidden="true" className="size-5" /> : <Eye aria-hidden="true" className="size-5" />}
              </button>} />
            {failure && <ErrorNotice message={failure} />}
            <Button type="submit" disabled={isSubmitting} className="w-full">
              {isSubmitting ? (joining ? 'Creating account…' : 'Signing in…') : (joining ? 'Create account' : 'Sign in')}
              <ArrowRight aria-hidden="true" className="size-4" />
            </Button>
          </form>
          <p className="mt-6 text-sm text-muted">
            {joining ? 'Already have an account? ' : 'New to FinTrack? '}
            <Link className="rounded-sm font-semibold text-highlight underline-offset-4 hover:underline" to={joining ? '/login' : '/register'}>
              {joining ? 'Sign in' : 'Create an account'}
            </Link>
          </p>
        </div>
      </main>
      <aside className="auth-art relative m-4 hidden flex-col justify-end overflow-hidden rounded-[2rem] bg-brand-primary p-12 text-white lg:flex">
        <div className="relative">
          <p className="max-w-sm text-5xl font-semibold leading-[1.05] tracking-[-.06em]">Track smarter.<br /><span className="text-accent">Spend better.</span></p>
          <p className="mt-5 max-w-xs leading-relaxed text-slate-300">A single place for your spending, budgets, and savings goals.</p>
        </div>
      </aside>
    </div>
  )
}
