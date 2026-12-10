import { useEffect, useState } from 'react'
import { Link, useParams, useSearchParams } from 'react-router'
import { api, ApiError } from '../../../lib/api'
import { formatArea, formatDate, formatDateTime, formatMoney } from '../../../lib/format'
import { formatRate } from '../../fees/pricing'
import { ListPageLayout, DataTableCard } from '../../../components/ui/ListPageLayout'
import { PageHeader } from '../../../components/ui/PageHeader'
import { PageState } from '../../../components/ui/PageState'
import { IconButton } from '../../../components/ui/ActionButton'
import { Table } from '../../../components/ui/Table'
import { InvoiceStatus } from '../components/InvoiceStatus'
import { CashPaymentControl, type CashPaymentResult } from '../components/CashPaymentControl'
import { QrPaymentControl } from '../components/QrPaymentControl'
import { Button } from '../../../components/ui/Button'
import { AppIcon } from '../../../components/ui/AppIcon'
import { UtilityTierBreakdownModal } from '../../utility/UtilityTierBreakdownModal'
import type { UtilityTierBreakdown, UtilityType } from '../../utility/types'
import type { Invoice } from '../types'
import { useAuth } from '../../auth/hooks/AuthProvider'
import '../invoices.css'

export function MyInvoiceDetailPage() {
  const { user } = useAuth()
  return <InvoiceDetailPage key={user?.id} resident />
}

export function InvoiceDetailPage({ resident = false }: { resident?: boolean }) {
  const { user } = useAuth()
  const [payment, setPayment] = useState<CashPaymentResult | null>(null)
  const { id } = useParams(), [params] = useSearchParams()
  const back = `${resident ? '/my-invoices' : '/invoices'}${params.size ? `?${params}` : ''}`
  const [data, setData] = useState<Invoice | null>(null), [loading, setLoading] = useState(true), [error, setError] = useState(''), [attempt, setAttempt] = useState(0)
  const [tierModal, setTierModal] = useState<{ utilityType: UtilityType; title: string; breakdown: UtilityTierBreakdown } | null>(null)
  useEffect(() => {
    const controller = new AbortController(); setData(null); setLoading(true); setError('')
    if (!id || !/^[1-9]\d{0,18}$/.test(id)) { setLoading(false); setError('Mã hóa đơn không hợp lệ.'); return }
    api<Invoice>(`/invoices/${id}`, { signal: controller.signal }).then(result => { if (!controller.signal.aborted) setData(result) })
      .catch((cause: unknown) => { if (!controller.signal.aborted) setError(resident && cause instanceof ApiError && [403, 404].includes(cause.status) ? 'Không tìm thấy hóa đơn hoặc tài khoản của bạn không có quyền xem hóa đơn này.' : cause instanceof Error ? cause.message : 'Không tải được hóa đơn.') })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [id, attempt, resident])
  return <ListPageLayout className="invoice-detail-page">
    <nav className="invoice-breadcrumb" aria-label="Đường dẫn"><Link to={back}>{resident ? 'Hóa đơn của tôi' : 'Hóa đơn'}</Link><span>/</span><span aria-current="page">Chi tiết hóa đơn</span></nav>
    <PageHeader title="Chi tiết hóa đơn" actions={<IconButton action="back" label="Quay lại" to={back} />} />
    {!resident && payment && payment.invoiceId === id && <p className="panel invoice-cash-success" role="status">Đã thu tiền mặt. Mã phiếu thu: <strong>{payment.receiptCode}</strong></p>}
    {loading ? <PageState kind="loading" title="Đang tải hóa đơn…" /> : error ? <PageState kind="error" title="Không tải được hóa đơn" description={error} onRetry={() => setAttempt(n => n + 1)} /> : data && <>
      <section className="panel invoice-info" aria-label="Thông tin hóa đơn">
        <div className="invoice-info-heading"><h2 className="invoice-number">{data.invoiceNo}</h2><InvoiceStatus invoice={data} /></div>
        <dl className="invoice-summary">
          <div><dt>Căn hộ</dt><dd>{data.apartmentCodeSnapshot}</dd></div>
          <div><dt>Diện tích</dt><dd>{formatArea(data.apartmentAreaSnapshot)}</dd></div>
          <div><dt>Chủ hộ chịu trách nhiệm</dt><dd>{data.payerNameSnapshot}</dd></div>
          <div><dt>Đợt thu</dt><dd>{data.feePeriodName}</dd></div>
          <div><dt>Tháng sử dụng dịch vụ</dt><dd>{data.serviceMonth ? data.serviceMonth.split('-').reverse().join('/') : '—'}</dd></div>
          <div><dt>Ngày phát hành</dt><dd>{formatDateTime(data.issuedAt)}</dd></div>
          <div><dt>Hạn thanh toán</dt><dd>{formatDate(data.dueDate)}</dd></div>
        </dl>
      </section>
      <DataTableCard title="Chi tiết khoản phí" count={data.items.length} countLabel="khoản phí">
        <Table caption="Các khoản phí trên hóa đơn" rows={data.items} rowKey={item => item.id} columns={[
          { key: 'name', title: 'Khoản phí', render: item => item.feeNameSnapshot },
          { key: 'price', title: 'Đơn giá', render: item => item.tierBreakdown ? <span className="invoice-money">Theo bậc thang</span> : <span className="invoice-money">{formatRate(item.unitPriceSnapshot)} <small>{item.unitSnapshot === 'VND/VEHICLE/MONTH' ? 'đ/xe/tháng' : 'đ/m²/tháng'}</small></span> },
          { key: 'quantity', title: 'Số lượng', render: item => {
            if (item.unitSnapshot === 'VND/kWh') return `${Number(item.quantitySnapshot || 0).toLocaleString('vi-VN')} kWh`
            if (item.unitSnapshot === 'VND/m3') return `${Number(item.quantitySnapshot || 0).toLocaleString('vi-VN')} m³`
            return item.unitSnapshot === 'VND/VEHICLE/MONTH' ? Number(item.quantitySnapshot || 0) + ' xe' : formatArea(item.quantitySnapshot || item.areaSnapshot)
          } },
          { key: 'vehicles', title: 'Đối chiếu / Bậc thang', render: item => {
            if (item.tierBreakdown) {
              const isElec = item.unitSnapshot === 'VND/kWh' || item.feeNameSnapshot.toLowerCase().includes('điện')
              return <Button variant="secondary" onClick={() => setTierModal({ utilityType: isElec ? 'ELECTRICITY' : 'WATER', title: `${item.feeNameSnapshot} — Căn ${data.apartmentCodeSnapshot}`, breakdown: item.tierBreakdown! })}><AppIcon name="layers" />Xem chi tiết bậc thang</Button>
            }
            return item.vehiclesSnapshot?.map(v => v.licensePlate).join(', ') || '—'
          } },
          { key: 'amount', title: 'Thành tiền', align: 'right', render: item => <span className="invoice-money">{formatMoney(item.amount)}</span> },
        ]} />
        <div className="invoice-total"><span>{data.status === 'PAID' ? 'Tổng tiền hóa đơn' : 'Tổng tiền phải thanh toán'}</span><strong>{formatMoney(data.totalAmount)}</strong></div>
        {!resident && user && ['ADMIN', 'STAFF'].includes(user.role) && <div className="invoice-cash-actions">
          <CashPaymentControl key={`${user.id}:${data.id}`} invoice={data} userId={user.id} onPaid={result => {
            setPayment(result)
            setData(current => current?.id === result.invoiceId ? { ...current, status: result.status, overdue: false } : current)
          }} />
        </div>}
        {data.status === 'UNPAID' && <QrPaymentControl invoiceId={data.id} onPaid={()=>setAttempt(n=>n+1)}/>}
      </DataTableCard>
      {tierModal && <UtilityTierBreakdownModal open={true} utilityType={tierModal.utilityType} title={tierModal.title} breakdown={tierModal.breakdown} onClose={() => setTierModal(null)} />}
    </>}
  </ListPageLayout>
}
