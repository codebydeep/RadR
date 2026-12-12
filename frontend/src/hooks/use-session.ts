import { useCallback, useEffect, useState } from 'react'
import { api, ApiError, type Profile } from '@/api/client'
export function useSession() {
  const [profile, setProfile] = useState<Profile | null>(null)
  const [starting, setStarting] = useState(true)
  const [startError, setStartError] = useState('')
  const errorText = (error: unknown) => error instanceof Error ? error.message : 'Something went wrong. Please try again.'
  const checkSession = useCallback(async () => {
    setStarting(true); setStartError('')
    try { setProfile(await api<Profile>('/profile')) }
    catch (e) { if (!(e instanceof ApiError && e.status === 401)) setStartError(errorText(e)) }
    finally { setStarting(false) }
  }, [])
  useEffect(() => { void checkSession() }, [checkSession])
  return { profile, setProfile, starting, startError, setStartError, checkSession }
}
