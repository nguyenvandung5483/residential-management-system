import { ActionButton } from '../../components/ui/ActionButton'
import { unitLabel } from '../fees/types'
import { householdReturnTo } from '../households/householdNavigation'
import { useAuth } from '../auth/hooks/AuthProvider'
import { useEffect, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { billingApi, type InvoiceDto, type InvoiceStatus, type NotificationLogDto, type PageResponse } from './billingApi'
import { QrPaymentModal } from './QrPaymentModal'
import { UtilityTierBreakdownModal } from '../utility/UtilityTierBreakdownModal'
import type { UtilityTierBreakdown, UtilityType } from '../utility/types'
import { InvoicePeriodFilter } from '../invoices/components/InvoicePeriodFilter'
import { ListPageLayout, DataTableCard, FilterBar, SearchInput } from '../../components/ui/ListPageLayout'
import { PageHeader } from '../../components/ui/PageHeader'
import { PageState } from '../../components/ui/PageState'
import { Button } from '../../components/ui/Button'
import { SelectControl } from '../../components/ui/SelectControl'
import { Table } from '../../components/ui/Table'
import { Pagination } from '../../components/ui/Pagination'
import { ConfirmDialog } from '../../components/ui/Modal'
import { formatDate, formatDateTime, formatMoney } from '../../lib/format'
import { exportToExcel, fetchAllPages } from '../../lib/excelExport'
import { ExportExcelButton } from '../../components/ui/ExportExcelButton'
import '../invoices/invoices.css'

export function UnifiedInvoicesPage() {
  const { user: exportUser } = useAuth()
  const [params, setParams] = useSearchParams()
  const period = params.get('feePeriodId') || '', status = params.get('status') || '', q = params.get('q') || ''
  const page = Math.max(0, Math.trunc(Number(params.get('page')) || 0))
  const [search, setSearch] = useState(q)
  const [data, setData] = useState<PageResponse<InvoiceDto> | null>(null)
  const [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  const [qr, setQr] = useState<InvoiceDto | null>(null)
  useEffect(() => { setSearch(q) }, [q])
  function filter(values: Record<string, string>) {
    setParams(current => { const next = new URLSearchParams(current); next.delete('page'); for (const [key, value] of Object.entries(values)) { if (value) next.set(key, value); else next.delete(key) }; return next })
  }
  useEffect(() => {
    let active = true
    setLoading(true); setError('')
    billingApi.listInvoices({ periodId: period ? Number(period) : undefined, status: status as InvoiceStatus | '', q, page, size: 20 })
      .then(result => { if (active) setData(result) })
      .catch(cause => { if (active) setError(cause instanceof Error ? cause.message : 'Không tải được hóa đơn.') })
      .finally(() => { if (active) setLoading(false) })
    return () => { active = false }
  }, [period, status, q, page, attempt])
  async function exportExcel() {
    const rows = await fetchAllPages<InvoiceDto>(p =>
      billingApi.listInvoices({ periodId: period ? Number(period) : undefined, status: status as InvoiceStatus | '', q, page: p, size: 100 }),
    )
    exportToExcel({
      exportedBy: exportUser?.fullName || exportUser?.username || '',
      summary: [{ label: 'Tổng hóa đơn', value: rows.length }, { label: 'Tổng phải thu', value: rows.reduce((sum, row) => sum + Number(row.totalAmount), 0), type: 'money' }, { label: 'Tổng đã thanh toán', value: rows.reduce((sum, row) => sum + Number(row.paidAmount), 0), type: 'money' }, { label: 'Tổng còn phải thu', value: rows.reduce((sum, row) => sum + Math.max(0, Number(row.totalAmount) - Number(row.paidAmount)), 0), type: 'money' }],
      reportTitle: 'Danh sách hóa đơn',
      filters: { 'Từ khóa': q, 'Đợt thu': period ? rows[0]?.feePeriodName || 'Đã chọn đợt thu' : 'Tất cả', 'Trạng thái': status ? statusLabel(status as InvoiceStatus) : 'Tất cả', 'Sắp xếp': 'Thứ tự mặc định của danh sách hóa đơn' },
      fileName: 'danh-sach-hoa-don',
      sheetName: 'HoaDon',
      columns: [
        { header: 'STT', value: (_r, idx) => idx + 1, width: 8 },
        { header: 'Mã hóa đơn / CK', value: r => r.paymentCode, width: 22 },
        { header: 'Căn hộ', value: r => r.apartmentCode, width: 12 },
        { header: 'Chủ hộ', value: r => r.recipientName, width: 24 },
        { header: 'Đợt thu', value: r => r.feePeriodName, width: 22 },
        { header: 'Tổng tiền (VND)', value: r => r.totalAmount, width: 16 },
        { header: 'Đã thanh toán (VND)', value: r => r.paidAmount, width: 18 },
        { header: 'Hạn thanh toán', value: r => r.dueDate, width: 16 },
        { header: 'Trạng thái', value: r => statusLabel(r.status), width: 18 },
      ],
      rows,
    })
  }
  return <ListPageLayout>
    <PageHeader title="Hóa đơn" description="Tra cứu hóa đơn theo đợt thu, xem chi tiết và theo dõi thanh toán chuyển khoản." actions={<><ActionButton action="refresh" variant="secondary" onClick={() => setAttempt(n => n + 1)}>Làm mới</ActionButton></>} />
    <p className="ui-hint">Hóa đơn được phát hành khi bắt đầu đợt thu phí. Mở chi tiết để xem khoản phí, thanh toán QR hoặc gửi email nhắc thanh toán.</p>
    <DataTableCard
      title="Danh sách hóa đơn" count={!loading && !error ? data?.totalElements : undefined} countLabel="hóa đơn" toolbar={
      <FilterBar onSubmit={event => { event.preventDefault(); filter({ q: search.trim() }) }}>
        <SearchInput id="billing-search" label="Tìm kiếm" placeholder="Mã hóa đơn, căn hộ hoặc chủ hộ" value={search} maxLength={150} onChange={event => setSearch(event.target.value)} />
        <InvoicePeriodFilter value={period} onChange={value => filter({ feePeriodId: value })} />
        <div className="ui-field"><label htmlFor="billing-status">Thanh toán</label><SelectControl id="billing-status" value={status} onChange={event => filter({ status: event.target.value })}>
          <option value="">Tất cả trạng thái</option><option value="UNPAID">Chưa thanh toán</option><option value="PAID">Đã thanh toán</option><option value="OVERDUE">Quá hạn</option>
        </SelectControl></div>
        <div className="ui-filter-actions"><ActionButton action="search" type="submit">Tìm kiếm</ActionButton><ActionButton action="clearFilters" variant="secondary" onClick={() => setParams({})}>Xóa bộ lọc</ActionButton><ExportExcelButton onExport={exportExcel} /></div>
      </FilterBar>}>
      <Table caption="Danh sách hóa đơn" rows={data?.items || []} rowKey={invoice => invoice.id} loading={loading} error={error} onRetry={() => setAttempt(n => n + 1)} columns={[
        { key: 'code', title: 'Mã hóa đơn / chuyển khoản', render: invoice => <Link to={`/invoices/${invoice.id}?${params}`}>{invoice.paymentCode}</Link> },
        { key: 'apartment', title: 'Căn hộ', render: invoice => invoice.apartmentCode },
        { key: 'payer', title: 'Chủ hộ', render: invoice => invoice.recipientName },
        { key: 'period', title: 'Đợt thu', render: invoice => invoice.feePeriodName },
        { key: 'amount', title: 'Tổng tiền', align: 'right', render: invoice => formatMoney(invoice.totalAmount) },
        { key: 'due', title: 'Hạn thanh toán', render: invoice => formatDate(invoice.dueDate) },
        { key: 'status', title: 'Trạng thái', render: invoice => statusLabel(invoice.status) },
        { key: 'actions', title: 'Thao tác', render: invoice => <div className="ui-filter-actions"><Link className="ui-button ui-button--secondary" to={`/invoices/${invoice.id}?${params}`}>Chi tiết</Link>{invoice.status !== 'PAID' && <ActionButton action="qr" onClick={() => setQr(invoice)}>Mã QR</ActionButton>}</div> },
      ]} />
      {!loading && !error && !!data?.totalElements && <Pagination page={page + 1} pageSize={20} total={data.totalElements} onPageChange={next => setParams(current => { const value = new URLSearchParams(current); value.set('page', String(next - 1)); return value })} />}
    </DataTableCard>
    {qr && <QrPaymentModal invoice={qr} onClose={() => setQr(null)} onPaid={() => setAttempt(n => n + 1)} />}
  </ListPageLayout>
}

export function UnifiedInvoiceDetailPage() {
  const { id } = useParams(), [params] = useSearchParams()
  const [invoice, setInvoice] = useState<InvoiceDto | null>(null), [logs, setLogs] = useState<NotificationLogDto[]>([])
  const [error, setError] = useState(''), [loading, setLoading] = useState(true), [attempt, setAttempt] = useState(0)
  const [qr, setQr] = useState(false), [cash, setCash] = useState(false), [busy, setBusy] = useState(false), [message, setMessage] = useState('')
  const [tierModal, setTierModal] = useState<{ utilityType: UtilityType; title: string; breakdown: UtilityTierBreakdown } | null>(null)
  useEffect(() => {
    let active = true
    setLoading(true); setError(''); setInvoice(null); setLogs([])
    if (!id || !/^[1-9]\d{0,14}$/.test(id)) { setLoading(false); setError('Mã hóa đơn không hợp lệ.'); return }
    billingApi.getInvoice(Number(id)).then(result => { if (active) setInvoice(result) })
      .catch(cause => { if (active) setError(cause instanceof Error ? cause.message : 'Không tải được hóa đơn.') })
      .finally(() => { if (active) setLoading(false) })
    billingApi.listNotifications().then(result => { if (active) setLogs(result.filter(log => log.invoiceId === Number(id))) }).catch(() => {})
    return () => { active = false }
  }, [id, attempt])
  async function remind() {
    if (!invoice) return
    setBusy(true); setMessage('')
    try { await billingApi.sendReminder(invoice.id); setMessage('Đã yêu cầu gửi email nhắc thanh toán. Xem kết quả trong lịch sử email.'); setAttempt(n => n + 1) }
    catch (cause) { setMessage(cause instanceof Error ? cause.message : 'Không gửi được yêu cầu nhắc thanh toán.') }
    finally { setBusy(false) }
  }
  return <ListPageLayout>
    <PageHeader title="Chi tiết hóa đơn" actions={<Link className="ui-button ui-button--secondary" to={householdReturnTo(params.get('returnTo')) || `/invoices?${params}`}>Quay lại</Link>} />
    {message && <p className="panel" role="status">{message}</p>}
    {loading ? <PageState kind="loading" title="Đang tải hóa đơn…" /> : error ? <PageState kind="error" title="Không tải được hóa đơn" description={error} onRetry={() => setAttempt(n => n + 1)} /> : invoice && <>
      <section className="panel"><h2>{invoice.paymentCode}</h2><p>{statusLabel(invoice.status)}</p><dl className="invoice-summary">
        <div><dt>Căn hộ</dt><dd>{invoice.apartmentCode}</dd></div><div><dt>Chủ hộ</dt><dd>{invoice.recipientName}</dd></div>
        <div><dt>Email</dt><dd>{invoice.recipientEmail || 'Chưa có email'}</dd></div><div><dt>Đợt thu</dt><dd>{invoice.feePeriodName}</dd></div>
        <div><dt>Tháng sử dụng dịch vụ</dt><dd>{String(invoice.billingMonth).padStart(2, '0')}/{invoice.billingYear}</dd></div><div><dt>Ngày phát hành</dt><dd>{formatDateTime(invoice.issuedAt)}</dd></div><div><dt>Hạn thanh toán</dt><dd>{formatDate(invoice.dueDate)}</dd></div>
      </dl></section>
      <DataTableCard title="Chi tiết khoản phí"><Table caption="Các khoản phí" rows={invoice.items} rowKey={item => item.id} columns={[
        { key: 'name', title: 'Khoản phí', render: item => item.feeName },
        { key: 'price', title: 'Đơn giá', render: item => item.tierBreakdown ? <span>Theo bậc thang</span> : <>{formatMoney(item.unitPrice)} <small>{unitLabel(item.calculationMethod)}</small></> },
        { key: 'quantity', title: 'Số lượng', render: item => {
          if (item.calculationMethod === 'VND/kWh') return `${Number(item.quantity).toLocaleString('vi-VN')} kWh`
          if (item.calculationMethod === 'VND/m3') return `${Number(item.quantity).toLocaleString('vi-VN')} m³`
          return item.quantity + (item.calculationMethod.includes('VEHICLE') ? ' xe' : ' m²')
        } },
        { key: 'vehicles', title: 'Đối chiếu / Bậc thang', render: item => {
          if (item.tierBreakdown) {
            const isElec = item.calculationMethod === 'VND/kWh' || item.feeName.toLowerCase().includes('điện')
            return <Button variant="secondary" onClick={() => setTierModal({ utilityType: isElec ? 'ELECTRICITY' : 'WATER', title: `${item.feeName} — Căn ${invoice.apartmentCode}`, breakdown: item.tierBreakdown! })}>Xem bậc thang</Button>
          }
          return item.vehiclesSnapshot?.map(v => v.licensePlate).join(', ') || '—'
        } },
        { key: 'amount', title: 'Thành tiền', align: 'right', render: item => formatMoney(item.amount) },
      ]} /><div className="invoice-total"><span>Tổng tiền</span><strong>{formatMoney(invoice.totalAmount)}</strong></div>
        <p>Đã thanh toán: {formatMoney(invoice.paidAmount)}</p>
        {invoice.status !== 'PAID' && <div className="ui-filter-actions"><ActionButton action="qr" onClick={() => setQr(true)}>Thanh toán bằng mã QR</ActionButton><ActionButton action="notify" variant="secondary" disabled={busy || !invoice.recipientEmail} onClick={() => void remind()}>Gửi email nhắc thanh toán</ActionButton><ActionButton action="cash" variant="secondary" onClick={() => setCash(true)}>Thu tiền mặt</ActionButton></div>}
        <p className="ui-hint">Thanh toán chuyển khoản được cập nhật khi hệ thống xác nhận giao dịch. Thu tiền mặt chỉ dùng khi đã nhận tiền trực tiếp.</p>
      </DataTableCard>
      <DataTableCard title="Lịch sử email gần đây"><Table caption="Lịch sử email của hóa đơn" rows={logs} rowKey={log => log.id} columns={[
        { key: 'recipient', title: 'Email nhận', render: log => log.recipientEmail }, { key: 'subject', title: 'Tiêu đề', render: log => log.subject },
        { key: 'status', title: 'Trạng thái', render: log => log.status === 'SENT' ? 'Đã gửi' : log.status === 'FAILED' ? 'Gửi thất bại' : 'Chưa gửi' },
        { key: 'note', title: 'Ghi chú', render: log => log.errorMessage || '—' },
      ]} /></DataTableCard>
      {qr && <QrPaymentModal invoice={invoice} onClose={() => setQr(false)} onPaid={() => setAttempt(n => n + 1)} />}
      {tierModal && <UtilityTierBreakdownModal open={true} utilityType={tierModal.utilityType} title={tierModal.title} breakdown={tierModal.breakdown} onClose={() => setTierModal(null)} />}
      {cash && <ConfirmDialog open title="Xác nhận thu tiền mặt" description={`Xác nhận đã nhận ${formatMoney(Math.max(0, invoice.totalAmount - invoice.paidAmount))} tiền mặt cho hóa đơn ${invoice.paymentCode}?`} confirmLabel="Đã nhận tiền mặt" onClose={() => setCash(false)} onConfirm={async () => { await billingApi.confirmPayment(invoice.id, 'CASH'); setCash(false); setMessage('Đã ghi nhận thu tiền mặt.'); setAttempt(n => n + 1) }} />}
    </>}
  </ListPageLayout>
}

function statusLabel(status: InvoiceStatus) { return status === 'PAID' ? 'Đã thanh toán' : status === 'OVERDUE' ? 'Quá hạn' : 'Chưa thanh toán' }
