import { Link } from 'react-router'
import { AppIcon } from '../../components/ui/AppIcon'
import type { IconName } from '../../components/ui/AppIcon'
import { Badge } from '../../components/ui/Badge'
import { formatDate, formatMoney } from '../../lib/format'
import type { InboxItem, NotificationCategory } from './notifications'

const icons: Record<NotificationCategory, IconName> = { INVOICE: 'invoice', REQUEST: 'residenceRequest', NEWS: 'news', DONATION: 'contributions', SYSTEM: 'alert' }
export function NotificationItem({ item, unread, onRead, compact = false }: { item: InboxItem; unread: boolean; onRead: () => void; compact?: boolean }) {
  const date = new Date(item.createdAt)
  const time = Number.isFinite(date.getTime()) && !item.dateOnly ? new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' }).format(date) : ''
  const content = <>
    <span className={`notification-kind notification-kind--${item.tone}`}><AppIcon name={icons[item.category]} /></span>
    <div className="notification-copy">
      <h3>{item.title}{unread && <span className="notification-unread-dot" aria-label="Chưa đọc" />}</h3>
      <p>{item.description}</p>
      {!compact && (item.status || item.amount !== undefined || item.detail || item.dueDate) && <div className="notification-meta">
        {item.status && <Badge tone={item.tone === 'danger' ? 'danger' : item.tone === 'success' ? 'success' : item.tone === 'warning' ? 'warning' : 'neutral'}>{item.status}</Badge>}
        {item.amount !== undefined && <strong>{formatMoney(item.amount)}</strong>}
        {item.dueDate && <span>Hạn nộp: {formatDate(item.dueDate)}</span>}
        {item.detail && <span>{item.detail}</span>}
      </div>}
    </div>
  </>
  if (compact) return <Link className={`notification-card notification-card--compact${unread ? ' is-unread' : ''}`} to={item.href} onClick={onRead}>{content}<AppIcon name="next" /></Link>
  return <article className={`notification-card${unread ? ' is-unread' : ''}`}>{content}
    <div className="notification-card-side">{time && <time dateTime={item.createdAt}>{time}</time>}
      <Link className="ui-button ui-button--secondary notification-detail-link" to={item.href} onClick={onRead}>Xem chi tiết<AppIcon name="chevronRight" /></Link>
    </div>
  </article>
}
