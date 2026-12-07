import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { api } from '../../lib/api'
import { formatDate, formatMoney } from '../../lib/format'
import { AppIcon } from '../../components/ui/AppIcon'
import { ListPageLayout, DataTableCard, FilterBar, StatCardGroup } from '../../components/ui/ListPageLayout'
import { StatCard } from '../../components/ui/StatCard'
import { Input } from '../../components/ui/Input'
import { Button } from '../../components/ui/Button'
import { PageState } from '../../components/ui/PageState'
import { IconButton } from '../../components/ui/ActionButton'
import { Table } from '../../components/ui/Table'
import { InvoicePeriodFilter } from '../invoices/components/InvoicePeriodFilter'
import { InvoiceStatisticsCards } from './InvoiceStatisticsCards'
import { InvoiceCollectionChart } from './InvoiceCollectionChart'
import type { CashFlowReport, InvoiceStatistics } from './types'
import './invoice-statistics.css'

export function InvoiceStatisticsPage() {
  const [params, setParams] = useSearchParams(), navigate = useNavigate()
  const periodId = params.get('feePeriodId') || ''
  const [data, setData] = useState<InvoiceStatistics | null>(null), [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)

  const [fromDateInput, setFromDateInput] = useState('')
  const [toDateInput, setToDateInput] = useState('')
  const [appliedRange, setAppliedRange] = useState<{ fromDate: string; toDate: string }>({ fromDate: '', toDate: '' })
  const [cashFlowError, setCashFlowError] = useState('')
  const [cashFlowData, setCashFlowData] = useState<CashFlowReport | null>(null)
  const [cashFlowLoading, setCashFlowLoading] = useState(true)
  const [cashFlowAttempt, setCashFlowAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController(); setData(null); setLoading(true); setError('')
    const query = new URLSearchParams(); if (periodId) query.set('feePeriodId', periodId)
    api<InvoiceStatistics>('/invoice-statistics' + (query.size ? '?' + query : ''), { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được thống kê hóa đơn.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [periodId, attempt])

  useEffect(() => {
    const controller = new AbortController()
    setCashFlowLoading(true)
    setCashFlowError('')
    const query = new URLSearchParams()
    if (appliedRange.fromDate) query.set('fromDate', appliedRange.fromDate)
    if (appliedRange.toDate) query.set('toDate', appliedRange.toDate)
    api<CashFlowReport>('/invoice-statistics/cash-flow' + (query.size ? '?' + query : ''), { signal: controller.signal })
      .then(result => {
        if (!controller.signal.aborted) {
          setCashFlowData(result)
          if (!appliedRange.fromDate && !appliedRange.toDate) {
            setFromDateInput(result.fromDate)
            setToDateInput(result.toDate)
          }
        }
      })
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setCashFlowError(cause instanceof Error ? cause.message : 'Không tải được dòng tiền thực thu.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setCashFlowLoading(false)
      })
    return () => controller.abort()
  }, [appliedRange, cashFlowAttempt])

  function browse(filter: 'all' | 'paid' | 'unpaid' | 'overdue') {
    const query = new URLSearchParams(); if (periodId) query.set('feePeriodId', periodId)
    if (filter === 'paid') query.set('status', 'PAID')
    if (filter === 'unpaid' || filter === 'overdue') query.set('status', 'UNPAID')
    if (filter === 'overdue') query.set('overdue', 'true')
    navigate('/invoices' + (query.size ? '?' + query : ''))
  }

  function applyCashFlowFilter(event: React.FormEvent) {
    event.preventDefault()
    if (fromDateInput && toDateInput && fromDateInput > toDateInput) {
      setCashFlowError('Đến ngày phải lớn hơn hoặc bằng từ ngày.')
      return
    }
    setAppliedRange({ fromDate: fromDateInput, toDate: toDateInput })
  }

  function resetCashFlowFilter() {
    setFromDateInput('')
    setToDateInput('')
    setAppliedRange({ fromDate: '', toDate: '' })
  }

  const amount = (value: string, count: number) => <><strong className="invoice-statistics-money">{formatMoney(value)}</strong><div className="ui-hint">{count.toLocaleString('vi-VN')} hóa đơn</div></>

  return <ListPageLayout className="invoice-statistics-page">
    <header><h2 className="statistics-section-heading">Thống kê chi phí</h2><p className="ui-hint">Công nợ theo đợt hóa đơn, tổng hợp từ số tiền đã phát hành.</p></header>
    <section className="panel invoice-statistics-filter" aria-label="Lọc thống kê"><InvoicePeriodFilter value={periodId} onChange={value => setParams(value ? { feePeriodId: value } : {})} />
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

    <section className="cash-flow-section" aria-labelledby="cash-flow-heading">
      <header className="cash-flow-header">
        <div>
          <h3 id="cash-flow-heading" className="statistics-subsection-heading">Dòng tiền thực thu theo ngày nộp (paid_at)</h3>
          <p className="ui-hint">Tính từ phiếu thu hóa đơn đã ghi nhận thành công theo giờ Việt Nam; không bao gồm khoản chờ đối soát hoặc ngoại lệ.</p>
        </div>
      </header>
      <FilterBar onSubmit={applyCashFlowFilter} className="panel cash-flow-filter">
        <Input type="date" label="Từ ngày" value={fromDateInput} onChange={e => setFromDateInput(e.target.value)} />
        <Input type="date" label="Đến ngày" value={toDateInput} onChange={e => setToDateInput(e.target.value)} />
        <div className="cash-flow-filter-actions">
          <Button type="submit" variant="primary"><AppIcon name="search" /> Lọc dòng tiền</Button>
          <Button type="button" variant="secondary" onClick={resetCashFlowFilter}><AppIcon name="clearFilters" /> Tháng hiện tại</Button>
        </div>
      </FilterBar>
      {cashFlowLoading ? <PageState kind="loading" title="Đang tải dòng tiền…" /> : cashFlowError ? <PageState kind="error" title="Không tải được dòng tiền" description={cashFlowError} onRetry={() => setCashFlowAttempt(n => n + 1)} /> : cashFlowData && <>
        <StatCardGroup label="Tổng hợp dòng tiền thực thu" className="invoice-statistics-cards">
          <StatCard label="Tổng thực thu" value={formatMoney(cashFlowData.totalCollected)} description={`${cashFlowData.receiptCount.toLocaleString('vi-VN')} phiếu thu (${formatDate(cashFlowData.fromDate)} – ${formatDate(cashFlowData.toDate)})`} tone="success" icon={<AppIcon name="wallet" />} onClick={() => navigate('/receipts?receiptType=INVOICE')} />
          <StatCard label="Thu tiền mặt" value={formatMoney(cashFlowData.cashAmount)} description={`${cashFlowData.cashCount.toLocaleString('vi-VN')} phiếu thu tiền mặt`} tone="primary" icon={<AppIcon name="cash" />} onClick={() => navigate('/receipts?receiptType=INVOICE&paymentMethod=CASH')} />
          <StatCard label="Chuyển khoản / QR" value={formatMoney(cashFlowData.qrAmount)} description={`${cashFlowData.qrCount.toLocaleString('vi-VN')} phiếu thu QR`} tone="primary" icon={<AppIcon name="qr" />} onClick={() => navigate('/receipts?receiptType=INVOICE&paymentMethod=QR')} />
          <StatCard label="Ngoại lệ đối soát" value={cashFlowData.openExceptionCount.toLocaleString('vi-VN')} description="Không tính vào doanh thu đã thu" tone={cashFlowData.openExceptionCount > 0 ? 'warning' : 'neutral'} icon={<AppIcon name="reconciliation" />} onClick={() => navigate('/payment-reconciliation')} />
        </StatCardGroup>
        <DataTableCard title="Chi tiết dòng tiền theo ngày" count={cashFlowData.dailyBreakdown.length} countLabel="ngày có thu">
          {cashFlowData.dailyBreakdown.length === 0 ? (
            <PageState kind="empty" title="Chưa có phiếu thu trong khoảng thời gian này" description="Các hóa đơn đã thanh toán sẽ được ghi nhận theo ngày nộp thực tế." />
          ) : (
            <Table caption="Dòng tiền thực thu theo ngày" rows={cashFlowData.dailyBreakdown} rowKey={r => r.date} columns={[
              { key: 'date', title: 'Ngày nộp', render: r => formatDate(r.date) },
              { key: 'cash', title: 'Tiền mặt', align: 'right', render: r => <span className="invoice-statistics-money">{formatMoney(r.cashAmount)}</span> },
              { key: 'qr', title: 'QR / Chuyển khoản', align: 'right', render: r => <span className="invoice-statistics-money">{formatMoney(r.qrAmount)}</span> },
              { key: 'total', title: 'Tổng thực thu', align: 'right', render: r => <strong className="invoice-statistics-money">{formatMoney(r.totalAmount)}</strong> },
              { key: 'count', title: 'Số phiếu', align: 'right', render: r => r.receiptCount.toLocaleString('vi-VN') },
              { key: 'actions', title: 'Phiếu thu', render: r => <IconButton action="view" label="Xem phiếu thu ngày này" tooltipLabel="Tra cứu phiếu thu ngày này" to={`/receipts?receiptType=INVOICE&fromDate=${r.date}&toDate=${r.date}`} /> },
            ]} />
          )}
        </DataTableCard>
      </>}
    </section>
  </ListPageLayout>
}
