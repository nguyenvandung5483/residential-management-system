import { useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router'
import { useAuth } from '../auth/hooks/AuthProvider'
import { AppIcon } from '../../components/ui/AppIcon'
import { Button } from '../../components/ui/Button'
import { ListPageLayout } from '../../components/ui/ListPageLayout'
import { PageHeader } from '../../components/ui/PageHeader'
import { PageState } from '../../components/ui/PageState'
import { NotificationCard } from './NotificationCard'
import { NotificationDetailsModal } from './NotificationDetailsModal'
import { NotificationFilterBar, type NotificationCounts, type NotificationTab } from './NotificationFilterBar'
import type { SystemNotification } from './notificationModels'
import { billingApi, type InvoiceDto, type NotificationLogDto } from './billingApi'
import { formatMoney } from '../../lib/format'
import '../reports/reports.css'
import './notifications.css'

const PAGE_SIZE = 5
type StatusFilter = 'ALL' | 'UNREAD' | 'ACTION' | 'READ'

function localDateKey(value: string | Date) {
  const date = typeof value === 'string' ? new Date(value) : value
  if (!Number.isFinite(date.getTime())) return ''
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}

function currentMonthKey() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`
}

function invoiceNotification(invoice: InvoiceDto): SystemNotification {
  const needsAction = invoice.status !== 'PAID'
  const statusLabel = invoice.status === 'PAID' ? 'Đã thanh toán' : invoice.status === 'OVERDUE' ? 'Quá hạn' : 'Cần thanh toán'
  return {
    id: `invoice-${invoice.id}`,
    title: invoice.feePeriodName.toLocaleLowerCase('vi-VN').startsWith('thu phí chung cư') ? invoice.feePeriodName : `Thu phí chung cư ${invoice.feePeriodName}`,
    kind: 'INVOICE', tone: needsAction ? 'invoice' : 'success', icon: 'invoice',
    statusLabel, statusTone: needsAction ? 'invoice' : 'success', createdAt: invoice.issuedAt,
    defaultUnread: needsAction, needsAction,
    primaryDetail: formatMoney(String(Math.max(0, needsAction ? invoice.totalAmount - invoice.paidAmount : invoice.paidAmount))),
    secondaryDetail: needsAction ? `Hạn nộp: ${invoice.dueDate}` : `Đã thanh toán · ${invoice.paymentCode}`,
    searchText: `${invoice.feePeriodName} ${invoice.paymentCode} ${invoice.id} ${invoice.apartmentCode}`,
    to: '/my-invoices', isInvoice: true, invoiceId: invoice.id, invoice,
    details: { paymentCode: invoice.paymentCode, apartmentCode: invoice.apartmentCode, paymentStatus: statusLabel, dueDate: invoice.dueDate },
  }
}

function logNotification(log: NotificationLogDto): SystemNotification {
  const isDonation = log.notificationType === 'DONATION_CAMPAIGN'
  const isInvoice = log.notificationType === 'INVOICE_ISSUED' || log.notificationType === 'PAYMENT_REMINDER'
  const tone = isDonation ? 'donation' : isInvoice ? 'invoice' : log.status === 'SENT' ? 'success' : 'system'
  const route = isDonation ? '/donation-campaigns'
    : log.subject.toLowerCase().includes('quyên góp') ? '/statistics/donations'
      : log.subject.toLowerCase().includes('mật khẩu') ? '/users' : '/invoices'
  return {
    id: `log-${log.id}`, title: log.subject,
    kind: isInvoice ? 'INVOICE' : 'SYSTEM', tone, icon: isDonation ? 'contributions' : isInvoice ? 'invoice' : 'requests',
    statusLabel: log.status === 'SENT' ? 'Đã gửi' : log.status === 'FAILED' ? 'Gửi thất bại' : 'Đã bỏ qua',
    statusTone: log.status === 'SENT' ? 'success' : 'system', createdAt: log.sentAt,
    defaultUnread: false, needsAction: false, secondaryDetail: log.recipientEmail || 'Thông báo hệ thống',
    searchText: `${log.subject} ${log.recipientEmail} ${log.invoiceId ?? ''} ${log.notificationType}`,
    to: route, isInvoice: isInvoice && log.invoiceId !== null,
  }
}

function readOverrides(key: string): Record<string, boolean> {
  try {
    const value: unknown = JSON.parse(localStorage.getItem(key) ?? '{}')
    return value && typeof value === 'object' && !Array.isArray(value) ? value as Record<string, boolean> : {}
  } catch {
    return {}
  }
}

function monthLabel(value: string) {
  const [year, month] = value.split('-').map(Number)
  return `Tháng ${String(month).padStart(2, '0')}/${year}`
}

export function NotificationsPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [logs, setLogs] = useState<NotificationLogDto[]>([])
  const [myInvoices, setMyInvoices] = useState<InvoiceDto[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [activeTab, setActiveTab] = useState<NotificationTab>('ALL')
  const [status, setStatus] = useState<StatusFilter>('ALL')
  const [month, setMonth] = useState(currentMonthKey)
  const [search, setSearch] = useState('')
  const [advanced, setAdvanced] = useState(false)
  const [fromDate, setFromDate] = useState('')
  const [toDate, setToDate] = useState('')
  const [page, setPage] = useState(1)
  const [selectedIds, setSelectedIds] = useState<string[]>([])
  const [activeDetails, setActiveDetails] = useState<SystemNotification | null>(null)
  const storageKey = `bluemoon_notification_read_${user?.username ?? 'guest'}`
  const [readState, setReadState] = useState<Record<string, boolean>>(() => readOverrides(storageKey))
  const isResident = user?.role === 'RESIDENT'

  useEffect(() => {
    setReadState(readOverrides(storageKey))
  }, [storageKey])

  useEffect(() => {
    if (!user) return
    let cancelled = false
    setLoading(true)
    setError('')
    const request = isResident
      ? billingApi.listMyInvoices().then(data => { if (!cancelled) setMyInvoices(data) })
      : billingApi.listNotifications().then(data => { if (!cancelled) setLogs(data) })
    request
      .catch((cause: unknown) => {
        if (!cancelled) setError(cause instanceof Error ? cause.message : 'Không tải được thông báo.')
      })
      .finally(() => {
        if (!cancelled) setLoading(false)
      })
    return () => { cancelled = true }
  }, [user, isResident, attempt])

  const notifications = useMemo(() => {
    const realItems = isResident ? myInvoices.map(invoiceNotification) : logs.map(logNotification)
    return realItems.sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt))
  }, [isResident, logs, myInvoices])

  const isUnread = (item: SystemNotification) => readState[item.id] ?? item.defaultUnread
  const counts: NotificationCounts = {
    ALL: notifications.length,
    UNREAD: notifications.filter(item => isUnread(item)).length,
    INVOICE: notifications.filter(item => item.kind === 'INVOICE').length,
    SYSTEM: notifications.filter(item => item.kind === 'SYSTEM').length,
    NEWS: notifications.filter(item => item.kind === 'NEWS').length,
    REQUEST: notifications.filter(item => item.kind === 'REQUEST').length,
  }

  const months = useMemo(() => {
    const available = new Set(notifications.map(item => localDateKey(item.createdAt).slice(0, 7)).filter(Boolean))
    available.add(currentMonthKey())
    return [...available].sort((a, b) => b.localeCompare(a)).map(value => ({
      value,
      label: value === currentMonthKey() ? `Tháng này (${monthLabel(value)})` : monthLabel(value),
    }))
  }, [notifications])

  const filtered = notifications.filter(item => {
    const unread = isUnread(item)
    if (activeTab === 'UNREAD' && !unread) return false
    if (activeTab !== 'ALL' && activeTab !== 'UNREAD' && item.kind !== activeTab) return false
    if (status === 'UNREAD' && !unread) return false
    if (status === 'READ' && unread) return false
    if (status === 'ACTION' && !item.needsAction) return false
    if (month !== 'ALL' && !localDateKey(item.createdAt).startsWith(month)) return false
    const date = localDateKey(item.createdAt)
    if (fromDate && date < fromDate) return false
    if (toDate && date > toDate) return false
    const query = search.trim().toLocaleLowerCase('vi-VN')
    if (query && !`${item.title} ${item.searchText} ${item.secondaryDetail}`.toLocaleLowerCase('vi-VN').includes(query)) return false
    return true
  })

  const pageCount = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE))
  const currentPage = Math.min(page, pageCount)
  const pageItems = filtered.slice((currentPage - 1) * PAGE_SIZE, currentPage * PAGE_SIZE)
  const todayKey = localDateKey(new Date())
  const todayItems = pageItems.filter(item => localDateKey(item.createdAt) === todayKey)
  const olderItems = pageItems.filter(item => localDateKey(item.createdAt) !== todayKey)
  function updateRead(id: string, unread: boolean) {
    const next = { ...readState, [id]: !unread }
    setReadState(next)
    localStorage.setItem(storageKey, JSON.stringify(next))
  }

  function markAllRead() {
    const next = { ...readState, ...Object.fromEntries(notifications.map(item => [item.id, true])) }
    setReadState(next)
    localStorage.setItem(storageKey, JSON.stringify(next))
  }

  function toggleSelected(id: string, selected: boolean) {
    setSelectedIds(current => selected ? [...new Set([...current, id])] : current.filter(value => value !== id))
  }

  function openDetails(item: SystemNotification) {
    updateRead(item.id, false)
    setActiveDetails(item)
  }

  function payInvoice(item: SystemNotification) {
    if (!isResident || !item.invoice || item.invoice.status === 'PAID') return
    navigate(`/my-invoices?invoiceId=${encodeURIComponent(item.invoice.paymentCode)}&autoPay=true`)
  }

  function changeTab(value: NotificationTab) { setActiveTab(value); setPage(1) }
  function changeStatus(value: string) { setStatus(value as StatusFilter); setPage(1) }
  function changeMonth(value: string) { setMonth(value); setPage(1) }

  const renderedCount = Math.min(currentPage * PAGE_SIZE, filtered.length)

  return <ListPageLayout className="reports-page notifications-page">
    <PageHeader title="Thông báo hệ thống" description="Tổng hợp thông báo hóa đơn, thanh toán, quyên góp và tài khoản."
      actions={<div className="notification-header-actions">
        <Button variant="secondary" onClick={markAllRead}><AppIcon name="check" />Đánh dấu đã đọc tất cả</Button>
        <Button variant="secondary" aria-expanded={advanced} onClick={() => setAdvanced(value => !value)}><AppIcon name="filter" />Bộ lọc nâng cao</Button>
      </div>} />

    <NotificationFilterBar search={search} onSearch={value => { setSearch(value); setPage(1) }} activeTab={activeTab} onTabChange={changeTab} counts={counts}
      status={status} onStatusChange={changeStatus} month={month} onMonthChange={changeMonth} months={months} advanced={advanced}
      fromDate={fromDate} toDate={toDate} onFromDateChange={value => { setFromDate(value); setPage(1) }} onToDateChange={value => { setToDate(value); setPage(1) }} />

    {loading ? <PageState kind="loading" title="Đang tải thông báo…" /> : error ? <PageState kind="error" title="Không tải được thông báo" description={error} onRetry={() => setAttempt(value => value + 1)} /> : filtered.length === 0 ? (
      <section className="notification-empty"><PageState kind="empty" title="Không có thông báo phù hợp" description="Thử đổi từ khóa hoặc bộ lọc để xem thêm thông báo." /></section>
    ) : <>
      {todayItems.length > 0 && <NotificationGroup title="HÔM NAY" count={todayItems.length} items={todayItems} isUnread={isUnread}
        selectedIds={selectedIds} isResident={isResident} onSelect={toggleSelected} onRead={updateRead} onOpen={openDetails} onPay={payInvoice} />}
      {olderItems.length > 0 && <NotificationGroup title="HÔM QUA & TRƯỚC ĐÓ" items={olderItems} isUnread={isUnread}
        selectedIds={selectedIds} isResident={isResident} onSelect={toggleSelected} onRead={updateRead} onOpen={openDetails} onPay={payInvoice} />}

      <footer className="notification-pagination">
        <span>Đang hiển thị {renderedCount}/{filtered.length} thông báo</span>
        <nav aria-label="Phân trang thông báo">
          <button type="button" className="notification-page-button" disabled={currentPage <= 1} onClick={() => setPage(value => Math.max(1, value - 1))}><AppIcon name="chevronLeft" />Trước</button>
          {Array.from({ length: pageCount }, (_, index) => index + 1).map(value => <button key={value} type="button" aria-current={currentPage === value ? 'page' : undefined}
            className="notification-page-number" onClick={() => setPage(value)}>{value}</button>)}
          <button type="button" className="notification-page-button" disabled={currentPage >= pageCount} onClick={() => setPage(value => Math.min(pageCount, value + 1))}>Sau<AppIcon name="chevronRight" /></button>
        </nav>
      </footer>
    </>}
    <NotificationDetailsModal item={activeDetails} onClose={() => setActiveDetails(null)} onPay={payInvoice}
      canPay={!!activeDetails?.invoice && isResident && activeDetails.invoice.status !== 'PAID'} />
  </ListPageLayout>
}

function NotificationGroup({ title, count, items, isUnread, selectedIds, isResident, onSelect, onRead, onOpen, onPay }: {
  title: string
  count?: number
  items: SystemNotification[]
  isUnread: (item: SystemNotification) => boolean
  selectedIds: string[]
  isResident: boolean
  onSelect: (id: string, selected: boolean) => void
  onRead: (id: string, unread: boolean) => void
  onOpen: (item: SystemNotification) => void
  onPay: (item: SystemNotification) => void
}) {
  return <section className="notification-group" aria-label={title}>
    <h2>{title}{count !== undefined && <span>({count} thông báo)</span>}</h2>
    <div className="notification-list">{items.map(item => <NotificationCard key={item.id} item={item} unread={isUnread(item)} selected={selectedIds.includes(item.id)}
      canPay={isResident && !!item.invoice && item.invoice.status !== 'PAID'} onSelect={onSelect} onRead={onRead} onOpen={onOpen} onPay={onPay} />)}</div>
  </section>
}
