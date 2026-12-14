import { useEffect, useState } from 'react'
import type { ReactNode } from 'react'
import { Header } from './Header'
import { Sidebar } from './Sidebar'
import { Outlet, useLocation } from 'react-router'
import { lockScroll } from '../components/ui/scrollLock'

export function AppLayout({ children }: { children?: ReactNode }) {
  const location = useLocation()
  const [collapsed, setCollapsed] = useState(() => { try { return localStorage.getItem('bluemoon.sidebar.collapsed') === 'true' } catch { return false } })
  useEffect(() => { try { localStorage.setItem('bluemoon.sidebar.collapsed', String(collapsed)) } catch { /* Storage may be unavailable. */ } }, [collapsed])
  const [menuOpen, setMenuOpen] = useState(false)
  useEffect(() => { setMenuOpen(false) }, [location.key])
  useEffect(() => {
    if (!menuOpen) return
    const main = document.getElementById('main-content')
    document.querySelector<HTMLElement>('#app-sidebar nav a')?.focus()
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
        event.preventDefault()
        setMenuOpen(false)
        document.getElementById('mobile-menu-toggle')?.focus()
      }
      if (event.key === 'Tab' && menuOpen) {
        const toggle = document.getElementById('mobile-menu-toggle')
        const links = [...document.querySelectorAll<HTMLElement>('#app-sidebar a[href], #app-sidebar button:not(:disabled)')]
          .filter(node => node.getClientRects().length > 0)
        const controls = [...links, ...(toggle ? [toggle] : [])]
        const first = controls[0]
        const last = controls.at(-1)
        const outside = !controls.includes(document.activeElement as HTMLElement)
        if (outside || (event.shiftKey ? document.activeElement === first : document.activeElement === last)) {
          event.preventDefault()
          const target = event.shiftKey ? last : first
          target?.focus()
        }
      }
    }
    window.addEventListener('keydown', escape)
    return () => window.removeEventListener('keydown', escape)
  }, [menuOpen])
  return (
    <div className={`app-layout${collapsed ? ' sidebar-collapsed' : ''}${menuOpen ? ' mobile-menu-open' : ''}`}>
      <a className="skip-link" href="#main-content">Đến nội dung chính</a>
      <Sidebar collapsed={collapsed && !menuOpen} onCollapse={() => setCollapsed(value => !value)} />
      <Header menuOpen={menuOpen} onToggleMenu={() => setMenuOpen(value => !value)} />
      {menuOpen && <button type="button" className="mobile-menu-backdrop" tabIndex={-1} aria-label="Đóng menu" onClick={() => {
        setMenuOpen(false)
        document.getElementById('mobile-menu-toggle')?.focus()
      }} />}
      <main id="main-content" className="app-scroll" tabIndex={-1} inert={menuOpen}>
        <div className="app-content">{children ?? <Outlet />}</div>
        <div id="workspace-page" className="app-content workspace-page" />
      </main>
    </div>
  )
}
