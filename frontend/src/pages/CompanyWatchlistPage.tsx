import { useEffect, useState, type FormEvent } from 'react'
import { Building2, RefreshCw, Loader2, Trash2, Pause, Play, ExternalLink, AlertCircle } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Label } from '@/components/ui/label'
import { Badge } from '@/components/ui/badge'
import { api, safeUrl } from '@/api/client'

interface Watch { id: number; company: string; careersUrl: string; provider: string; initialized: boolean; enabled: boolean; emailAlerts: boolean; totalSeen: number; lastNewCount: number; lastCheckedAt: string | null; nextCheckAt: string; lastError: string | null }
export function CompanyWatchlist({ onChanged }: { onChanged: () => void }) {
  const [items, setItems] = useState<Watch[]>([])
  const [loading, setLoading] = useState(true)
  const [busy, setBusy] = useState<number | 'create' | null>(null)
  const [error, setError] = useState('')
  const [message, setMessage] = useState('')
  const [url, setUrl] = useState('')
  const [email, setEmail] = useState(true)
  const [deleting, setDeleting] = useState<number | null>(null)
  async function load() {
    try { setItems(await api<Watch[]>('/watchlist')) }
    catch (e) { setError(e instanceof Error ? e.message : 'Could not load watchlist.') }
    finally { setLoading(false) }
  }
  useEffect(() => { void load() }, [])
  async function create(event: FormEvent) {
    event.preventDefault(); setBusy('create'); setError(''); setMessage('')
    try {
      const watch = await api<Watch>('/watchlist', { method: 'POST', body: JSON.stringify({ careersUrl: url, emailAlerts: email }) })
      setUrl(''); setItems(prev => [watch, ...prev]); onChanged()
      setMessage(watch.lastError ? `Company saved, but jobs could not be imported: ${watch.lastError}` : `Watching ${watch.company}. ${watch.totalSeen} existing jobs saved without new-job alerts.`)
    } catch (e) { setError(e instanceof Error ? e.message : 'Could not add company.') }
    finally { setBusy(null) }
  }
  async function action(watch: Watch, kind: 'sync' | 'pause' | 'alerts' | 'delete') {
    setBusy(watch.id); setError(''); setMessage('')
    try {
      if (kind === 'delete') {
        await api(`/watchlist/${watch.id}`, { method: 'DELETE' }); setItems(prev => prev.filter(w => w.id !== watch.id)); setDeleting(null)
        setMessage('Company removed from watchlist. Your saved jobs are kept.')
      } else {
        const updated = await api<Watch>(`/watchlist/${watch.id}${kind === 'sync' ? '/sync' : ''}`, {
          method: kind === 'sync' ? 'POST' : 'PATCH',
          ...(kind !== 'sync' ? { body: JSON.stringify({ enabled: kind === 'pause' ? !watch.enabled : watch.enabled, emailAlerts: kind === 'alerts' ? !watch.emailAlerts : watch.emailAlerts }) } : {}),
        })
        setItems(prev => prev.map(w => w.id === updated.id ? updated : w))
        if (kind === 'sync') { onChanged(); setMessage(updated.lastError ? 'Check failed. See the company error below.' : `Check complete. ${updated.lastNewCount} new jobs found.`) }
      }
    } catch (e) { setError(e instanceof Error ? e.message : 'Request failed.') }
    finally { setBusy(null) }
  }
  return <div className="max-w-5xl grid gap-5">
    <div className="notice">Paste a company careers board link once. Existing jobs are saved silently, then RadR checks every 6 hours. Only newly discovered jobs create email alerts. Lever, Greenhouse, Ashby, Workday and supported public careers listings are supported. No company, role or personal profile form is required.</div>
    {error && <div role="alert" className="error-banner"><AlertCircle size={16} />{error}</div>}
    {message && <p role="status" className="text-sm text-emerald-700">{message}</p>}
    <form onSubmit={create} className="panel p-5 grid gap-4"><Label htmlFor="careers-url">Company careers link</Label><div className="flex gap-3 flex-col sm:flex-row"><Input id="careers-url" inputMode="url" required maxLength={512} value={url} onChange={e => setUrl(e.target.value)} placeholder="https://jobs.lever.co/company" disabled={busy !== null} /><Button type="submit" disabled={busy !== null}>{busy === 'create' ? <Loader2 className="animate-spin" size={16} /> : <Building2 size={16} />}Watch company</Button></div><label className="text-sm text-muted-foreground flex items-center gap-2"><input type="checkbox" checked={email} onChange={e => setEmail(e.target.checked)} />Email me when new jobs appear</label><p className="text-xs text-muted-foreground">Paste a public careers URL. Auto-detects Lever, Greenhouse, Ashby, Workday and supported website listings. Some sites block access or require a dedicated adapter. First sync may take up to two minutes. Email delivery also follows your profile’s email preference.</p></form>
    {loading ? <div className="flex items-center gap-2 text-sm text-muted-foreground p-5"><Loader2 className="animate-spin" size={16} />Loading companies…</div> : !items.length ? <div className="panel empty-state"><Building2 size={28} /><h3>Your company radar starts here</h3><p className="text-sm">Add a careers board to keep an eye on new opportunities.</p></div> : items.map(w => <section className="panel p-5" key={w.id}><div className="flex items-start justify-between gap-4"><div><div className="flex items-center gap-3 mb-2"><h2 className="text-base font-semibold">{w.company}</h2><Badge variant="secondary">{w.enabled ? w.initialized ? 'Watching' : 'Waiting for first sync' : 'Paused'}</Badge><span className="text-xs text-muted-foreground">{w.provider}</span></div><a href={safeUrl(w.careersUrl)} target="_blank" rel="noopener noreferrer" className="text-xs text-blue-400 inline-flex items-center gap-1 break-all">{w.careersUrl}<ExternalLink size={12} className="shrink-0" /></a></div><Button variant="ghost" size="icon" aria-label={`Remove ${w.company}`} onClick={() => setDeleting(w.id)} disabled={busy !== null}><Trash2 size={16} /></Button></div><div className="flex flex-wrap gap-x-6 gap-y-2 text-xs text-muted-foreground my-5"><span>{w.totalSeen} jobs discovered</span><span>{w.lastNewCount} new on last successful check</span><span>Last checked: {w.lastCheckedAt ? new Date(w.lastCheckedAt).toLocaleString() : 'Not yet'}</span>{w.enabled && <span>Next check: {new Date(w.nextCheckAt).toLocaleString()}</span>}</div>{w.lastError && <div role="alert" className="error-banner text-xs">{w.lastError}. Saved jobs and the previous baseline were kept.</div>}<div className="flex items-center flex-wrap gap-3"><Button size="sm" variant="outline" onClick={() => action(w, 'sync')} disabled={busy !== null || !w.enabled}>{busy === w.id ? <Loader2 size={14} className="animate-spin" /> : <RefreshCw size={14} />}Check now</Button><Button size="sm" variant="ghost" onClick={() => action(w, 'pause')} disabled={busy !== null}>{w.enabled ? <Pause size={14} /> : <Play size={14} />}{w.enabled ? 'Pause' : 'Resume'}</Button><label className="flex items-center gap-2 text-xs text-muted-foreground"><input type="checkbox" checked={w.emailAlerts} disabled={busy !== null} onChange={() => action(w, 'alerts')} />New-job emails</label></div>{deleting === w.id && <div className="mt-4 border-t border-border pt-4"><p className="text-sm mb-3">Stop watching this company? Saved jobs will remain.</p><div className="flex gap-2"><Button variant="destructive" size="sm" disabled={busy !== null} onClick={() => action(w, 'delete')}>Remove company</Button><Button variant="outline" size="sm" disabled={busy !== null} onClick={() => setDeleting(null)}>Cancel</Button></div></div>}</section>)}
    <p className="text-xs text-muted-foreground leading-relaxed">Jobs appear in My opportunities. Edit a job to add its verified deadline and enable the existing deadline reminder. Descriptions, locations and other available job fields are imported automatically. A deadline is imported only when the source provides it; missing fields are never invented.</p>
  </div>
}
