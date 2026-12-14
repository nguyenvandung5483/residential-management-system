import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import { api } from '../../../lib/api'
import { formatDate, formatMoney } from '../../../lib/format'
import { Badge } from '../../../components/ui/Badge'
import { Table } from '../../../components/ui/Table'
import { Button } from '../../../components/ui/Button'
import type { InvoicePage } from '../../invoices/types'

export function HouseholdInvoices({ householdId }: { householdId: string }) {
  const [data, setData] = useState<InvoicePage | null>(null)
  const [page, setPage] = useState(0)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)
  useEffect(() => {
    const controller = new AbortController()
    setLoading(true); setError(''); setData(null)
    const query = new URLSearchParams({ householdId, page: String(page), size: '20' })
    api<InvoicePage>(`/invoices?${query}`, { signal: controller.signal })
      .then(result => { if (!controller.signal.aborted) setData(result) })
      .catch(cause => { if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được hóa đơn của hộ.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [householdId, page, attempt])
  return <section className="panel" aria-labelledby="household-invoices-title">
    <div className="panel-heading"><h2 id="household-invoices-title">Hóa đơn của hộ{data ? ` (${data.totalElements})` : ''}</h2></div>
    <Table caption="Hóa đơn của hộ gia đình" rows={data?.items || []} rowKey={invoice => invoice.id} loading={loading} error={error} onRetry={() => setAttempt(value => value + 1)} columns={[
      { key: 'number', title: 'Mã hóa đơn', render: invoice => <Link className="apartment-link" to={`/invoices/${invoice.id}?${new URLSearchParams({ returnTo: `/households/${householdId}?tab=invoices` })}`}>{invoice.invoiceNo}</Link> },
      { key: 'period', title: 'Đợt thu', render: invoice => invoice.feePeriodName },
      { key: 'amount', title: 'Tổng tiền', render: invoice => formatMoney(invoice.totalAmount) },
      { key: 'due', title: 'Hạn thanh toán', render: invoice => formatDate(invoice.dueDate) },
      { key: 'status', title: 'Trạng thái', render: invoice => <Badge tone={invoice.status === 'PAID' ? 'success' : invoice.overdue ? 'danger' : 'warning'}>{invoice.status === 'PAID' ? 'Đã thanh toán' : invoice.overdue ? 'Quá hạn' : 'Chưa thanh toán'}</Badge> },
    ]} />
    {data && data.totalPages > 1 && <div className="ui-modal-actions">
      <Button variant="secondary" disabled={loading || page === 0} onClick={() => setPage(value => value - 1)}>Trang trước</Button>
      <span>Trang {page + 1}/{data.totalPages}</span>
      <Button variant="secondary" disabled={loading || page + 1 >= data.totalPages} onClick={() => setPage(value => value + 1)}>Trang sau</Button>
    </div>}
  </section>
}
