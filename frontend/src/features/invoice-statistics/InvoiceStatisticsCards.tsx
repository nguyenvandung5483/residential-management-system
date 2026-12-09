import { StatCard } from '../../components/ui/StatCard'
import { Link } from 'react-router'
import { StatCardGroup } from '../../components/ui/ListPageLayout'
import { AppIcon } from '../../components/ui/AppIcon'
import { formatMoney } from '../../lib/format'
import type { InvoiceTotals } from './types'

export function InvoiceStatisticsCards({ totals, onBrowse, receiptCount, receiptsUrl }: { totals: InvoiceTotals; onBrowse: (filter: 'all' | 'paid' | 'unpaid' | 'overdue') => void; receiptCount: number | null; receiptsUrl: string }) {
  return <StatCardGroup label="Tổng quan công nợ hóa đơn" className="invoice-statistics-cards fee-overview-cards statistics-summary">
    <StatCard label="Tổng phải thu" value={formatMoney(totals.totalAmount)} description={`${totals.invoiceCount.toLocaleString('vi-VN')} hóa đơn`} icon={<AppIcon name="cash" />} onClick={() => onBrowse('all')} />
    <StatCard label="Đã thanh toán" value={formatMoney(totals.paidAmount)} description={`${totals.paidCount.toLocaleString('vi-VN')} hóa đơn`} tone="success" icon={<AppIcon name="approve" />} onClick={() => onBrowse('paid')} />
    <StatCard label="Chưa thanh toán" value={formatMoney(totals.unpaidAmount)} description={`${totals.unpaidCount.toLocaleString('vi-VN')} hóa đơn`} tone="warning" icon={<AppIcon name="clock" />} onClick={() => onBrowse('unpaid')} />
    <StatCard label="Quá hạn" value={formatMoney(totals.overdueAmount)} description={`${totals.overdueCount.toLocaleString('vi-VN')} hóa đơn`} tone="danger" icon={<AppIcon name="alert" />} onClick={() => onBrowse('overdue')} />
    <article className="ui-stat-card ui-stat-card--purple fee-receipts-card">
      <span className="ui-stat-card-icon" aria-hidden="true"><AppIcon name="paymentReceipt" /></span>
      <div><h3>Phiếu thu trong tháng</h3><p className="ui-stat-card-value">{receiptCount === null ? '—' : `${receiptCount.toLocaleString('vi-VN')} phiếu`}</p>
        <Link to={receiptsUrl}>Xem danh sách →</Link>
      </div>
    </article>
  </StatCardGroup>
}
