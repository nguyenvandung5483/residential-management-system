import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { AppIcon } from '../../components/ui/AppIcon'
import { Badge } from '../../components/ui/Badge'
import { IconButton } from '../../components/ui/ActionButton'
import { StatCard } from '../../components/ui/StatCard'
import { StatCardGroup, DataTableCard, RowActions } from '../../components/ui/ListPageLayout'
import { PageState } from '../../components/ui/PageState'
import { Table } from '../../components/ui/Table'
import { ReceiptDetailModal } from '../receipts/components/ReceiptDetailModal'
import { api } from '../../lib/api'
import { formatDate, formatDateTime, formatMoney } from '../../lib/format'
import type { DashboardResponse } from '../reports/types'
import './overview.css'

export function ResidentDashboard({ fullName }: { fullName: string }) {
  const [data, setData] = useState<DashboardResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [selectedReceiptId, setSelectedReceiptId] = useState<string | null>(null)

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
          setError(cause instanceof Error ? cause.message : 'Không tải được dữ liệu hộ gia đình.')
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
        <PageState kind="loading" title="Đang tải không gian cư dân…" />
      </div>
    )
  }

  if (error || !data?.resident) {
    return (
      <div className="overview-dashboard">
        <p className="overview-greeting">Xin chào {fullName} · {today}</p>
        <PageState
          kind="error"
          title="Chưa tải được dữ liệu cư dân"
          description={error || 'Không có dữ liệu tổng quan.'}
          onRetry={() => setAttempt(n => n + 1)}
        />
      </div>
    )
  }

  const r = data.resident

  return (
    <div className="overview-dashboard">
      <section className="dashboard-intro">
        <p className="eyebrow">KHÔNG GIAN CƯ DÂN</p>
        <h1>Xin chào, {fullName}.</h1>
        <p className="description">
          {r.hasActiveHousehold
            ? `Căn hộ ${r.apartmentCode} · Chuyển vào ngày ${formatDate(r.moveInDate)}.`
            : 'Tài khoản hiện chưa gắn với hộ gia đình đang cư trú.'}
        </p>
      </section>

      <div role="region" aria-label="Thông tin hộ gia đình của tôi" className="resident-dashboard-cards" style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: '16px' }}>
        <StatCard
          label="Thành viên hộ"
          value={r.hasActiveHousehold ? r.activeMemberCount.toLocaleString('vi-VN') : '0'}
          description={r.hasActiveHousehold ? `${r.activeRegistrationCount.toLocaleString('vi-VN')} đăng ký hiệu lực` : 'Chưa có hộ đang ở'}
          tone="primary"
          icon={<AppIcon name="people" />}
        />
        <StatCard
          label="Hóa đơn chưa thanh toán"
          value={formatMoney(r.unpaidInvoiceAmount)}
          description={`${r.unpaidInvoiceCount.toLocaleString('vi-VN')} hóa đơn đang chờ nộp`}
          tone={r.unpaidInvoiceCount > 0 ? 'warning' : 'success'}
          icon={<AppIcon name="invoice" />}
        />
        <StatCard
          label="Hóa đơn quá hạn"
          value={formatMoney(r.overdueInvoiceAmount)}
          description={`${r.overdueInvoiceCount.toLocaleString('vi-VN')} hóa đơn quá hạn`}
          tone={r.overdueInvoiceCount > 0 ? 'danger' : 'neutral'}
          icon={<AppIcon name="calendar" />}
        />
        <StatCard
          label="Yêu cầu chờ duyệt"
          value={r.pendingRequestCount.toLocaleString('vi-VN')}
          description={`${r.openCampaignCount.toLocaleString('vi-VN')} đợt đóng góp đang mở`}
          tone="neutral"
          icon={<AppIcon name="requests" />}
        />
      </div>

      <section className="resident-quick-links" aria-label="Thao tác nhanh cư dân">
        <Link to="/my-household" className="overview-task">
          <span className="overview-task-icon"><AppIcon name="house" /></span>
          <span className="overview-task-copy"><strong>Hộ gia đình của tôi</strong><span>Xem thành viên &amp; thông tin căn hộ</span></span>
          <span className="overview-task-action">Mở <AppIcon name="next" /></span>
        </Link>
        <Link to="/my-invoices" className="overview-task">
          <span className="overview-task-icon"><AppIcon name="invoice" /></span>
          <span className="overview-task-copy"><strong>Hóa đơn &amp; thanh toán QR</strong><span>Theo dõi và thanh toán hóa đơn của hộ</span></span>
          <span className="overview-task-action">Mở <AppIcon name="next" /></span>
        </Link>
        <Link to="/receipts" className="overview-task">
          <span className="overview-task-icon"><AppIcon name="wallet" /></span>
          <span className="overview-task-copy"><strong>Phiếu thu của tôi</strong><span>Tra cứu và in chứng từ đã nộp</span></span>
          <span className="overview-task-action">Mở <AppIcon name="next" /></span>
        </Link>
        <Link to="/donation-campaigns" className="overview-task">
          <span className="overview-task-icon"><AppIcon name="contributions" /></span>
          <span className="overview-task-copy"><strong>Đóng góp tự nguyện</strong><span>Xem các đợt quyên góp đang mở</span></span>
          <span className="overview-task-action">Mở <AppIcon name="next" /></span>
        </Link>
      </section>

      <DataTableCard title="Phiếu thu gần đây của tôi" count={r.recentReceipts.length} countLabel="phiếu thu">
        {r.recentReceipts.length === 0 ? (
          <PageState kind="empty" title="Chưa có phiếu thu nào" description="Các khoản thanh toán hóa đơn hoặc đóng góp của bạn sẽ hiển thị tại đây." />
        ) : (
          <Table
            caption="Phiếu thu gần đây"
            rows={r.recentReceipts}
            rowKey={row => row.id}
            columns={[
              { key: 'code', title: 'Mã phiếu', render: row => row.receiptCode },
              {
                key: 'type',
                title: 'Loại',
                render: row => <Badge tone={row.receiptType === 'DONATION' ? 'success' : 'info'}>{row.receiptType === 'DONATION' ? 'Đóng góp' : 'Hóa đơn'}</Badge>,
              },
              { key: 'title', title: 'Nội dung', render: row => row.title },
              { key: 'method', title: 'Hình thức', render: row => row.paymentMethod === 'QR' ? 'Chuyển khoản QR' : 'Tiền mặt' },
              { key: 'paidAt', title: 'Thời gian nộp', render: row => formatDateTime(row.paidAt) },
              { key: 'amount', title: 'Số tiền', align: 'right', render: row => <strong>{formatMoney(row.amount)}</strong> },
              {
                key: 'actions',
                title: 'Chứng từ',
                render: row => (
                  <RowActions>
                    <IconButton
                      action="view"
                      label="Xem chứng từ"
                      tooltipLabel="Xem chi tiết phiếu thu"
                      onClick={() => setSelectedReceiptId(row.id)}
                    />
                  </RowActions>
                ),
              },
            ]}
          />
        )}
      </DataTableCard>

      {selectedReceiptId && (
        <ReceiptDetailModal receiptId={selectedReceiptId} onClose={() => setSelectedReceiptId(null)} />
      )}
    </div>
  )
}
