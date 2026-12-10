import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { AppIcon } from '../../components/ui/AppIcon'
import { Button } from '../../components/ui/Button'
import { Input } from '../../components/ui/Input'
import { SelectControl } from '../../components/ui/SelectControl'
import { PageState } from '../../components/ui/PageState'
import { Pagination } from '../../components/ui/Pagination'
import { Modal } from '../../components/ui/Modal'
import { formatDate, formatDateTime } from '../../lib/format'
import { useNotifications } from './useNotifications'
import { notificationDay } from './notifications'
import type { InboxItem } from './notifications'
import { NotificationItem } from './NotificationItem'
import './notifications.css'

const tabs = [['ALL', 'Tất cả'], ['UNREAD', 'Chưa đọc'], ['INVOICE', 'Hóa đơn'], ['REQUEST', 'Yêu cầu'], ['NEWS', 'Tin tức'], ['DONATION', 'Đóng góp'], ['SYSTEM', 'Hệ thống']] as const
export function NotificationsPage() {
  const feed = useNotifications()
  const [params, setParams] = useSearchParams()
  const tab = params.get('category') || 'ALL', range = params.get('range') || ''
  const [query, setQuery] = useState(params.get('q') || '')
  const page = Math.max(1, Number(params.get('page')) || 1)
  function filter(values: Record<string, string>) {
    setParams(current => { const next = new URLSearchParams(current); next.delete('page'); for (const [key, value] of Object.entries(values)) { if (value) next.set(key, value); else next.delete(key) }; return next }, { replace: true })
  }
  const today = notificationDay(new Date().toISOString())
  const normalize = (value: string) => value.toLocaleLowerCase('vi').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/đ/g, 'd').toLocaleLowerCase('vi')
  const search = normalize(params.get('q') || '')
  const days = range === 'today' ? 1 : range === '7' ? 7 : range === '30' ? 30 : 0
  const cutoff = days ? Date.parse(`${today}T00:00:00+07:00`) - (days - 1) * 86400000 : 0
  const filtered = feed.items.filter(item => (tab === 'ALL' || tab === 'UNREAD' && feed.isUnread(item.id) || tab === item.category)
    && (!days || Date.parse(item.createdAt) >= cutoff && Date.parse(item.createdAt) <= Date.parse(`${today}T23:59:59.999+07:00`))
    && (!search || normalize(`${item.title} ${item.description} ${item.status || ''}`).includes(search)))
  const currentPage = Math.min(page, Math.max(1, Math.ceil(filtered.length / 20)))
  const visible = filtered.slice((currentPage - 1) * 20, currentPage * 20)
  const detail = feed.items.find(item => item.id === params.get('notificationId'))
  function closeDetail() { setParams(current => { const next = new URLSearchParams(current); next.delete('notificationId'); return next }, { replace: true }) }
  const groups = new Map<string, InboxItem[]>()
  visible.forEach(item => { const day = notificationDay(item.createdAt); const group = groups.get(day) || []; group.push(item); groups.set(day, group) })
  return <div className="notifications-page">
    <section className="notifications-panel" aria-label="Danh sách thông báo">
      <div className="notifications-controls">
        <form onSubmit={event => { event.preventDefault(); filter({ q: query.trim() }) }} className="notifications-search">
          <Input id="notifications-search" label="Tìm kiếm thông báo" aria-label="Tìm kiếm thông báo" placeholder="Tìm kiếm thông báo…" maxLength={150} value={query} onChange={event => { setQuery(event.target.value); filter({ q: event.target.value }) }} endAdornment={<AppIcon name="search" />} />
        </form>
        <div className="notifications-time-filter"><SelectControl id="notifications-range" className="notifications-range" aria-label="Lọc thời gian thông báo" value={range} onChange={event => filter({ range: event.target.value })}>
          <option value="">Tất cả thời gian</option><option value="today">Hôm nay</option><option value="7">7 ngày gần đây</option><option value="30">30 ngày gần đây</option>
        </SelectControl></div>
        <Button className="notifications-mark-read" variant="secondary" disabled={feed.loading || !feed.unreadCount} onClick={feed.markAllRead}><AppIcon name="check" />Đánh dấu đã đọc tất cả</Button>
      </div>
      <nav className="notifications-tabs" aria-label="Phân loại thông báo">{tabs.map(([value, label]) => <button type="button" key={value} aria-current={tab === value ? 'page' : undefined} onClick={() => filter({ category: value })}>{label}{value === 'UNREAD' && feed.unreadCount > 0 && <span>{feed.unreadCount}</span>}</button>)}</nav>
      <div className="notifications-content">
        {feed.warning && <div className="notifications-warning" role="alert"><span>{feed.warning}</span><Button variant="secondary" onClick={feed.refresh}>Tải lại</Button></div>}
        {feed.loading ? <PageState kind="loading" title="Đang tải thông báo…" /> : !filtered.length ? <PageState kind="empty" title={tab === 'UNREAD' ? 'Bạn đã đọc hết thông báo' : 'Không có thông báo phù hợp'} description="Thông báo mới sẽ xuất hiện tại đây." />
          : [...groups].map(([day, items]) => <section className="notification-day" key={day || 'unknown'} aria-label={day === today ? 'Hôm nay' : formatDate(day)}>
            <h3 className="notification-day-title">{day === today ? 'Hôm nay' : day ? formatDate(day) : 'Thông báo khác'}</h3>
            <div className="notification-day-items">{items.map(item => <NotificationItem key={item.id} item={item} unread={feed.isUnread(item.id)} onRead={() => feed.markRead([item.id])} />)}</div>
          </section>)}
        {!feed.loading && !!filtered.length && <footer className="notifications-footer"><span>Hiển thị {visible.length}/{filtered.length} thông báo gần đây</span>
          {filtered.length > 20 && <Pagination page={currentPage} pageSize={20} total={filtered.length} onPageChange={next => setParams(current => { const value = new URLSearchParams(current); value.set('page', String(next)); return value })} />}
        </footer>}
      </div>
    </section>
    {detail && <Modal open title={detail.title} onClose={closeDetail}>
      <p className="notification-modal-description">{detail.description}</p>
      <dl className="account-details"><div><dt>Thời gian</dt><dd>{formatDateTime(detail.createdAt)}</dd></div></dl>
      <div className="ui-modal-actions"><Button variant="secondary" onClick={closeDetail}>Đóng</Button></div>
    </Modal>}
  </div>
}
