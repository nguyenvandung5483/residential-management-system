import { useEffect, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router'
import { api } from '../../../lib/api'
import { formatDate, formatMoney } from '../../../lib/format'
import { ListPageLayout, DataTableCard, FilterBar, SearchInput } from '../../../components/ui/ListPageLayout'
import { PageHeader } from '../../../components/ui/PageHeader'
import { ActionButton, IconButton } from '../../../components/ui/ActionButton'
import { Button } from '../../../components/ui/Button'
import { PageState } from '../../../components/ui/PageState'
import { Pagination } from '../../../components/ui/Pagination'
import { SelectControl } from '../../../components/ui/SelectControl'
import { InvoiceStatus } from '../components/InvoiceStatus'
import { ResidentInvoicePeriodFilter } from '../components/ResidentInvoicePeriodFilter'
import type { InvoicePage } from '../types'
import { useAuth } from '../../auth/hooks/AuthProvider'
import '../invoices.css'
import '../resident-invoices.css'

export function MyInvoicesPage() {
  const { user } = useAuth()
  return <MyInvoiceList key={user?.id} />
}

function MyInvoiceList() {
  const [params, setParams] = useSearchParams()
  const q = params.get('q') || '', period = params.get('feePeriodId') || ''
  // Unpaid is the explicit initial filter; ALL removes the status predicate on the server.
  const status = params.get('status') || 'UNPAID'
  const page = Math.max(0, Math.trunc(Number(params.get('page')) || 0)), size = [10, 20, 50].includes(Number(params.get('size'))) ? Number(params.get('size')) : 10
  const [search, setSearch] = useState(q), [data, setData] = useState<InvoicePage | null>(null), [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  useEffect(() => { setSearch(q) }, [q])
  function query(values: Record<string, string>) {
    setParams(current => { const next = new URLSearchParams(current); for (const [key, value] of Object.entries(values)) { if (value) next.set(key, value); else next.delete(key) }; return next })
  }
  useEffect(() => {
    const controller = new AbortController(); setLoading(true); setError(''); setData(null)
    const request = new URLSearchParams({ q, page: String(page), size: String(size), sort: 'issuedAt,desc' })
    if (period) request.set('feePeriodId', period)
    if (status !== 'ALL') request.set('status', status)
    // No user/household/apartment identity comes from the URL: backend scope is authoritative.
    api<InvoicePage>('/invoices?' + request, { signal: controller.signal }).then(result => {
      if (controller.signal.aborted) return
      if (page > 0 && page >= result.totalPages) { setParams(current => { const next = new URLSearchParams(current); next.set('page', String(Math.max(0, result.totalPages - 1))); return next }, { replace: true }); return }
      setData(result)
    }).catch((cause: unknown) => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hóa đơn của bạn.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [q, period, status, page, size, attempt, setParams])
  function filter(event: FormEvent) { event.preventDefault(); query({ q: search.trim(), page: '0' }) }
  return <ListPageLayout className="my-invoices-page">
    <PageHeader title="Hóa đơn của tôi" description="Theo dõi các hóa đơn gắn với tài khoản của bạn." />
    <DataTableCard title="Danh sách hóa đơn" count={!loading && !error && data ? data.totalElements : undefined} countLabel="hóa đơn" toolbar={
      <FilterBar onSubmit={filter}><div className="ui-filter-fields my-invoice-filter-fields">
        <SearchInput id="my-invoice-search" label="Tìm kiếm" placeholder="Mã hóa đơn, căn hộ hoặc chủ hộ" maxLength={150} value={search} onChange={event => setSearch(event.target.value)} />
        <ResidentInvoicePeriodFilter value={period} onChange={value => query({ feePeriodId: value, page: '0' })} />
        <div className="ui-field"><label htmlFor="my-invoice-status">Thanh toán</label><SelectControl id="my-invoice-status" value={status} onChange={event => query({ status: event.target.value, page: '0' })}>
          <option value="UNPAID">Chưa thanh toán</option><option value="ALL">Tất cả</option><option value="PAID">Đã thanh toán</option>
        </SelectControl></div>
      </div><div className="ui-filter-actions"><Button type="submit">Tìm kiếm</Button><ActionButton action="clearFilters" onClick={() => { setParams({}); setSearch('') }}>Xóa bộ lọc</ActionButton></div></FilterBar>}>
      {loading ? <PageState kind="loading" title="Đang tải hóa đơn…" /> : error ? <PageState kind="error" title="Không tải được hóa đơn" description={error} onRetry={() => setAttempt(n => n + 1)} /> : !data?.items.length ? <PageState kind="empty" title="Không có hóa đơn phù hợp" description={status === 'UNPAID' ? 'Hiện không có hóa đơn chưa thanh toán theo bộ lọc này. Chọn Tất cả để xem thêm các hóa đơn đã thanh toán.' : 'Thử thay đổi từ khóa hoặc bộ lọc.'} /> :
        <div className="my-invoice-grid">{data.items.map(invoice => <article className="my-invoice-card" key={invoice.id}>
          <div className="my-invoice-card-heading"><h3 className="invoice-number">{invoice.invoiceNo}</h3><InvoiceStatus invoice={invoice} /></div>
          <dl><div><dt>Đợt thu</dt><dd>{invoice.feePeriodName}</dd></div><div><dt>Hạn thanh toán</dt><dd>{formatDate(invoice.dueDate)}</dd></div><div><dt>Tổng tiền</dt><dd className="my-invoice-amount">{formatMoney(invoice.totalAmount)}</dd></div></dl>
          <div className="my-invoice-card-actions"><IconButton action="view" label="Xem chi tiết" to={`/my-invoices/${invoice.id}${params.size ? `?${params}` : ''}`} /></div>
        </article>)}</div>}
      {!loading && !error && !!data?.totalElements && <Pagination page={page + 1} pageSize={size} total={data.totalElements} onPageChange={next => query({ page: String(next - 1) })} sizeControl={<div className="ui-field"><label htmlFor="my-invoice-size">Mỗi trang</label><SelectControl id="my-invoice-size" value={size} onChange={event => query({ size: event.target.value, page: '0' })}>{[10, 20, 50].map(n => <option key={n} value={n}>{n} hóa đơn</option>)}</SelectControl></div>} />}
    </DataTableCard>
  </ListPageLayout>
}
