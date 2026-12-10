import { createContext, useContext, useEffect, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { api, ApiError, beginSessionTransition, getSessionRevision, isCurrentSessionTransition } from '../../../lib/api'
import type { LoginCredentials } from '../components/LoginForm'

export type AuthRole = 'ADMIN' | 'STAFF' | 'RESIDENT'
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
  const currentUser = useRef<AuthUser | null>(null)
  const refreshSequence = useRef(0)

  function applyUser(account: AuthUser | null) {
    currentUser.current = account
    setUser(account)
  }

  async function refresh(silent = false) {
    const revision = getSessionRevision()
    const sequence = ++refreshSequence.current
    if (!silent) setLoading(true)
    setError('')
    try {
      const account = await api<AuthUser>('/auth/me')
      if (!isCurrentSessionTransition(revision) || sequence !== refreshSequence.current) return
      applyUser(account)
      setSessionNotice('')
      setLoading(false)
    }
    catch (cause) {
      if (!isCurrentSessionTransition(revision) || sequence !== refreshSequence.current) return
      if (cause instanceof ApiError && cause.status === 401) applyUser(null)
      if (!silent && !(cause instanceof ApiError && cause.status === 401)) {
        setError(cause instanceof Error ? cause.message : 'Không kiểm tra được phiên đăng nhập.')
      }
      setLoading(false)
    }
  }

  useEffect(() => {
    void refresh()
    const expired = () => clearSession(currentUser.current ? 'Phiên đăng nhập đã hết hiệu lực. Vui lòng đăng nhập lại.' : '')
    const restored = (event: PageTransitionEvent) => { if (event.persisted) void refresh() }
    const focused = () => { void refresh(true) }
    window.addEventListener('auth:expired', expired)
    window.addEventListener('pageshow', restored)
    window.addEventListener('focus', focused)
    return () => {
      beginSessionTransition()
      window.removeEventListener('auth:expired', expired)
      window.removeEventListener('pageshow', restored)
      window.removeEventListener('focus', focused)
    }
  }, [])

  async function login(credentials: LoginCredentials) {
    const revision = beginSessionTransition()
    const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
    if (!isCurrentSessionTransition(revision)) return
    const account = await api<AuthUser>('/auth/login', {
      method: 'POST', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify(credentials),
    })
    if (!isCurrentSessionTransition(revision)) return
    beginSessionTransition()
    setError('')
    setSessionNotice('')
    applyUser(account)
    setLoading(false)
    // Mutation callers fetch a fresh token themselves; no fallible post-login request is needed.
  }

  async function logout() {
    const revision = beginSessionTransition()
    const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
    if (!isCurrentSessionTransition(revision)) return
    await api('/auth/logout', { method: 'POST', headers: { [csrf.headerName]: csrf.token } })
    if (!isCurrentSessionTransition(revision)) return
    beginSessionTransition()
    applyUser(null)
    setError('')
    setSessionNotice('')
    setLoading(false)
  }

  function updateOwnName(id: string, fullName: string) {
    if (currentUser.current && String(currentUser.current.id) === id) applyUser({ ...currentUser.current, fullName })
  }

  function clearSession(notice = '') {
    beginSessionTransition()
    applyUser(null)
    setLoading(false)
    setError('')
    setSessionNotice(notice)
  }

  return <AuthContext.Provider value={{ user, loading, error, sessionNotice, refresh, login, logout, updateOwnName, clearSession }}>{children}</AuthContext.Provider>
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('AuthProvider is required')
  return context
}
