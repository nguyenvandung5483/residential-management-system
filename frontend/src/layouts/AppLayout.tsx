import { useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { Header } from './Header'
import { Sidebar } from './Sidebar'
import { Outlet, useLocation } from 'react-router'

export function AppLayout({ children }: { children?: ReactNode }) {
  const location = useLocation()
  const [collapsed, setCollapsed] = useState(false)
  const [menuOpen, setMenuOpen] = useState(false)
  useEffect(() => { setMenuOpen(false) }, [location.key])
  useEffect(() => {
    function escape(event: KeyboardEvent) {
      if (event.key === 'Escape' && menuOpen) {
        setMenuOpen(false)
        document.getElementById('mobile-menu-toggle')?.focus()
      }
    }
    window.addEventListener('keydown', escape)
    return () => window.removeEventListener('keydown', escape)
  }, [menuOpen])
  return (
    <div className={`app-layout${collapsed ? ' sidebar-collapsed' : ''}${menuOpen ? ' mobile-menu-open' : ''}`}>
      <a className="skip-link" href="#main-content">Đến nội dung chính</a>
      <Sidebar collapsed={collapsed} onCollapse={() => setCollapsed(value => !value)} />
      <Header menuOpen={menuOpen} onToggleMenu={() => setMenuOpen(value => !value)} />
      <main id="main-content" className="app-content" tabIndex={-1}>{children ?? <Outlet />}</main>
    </div>
  )
}
