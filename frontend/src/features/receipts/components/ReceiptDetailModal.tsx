import { useEffect, useState } from 'react'
import { AppIcon } from '../../../components/ui/AppIcon'
import { Badge } from '../../../components/ui/Badge'
import { Button } from '../../../components/ui/Button'
import { Modal } from '../../../components/ui/Modal'
import { PageState } from '../../../components/ui/PageState'
import { Table } from '../../../components/ui/Table'
import { api } from '../../../lib/api'
import { formatDateTime, formatMoney } from '../../../lib/format'
import { unitLabel } from '../../fees/types'
import {
  PAYMENT_METHOD_LABELS,
  PAYMENT_METHOD_TONES,
  paymentChannelLabel,
  RECEIPT_TYPE_LABELS,
  RECEIPT_TYPE_TONES,
} from '../types'
import type { Receipt, ReceiptItemSnapshot } from '../types'

type Props = {
  receiptId: string
  onClose: () => void
}

export function ReceiptDetailModal({ receiptId, onClose }: Props) {
  const [receipt, setReceipt] = useState<Receipt | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    setReceipt(null)
    api<Receipt>(`/receipts/${receiptId}`, { signal: controller.signal })
      .then(result => {
        if (!controller.signal.aborted) setReceipt(result)
      })
      .catch(cause => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được chi tiết phiếu thu.')
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setLoading(false)
      })
    return () => controller.abort()
  }, [receiptId, attempt])

  const rows: ReceiptItemSnapshot[] = receipt
    ? receipt.items.length
      ? receipt.items
      : [{ name: receipt.title, unit: 'VND', quantity: '1', unitPrice: receipt.amount, amount: receipt.amount }]
    : []

  return (
    <Modal
      open
      title={receipt ? `Chứng từ ${receipt.receiptCode}` : 'Chi tiết chứng từ'}
      onClose={onClose}
    >
      {loading ? (
        <PageState kind="loading" title="Đang tải chứng từ phiếu thu…" />
      ) : error ? (
        <PageState
          kind="error"
          title="Không tải được chứng từ"
          description={error}
          onRetry={() => setAttempt(n => n + 1)}
        />
      ) : receipt && (
        <article className="receipt-voucher" aria-label={`Chứng từ ${receipt.receiptCode}`}>
          <header className="receipt-voucher-header">
            <div>
              <p className="receipt-voucher-eyebrow">CHUNG CƯ BLUEMOON — PHIẾU THU</p>
              <h3>{receipt.title}</h3>
              <p className="receipt-voucher-code">
                Mã chứng từ: <strong>{receipt.receiptCode}</strong>
              </p>
            </div>
            <Badge tone={RECEIPT_TYPE_TONES[receipt.receiptType]}>
              {RECEIPT_TYPE_LABELS[receipt.receiptType]}
            </Badge>
          </header>

          <dl className="account-details">
            <div><dt>Căn hộ</dt><dd>{receipt.apartmentCode}</dd></div>
            <div><dt>Người nộp</dt><dd>{receipt.payerName}</dd></div>
            <div><dt>Thời điểm thu</dt><dd>{formatDateTime(receipt.paidAt)}</dd></div>
            <div>
              <dt>Phương thức thanh toán</dt>
              <dd>
                <Badge tone={PAYMENT_METHOD_TONES[receipt.paymentMethod]}>
                  {PAYMENT_METHOD_LABELS[receipt.paymentMethod]}
                </Badge>
              </dd>
            </div>
            <div>
              <dt>Kênh / Nguồn xác nhận</dt>
              <dd>{paymentChannelLabel(receipt.paymentChannel, receipt.paymentMethod)}</dd>
            </div>
            <div>
              <dt>Nhân viên xác nhận thu</dt>
              <dd>{receipt.confirmedByName || 'Hệ thống đối soát QR tự động'}</dd>
            </div>
            {receipt.invoiceId && (
              <div><dt>Mã hóa đơn nguồn</dt><dd>#{receipt.invoiceId}</dd></div>
            )}
            {receipt.donationCampaignId && (
              <div><dt>Mã đợt đóng góp nguồn</dt><dd>#{receipt.donationCampaignId}</dd></div>
            )}
          </dl>

          <div className="receipt-voucher-items">
            <h4>Chi tiết các khoản thu</h4>
            <Table
              caption="Chi tiết khoản thu tại thời điểm giao dịch"
              rows={rows.map((item, idx) => ({ ...item, idx }))}
              rowKey={row => String(row.idx)}
              columns={[
                { key: 'stt', title: 'STT', render: row => row.idx + 1 },
                { key: 'name', title: 'Khoản thu', render: row => <strong>{row.name}</strong> },
                {
                  key: 'detail',
                  title: 'Chi tiết / SL',
                  render: row => row.unit === 'VND/VEHICLE/MONTH' ? Number(row.quantity) + ' xe' : row.unit === 'VND/M2/MONTH' ? row.quantity + ' m²' : row.quantity || row.unit || '—',
                },
                {
                  key: 'unitPrice',
                  title: 'Đơn giá',
                  render: row => row.unitPrice != null ? <>{formatMoney(row.unitPrice)}{row.unit?.endsWith('/MONTH') && <small> {unitLabel(row.unit)}</small>}</> : '—',
                },
                {
                  key: 'amount',
                  title: 'Thành tiền',
                  render: row => <span className="receipt-amount-cell">{formatMoney(row.amount)}</span>,
                },
              ]}
            />
          </div>

          <div className="receipt-voucher-total">
            <span>Tổng số tiền đã thu</span>
            <strong>{formatMoney(receipt.amount)}</strong>
          </div>

          {receipt.note && (
            <p className="receipt-voucher-note">
              <strong>Ghi chú:</strong> {receipt.note}
            </p>
          )}

          <div className="receipt-voucher-signatures">
            <div>
              <strong>Người nộp tiền</strong>
              <small>({receipt.payerName})</small>
            </div>
            <div>
              <strong>Người xác nhận / Ban quản trị</strong>
              <small>({receipt.confirmedByName || 'Xác nhận tự động qua QR'})</small>
            </div>
          </div>
        </article>
      )}

      <div className="ui-modal-actions receipt-no-print">
        <Button variant="secondary" onClick={onClose}>Đóng</Button>
        {receipt && (
          <Button onClick={() => window.print()}>
            <AppIcon name="print" />In chứng từ
          </Button>
        )}
      </div>
    </Modal>
  )
}
