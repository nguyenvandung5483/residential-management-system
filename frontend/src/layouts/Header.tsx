import { AppIcon } from '../components/ui/AppIcon'
import { pageTitle } from '../app/pageTitle'
import { useRef, useState } from 'react'
import { useAuth } from '../features/auth/hooks/AuthProvider'
import { Link, useLocation } from 'react-router'
import { Button } from '../components/ui/Button'

type Props = { menuOpen: boolean; onToggleMenu: () => void }

export function Header({ menuOpen, onToggleMenu }: Props) {
  const { pathname } = useLocation()
  const title = pageTitle(pathname, import.meta.env.DEV)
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
          title={menuOpen ? 'Đóng menu' : 'Mở menu'} aria-controls="app-sidebar" aria-expanded={menuOpen} aria-label={menuOpen ? 'Đóng menu' : 'Mở menu'}>
          <AppIcon name={menuOpen ? 'close' : 'menu'} />
        </button>
        <span className="header-title" title={title}>{title}</span>
        <Link className="header-account" to="/profile" aria-label={`Hồ sơ của ${user.fullName}`} title="Hồ sơ cá nhân">
          <span className="account-avatar" aria-hidden="true">{user.fullName.trim().charAt(0).toLocaleUpperCase('vi')}</span>
          <div className="header-account-text"><strong title={user.fullName}>{user.fullName}</strong><span>{user.role === 'ADMIN' ? 'Quản trị viên' : user.role === 'RESIDENT' ? 'Cư dân' : 'Nhân viên'}</span></div>
        </Link>
        <Button variant="secondary" className="logout-button" onClick={() => void signOut()} disabled={pending}
          aria-busy={pending || undefined} aria-label={pending ? 'Đang đăng xuất…' : 'Đăng xuất'} title={pending ? 'Đang đăng xuất…' : 'Đăng xuất'}>
          {pending ? <span className="ui-spinner header-logout-spinner" aria-hidden="true" /> :
            <AppIcon name="logout" />}
          <span className="header-logout-label">{pending ? 'Đang đăng xuất…' : 'Đăng xuất'}</span>
        </Button>
      </div>
      {error && <p className="login-error header-error" role="alert">{error}</p>}
    </header>
  )
}
