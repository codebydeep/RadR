import { describe, it, expect, vi, afterEach } from 'vitest'
import { api, ApiError, deadlineLabel, localInput, safeUrl } from './client'

afterEach(() => vi.unstubAllGlobals())
describe('API and job helpers', () => {
  it('shows the actual backend reason for an unsupported careers page', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ error: 'This careers site blocks automated access.' }), { status: 400 })))
    await expect(api('/watchlist')).rejects.toThrow('This careers site blocks automated access.')
  })
  it('uses session cookies and includes CSRF on mutations', async () => {
    const fetcher = vi.fn().mockResolvedValueOnce(new Response(JSON.stringify({ token: 'csrf-value', headerName: 'X-XSRF-TOKEN' })))
      .mockResolvedValueOnce(new Response(JSON.stringify({ id: 1 })))
    vi.stubGlobal('fetch', fetcher)
    await api('/jobs', { method: 'POST', body: '{}' })
    expect(fetcher.mock.calls[1][0]).toBe('/api/jobs')
    expect(fetcher.mock.calls[1][1].credentials).toBe('include')
    expect(fetcher.mock.calls[1][1].headers.get('X-XSRF-TOKEN')).toBe('csrf-value')
  })
  it('reports expired sessions', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('{}', { status: 401 })))
    await expect(api('/profile')).rejects.toBeInstanceOf(ApiError)
  })
  it('blocks unsafe apply links', () => {
    expect(safeUrl('javascript:alert(1)')).toBeUndefined()
    expect(safeUrl('http://example.com')).toBeUndefined()
    expect(safeUrl('https://example.com/jobs')).toBe('https://example.com/jobs')
  })
  it('distinguishes past, imminent and missing deadlines', () => {
    const now = Date.parse('2026-12-09T00:00:00Z')
    expect(deadlineLabel(null, now)).toBe('No deadline')
    expect(deadlineLabel('2026-12-08T00:00:00Z', now)).toBe('Closed')
    expect(deadlineLabel('2026-12-09T12:00:00Z', now)).toBe('Due within 24h')
    expect(deadlineLabel('2026-12-12T00:00:00Z', now)).toBe('3 days left')
  })
  it('roundtrips local deadline inputs', () => {
    const iso = '2026-12-09T12:30:00.000Z'
    expect(new Date(localInput(iso)).toISOString()).toBe(iso)
  })
})
