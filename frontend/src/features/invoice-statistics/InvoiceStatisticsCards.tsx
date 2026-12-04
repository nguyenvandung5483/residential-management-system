import { StatCard } from '../../components/ui/StatCard'
import { StatCardGroup } from '../../components/ui/ListPageLayout'
import { AppIcon } from '../../components/ui/AppIcon'
import { formatMoney } from '../../lib/format'
import type { InvoiceTotals } from './types'

export function InvoiceStatisticsCards({ totals, onBrowse }: { totals: InvoiceTotals; onBrowse: (filter: 'all' | 'paid' | 'unpaid' | 'overdue') => void }) {
  return <StatCardGroup label="Tổng quan công nợ hóa đơn" className="invoice-statistics-cards">
    <StatCard label="Phải thu" value={formatMoney(totals.totalAmount)} description={`${totals.invoiceCount.toLocaleString('vi-VN')} hóa đơn`} icon={<AppIcon name="invoice" />} onClick={() => onBrowse('all')} />
    <StatCard label="Đã thu" value={formatMoney(totals.paidAmount)} description={`${totals.paidCount.toLocaleString('vi-VN')} hóa đơn đã thanh toán`} tone="success" icon={<AppIcon name="check" />} onClick={() => onBrowse('paid')} />
    <StatCard label="Chưa thu" value={formatMoney(totals.unpaidAmount)} description={`${totals.unpaidCount.toLocaleString('vi-VN')} hóa đơn chưa thanh toán`} tone="warning" icon={<AppIcon name="wallet" />} onClick={() => onBrowse('unpaid')} />
    <StatCard label="Quá hạn" value={formatMoney(totals.overdueAmount)} description={`${totals.overdueCount.toLocaleString('vi-VN')} hóa đơn quá hạn · thuộc chưa thu`} tone="danger" icon={<AppIcon name="calendar" />} onClick={() => onBrowse('overdue')} />
  </StatCardGroup>
}
