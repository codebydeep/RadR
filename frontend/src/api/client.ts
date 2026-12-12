export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message) }
}

let csrf: { token: string; headerName: string } | null = null
export async function api<T>(path: string, options: RequestInit = {}): Promise<T> {
  const method = options.method || 'GET'
  const headers = new Headers(options.headers)
  if (options.body) headers.set('Content-Type', 'application/json')
  if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
    if (!csrf) {
      const response = await fetch('/api/auth/csrf', { credentials: 'include' })
      if (!response.ok) throw new ApiError(response.status, 'Cannot connect to RadR. Please try again.')
      csrf = await response.json()
    }
    headers.set(csrf!.headerName, csrf!.token)
  }
  let response: Response
  try { response = await fetch(`/api${path}`, { ...options, method, headers, credentials: 'include' }) }
  catch { throw new ApiError(0, 'Cannot reach RadR. Check that the backend is running on port 8080.') }
  if (!response.ok) {
    if (response.status === 403) csrf = null
    const body = await response.json().catch(() => ({}))
    const fallback: Record<number, string> = { 401: path === '/auth/login' ? 'Email or password is incorrect.' : 'Your session ended. Please sign in again.', 403: 'Your security token expired. Please try again.', 409: 'This email is already registered.', 500: 'Something went wrong. Please try again.' }
    throw new ApiError(response.status, body.fields?.join(' · ') || body.message || body.error || fallback[response.status] || 'Request failed. Please try again.')
  }
  if (path === '/auth/logout') csrf = null
  if (response.status === 204) return undefined as T
  return response.json()
}

export type Status = 'SAVED' | 'APPLIED' | 'INTERVIEW' | 'OFFER' | 'REJECTED'
export const statuses: Status[] = ['SAVED', 'APPLIED', 'INTERVIEW', 'OFFER', 'REJECTED']
export const statusLabel: Record<Status, string> = { SAVED: 'Saved', APPLIED: 'Applied', INTERVIEW: 'Interview', OFFER: 'Offer', REJECTED: 'Rejected' }
export interface Profile { id: number; email: string; degree: string; batch: number | null; skills: string; preferredLocation: string; emailReminders: boolean }
export interface Job { id: number; company: string; role: string; applyUrl: string; location: string | null; requiredSkills: string | null; eligibleDegrees: string | null; eligibleBatch: number | null; deadline: string | null; status: Status; notes: string | null; createdAt: string; description?: string | null; employmentType?: string | null; department?: string | null; publishedAt?: string | null; sourceProvider?: string | null }
export interface Dashboard { total: number; byStatus: Record<Status, number>; upcomingDeadlines: Job[] }
export interface Page { content: Job[]; totalElements: number; totalPages: number }
export interface Eligibility { result: 'MATCHED' | 'NOT_MATCHED' | 'UNKNOWN'; missingSkills: string[]; reasons: string[]; uncertainties: string[]; note: string }
export function safeUrl(url: string) { try { const parsed = new URL(url); return parsed.protocol === 'https:' ? parsed.href : undefined } catch { return undefined } }
export function deadlineLabel(value: string | null, now = Date.now()) {
  if (!value) return 'No deadline'
  const days = Math.ceil((new Date(value).getTime() - now) / 86400000)
  if (new Date(value).getTime() < now) return 'Closed'
  return days <= 1 ? 'Due within 24h' : `${days} days left`
}
export function localInput(value: string | null) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  return new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16)
}
