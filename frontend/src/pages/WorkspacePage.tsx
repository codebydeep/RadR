import { LandingPage } from '@/pages/LandingPage'
import { useSession } from '@/hooks/use-session'
import { AuthScreen as Auth } from '@/pages/AuthPage'
import { CompanyWatchlist } from '@/pages/CompanyWatchlistPage'
import { useEffect, useState, type FormEvent, type ReactNode } from 'react'
import { Radar, LayoutDashboard, BriefcaseBusiness, CalendarDays, UserRound, LogOut, Search, Plus, Bell, Menu, X, MapPin, Clock3, Bookmark, Send, Trophy, Sparkles, Check, Loader2, ExternalLink, Trash2, Pencil, AlertCircle, ChevronLeft, ChevronRight, SlidersHorizontal, Mail, Target, CheckCircle2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Textarea } from '@/components/ui/textarea'
import { Badge } from '@/components/ui/badge'
import { Dialog, DialogContent, DialogHeader, DialogTitle, DialogDescription, DialogFooter } from '@/components/ui/dialog'
import { api, ApiError, type Profile, type Job, type Dashboard, type Eligibility, type Status, statuses, statusLabel, deadlineLabel, localInput, safeUrl } from '@/api/client'

type View = 'dashboard' | 'jobs' | 'deadlines' | 'profile' | 'watchlist'
const badgeStyles: Record<Status, string> = { SAVED: 'bg-slate-100 text-slate-600', APPLIED: 'bg-blue-50 text-blue-600', INTERVIEW: 'bg-violet-50 text-violet-600', OFFER: 'bg-emerald-50 text-emerald-700', REJECTED: 'bg-rose-50 text-rose-600' }
const palette = ['#eef2ff', '#ecfdf5', '#fff7ed', '#f0f9ff', '#fdf2f8']
const date = (value: string) => new Date(value).toLocaleDateString(undefined, { day: 'numeric', month: 'short' })
const errorText = (error: unknown) => error instanceof Error ? error.message : 'Something went wrong. Please try again.'
function Brand() { return <div className="brand"><span className="brand-icon"><Radar size={24} strokeWidth={1.7} /></span>RadR<span className="text-blue-400">.</span></div> }
function Busy() { return <Loader2 className="animate-spin" size={16} aria-label="Loading" /> }
function ErrorMessage({ children }: { children: ReactNode }) { return <div role="alert" className="error-banner"><AlertCircle size={17} className="shrink-0" /><span>{children}</span></div> }
function StatusBadge({ status }: { status: Status }) { return <Badge variant="secondary" className={`${badgeStyles[status]} border-0 rounded-md font-medium text-[11px] px-2 py-1`}>{statusLabel[status]}</Badge> }
function CompanyLogo({ company }: { company: string }) { return <div className="company-logo" style={{ background: palette[company.charCodeAt(0) % palette.length], color: '#445b83' }}>{company.slice(0, 2).toUpperCase()}</div> }
function Empty({ title, text, action }: { title: string; text: string; action?: ReactNode }) { return <div className="empty-state"><BriefcaseBusiness size={30} className="mx-auto text-slate-300" /><h3>{title}</h3><p className="text-sm leading-relaxed mb-4">{text}</p>{action}</div> }

export default function WorkspacePage() {
  const { profile, setProfile, starting, startError, setStartError, checkSession } = useSession()
  const readPublicRoute = () => window.location.pathname === '/register' ? 'register' : window.location.pathname === '/login' ? 'login' : 'home'
  const [publicRoute, setPublicRoute] = useState(readPublicRoute)
  function navigatePublic(route: 'home' | 'login' | 'register') {
    window.history.pushState({}, '', route === 'home' ? '/' : `/${route}`)
    setPublicRoute(route)
    window.scrollTo(0, 0)
  }
  useEffect(() => {
    const update = () => setPublicRoute(readPublicRoute())
    window.addEventListener('popstate', update)
    return () => window.removeEventListener('popstate', update)
  }, [])
  const [view, setView] = useState<View>('watchlist')
  const [dashboard, setDashboard] = useState<Dashboard | null>(null)
  const [jobs, setJobs] = useState<Job[]>([])
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [query, setQuery] = useState('')
  const [filter, setFilter] = useState<Status | 'ALL'>('ALL')
  const [mobile, setMobile] = useState(false)
  const [sidebarCollapsed, setSidebarCollapsed] = useState(false)
  const [editor, setEditor] = useState<Job | 'new' | null>(null)
  const [selected, setSelected] = useState<Job | null>(null)
  const [logoutBusy, setLogoutBusy] = useState(false)
  const [page, setPage] = useState(0)
  const [refreshKey, setRefreshKey] = useState(0)



  useEffect(() => {
    if (!profile) return
    let cancelled = false
    setLoading(true); setError('')
    void (async () => {
      try {
        const [summary, first] = await Promise.all([api<Dashboard>('/dashboard'), api<{ content: Job[]; totalPages: number }>('/jobs?size=100')])
        const all = [...first.content]
        for (let p = 1; p < first.totalPages; p++) {
          const next = await api<{ content: Job[] }>(`/jobs?size=100&page=${p}`)
          all.push(...next.content)
        }
        if (!cancelled) { setDashboard(summary); setJobs(all) }
      } catch (e) {
        if (!cancelled) {
          if (e instanceof ApiError && e.status === 401) { navigatePublic('home'); setProfile(null); setJobs([]); setDashboard(null) }
          else setError(errorText(e))
        }
      } finally { if (!cancelled) setLoading(false) }
    })()
    return () => { cancelled = true }
  }, [profile?.id, refreshKey]) // profile edits don't need a full jobs fetch
  useEffect(() => { setPage(0) }, [query, filter, view])
  useEffect(() => { if (notice) { const timer = setTimeout(() => setNotice(''), 5000); return () => clearTimeout(timer) } }, [notice])
  useEffect(() => {
    if (!mobile) return
    const close = (event: KeyboardEvent) => { if (event.key === 'Escape') setMobile(false) }
    window.addEventListener('keydown', close)
    return () => window.removeEventListener('keydown', close)
  }, [mobile])

  function navigate(next: View) { setView(next); setMobile(false); setQuery(''); setFilter('ALL') }
  function refresh(message: string) { setRefreshKey(k => k + 1); setNotice(message) }
  async function logout() {
    setLogoutBusy(true)
    try { await api('/auth/logout', { method: 'POST' }); navigatePublic('home'); setProfile(null); setJobs([]); setDashboard(null); setSelected(null); setEditor(null); setView('watchlist'); setNotice(''); setQuery('') }
    catch (e) { setError(errorText(e)) } finally { setLogoutBusy(false) }
  }
  if (starting) return <div className="loading-screen"><div className="flex items-center gap-3"><Busy />Getting your workspace ready…</div></div>
  if (!profile && publicRoute === 'home') return <LandingPage onNavigate={navigatePublic} />
  if (!profile) return <Auth key={publicRoute} signup={publicRoute === 'register'} onModeChange={() => navigatePublic(publicRoute === 'register' ? 'login' : 'register')} onSuccess={p => { window.history.replaceState({}, '', '/'); setPublicRoute('home'); setProfile(p); setStartError('') }} connectionError={startError} onRetry={checkSession} />

  const counts = dashboard?.byStatus
  const active = (counts?.APPLIED || 0) + (counts?.INTERVIEW || 0) + (counts?.OFFER || 0) + (counts?.REJECTED || 0)
  const upcoming = dashboard?.upcomingDeadlines || []
  const completeness = [profile.degree, profile.batch, profile.skills, profile.preferredLocation].filter(Boolean).length * 25
  const filtered = jobs.filter(j => (filter === 'ALL' || j.status === filter) && `${j.company} ${j.role} ${j.location || ''} ${j.requiredSkills || ''}`.toLowerCase().includes(query.toLowerCase()))
    .filter(j => view !== 'deadlines' || (j.status === 'SAVED' && j.deadline !== null && new Date(j.deadline).getTime() >= Date.now()))
  if (view === 'deadlines') filtered.sort((a, b) => new Date(a.deadline!).getTime() - new Date(b.deadline!).getTime())
  const pageCount = Math.max(1, Math.ceil(filtered.length / 8))
  const currentPage = Math.min(page, pageCount - 1)
  const displayed = filtered.slice(currentPage * 8, currentPage * 8 + 8)
  const viewTitle = { dashboard: 'Your next move, in focus.', jobs: 'Your opportunities.', deadlines: 'Stay one step ahead.', profile: 'Make your profile work for you.', watchlist: 'Company watchlist' }[view]
  const viewSubtitle = { dashboard: 'A little clarity for your next big career step.', jobs: 'Every saved link. Every application. One clear view.', deadlines: 'Upcoming deadlines for opportunities you have saved.', profile: 'Better details make your eligibility checks more useful.', watchlist: 'Add a careers link once. Keep new opportunities on your radar.' }[view]

  return <div className={`app-layout dark ${sidebarCollapsed ? 'sidebar-collapsed' : ''}`}>
    {mobile && <button className="mobile-overlay" aria-label="Close navigation" onClick={() => setMobile(false)} />}
    <aside className={`sidebar ${mobile ? 'open' : ''}`}>
      <div className="flex justify-between items-center"><Brand />{mobile && <button className="text-white p-1" onClick={() => setMobile(false)} aria-label="Close navigation"><X size={20} /></button>}</div>
      <label className="sidebar-search"><Search size={16} /><input aria-label="Search your jobs" placeholder="Search opportunities…" value={query} onChange={e => { setQuery(e.target.value); if (view === 'profile') setView('jobs') }} /></label>
      <div className="nav-label">Workspace</div>
      <nav aria-label="Main navigation">{([
        ['dashboard', LayoutDashboard, 'Overview'], ['jobs', BriefcaseBusiness, 'My opportunities'], ['watchlist', Radar, 'Company watchlist'], ['deadlines', CalendarDays, 'Deadlines'], ['profile', UserRound, 'Profile (optional)'],
      ] as const).map(([key, Icon, label]) => <button key={key} className={`nav-item ${view === key ? 'active' : ''}`} aria-current={view === key ? 'page' : undefined} onClick={() => navigate(key)}><Icon size={18} />{label}{key === 'jobs' && <span className="nav-count">{dashboard?.total || 0}</span>}</button>)}</nav>
      <div className="sidebar-tip"><div className="text-blue-400"><Sparkles size={20} /></div><strong>Your next chapter starts here.</strong>Save the opportunities that matter. We’ll help you keep them in sight.</div>
      <div className="sidebar-user"><div className="avatar">{profile.email.slice(0, 2).toUpperCase()}</div><div className="min-w-0 flex-1"><div className="text-[13px] text-white font-medium truncate">{profile.email.split('@')[0]}</div><div className="text-[11px] mt-1">Personal workspace</div></div><button aria-label="Sign out" title="Sign out" onClick={logout} disabled={logoutBusy} className="p-1 hover:text-white">{logoutBusy ? <Busy /> : <LogOut size={17} />}</button></div>
    </aside>
    <div className="min-w-0">
      <header className="topbar"><div className="flex items-center gap-4 min-w-0"><button className="mobile-menu p-1 text-slate-600" onClick={() => setMobile(true)} aria-label="Open navigation"><Menu size={20} /></button><button className="desktop-sidebar-toggle" onClick={() => setSidebarCollapsed(value => !value)} aria-label={sidebarCollapsed ? 'Expand sidebar' : 'Collapse sidebar'} aria-expanded={!sidebarCollapsed}><LayoutDashboard size={16} /></button><span className="header-divider" /><nav aria-label="Breadcrumb" className="breadcrumb"><button onClick={() => navigate('dashboard')}>Workspace</button><ChevronRight size={14} /><span aria-current="page">{{ dashboard: 'Overview', jobs: 'My opportunities', deadlines: 'Deadlines', profile: 'My profile', watchlist: 'Company watchlist' }[view]}</span></nav></div><div className="topbar-right"><span className="topbar-date">{new Date().toLocaleDateString(undefined, { month: 'short', day: 'numeric' })}</span><button aria-label="View upcoming deadlines" className="relative p-2 hover:bg-slate-50 rounded-lg" onClick={() => navigate('deadlines')}><Bell size={17} />{upcoming.length > 0 && <span className="absolute top-1 right-1 w-1.5 h-1.5 bg-blue-500 rounded-full" />}</button><button aria-label="Open profile" onClick={() => navigate('profile')} className="avatar">{profile.email.slice(0, 2).toUpperCase()}</button></div></header>
      <main className="workspace">
        <div className="page-heading"><div><div className="eyebrow mb-2">Your career workspace</div><h1>{viewTitle}</h1><p className="subtitle">{viewSubtitle}</p></div>{view !== 'profile' && view !== 'watchlist' && <Button onClick={() => navigate('watchlist')} className="shadow-sm shrink-0"><Plus size={16} /><span className="hidden sm:inline">Watch a company</span><span className="sm:hidden">Watch</span></Button>}</div>
        {error && <ErrorMessage>{error} <button className="underline ml-2" onClick={() => setRefreshKey(k => k + 1)}>Retry</button></ErrorMessage>}
        {notice && <div role="status" className="mb-5 flex items-center gap-2 text-sm text-emerald-700 bg-emerald-50 border border-emerald-100 rounded-lg px-4 py-3"><CheckCircle2 size={17} />{notice}</div>}
        {view === 'watchlist' ? <CompanyWatchlist onChanged={() => setRefreshKey(k => k + 1)} /> : view === 'profile' ? <ProfileForm profile={profile} onSave={p => { setProfile(p); setNotice('Profile updated.') }} /> : <>
          {view === 'dashboard' && <div className="stats">{[
            { label: 'Total opportunities', value: dashboard?.total || 0, sub: 'All your possibilities', icon: BriefcaseBusiness, bg: '#eff6ff', color: '#3b82f6' },
            { label: 'Applications sent', value: active, sub: 'Steps toward your next role', icon: Send, bg: '#f0fdfa', color: '#14b8a6' },
            { label: 'Interviews', value: counts?.INTERVIEW || 0, sub: 'Time to make an impression', icon: CalendarDays, bg: '#f5f3ff', color: '#8b5cf6' },
          ].map(s => <div className="stat-card" key={s.label}><div className="stat-label">{s.label}<span className="stat-icon" style={{ background: s.bg, color: s.color }}><s.icon size={17} /></span></div><div className="stat-number">{loading && !dashboard ? '—' : s.value}</div><div className="stat-foot">{s.sub}</div></div>)}</div>}
          <div className={view === 'dashboard' ? 'content-grid' : ''}>
            <section className="min-w-0"><div className="section-head"><h2 className="section-title">{view === 'deadlines' ? 'Upcoming deadlines' : view === 'jobs' ? 'All opportunities' : 'Your opportunities'} <span className="text-xs text-slate-400 font-normal ml-1">({filtered.length})</span></h2><div className="flex items-center gap-2 text-xs text-slate-400"><SlidersHorizontal size={13} />{view === 'deadlines' ? 'Soonest first' : 'Newest first'}</div></div>
              <div className="panel"><div className="filters"><button className={`filter-tab ${filter === 'ALL' ? 'active' : ''}`} onClick={() => setFilter('ALL')}>All opportunities</button>{statuses.map(s => <button key={s} className={`filter-tab ${filter === s ? 'active' : ''}`} onClick={() => setFilter(s)}>{statusLabel[s]}{counts && <span className="ml-1.5 opacity-60">{counts[s]}</span>}</button>)}</div>
                {loading && !jobs.length ? <div className="flex items-center justify-center gap-2 p-16 text-slate-500 text-sm"><Busy />Loading your opportunities…</div> : displayed.length ? displayed.map(job => <div className="job-row" key={job.id}><CompanyLogo company={job.company} /><div className="job-main"><div className="flex justify-between items-start gap-2"><button className="job-title" onClick={() => setSelected(job)}>{job.role}</button><StatusBadge status={job.status} /></div><div className="job-meta"><span className="text-slate-600">{job.company}</span><span><MapPin size={12} />{job.location || 'Location not specified'}</span></div><div className="job-bottom"><div className="job-skills">{(job.requiredSkills || '').split(',').filter(Boolean).slice(0, 3).map((s, i) => <span className="skill" key={i}>{s.trim()}</span>)}</div><span className={`text-[11px] flex items-center gap-1 ${deadlineLabel(job.deadline) === 'Due within 24h' ? 'text-amber-600' : 'text-slate-400'}`}><Clock3 size={12} />{deadlineLabel(job.deadline)}</span></div></div><Button variant="ghost" size="icon" className="job-actions h-7 w-7 text-slate-400" onClick={() => setSelected(job)} aria-label={`View ${job.role} at ${job.company}`}><ExternalLink size={14} /></Button></div>) : <Empty title={query || filter !== 'ALL' ? 'No matching opportunities' : view === 'deadlines' ? 'You’re all caught up' : 'Make room for your next move'} text={query || filter !== 'ALL' ? 'Try another search or change your status filter.' : view === 'deadlines' ? 'Saved jobs with a future deadline will appear here.' : 'Paste one company careers link. Its roles and job details will be imported automatically.'} action={view !== 'deadlines' && !query && filter === 'ALL' ? <Button variant="outline" onClick={() => navigate('watchlist')}><Plus size={15} />Watch your first company</Button> : undefined} />}
                <div className="flex items-center justify-between px-5 py-3 text-xs text-slate-400"><span>{filtered.length ? `${currentPage * 8 + 1}–${Math.min((currentPage + 1) * 8, filtered.length)} of ${filtered.length} opportunities` : 'Your journey starts with one opportunity.'}</span><div className="flex gap-1"><Button size="icon" variant="ghost" className="h-7 w-7" disabled={currentPage === 0} onClick={() => setPage(currentPage - 1)} aria-label="Previous page"><ChevronLeft size={15} /></Button><Button size="icon" variant="ghost" className="h-7 w-7" disabled={currentPage >= pageCount - 1} onClick={() => setPage(currentPage + 1)} aria-label="Next page"><ChevronRight size={15} /></Button></div></div>
              </div>
              <div className="flex items-center gap-2 mt-4 text-xs text-slate-400"><Check size={13} />A small step today. A new possibility tomorrow.</div>
            </section>
            {view === 'dashboard' && <aside className="right-column"><section><div className="section-head"><h2 className="section-title">On the horizon</h2><span className="text-xs text-slate-400">Next 7 days</span></div><div className="panel p-4">{upcoming.length ? upcoming.slice(0, 3).map(j => <button key={j.id} className="deadline-card w-full text-left hover:border-blue-200 transition-colors" onClick={() => setSelected(j)}><span className="deadline-date"><Clock3 size={11} />{deadlineLabel(j.deadline)}</span><div className="text-[13px] font-semibold mb-1">{j.role}</div><div className="flex justify-between text-xs text-slate-400"><span>{j.company}</span><span>{date(j.deadline!)}</span></div></button>) : <div className="text-center py-5"><div className="inline-flex p-3 rounded-full bg-blue-50 text-blue-400 mb-3"><CalendarDays size={21} /></div><p className="text-sm font-medium text-slate-600 mb-1">A little breathing room.</p><p className="text-xs text-slate-400 leading-relaxed">No saved opportunities closing<br />in the next 7 days.</p></div>}<Button variant="ghost" className="w-full text-blue-600 text-xs mt-1" onClick={() => navigate('deadlines')}>View all deadlines</Button></div></section>
              <section className="mt-6"><div className="section-head"><h2 className="section-title">Built around you</h2><UserRound size={16} className="text-slate-400" /></div><div className="panel p-5"><div className="flex justify-between text-xs mb-3"><span className="text-slate-500">Profile completeness</span><strong className="text-blue-600">{completeness}%</strong></div><div className="progress-track" role="progressbar" aria-valuenow={completeness} aria-valuemin={0} aria-valuemax={100} aria-label="Profile completeness"><div className="progress-fill" style={{ width: `${completeness}%` }} /></div><p className="text-xs text-slate-400 leading-relaxed mt-4 mb-4">{completeness === 100 ? 'Your profile is ready. Check how your skills match each opportunity.' : 'Profile details are optional. You can track companies and receive new-job emails without filling them in.'}</p><Button variant="outline" className="w-full text-xs" onClick={() => navigate('profile')}>{completeness === 100 ? 'View your profile' : 'Optional profile settings'}</Button></div><div className="flex gap-2 p-4 text-[11px] text-slate-400 leading-relaxed"><Mail size={15} className="shrink-0 mt-0.5" />{profile.emailReminders ? 'Email reminders are opted in. Delivery requires the backend email service to be configured.' : 'Email reminders are off. You can enable them in your profile.'}</div></section>
            </aside>}
          </div>
        </>}
      </main>
    </div>
    {editor && <JobEditor job={editor === 'new' ? null : editor} onClose={() => setEditor(null)} onSaved={() => { setEditor(null); refresh(editor === 'new' ? 'Opportunity saved. Your next move is on the radar.' : 'Opportunity updated.') }} />}
    {selected && <JobDetails key={selected.id} job={selected} onClose={() => setSelected(null)} onEdit={() => { setEditor(selected); setSelected(null) }} onUpdated={job => { setSelected(job); refresh('Application status updated.') }} onDeleted={() => { setSelected(null); refresh('Opportunity deleted.') }} />}
  </div>
}

function ProfileForm({ profile, onSave }: { profile: Profile; onSave: (p: Profile) => void }) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setBusy(true); setError('')
    const form = new FormData(event.currentTarget)
    try { onSave(await api<Profile>('/profile', { method: 'PUT', body: JSON.stringify({ degree: form.get('degree'), batch: form.get('batch') ? Number(form.get('batch')) : null, skills: form.get('skills'), preferredLocation: form.get('location'), emailReminders: form.get('reminders') === 'on' }) })) }
    catch (e) { setError(errorText(e)) } finally { setBusy(false) }
  }
  return <div className="max-w-3xl"><div className="panel p-6 sm:p-8"><div className="flex items-center gap-4 mb-7"><div className="avatar !w-12 !h-12 !text-base">{profile.email.slice(0, 2).toUpperCase()}</div><div><h2 className="font-semibold">Your profile</h2><p className="text-sm text-slate-400 break-all">{profile.email}</p></div></div>{error && <ErrorMessage>{error}</ErrorMessage>}<form onSubmit={submit}><div className="form-grid"><Field label="Degree" id="degree"><Input id="degree" name="degree" defaultValue={profile.degree} maxLength={200} placeholder="e.g. B.Tech" /></Field><Field label="Graduation batch" id="batch"><Input id="batch" name="batch" type="number" min={1950} max={2200} defaultValue={profile.batch || ''} placeholder="e.g. 2027" /></Field><Field label="Skills" id="skills" full><Textarea id="skills" name="skills" defaultValue={profile.skills} maxLength={2000} placeholder="Java, React, SQL, Docker" /><p className="text-xs text-slate-400">Separate skills with commas. Use the same names as the job requirements.</p></Field><Field label="Preferred location" id="location" full><Input id="location" name="location" defaultValue={profile.preferredLocation} maxLength={200} placeholder="e.g. Bengaluru or Remote" /></Field></div><div className="border-t border-slate-100 mt-7 pt-6"><label className="flex gap-3 cursor-pointer items-start"><input type="checkbox" name="reminders" defaultChecked={profile.emailReminders} className="mt-1" /><span><span className="text-sm font-medium">Keep deadlines on my radar</span><span className="block text-xs text-slate-400 leading-relaxed mt-1">Opt in to email reminders for saved jobs closing within 24 hours. Email delivery must be enabled on the server.</span></span></label></div><div className="mt-7 flex justify-end"><Button type="submit" disabled={busy}>{busy && <Busy />}Save profile</Button></div></form></div><p className="text-xs text-slate-400 mt-4 leading-relaxed">Eligibility checks compare your degree, batch and skills with saved job requirements. Always verify the official listing before applying.</p></div>
}

function Field({ label, id, full, children }: { label: string; id: string; full?: boolean; children: ReactNode }) { return <div className={`field ${full ? 'full' : ''}`}><Label htmlFor={id}>{label}</Label>{children}</div> }

function JobEditor({ job, onClose, onSaved }: { job: Job | null; onClose: () => void; onSaved: () => void }) {
  const [busy, setBusy] = useState(false)
  const [extractBusy, setExtractBusy] = useState(false)
  const [error, setError] = useState('')
  const [paste, setPaste] = useState('')
  const [extracted, setExtracted] = useState(false)
  const [form, setForm] = useState({ company: job?.company || '', role: job?.role || '', applyUrl: job?.applyUrl || '', location: job?.location || '', requiredSkills: job?.requiredSkills || '', eligibleDegrees: job?.eligibleDegrees || '', eligibleBatch: job?.eligibleBatch?.toString() || '', deadline: localInput(job?.deadline || null), notes: job?.notes || '' })
  const update = (key: keyof typeof form, value: string) => setForm(prev => ({ ...prev, [key]: value }))
  async function extract() {
    setExtractBusy(true); setError('')
    try {
      const result = await api<{ fields: Record<string, string> }>('/jobs/extract', { method: 'POST', body: JSON.stringify({ text: paste }) })
      const draft = result.fields
      setForm(prev => ({ ...prev, ...Object.fromEntries(Object.entries(draft).filter(([key]) => key in prev)), deadline: draft.deadline ? localInput(draft.deadline) : prev.deadline }))
      setExtracted(true)
    } catch (e) { setError(errorText(e)) } finally { setExtractBusy(false) }
  }
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); setError('')
    if (!safeUrl(form.applyUrl)) { setError('Enter a valid HTTPS link to the official career page.'); return }
    setBusy(true)
    try {
      await api(job ? `/jobs/${job.id}` : '/jobs', { method: job ? 'PUT' : 'POST', body: JSON.stringify({ ...form, company: form.company.trim(), role: form.role.trim(), applyUrl: form.applyUrl.trim(), eligibleBatch: form.eligibleBatch ? Number(form.eligibleBatch) : null, deadline: form.deadline ? new Date(form.deadline).toISOString() : null }) })
      onSaved()
    } catch (e) { setError(errorText(e)) } finally { setBusy(false) }
  }
  return <Dialog open onOpenChange={open => { if (!open && !busy) onClose() }}><DialogContent className="sm:max-w-2xl max-h-[90dvh] overflow-y-auto"><DialogHeader><DialogTitle>{job ? 'Edit opportunity' : 'Put an opportunity on your radar'}</DialogTitle><DialogDescription>{job ? 'Keep the details up to date.' : 'Save a role now. Give your future self a head start.'}</DialogDescription></DialogHeader>{!job && <details className="rounded-lg border border-slate-200 p-4 text-sm"><summary className="cursor-pointer text-slate-600 font-medium">Paste a job message or link</summary><p className="text-xs text-slate-400 leading-relaxed my-3">Reads labeled lines like “company: Acme” and “role: Engineer”. Links are saved without fetching the page. AI extraction is not enabled yet.</p><Textarea aria-label="Job message" value={paste} onChange={e => setPaste(e.target.value)} maxLength={20000} placeholder={'company: Acme\nrole: Backend Engineer\nhttps://example.com/careers'} /><Button type="button" variant="outline" size="sm" className="mt-3" disabled={!paste.trim() || extractBusy} onClick={extract}>{extractBusy ? <Busy /> : <Sparkles size={14} />}Fill draft</Button>{extracted && <p role="status" className="text-xs text-blue-600 mt-3">Draft filled where labeled fields were found. Review every field below.</p>}</details>}{error && <ErrorMessage>{error}</ErrorMessage>}<form onSubmit={submit} className="grid gap-5"><div className="form-grid"><Field label="Company *" id="job-company"><Input id="job-company" value={form.company} onChange={e => update('company', e.target.value)} required maxLength={200} placeholder="e.g. Acme" /></Field><Field label="Role *" id="job-role"><Input id="job-role" value={form.role} onChange={e => update('role', e.target.value)} required maxLength={200} placeholder="e.g. Backend Engineer" /></Field><Field label="Official career link *" id="job-link" full><Input id="job-link" type="url" value={form.applyUrl} onChange={e => update('applyUrl', e.target.value)} required maxLength={2000} placeholder="https://company.com/careers/role" /></Field><Field label="Location" id="job-location"><Input id="job-location" value={form.location} onChange={e => update('location', e.target.value)} maxLength={200} placeholder="e.g. Remote" /></Field><Field label="Application deadline" id="job-deadline"><Input id="job-deadline" type="datetime-local" value={form.deadline} onChange={e => update('deadline', e.target.value)} /><p className="text-xs text-slate-400">Your local timezone. Leave blank if unknown.</p></Field><Field label="Required skills" id="job-skills" full><Input id="job-skills" value={form.requiredSkills} onChange={e => update('requiredSkills', e.target.value)} maxLength={2000} placeholder="Java, SQL, Spring Boot" /></Field><Field label="Eligible degrees" id="job-degrees"><Input id="job-degrees" value={form.eligibleDegrees} onChange={e => update('eligibleDegrees', e.target.value)} maxLength={500} placeholder="B.Tech, B.E." /></Field><Field label="Eligible graduation batch" id="job-batch"><Input id="job-batch" type="number" min={1950} max={2200} value={form.eligibleBatch} onChange={e => update('eligibleBatch', e.target.value)} placeholder="e.g. 2027" /></Field><Field label="Notes" id="job-notes" full><Textarea id="job-notes" value={form.notes} onChange={e => update('notes', e.target.value)} maxLength={10000} placeholder="Referral details, application tips, or anything worth remembering…" /></Field></div><DialogFooter><Button variant="outline" type="button" onClick={onClose} disabled={busy}>Cancel</Button><Button type="submit" disabled={busy || extractBusy}>{busy && <Busy />}{job ? 'Save changes' : 'Save opportunity'}</Button></DialogFooter></form></DialogContent></Dialog>
}

function JobDetails({ job, onClose, onEdit, onUpdated, onDeleted }: { job: Job; onClose: () => void; onEdit: () => void; onUpdated: (j: Job) => void; onDeleted: () => void }) {
  const [eligibility, setEligibility] = useState<Eligibility | null>(null)
  const [eligibilityError, setEligibilityError] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [confirmDelete, setConfirmDelete] = useState(false)
  useEffect(() => {
    let cancelled = false
    api<Eligibility>(`/jobs/${job.id}/eligibility`).then(result => { if (!cancelled) setEligibility(result) }).catch(e => { if (!cancelled) setEligibilityError(errorText(e)) })
    return () => { cancelled = true }
  }, [job.id])
  async function changeStatus(status: Status) {
    setBusy(true); setError('')
    try { onUpdated(await api<Job>(`/jobs/${job.id}/status`, { method: 'PATCH', body: JSON.stringify({ status }) })) }
    catch (e) { setError(errorText(e)) } finally { setBusy(false) }
  }
  async function remove() {
    setBusy(true); setError('')
    try { await api(`/jobs/${job.id}`, { method: 'DELETE' }); onDeleted() }
    catch (e) { setError(errorText(e)) } finally { setBusy(false) }
  }
  return <Dialog open onOpenChange={open => { if (!open && !busy) onClose() }}><DialogContent className="sm:max-w-xl max-h-[90dvh] overflow-y-auto"><DialogHeader><div className="flex gap-3 items-center mb-2"><CompanyLogo company={job.company} /><div><DialogTitle className="leading-snug pr-4">{job.role}</DialogTitle><DialogDescription className="mt-1">{job.company} · {job.location || 'Location not specified'}</DialogDescription></div></div></DialogHeader>{error && <ErrorMessage>{error}</ErrorMessage>}<div className="flex flex-wrap gap-3 items-center justify-between border-y border-slate-100 py-4"><StatusBadge status={job.status} /><label className="flex items-center gap-2 text-xs text-slate-500">Status<select className="native-select" value={job.status} disabled={busy} onChange={e => changeStatus(e.target.value as Status)}>{statuses.map(s => <option key={s} value={s}>{statusLabel[s]}</option>)}</select>{busy && <Busy />}</label></div><div className="grid grid-cols-2 gap-4 text-sm"><div><div className="text-xs text-slate-400 mb-1">Application deadline</div><div className="font-medium">{job.deadline ? new Date(job.deadline).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' }) : 'Not specified'}</div></div><div><div className="text-xs text-slate-400 mb-1">Eligibility</div><div className="font-medium">{job.eligibleDegrees || 'Degree not specified'}{job.eligibleBatch ? ` · ${job.eligibleBatch}` : ''}</div></div></div>{job.requiredSkills && <div><div className="text-xs text-slate-400 mb-2">Required skills</div><div className="job-skills">{job.requiredSkills.split(',').map((s, i) => <span key={i} className="skill">{s.trim()}</span>)}</div></div>}<div className="rounded-lg bg-slate-50 border border-slate-100 p-4"><h3 className="text-sm font-semibold mb-2 flex gap-2 items-center"><Target size={16} className="text-blue-500" />Your profile match</h3>{eligibility ? <><p className={`text-sm font-medium ${eligibility.result === 'MATCHED' ? 'text-emerald-600' : eligibility.result === 'NOT_MATCHED' ? 'text-amber-700' : 'text-slate-500'}`}>{eligibility.result === 'MATCHED' ? 'Your profile matches the saved requirements' : eligibility.result === 'NOT_MATCHED' ? 'Some saved requirements don’t match' : 'More information is needed'}</p>{eligibility.missingSkills.length > 0 && <p className="text-xs text-slate-500 mt-2">Missing skills: {eligibility.missingSkills.join(', ')}</p>}{[...eligibility.reasons.filter(r => r !== 'Required skills missing'), ...eligibility.uncertainties].map((text, i) => <p className="text-xs text-slate-500 mt-2" key={i}>{text}</p>)}<p className="text-[11px] text-slate-400 leading-relaxed mt-3">{eligibility.note}</p></> : eligibilityError ? <p className="text-xs text-rose-600" role="alert">{eligibilityError}</p> : <div className="flex items-center gap-2 text-xs text-slate-400"><Busy />Checking your profile…</div>}</div>{job.description && <div><h3 className="text-sm font-semibold mb-2">Job description</h3><div className="flex flex-wrap gap-2 text-xs text-muted-foreground mb-3">{job.employmentType && <Badge variant="secondary">{job.employmentType}</Badge>}{job.department && <Badge variant="secondary">{job.department}</Badge>}{job.sourceProvider && <Badge variant="outline">{job.sourceProvider}</Badge>}</div><p className="text-sm text-slate-600 whitespace-pre-wrap break-words max-h-80 overflow-y-auto leading-relaxed">{job.description}</p></div>}{job.notes && <div><h3 className="text-xs text-slate-400 mb-2">Your notes</h3><p className="text-sm text-slate-600 whitespace-pre-wrap break-words">{job.notes}</p></div>}{confirmDelete ? <div className="rounded-lg p-4 border border-rose-200 bg-rose-50"><p className="text-sm text-rose-800 mb-3">Delete this opportunity and its application history?</p><div className="flex gap-2"><Button variant="destructive" size="sm" disabled={busy} onClick={remove}>{busy && <Busy />}Delete opportunity</Button><Button variant="outline" size="sm" disabled={busy} onClick={() => setConfirmDelete(false)}>Keep it</Button></div></div> : <DialogFooter className="sm:justify-between"><div className="flex gap-1"><Button variant="ghost" size="icon" aria-label="Delete opportunity" onClick={() => setConfirmDelete(true)} disabled={busy} className="text-slate-400 hover:text-red-600"><Trash2 size={16} /></Button><Button variant="outline" onClick={onEdit} disabled={busy}><Pencil size={14} />Edit</Button></div>{safeUrl(job.applyUrl) && <Button asChild><a href={safeUrl(job.applyUrl)} target="_blank" rel="noopener noreferrer">Apply on career site<ExternalLink size={14} /></a></Button>}</DialogFooter>}</DialogContent></Dialog>
}
