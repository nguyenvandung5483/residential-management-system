import { createContext, useContext, useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { api, ApiError } from '../../../lib/api'
import type { LoginCredentials } from '../components/LoginForm'

export type AuthRole = 'ADMIN' | 'STAFF' | 'OWNER' | 'RESIDENT'
type AuthUser = { id: number; username: string; fullName: string; role: AuthRole }
type AuthContextValue = {
  user: AuthUser | null
  loading: boolean
  error: string
  sessionNotice: string
  refresh: () => Promise<void>
  login: (credentials: LoginCredentials) => Promise<void>
  logout: () => Promise<void>
  updateOwnName: (id: string, fullName: string) => void
  clearSession: (notice?: string) => void
}
const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [sessionNotice, setSessionNotice] = useState('')

  async function refresh() {
    setLoading(true)
    setError('')
    try { setUser(await api<AuthUser>('/auth/me')) }
    catch (cause) {
      setUser(null)
      if (!(cause instanceof ApiError && cause.status === 401)) {
        setError(cause instanceof Error ? cause.message : 'Không kiểm tra được phiên đăng nhập.')
      }
    } finally { setLoading(false) }
  }

  useEffect(() => {
    void refresh()
    const expired = () => setUser(null)
    const restored = (event: PageTransitionEvent) => { if (event.persisted) void refresh() }
    window.addEventListener('auth:expired', expired)
    window.addEventListener('pageshow', restored)
    return () => {
      window.removeEventListener('auth:expired', expired)
      window.removeEventListener('pageshow', restored)
    }
  }, [])

  async function login(credentials: LoginCredentials) {
    const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
    const account = await api<AuthUser>('/auth/login', {
      method: 'POST', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify(credentials),
    })
    setError('')
    setSessionNotice('')
    setUser(account)
    // The pre-login token is no longer valid after session rotation.
    await api('/auth/csrf')
  }

  async function logout() {
    const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
    await api('/auth/logout', { method: 'POST', headers: { [csrf.headerName]: csrf.token } })
    setUser(null)
    setError('')
    // A fresh anonymous token is optional here; login also fetches one before submitting.
    await api('/auth/csrf').catch(() => {})
  }

  function updateOwnName(id: string, fullName: string) {
    setUser(current => current && String(current.id) === id ? { ...current, fullName } : current)
  }

  function clearSession(notice = '') { setUser(null); setError(''); setSessionNotice(notice) }

  return <AuthContext.Provider value={{ user, loading, error, sessionNotice, refresh, login, logout, updateOwnName, clearSession }}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('AuthProvider is required')
  return context
}
