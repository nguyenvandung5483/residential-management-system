import { Navigate, Outlet } from 'react-router'
import { useAuth } from '../features/auth/hooks/AuthProvider'
import type { AuthRole } from '../features/auth/hooks/AuthProvider'
import { PageState } from '../components/ui/PageState'

export function SessionCheck() {
  const { error, refresh } = useAuth()
  return <main className="shell"><PageState kind={error ? 'error' : 'loading'}
    title={error ? 'Không kiểm tra được phiên đăng nhập' : 'Đang kiểm tra phiên đăng nhập…'}
    description={error || undefined} onRetry={() => void refresh()} /></main>
}

export function ProtectedRoute({ roles }: { roles?: readonly AuthRole[] }) {
  const { user, loading, error } = useAuth()
  if (loading || error) return <SessionCheck />
  if (!user) return <Navigate to="/login" replace />
  if (roles && !roles.includes(user.role)) return <Navigate to="/403" replace />
  return <Outlet />
}

export function GuestRoute() {
  const { user, loading, error } = useAuth()
  if (loading || error) return <SessionCheck />
  return user ? <Navigate to="/dashboard" replace /> : <Outlet />
}
