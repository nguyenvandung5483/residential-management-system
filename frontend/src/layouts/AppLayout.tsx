import { useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { Header } from './Header'
import { Sidebar } from './Sidebar'
import { Outlet, useLocation } from 'react-router'
import { lockScroll } from '../components/ui/scrollLock'

export function AppLayout({ children }: { children?: ReactNode }) {
  const location = useLocation()
  const [collapsed, setCollapsed] = useState(false)
  const [menuOpen, setMenuOpen] = useState(false)
  useEffect(() => { setMenuOpen(false) }, [location.key])
  useEffect(() => {
    if (!menuOpen) return
    const main = document.getElementById('main-content')
    return main ? lockScroll(main) : undefined
  }, [menuOpen])
  useEffect(() => {
    const desktop = window.matchMedia('(min-width: 801px)')
    const closeOnDesktop = () => { if (desktop.matches) setMenuOpen(false) }
    desktop.addEventListener('change', closeOnDesktop)
    return () => desktop.removeEventListener('change', closeOnDesktop)
  }, [])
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
      {menuOpen && <button type="button" className="mobile-menu-backdrop" aria-label="Đóng menu" onClick={() => setMenuOpen(false)} />}
      <main id="main-content" className="app-scroll" tabIndex={-1} inert={menuOpen}>
        <div className="app-content">{children ?? <Outlet />}</div>
        <div id="workspace-page" className="app-content workspace-page" />
      </main>
    </div>
  )
}
