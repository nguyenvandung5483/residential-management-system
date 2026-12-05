import { useEffect, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatDate, formatMoney } from '../../../lib/format'
import { ListPageLayout, DataTableCard, FilterBar, SearchInput } from '../../../components/ui/ListPageLayout'
import { PageHeader } from '../../../components/ui/PageHeader'
import { ActionButton, IconButton } from '../../../components/ui/ActionButton'
import { Button } from '../../../components/ui/Button'
import { Table } from '../../../components/ui/Table'
import { SelectControl } from '../../../components/ui/SelectControl'
import { Pagination } from '../../../components/ui/Pagination'
import { InvoiceStatus } from '../components/InvoiceStatus'
import { InvoicePeriodFilter } from '../components/InvoicePeriodFilter'
import type { InvoicePage } from '../types'
import '../invoices.css'

export function InvoicesPage() {
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || '', period = params.get('feePeriodId') || '', status = params.get('status') || '', overdue = params.get('overdue') || ''
  const page = Math.max(0, Math.trunc(Number(params.get('page')) || 0)), size = [10, 20, 50].includes(Number(params.get('size'))) ? Number(params.get('size')) : 20
  const [search, setSearch] = useState(q), [data, setData] = useState<InvoicePage | null>(null), [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  useEffect(() => { setSearch(q) }, [q])
  function query(values: Record<string, string>) {
    setParams(current => { const next = new URLSearchParams(current); for (const [key, value] of Object.entries(values)) { if (value) next.set(key, value); else next.delete(key) }; return next })
  }
  useEffect(() => {
    const controller = new AbortController(); setLoading(true); setError('')
    const request = new URLSearchParams({ q, page: String(page), size: String(size), sort: 'issuedAt,desc' })
    if (period) request.set('feePeriodId', period)
    if (status) request.set('status', status)
    if (overdue) request.set('overdue', overdue)
    api<InvoicePage>('/invoices?' + request, { signal: controller.signal }).then(result => {
      if (controller.signal.aborted) return
      if (page > 0 && page >= result.totalPages) { setParams(current => { const next = new URLSearchParams(current); next.set('page', String(Math.max(0, result.totalPages - 1))); return next }, { replace: true }); return }
      setData(result)
    }).catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hóa đơn.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, period, status, overdue, page, size, attempt, setParams])
  function filter(event: FormEvent) { event.preventDefault(); query({ q: search.trim(), page: '0' }) }
  return <ListPageLayout className="invoices-page">
    <PageHeader title="Hóa đơn" description="Tra cứu hóa đơn và nghĩa vụ thanh toán của các căn hộ." />
    <DataTableCard title="Danh sách hóa đơn" count={!loading && !error && data ? data.totalElements : undefined} countLabel="hóa đơn" toolbar={
      <FilterBar onSubmit={filter}><div className="ui-filter-fields invoice-filter-fields">
        <SearchInput id="invoice-search" label="Tìm kiếm" placeholder="Mã hóa đơn, căn hộ hoặc chủ hộ" maxLength={150} value={search} onChange={event => setSearch(event.target.value)} />
        <InvoicePeriodFilter value={period} onChange={value => query({ feePeriodId: value, page: '0' })} />
        <div className="ui-field"><label htmlFor="invoice-status">Thanh toán</label><SelectControl id="invoice-status" value={status} onChange={event => query({ status: event.target.value, page: '0' })}><option value="">Tất cả trạng thái</option><option value="UNPAID">Chưa thanh toán</option><option value="PAID">Đã thanh toán</option></SelectControl></div>
        <div className="ui-field"><label htmlFor="invoice-overdue">Hạn thanh toán</label><SelectControl id="invoice-overdue" value={overdue} onChange={event => query({ overdue: event.target.value, page: '0' })}><option value="">Tất cả</option><option value="true">Quá hạn</option><option value="false">Không quá hạn</option></SelectControl></div>
      </div><div className="ui-filter-actions"><Button type="submit">Tìm kiếm</Button><ActionButton action="clearFilters" onClick={() => { setParams({}); setSearch('') }}>Xóa bộ lọc</ActionButton></div></FilterBar>}>
      <Table caption="Danh sách hóa đơn" rows={data?.items || []} rowKey={i => i.id} loading={loading} error={error} onRetry={() => setAttempt(n => n + 1)} columns={[
        { key: 'number', title: 'Mã hóa đơn', render: i => <strong className="invoice-number">{i.invoiceNo}</strong> },
        { key: 'apartment', title: 'Căn hộ', render: i => i.apartmentCodeSnapshot },
        { key: 'payer', title: 'Chủ hộ chịu trách nhiệm', render: i => i.payerNameSnapshot },
        { key: 'period', title: 'Đợt thu', render: i => i.feePeriodName },
        { key: 'total', title: 'Tổng tiền', align: 'right', render: i => <span className="invoice-money">{formatMoney(i.totalAmount)}</span> },
        { key: 'due', title: 'Hạn thanh toán', render: i => formatDate(i.dueDate) },
        { key: 'status', title: 'Trạng thái', render: i => <InvoiceStatus invoice={i} /> },
        { key: 'actions', title: 'Thao tác', render: i => <IconButton action="view" label="Xem chi tiết" to={`/invoices/${i.id}${params.size ? `?${params}` : ''}`} /> },
      ]} />
      {!loading && !error && !!data?.totalElements && <Pagination page={page + 1} pageSize={size} total={data.totalElements} onPageChange={next => query({ page: String(next - 1) })} sizeControl={<div className="ui-field"><label htmlFor="invoice-size">Mỗi trang</label><SelectControl id="invoice-size" value={size} onChange={event => query({ size: event.target.value, page: '0' })}>{[10, 20, 50].map(n => <option key={n} value={n}>{n} hóa đơn</option>)}</SelectControl></div>} />}
    </DataTableCard>
  </ListPageLayout>
}
