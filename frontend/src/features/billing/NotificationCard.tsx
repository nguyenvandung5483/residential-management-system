import { AppIcon } from '../../components/ui/AppIcon'
import type { SystemNotification } from './notificationModels'

function localDay(value: string) {
  const date = new Date(value)
  return `${date.getFullYear()}-${date.getMonth()}-${date.getDate()}`
}

function timeLabel(value: string) {
  const date = new Date(value)
  if (!Number.isFinite(date.getTime())) return '—'
  if (localDay(value) === localDay(new Date().toISOString())) {
    return new Intl.DateTimeFormat('vi-VN', { hour: '2-digit', minute: '2-digit' }).format(date)
  }
  return new Intl.DateTimeFormat('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' }).format(date)
}

export function NotificationCard({ item, unread, selected, onSelect, onRead, onOpen, onPay, canPay }: {
  item: SystemNotification
  unread: boolean
  selected: boolean
  canPay: boolean
  onSelect: (id: string, selected: boolean) => void
  onRead: (id: string, read: boolean) => void
  onOpen: (item: SystemNotification) => void
  onPay: (item: SystemNotification) => void
}) {
  const detailLabel = item.kind === 'REQUEST' && item.statusLabel === 'Đã xử lý' ? 'Xem kết quả' : 'Xem chi tiết'

  return <article className={`notification-card notification-card--${item.tone} ${unread ? 'is-unread' : ''} ${item.needsAction ? 'needs-action' : ''}`}>
    <div className="notification-card-leading">
      <input
        type="checkbox"
        checked={selected}
        onChange={event => onSelect(item.id, event.target.checked)}
        aria-label={`Chọn thông báo: ${item.title}`}
      />
      <span className={`notification-icon notification-icon--${item.tone}`}><AppIcon name={item.icon} /></span>
    </div>

    <div className="notification-card-content" role="button" tabIndex={0} onClick={() => onOpen(item)}
      onKeyDown={event => { if (event.key === 'Enter' || event.key === ' ') { event.preventDefault(); onOpen(item) } }}>
      <div className="notification-title-row">
        <h3>{item.title}</h3>
      </div>
      <div className="notification-meta">
        <span className={`notification-status notification-status--${item.statusTone}`}>{item.statusLabel}</span>
        {item.primaryDetail && <><span className="notification-separator">•</span><strong>{item.primaryDetail}</strong></>}
        {item.primaryDetail && <span className="notification-separator">•</span>}
        <span>{item.secondaryDetail}</span>
      </div>
    </div>

    <div className="notification-card-actions">
      <div className="notification-action-buttons">
        {item.isInvoice && item.needsAction ? <>
          {canPay && <button type="button" className="notification-button notification-button--primary" onClick={() => onPay(item)}>Thanh toán ngay</button>}
          <button type="button" className="notification-button" onClick={() => onOpen(item)}>Chi tiết</button>
          <details className="notification-more">
            <summary aria-label="Tùy chọn thông báo"><AppIcon name="more" /></summary>
            <div className="notification-more-menu">
              <button type="button" onClick={() => onRead(item.id, !unread)}>{unread ? 'Đánh dấu đã đọc' : 'Đánh dấu chưa đọc'}</button>
            </div>
          </details>
        </> : <>
          <button type="button" className="notification-button" onClick={() => onOpen(item)}>{detailLabel}</button>
          <details className="notification-more">
            <summary aria-label="Tùy chọn thông báo"><AppIcon name="more" /></summary>
            <div className="notification-more-menu">
              <button type="button" onClick={() => onRead(item.id, !unread)}>{unread ? 'Đánh dấu đã đọc' : 'Đánh dấu chưa đọc'}</button>
            </div>
          </details>
        </>}
      </div>
      <time className="notification-time" dateTime={item.createdAt}>{timeLabel(item.createdAt)}</time>
    </div>
  </article>
}
