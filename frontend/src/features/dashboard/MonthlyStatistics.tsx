import { useEffect, useState } from 'react'
import { AppIcon } from '../../components/ui/AppIcon'
import { PageState } from '../../components/ui/PageState'
import { StatCard } from '../../components/ui/StatCard'
import { api } from '../../lib/api'
import { formatMoney } from '../../lib/format'
import { InvoiceCollectionChart } from '../invoice-statistics/InvoiceCollectionChart'
import type { InvoiceStatistics } from '../invoice-statistics/types'
import { monthlyTotals } from './monthlyTotals'
import '../invoice-statistics/invoice-statistics.css'

export function MonthlyStatistics() {
  const [data, setData] = useState<InvoiceStatistics | null>(null)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    setData(null); setError('')
    api<InvoiceStatistics>('/invoice-statistics', { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thống kê tháng.') })
    return () => controller.abort()
  }, [attempt])
  const month = data?.asOfDate.slice(0, 7).split('-').reverse().join('/')
  const totals = data ? monthlyTotals(data) : null
  return <section aria-labelledby="dashboard-monthly-title">
    <div className="dashboard-section-heading"><h2 id="dashboard-monthly-title">Thống kê thu phí {month ? `tháng ${month}` : 'tháng hiện tại'}</h2></div>
    {error ? <PageState kind="error" title="Chưa tải được thống kê tháng" description={error} onRetry={() => setAttempt(n => n + 1)} />
      : !totals ? <PageState kind="loading" title="Đang tải thống kê tháng…" /> : <>
        <p className="ui-hint dashboard-monthly-description">Tổng hợp hóa đơn của các đợt thu thuộc tháng {month}.</p>
        <div className="dashboard-monthly-cards">
          <StatCard label="Phải thu" value={formatMoney(totals.totalAmount)} description={`${totals.invoiceCount} hóa đơn`} icon={<AppIcon name="invoice" />} />
          <StatCard label="Đã thu" value={formatMoney(totals.paidAmount)} description={`${totals.paidCount} hóa đơn đã thanh toán`} tone="success" icon={<AppIcon name="approve" />} />
          <StatCard label="Chưa thu" value={formatMoney(totals.unpaidAmount)} description={`${totals.unpaidCount} hóa đơn chưa thanh toán`} tone="warning" icon={<AppIcon name="wallet" />} />
          <StatCard label="Quá hạn" value={formatMoney(totals.overdueAmount)} description={`${totals.overdueCount} hóa đơn quá hạn`} tone="danger" icon={<AppIcon name="history" />} />
        </div>
        {totals.invoiceCount === 0 ? <PageState kind="empty" title="Tháng này chưa có hóa đơn" description="Số liệu sẽ được cập nhật khi các đợt thu trong tháng phát hành hóa đơn." /> : <InvoiceCollectionChart totals={totals} />}
      </>}
  </section>
}
