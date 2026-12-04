import { useRef, useState } from 'react'
import { api, ApiError } from '../../../lib/api'
import { formatMoney } from '../../../lib/format'
import { Modal } from '../../../components/ui/Modal'
import { Button } from '../../../components/ui/Button'
import { ActionButton } from '../../../components/ui/ActionButton'
import { Tooltip } from '../../../components/ui/Tooltip'
import type { Invoice } from '../types'

export type CashPaymentResult = {
  invoiceId: string; status: 'PAID'; receiptId: string; receiptCode: string
  amount: string; paidAt: string; replay: boolean
}
const messages: Record<string, string> = {
  FEE_PERIOD_PAUSED: 'Đợt thu đang tạm dừng. Vui lòng tiếp tục đợt thu trước khi nhận thanh toán.',
  INVOICE_ALREADY_PAID: 'Hóa đơn đã được thanh toán bởi một yêu cầu khác. Hãy tải lại hóa đơn; không thu thêm tiền.',
  PAYMENT_RETRY_CONFLICT: 'Yêu cầu này đã được xác nhận với thông tin hoặc nhân viên khác. Hãy kiểm tra lại hóa đơn.',
  PAYMENT_IDENTITY_CONFLICT: 'Mã yêu cầu đã được sử dụng cho khoản thu khác. Vui lòng kiểm tra lại.',
  PAYMENT_DATA_INCONSISTENT: 'Dữ liệu hóa đơn và phiếu thu chưa nhất quán. Cần kiểm tra trước khi thu tiền.',
  INVOICE_ITEMS_INVALID: 'Chi tiết khoản phí không khớp tổng hóa đơn. Không thể xác nhận thu tiền.',
  PAYMENT_AMOUNT_MISMATCH: 'Số tiền hóa đơn đã thay đổi. Hãy tải lại hóa đơn trước khi xác nhận.',
  PAYMENT_INVALID: 'Thông tin thanh toán không hợp lệ. Hãy kiểm tra lại hóa đơn.',
  INVOICE_NOT_FOUND: 'Không tìm thấy hóa đơn. Hãy quay lại danh sách và kiểm tra lại.',
  CASH_CONFIRMATION_REQUIRED: 'Cần tích xác nhận đã nhận đủ tiền trước khi thu.',
  CSRF_INVALID: 'Phiên bảo mật đã hết hạn. Vui lòng thử lại.',
  UNAUTHENTICATED: 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.',
  FORBIDDEN: 'Tài khoản không có quyền xác nhận thu tiền mặt.',
}

export function CashPaymentControl({ invoice, userId, onPaid }: {
  invoice: Invoice; userId: number; onPaid: (result: CashPaymentResult) => void
}) {
  const [open, setOpen] = useState(false), [checked, setChecked] = useState(false)
  const [busy, setBusy] = useState(false), [error, setError] = useState('')
  const pending = useRef(false), requestId = useRef('')
  async function collect() {
    if (!checked || pending.current || invoice.status !== 'UNPAID') return
    pending.current = true; setBusy(true); setError('')
    try {
      const key = `bluemoon:cash:${userId}:${invoice.id}`
      // Keep the operation identity after a timeout, cancellation or page reload.
      if (!requestId.current) {
        try { requestId.current = sessionStorage.getItem(key) || '' } catch { /* Memory fallback. */ }
        requestId.current ||= crypto.randomUUID()
        try { sessionStorage.setItem(key, requestId.current) } catch { /* Memory fallback. */ }
      }
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const result = await api<CashPaymentResult>(`/invoices/${invoice.id}/cash-payment`, {
        method: 'POST', headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({ requestId: requestId.current, confirmed: true }),
      })
      try { sessionStorage.removeItem(key) } catch { /* Receipt already committed. */ }
      onPaid(result); setOpen(false)
    } catch (cause) {
      setError(cause instanceof ApiError ? messages[cause.code] || cause.message
        : cause instanceof Error ? cause.message : 'Không thể xác nhận thu tiền. Vui lòng thử lại.')
    } finally { pending.current = false; setBusy(false) }
  }
  if (invoice.status !== 'UNPAID') return null
  return <>
    <Tooltip label="Xác nhận đã thu đủ tiền mặt cho hóa đơn này">
      <ActionButton action="cash" onClick={() => { setChecked(false); setError(''); setOpen(true) }}>Thu tiền mặt</ActionButton>
    </Tooltip>
    <Modal open={open} title="Xác nhận thu tiền mặt" busy={busy} onClose={() => { if (!pending.current) setOpen(false) }}>
      <dl className="invoice-cash-summary">
        <div><dt>Mã hóa đơn</dt><dd>{invoice.invoiceNo}</dd></div>
        <div><dt>Căn hộ</dt><dd>{invoice.apartmentCodeSnapshot}</dd></div>
        <div><dt>Chủ hộ</dt><dd>{invoice.payerNameSnapshot}</dd></div>
        <div><dt>Số tiền phải thu</dt><dd className="invoice-cash-amount">{formatMoney(invoice.totalAmount)}</dd></div>
      </dl>
      <label className="invoice-cash-confirm">
        <input type="checkbox" checked={checked} disabled={busy} onChange={event => setChecked(event.target.checked)} />
        <span>Tôi xác nhận đã nhận đủ số tiền trên và đã trả lại tiền thừa (nếu có)</span>
      </label>
      {error && <p className="login-error" role="alert">{error}</p>}
      <div className="ui-modal-actions">
        <Button variant="secondary" disabled={busy} onClick={() => setOpen(false)}>Hủy</Button>
        <Button disabled={!checked || busy} busy={busy} onClick={() => void collect()}>Xác nhận thu tiền</Button>
      </div>
    </Modal>
  </>
}
