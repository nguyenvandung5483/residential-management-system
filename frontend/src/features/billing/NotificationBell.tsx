import { useEffect, useId, useRef, useState } from 'react'
import { Link } from 'react-router'
import { AppIcon } from '../../components/ui/AppIcon'
import { Button } from '../../components/ui/Button'
import { useAuth } from '../auth/hooks/AuthProvider'
import { useNotifications } from './useNotifications'
import { NotificationItem } from './NotificationItem'
import './notifications.css'

export function NotificationBell() {
  const { user } = useAuth()
  const feed = useNotifications()
  const [open, setOpen] = useState(false)
  const container = useRef<HTMLDivElement>(null), trigger = useRef<HTMLButtonElement>(null)
  const id = useId()
  useEffect(() => {
    function dismiss(event: PointerEvent) { if (!container.current?.contains(event.target as Node)) setOpen(false) }
    document.addEventListener('pointerdown', dismiss)
    return () => document.removeEventListener('pointerdown', dismiss)
  }, [])
  useEffect(() => { setOpen(false) }, [user?.id])
  if (!user) return null
  return <div className="notification-bell" ref={container} onKeyDown={event => { if (event.key === 'Escape') { setOpen(false); trigger.current?.focus() } }}>
    <button ref={trigger} type="button" className="notification-bell-trigger" aria-label={`Thông báo${feed.unreadCount ? `, ${feed.unreadCount} chưa đọc` : ''}`} aria-expanded={open} aria-controls={id} onClick={() => setOpen(value => !value)}>
      <AppIcon name="bell" />{feed.unreadCount > 0 && <span className="notification-bell-count">{feed.unreadCount > 99 ? '99+' : feed.unreadCount}</span>}
    </button>
    {open && <section id={id} className="notification-popover" aria-label="Thông báo gần đây">
      <div className="notification-popover-heading"><strong>Thông báo</strong><Button variant="secondary" disabled={!feed.unreadCount} onClick={feed.markAllRead}><AppIcon name="check" />Đọc tất cả</Button></div>
      <div className="notification-popover-list">
        {feed.loading ? <p role="status">Đang tải thông báo…</p> : !feed.items.length ? <p>Chưa có thông báo nào.</p> : feed.items.slice(0, 6).map(item => <NotificationItem key={item.id} item={item} unread={feed.isUnread(item.id)} compact onRead={() => { feed.markRead([item.id]); setOpen(false) }} />)}
        {feed.warning && <p className="notification-popover-warning" role="alert">{feed.warning}</p>}
      </div>
      <Link className="notification-popover-all" to="/notifications" onClick={() => setOpen(false)}>Xem tất cả thông báo<AppIcon name="chevronRight" /></Link>
    </section>}
  </div>
}
