import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { AppIcon, type IconName } from '../../components/ui/AppIcon'
import { Badge } from '../../components/ui/Badge'
import { PageState } from '../../components/ui/PageState'
import { api } from '../../lib/api'
import { formatDate, formatMoney } from '../../lib/format'
import type { DashboardResponse } from '../reports/types'
import './overview.css'

const EVENT_TYPE_LABELS: Record<string, string> = {
  MOVE_IN: 'Chuyển đến',
  MOVE_OUT: 'Chuyển đi',
  TRANSFER_HOUSEHOLD: 'Chuyển hộ',
  TRANSFER_APARTMENT: 'Đổi căn hộ',
  UPDATE: 'Cập nhật nhân khẩu',
  CHANGE_REPRESENTATIVE: 'Đổi chủ hộ',
  REGISTER_RESIDENCE: 'Đăng ký cư trú',
  END_REGISTRATION: 'Kết thúc đăng ký',
}

export function DashboardOverview({ fullName }: { fullName: string }) {
  const [data, setData] = useState<DashboardResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api<DashboardResponse>('/dashboard', { signal: controller.signal })
      .then(result => {
        if (!controller.signal.aborted) setData(result)
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được dữ liệu tổng quan.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [attempt])

  const today = new Intl.DateTimeFormat('vi-VN', {
    timeZone: 'Asia/Ho_Chi_Minh',
    weekday: 'long',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  }).format(new Date())

  if (loading) {
    return (
      <div className="overview-dashboard">
        <p className="overview-greeting">Xin chào {fullName} · {today}</p>
        <PageState kind="loading" title="Đang tải tổng quan chung cư…" />
      </div>
    )
  }

  if (error || !data?.management) {
    return (
      <div className="overview-dashboard">
        <p className="overview-greeting">Xin chào {fullName} · {today}</p>
        <PageState
          kind="error"
          title="Chưa tải được tổng quan"
          description={error || 'Không có dữ liệu tổng quan.'}
          onRetry={() => setAttempt(n => n + 1)}
        />
      </div>
    )
  }

  const m = data.management
  const totals = m.monthlyInvoices
  const month = data.asOfDate.slice(0, 7).split('-').reverse().join('/')
  const occupancy = m.apartments.total ? Math.round((m.apartments.occupied / m.apartments.total) * 100) : 0

  const tasks: { key: string; value: number; label: string; icon: IconName; to: string; action: string }[] = [
    { key: 'requests', value: m.pendingRequests, label: 'Yêu cầu cư dân chờ duyệt', icon: 'requests', to: '/residence-requests?status=PENDING', action: 'Duyệt ngay' },
    { key: 'invoices', value: m.overallOverdueCount, label: 'Hóa đơn quá hạn', icon: 'invoice', to: '/invoices?status=UNPAID&overdue=true', action: 'Xem hóa đơn' },
    { key: 'periods', value: m.notStartedPeriods, label: 'Đợt thu phí chưa bắt đầu', icon: 'calendar', to: '/fee-periods?state=NOT_STARTED', action: 'Xem đợt thu' },
    { key: 'reconciliation', value: m.openReconciliationCount, label: 'Ngoại lệ đối soát QR', icon: 'reconciliation', to: '/payment-reconciliation', action: 'Kiểm tra' },
  ]

  return (
    <div className="overview-dashboard">
      <p className="overview-greeting">Xin chào {fullName} · {today}</p>

      <section aria-labelledby="overview-tasks-title">
        <h2 id="overview-tasks-title" className="overview-section-title">Cần xử lý hôm nay</h2>
        <div className="overview-tasks overview-tasks--4">
          {tasks.map(task => (
            <Link key={task.key} to={task.to} className={`overview-task ${task.value > 0 ? 'overview-task--attention' : ''}`}>
              <span className="overview-task-icon"><AppIcon name={task.icon} /></span>
              <span className="overview-task-copy">
                <strong>{task.value.toLocaleString('vi-VN')}</strong>
                <span>{task.label}</span>
              </span>
              {task.value > 0 && <span className="overview-task-action">{task.action} <AppIcon name="next" /></span>}
            </Link>
          ))}
        </div>
      </section>

      <div className="overview-panels">
        <section className="overview-panel" aria-labelledby="overview-fees-title">
          <div className="overview-panel-heading">
            <h2 id="overview-fees-title">Tình hình thu phí &amp; dòng tiền</h2>
            <span className="overview-month"><AppIcon name="calendar" /> Tháng {month}</span>
          </div>
          <div className="overview-fee-total">
            <div>
              <p>Phải thu kỳ tháng {month} · {totals.invoiceCount.toLocaleString('vi-VN')} hóa đơn</p>
              <strong>{formatMoney(totals.totalAmount)}</strong>
            </div>
            <div className="overview-rate">
              <p>Tỷ lệ đã thu</p>
              <strong>{totals.collectionRate.replace(/\.00$/, '').replace('.', ',')}%</strong>
            </div>
          </div>
          <div
            className="overview-progress overview-progress--fees"
            role="progressbar"
            aria-label="Tỷ lệ đã thu tháng hiện tại"
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={Number(totals.collectionRate)}
          >
            <span style={{ width: `${Math.min(100, Math.max(0, Number(totals.collectionRate)))}%` }} />
          </div>
          <div className="overview-legend"><span><i />Đã thu</span><span><i />Còn lại</span></div>
          <div className="overview-money-cards">
            {[
              { label: 'Đã thu kỳ', amount: totals.paidAmount, count: totals.paidCount, tone: 'paid' },
              { label: 'Chưa thu', amount: totals.unpaidAmount, count: totals.unpaidCount, tone: 'unpaid' },
              { label: 'Quá hạn', amount: totals.overdueAmount, count: totals.overdueCount, tone: 'overdue' },
            ].map(item => (
              <div className={`overview-money overview-money--${item.tone}`} key={item.tone}>
                <span>{item.label}</span>
                <strong>{formatMoney(item.amount)}</strong>
                <small>{item.count.toLocaleString('vi-VN')} hóa đơn</small>
              </div>
            ))}
          </div>
          <div className="overview-cashflow-strip">
            <div>
              <span>Thực thu theo ngày nộp tháng {month}</span>
              <strong>{formatMoney(m.monthlyCashFlow.totalCollected)}</strong>
            </div>
            <small>
              Tiền mặt {formatMoney(m.monthlyCashFlow.cashAmount)} · QR {formatMoney(m.monthlyCashFlow.qrAmount)} ({m.monthlyCashFlow.receiptCount.toLocaleString('vi-VN')} phiếu thu)
            </small>
          </div>
          <Link className="overview-detail-link" to="/statistics/fees">
            Xem báo cáo thu phí &amp; dòng tiền <AppIcon name="next" />
          </Link>
        </section>

        <section className="overview-panel overview-apartments" aria-labelledby="overview-apartments-title">
          <div className="overview-panel-heading"><h2 id="overview-apartments-title">Căn hộ &amp; cư trú hiện tại</h2></div>
          <p className="overview-apartment-total"><strong>{m.apartments.total.toLocaleString('vi-VN')}</strong> căn hộ</p>
          <div
            className="overview-progress overview-progress--apartments"
            role="progressbar"
            aria-label="Tỷ lệ căn hộ có cư dân"
            aria-valuemin={0}
            aria-valuemax={100}
            aria-valuenow={occupancy}
          >
            <span style={{ width: `${occupancy}%` }} />
          </div>
          <p className="overview-occupancy">Lấp đầy {occupancy}% ({m.apartments.occupied}/{m.apartments.total} căn)</p>
          <dl className="overview-apartment-details">
            <div><dt><i />Đang có hộ cư trú</dt><dd>{m.apartments.occupied.toLocaleString('vi-VN')}</dd></div>
            <div><dt><AppIcon name="vacant" />Căn hộ trống</dt><dd>{m.apartments.vacant.toLocaleString('vi-VN')}</dd></div>
            <div><dt><AppIcon name="house" />Hộ gia đình đang ở</dt><dd>{m.residency.residingHouseholds.toLocaleString('vi-VN')}</dd></div>
            <div><dt><AppIcon name="people" />Nhân khẩu đang ở</dt><dd>{m.residency.activeResidents.toLocaleString('vi-VN')}</dd></div>
            <div><dt><AppIcon name="registrations" />Đăng ký hiệu lực (tạm vắng: {m.residency.temporaryAbsenceCount})</dt><dd>{m.residency.activeRegistrations.toLocaleString('vi-VN')}</dd></div>
          </dl>
          <Link className="overview-detail-link" to="/statistics/residency">
            Xem thống kê cư trú <AppIcon name="next" />
          </Link>
        </section>
      </div>

      <div className="overview-secondary-grid">
        <section className="overview-panel" aria-labelledby="overview-donations-title">
          <div className="overview-panel-heading">
            <h2 id="overview-donations-title">Đóng góp tự nguyện tháng {month}</h2>
            <span className="overview-month"><AppIcon name="contributions" /> {m.monthlyDonations.openCampaignCount} đợt đang mở</span>
          </div>
          <div className="overview-fee-total">
            <div>
              <p>Tổng thực thu đóng góp trong tháng</p>
              <strong>{formatMoney(m.monthlyDonations.totalAmount)}</strong>
            </div>
            <div className="overview-rate">
              <p>Hộ tham gia</p>
              <strong>{m.monthlyDonations.distinctHouseholdCount.toLocaleString('vi-VN')} hộ</strong>
            </div>
          </div>
          <p className="overview-fees-caption">
            Ghi nhận {m.monthlyDonations.donationCount.toLocaleString('vi-VN')} phiếu thu đóng góp trong tháng {month}.
          </p>
          <Link className="overview-detail-link" to="/statistics/donations">
            Xem thống kê đóng góp <AppIcon name="next" />
          </Link>
        </section>

        <section className="overview-panel" aria-labelledby="overview-events-title">
          <div className="overview-panel-heading">
            <h2 id="overview-events-title">Biến động cư trú gần đây</h2>
          </div>
          {m.recentEvents.length === 0 ? (
            <p className="overview-empty">Chưa ghi nhận biến động cư trú nào.</p>
          ) : (
            <ul className="overview-events-list">
              {m.recentEvents.map(ev => (
                <li key={ev.id}>
                  <div className="overview-event-main">
                    <Badge tone="info">{EVENT_TYPE_LABELS[ev.eventType] || ev.eventType}</Badge>
                    <span>{ev.apartmentCode ? `Căn ${ev.apartmentCode}` : ''}{ev.residentName ? ` · ${ev.residentName}` : ''}</span>
                  </div>
                  <time>{formatDate(ev.effectiveDate)}</time>
                </li>
              ))}
            </ul>
          )}
          <Link className="overview-detail-link" to="/residence-events">
            Xem toàn bộ biến động <AppIcon name="next" />
          </Link>
        </section>
      </div>
    </div>
  )
}
