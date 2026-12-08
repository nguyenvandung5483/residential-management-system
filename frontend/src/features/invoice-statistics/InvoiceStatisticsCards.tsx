import { StatCard } from '../../components/ui/StatCard'
import { StatCardGroup } from '../../components/ui/ListPageLayout'
import { AppIcon } from '../../components/ui/AppIcon'
import { formatMoney } from '../../lib/format'
import type { InvoiceTotals } from './types'

export function InvoiceStatisticsCards({ totals, onBrowse }: { totals: InvoiceTotals; onBrowse: (filter: 'all' | 'paid' | 'unpaid' | 'overdue') => void }) {
  return <StatCardGroup label="Tổng quan công nợ hóa đơn" className="invoice-statistics-cards">
    <StatCard label="Tổng phải thu" value={formatMoney(totals.totalAmount)} description={`${totals.invoiceCount.toLocaleString('vi-VN')} hóa đơn`} icon={<AppIcon name="invoice" />} onClick={() => onBrowse('all')} />
    <StatCard label="Đã thanh toán" value={formatMoney(totals.paidAmount)} description={`${totals.paidCount.toLocaleString('vi-VN')} hóa đơn`} tone="success" icon={<AppIcon name="check" />} onClick={() => onBrowse('paid')} />
    <StatCard label="Chưa thanh toán" value={formatMoney(totals.unpaidAmount)} description={`${totals.unpaidCount.toLocaleString('vi-VN')} hóa đơn`} tone="warning" icon={<AppIcon name="wallet" />} onClick={() => onBrowse('unpaid')} />
    <StatCard label="Quá hạn" value={formatMoney(totals.overdueAmount)} description={`${totals.overdueCount.toLocaleString('vi-VN')} hóa đơn`} tone="danger" icon={<AppIcon name="calendar" />} onClick={() => onBrowse('overdue')} />
  </StatCardGroup>
}
