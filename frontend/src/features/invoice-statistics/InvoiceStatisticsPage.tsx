import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { api } from '../../lib/api'
import { formatDate, formatMoney } from '../../lib/format'
import { ListPageLayout, DataTableCard } from '../../components/ui/ListPageLayout'
import { PageHeader } from '../../components/ui/PageHeader'
import { PageState } from '../../components/ui/PageState'
import { IconButton } from '../../components/ui/ActionButton'
import { Table } from '../../components/ui/Table'
import { InvoicePeriodFilter } from '../invoices/components/InvoicePeriodFilter'
import { InvoiceStatisticsCards } from './InvoiceStatisticsCards'
import { InvoiceCollectionChart } from './InvoiceCollectionChart'
import type { InvoiceStatistics } from './types'
import './invoice-statistics.css'

export function InvoiceStatisticsPage() {
  const [params, setParams] = useSearchParams(), navigate = useNavigate()
  const periodId = params.get('feePeriodId') || ''
  const [data, setData] = useState<InvoiceStatistics | null>(null), [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController(); setData(null); setLoading(true); setError('')
    const query = new URLSearchParams(); if (periodId) query.set('feePeriodId', periodId)
    api<InvoiceStatistics>('/invoice-statistics' + (query.size ? '?' + query : ''), { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thống kê hóa đơn.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [periodId, attempt])
  function browse(filter: 'all' | 'paid' | 'unpaid' | 'overdue') {
    const query = new URLSearchParams(); if (periodId) query.set('feePeriodId', periodId)
    if (filter === 'paid') query.set('status', 'PAID')
    if (filter === 'unpaid' || filter === 'overdue') query.set('status', 'UNPAID')
    if (filter === 'overdue') query.set('overdue', 'true')
    navigate('/invoices' + (query.size ? '?' + query : ''))
  }
  const amount = (value: string, count: number) => <><strong className="invoice-statistics-money">{formatMoney(value)}</strong><div className="ui-hint">{count.toLocaleString('vi-VN')} hóa đơn</div></>
  return <ListPageLayout className="invoice-statistics-page">
    <PageHeader title="Thống kê thu phí" description="Công nợ theo đợt hóa đơn, tổng hợp từ số tiền đã phát hành." />
    <section className="panel invoice-statistics-filter" aria-label="Lọc thống kê"><InvoicePeriodFilter value={periodId} onChange={value => setParams(value ? { feePeriodId: value } : {})} />
      <p className="ui-hint">Đã thu dựa trên hóa đơn PAID, không phải dòng tiền theo ngày thanh toán; không cộng giao dịch chờ hoặc đối soát chưa xác nhận.</p>
    </section>
    {loading ? <PageState kind="loading" title="Đang tải thống kê…" /> : error ? <PageState kind="error" title="Không tải được thống kê" description={error} onRetry={() => setAttempt(n => n + 1)} /> : data && <>
      <InvoiceStatisticsCards totals={data.totals} onBrowse={browse} />
      <InvoiceCollectionChart totals={data.totals} />
      <DataTableCard title="Chi tiết theo đợt thu" count={data.periods.length} countLabel="đợt thu">
        <p className="ui-hint">Quá hạn được xác định theo ngày {formatDate(data.asOfDate)} tại Việt Nam. Đợt chưa có hóa đơn có số liệu bằng 0.</p>
        <Table caption="Thống kê hóa đơn từng đợt" rows={data.periods} rowKey={p => p.feePeriodId} columns={[
          { key: 'period', title: 'Đợt thu', render: p => p.name },
          { key: 'total', title: 'Phải thu', align: 'right', render: p => amount(p.totals.totalAmount, p.totals.invoiceCount) },
          { key: 'paid', title: 'Đã thu', align: 'right', render: p => amount(p.totals.paidAmount, p.totals.paidCount) },
          { key: 'unpaid', title: 'Chưa thu', align: 'right', render: p => amount(p.totals.unpaidAmount, p.totals.unpaidCount) },
          { key: 'overdue', title: 'Quá hạn', align: 'right', render: p => amount(p.totals.overdueAmount, p.totals.overdueCount) },
          { key: 'rate', title: 'Tỷ lệ thu', align: 'right', render: p => `${p.totals.collectionRate.replace('.', ',')}%` },
          { key: 'actions', title: 'Tra cứu', render: p => <IconButton action="view" label="Xem chi tiết" tooltipLabel="Xem hóa đơn của đợt thu" to={`/invoices?feePeriodId=${p.feePeriodId}`} /> },
        ]} />
      </DataTableCard>
    </>}
  </ListPageLayout>
}
