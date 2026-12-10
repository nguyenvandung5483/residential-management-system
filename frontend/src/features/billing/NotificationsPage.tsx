import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { useAuth } from '../auth/hooks/AuthProvider'
import { AppIcon } from '../../components/ui/AppIcon'
import { Badge } from '../../components/ui/Badge'
import { Button } from '../../components/ui/Button'
import { DataTableCard, ListPageLayout } from '../../components/ui/ListPageLayout'
import { PageHeader } from '../../components/ui/PageHeader'
import { PageState } from '../../components/ui/PageState'
import { formatDate, formatDateTime, formatMoney } from '../../lib/format'
import { billingApi, type InvoiceDto, type NotificationLogDto } from './billingApi'
import { api } from '../../lib/api'
import type { VehicleResultNotification } from '../vehicles/types'
import '../reports/reports.css'

export function NotificationsPage() {
  const { user } = useAuth()
  const [logs, setLogs] = useState<NotificationLogDto[]>([])
  const [myInvoices, setMyInvoices] = useState<InvoiceDto[]>([])
  const [vehicleResults, setVehicleResults] = useState<VehicleResultNotification[]>([])
  const [filter, setFilter] = useState<'ALL' | 'INVOICE' | 'PAYMENT'>('ALL')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  const isResident = user?.role === 'RESIDENT'

  useEffect(() => {
    if (!user) return
    let cancelled = false
    setLoading(true)
    setError('')
    const request = isResident
      ? Promise.all([billingApi.listMyInvoices(), api<VehicleResultNotification[]>('/my-vehicles/notifications')])
        .then(([invoices, results]) => { if (!cancelled) { setMyInvoices(invoices); setVehicleResults(results) } })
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

  const getTargetLink = (log: NotificationLogDto) => {
    if (log.notificationType === 'DONATION_CAMPAIGN') return '/donation-campaigns'
    const subj = log.subject.toLowerCase()
    if (subj.includes('quyên góp')) return '/statistics/donations'
    if (subj.includes('mật khẩu')) return '/users'
    return '/invoices'
  }

  const filteredLogs = logs.filter(log => {
    if (filter === 'ALL') return true
    if (filter === 'INVOICE') return log.notificationType === 'INVOICE_ISSUED' || log.notificationType === 'PAYMENT_REMINDER'
    if (filter === 'PAYMENT') return log.notificationType === 'PAYMENT_SUCCESS' || log.notificationType === 'DONATION_CAMPAIGN'
    return true
  })

  return (
    <ListPageLayout className="reports-page">
      <PageHeader
        title="Thông báo hệ thống"
        description="Tổng hợp thông báo hóa đơn, thanh toán, quyên góp và tài khoản."
      />

      {!isResident && (
        <div className="reports-filter-actions" role="tablist" aria-label="Lọc thông báo">
          {(['ALL', 'INVOICE', 'PAYMENT'] as const).map(tab => (
            <Button
              key={tab}
              type="button"
              variant={filter === tab ? 'primary' : 'secondary'}
              onClick={() => setFilter(tab)}
            >
              {tab === 'ALL' ? 'Tất cả' : tab === 'INVOICE' ? 'Hóa đơn & Nhắc nợ' : 'Thanh toán & Quyên góp'}
            </Button>
          ))}
        </div>
      )}

      {isResident && !loading && !error && !!vehicleResults.length && <DataTableCard title="Kết quả yêu cầu phương tiện" count={vehicleResults.length} countLabel="thông báo">
        <div className="overview-events-list">{vehicleResults.map(result => <Link key={result.requestId} to="/my-vehicles" className="overview-task">
          <span className="overview-task-icon"><AppIcon name="vehicle" /></span>
          <span className="overview-task-copy"><strong>{result.message}</strong><span>{formatDateTime(result.createdAt)}</span></span>
          <span className="overview-task-action">Xem <AppIcon name="next" /></span>
        </Link>)}</div>
      </DataTableCard>}
      <DataTableCard
        title={isResident ? 'Thông báo hóa đơn của tôi' : 'Nhật ký thông báo'}
        count={isResident ? myInvoices.length : filteredLogs.length}
        countLabel="thông báo"
      >
        {loading ? (
          <PageState kind="loading" title="Đang tải thông báo…" />
        ) : error ? (
          <PageState kind="error" title="Không tải được thông báo" description={error} onRetry={() => setAttempt(n => n + 1)} />
        ) : isResident ? (
          myInvoices.length === 0 ? (
            <PageState kind="empty" title="Bạn chưa có thông báo nào" description="Các thông báo phát hành và thanh toán hóa đơn sẽ hiển thị tại đây." />
          ) : (
            <div className="overview-events-list">
              {myInvoices.map(inv => (
                <Link key={inv.id} to="/my-invoices" className="overview-task">
                  <span className="overview-task-icon"><AppIcon name="invoice" /></span>
                  <span className="overview-task-copy">
                    <strong>{inv.feePeriodName}</strong>
                    <span>
                      <Badge tone={inv.status === 'PAID' ? 'success' : 'warning'}>
                        {inv.status === 'PAID' ? 'Đã thanh toán' : 'Cần thanh toán'}
                      </Badge>{' '}
                      {inv.status === 'PAID'
                        ? formatMoney(inv.paidAmount)
                        : `${formatMoney(inv.totalAmount - inv.paidAmount)} · Hạn ${formatDate(inv.dueDate)}`}
                    </span>
                  </span>
                  <span className="overview-task-action">Xem <AppIcon name="next" /></span>
                </Link>
              ))}
            </div>
          )
        ) : filteredLogs.length === 0 ? (
          <PageState kind="empty" title="Chưa có thông báo nào" description="Thông báo gửi qua hệ thống sẽ được ghi nhận tại đây." />
        ) : (
          <div className="overview-events-list">
            {filteredLogs.map(log => (
              <Link key={log.id} to={getTargetLink(log)} className="overview-task">
                <span className="overview-task-icon"><AppIcon name="requests" /></span>
                <span className="overview-task-copy">
                  <strong>{log.subject}</strong>
                  <span>{log.recipientEmail || 'Hệ thống'} · {log.status} · {formatDateTime(log.sentAt)}</span>
                </span>
                <span className="overview-task-action">Mở <AppIcon name="next" /></span>
              </Link>
            ))}
          </div>
        )}
      </DataTableCard>
    </ListPageLayout>
  )
}
