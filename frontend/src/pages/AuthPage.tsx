import { useState, type FormEvent } from 'react'
import { Radar, Eye, EyeOff, Loader2, AlertCircle, CheckCircle2, Bookmark, CalendarClock, ListChecks } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Card, CardContent, CardDescription, CardFooter, CardHeader, CardTitle } from '@/components/ui/card'
import { Separator } from '@/components/ui/separator'
import { api, type Profile } from '@/api/client'

export function AuthScreen({ onSuccess, connectionError, onRetry, signup, onModeChange }: {
  signup: boolean
  onModeChange: () => void
  onSuccess: (profile: Profile) => void
  connectionError: string
  onRetry: () => void
}) {
  const [showPassword, setShowPassword] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  function changeMode() {
    onModeChange()
    setError('')
    setShowPassword(false)
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const password = String(form.get('password'))
    if (signup && password !== form.get('confirmPassword')) {
      setError('Passwords do not match.')
      return
    }
    setBusy(true)
    setError('')
    try {
      const profile = await api<Profile>(signup ? '/auth/signup' : '/auth/login', {
        method: 'POST',
        body: JSON.stringify({ email: String(form.get('email')).trim(), password }),
      })
      onSuccess(profile)
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Unable to sign in. Please try again.')
    } finally { setBusy(false) }
  }

  return <main className="auth-shell dark">
    <header className="auth-top"><a href="/" className="auth-logo" aria-label="RadR home"><span className="brand-icon"><Radar size={20} /></span><span>RadR</span></a><span className="auth-top-caption">Your career, in focus.</span></header>
    <div className="auth-center">
      <div className="auth-intro"><span className="auth-emblem"><Radar size={28} strokeWidth={1.5} /></span><p className="eyebrow">A little clarity. A new possibility.</p></div>
      <Card className="auth-card">
        <CardHeader className="text-center gap-2 pb-6">
          <CardTitle className="text-2xl font-semibold tracking-tight">{signup ? 'Create your account' : 'Welcome back'}</CardTitle>
          <CardDescription className="leading-relaxed">{signup ? 'A single place for your next career move.' : 'Sign in to your RadR workspace.'}</CardDescription>
        </CardHeader>
        <CardContent>
          {connectionError && <div role="alert" className="error-banner"><AlertCircle size={16} className="shrink-0" /><div>{connectionError}<Button type="button" variant="link" size="sm" className="px-0 text-inherit block h-auto mt-1" onClick={onRetry} disabled={busy}>Retry connection</Button></div></div>}
          {error && <div role="alert" id="auth-error" className="error-banner"><AlertCircle size={16} className="shrink-0" />{error}</div>}
          <form key={signup ? 'signup' : 'login'} onSubmit={submit} aria-label={signup ? 'Create account' : 'Sign in'} aria-describedby={error ? 'auth-error' : undefined}>
            <fieldset disabled={busy} className="grid gap-5 border-0 m-0 p-0 min-w-0">
              <div className="grid gap-2"><Label htmlFor="auth-email">Email address</Label><Input id="auth-email" name="email" type="email" autoComplete="email" placeholder="you@example.com" required maxLength={254} className="h-10" /></div>
              <div className="grid gap-2"><Label htmlFor="auth-password">Password</Label><div className="relative"><Input id="auth-password" name="password" type={showPassword ? 'text' : 'password'} autoComplete={signup ? 'new-password' : 'current-password'} placeholder={signup ? 'Create a password' : 'Enter your password'} required minLength={10} maxLength={72} aria-describedby={signup ? 'password-hint' : undefined} className="h-10 pr-11" /><Button type="button" variant="ghost" size="icon" className="absolute right-1 top-1 h-8 w-8 text-muted-foreground hover:text-foreground" onClick={() => setShowPassword(value => !value)} aria-label={showPassword ? 'Hide password' : 'Show password'} aria-pressed={showPassword}>{showPassword ? <EyeOff size={16} /> : <Eye size={16} />}</Button></div>{signup && <p id="password-hint" className="text-xs text-muted-foreground">Use between 10 and 72 characters.</p>}</div>
              {signup && <div className="grid gap-2"><Label htmlFor="auth-confirm">Confirm password</Label><Input id="auth-confirm" name="confirmPassword" type={showPassword ? 'text' : 'password'} autoComplete="new-password" placeholder="Re-enter your password" required minLength={10} maxLength={72} className="h-10" /></div>}
              <Button type="submit" className="h-10 w-full auth-submit mt-1">{busy && <Loader2 size={16} className="animate-spin" />}{busy ? (signup ? 'Creating account…' : 'Signing in…') : (signup ? 'Create account' : 'Sign in')}</Button>
            </fieldset>
          </form>
          <div className="auth-divider"><Separator /><span>Keep your next move in sight</span><Separator /></div>
          <div className="auth-features"><span><Bookmark size={14} />Save jobs</span><span><ListChecks size={14} />Track progress</span><span><CalendarClock size={14} />Stay on time</span></div>
        </CardContent>
        <CardFooter className="justify-center border-t border-border py-4 text-sm gap-1 flex-wrap"><span className="text-muted-foreground">{signup ? 'Already have an account?' : 'New to RadR?'}</span><Button type="button" variant="link" disabled={busy} onClick={changeMode} className="h-auto p-0 text-foreground underline-offset-4">{signup ? 'Sign in' : 'Create an account'}</Button></CardFooter>
      </Card>
      <p className="auth-bottom-note"><CheckCircle2 size={13} />Your workspace. Your opportunities.</p>
    </div>
    <footer className="auth-page-footer">Built for the next chapter of your career.</footer>
  </main>
}
