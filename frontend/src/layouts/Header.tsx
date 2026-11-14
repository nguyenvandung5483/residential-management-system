import { useRef, useState } from 'react'
import { useAuth } from '../features/auth/hooks/AuthProvider'
import { useLocation } from 'react-router'
import { Button } from '../components/ui/Button'

type Props = { menuOpen: boolean; onToggleMenu: () => void }

export function Header({ menuOpen, onToggleMenu }: Props) {
  const { pathname } = useLocation()
  const title = pathname.replace(/\/$/, '') === '/dashboard' ? 'Tổng quan' : pathname.replace(/\/$/, '') === '/profile' ? 'Hồ sơ cá nhân' : pathname === '/403' ? 'Không có quyền' : import.meta.env.DEV && pathname.replace(/\/$/, '') === '/dev/ui' ? 'Mẫu giao diện' : 'Không tìm thấy trang'
  const { user, logout } = useAuth()
  const [pending, setPending] = useState(false)
  const [error, setError] = useState('')
  const sending = useRef(false)
  async function signOut() {
    if (sending.current) return
    sending.current = true
    setPending(true)
    setError('')
    try { await logout() }
    catch (cause) { setError(cause instanceof Error ? cause.message : 'Không đăng xuất được. Vui lòng thử lại.') }
    finally { sending.current = false; setPending(false) }
  }
  if (!user) return null
  return (
    <header className="app-header">
      <div className="header-row">
        <button id="mobile-menu-toggle" className="mobile-menu-toggle" type="button" onClick={onToggleMenu}
          aria-controls="app-sidebar" aria-expanded={menuOpen} aria-label={menuOpen ? 'Đóng menu' : 'Mở menu'}>
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" aria-hidden="true"><path d={menuOpen ? 'M6 6l12 12M6 18L18 6' : 'M4 6h16M4 12h16M4 18h16'} /></svg>
        </button>
        <span className="header-title">{title}</span>
        <div className="header-account">
          <span className="account-avatar" aria-hidden="true">{user.fullName.trim().charAt(0).toLocaleUpperCase('vi')}</span>
          <div className="header-account-text"><strong title={user.fullName}>{user.fullName}</strong><span>{user.role === 'ADMIN' ? 'Quản trị viên' : 'Nhân viên'}</span></div>
        </div>
        <Button variant="secondary" className="logout-button" onClick={() => void signOut()} busy={pending} busyLabel="Đang đăng xuất…">Đăng xuất</Button>
      </div>
      {error && <p className="login-error header-error" role="alert">{error}</p>}
    </header>
  )
}
