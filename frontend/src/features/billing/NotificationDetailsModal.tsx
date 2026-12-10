import { Modal } from '../../components/ui/Modal'
import { Button } from '../../components/ui/Button'
import type { SystemNotification } from './notificationModels'
import { formatMoney } from '../../lib/format'

export function NotificationDetailsModal({ item, onClose, onPay, canPay }: {
  item: SystemNotification | null
  onClose: () => void
  onPay: (item: SystemNotification) => void
  canPay: boolean
}) {
  const invoice = item?.invoice
  const details = item?.details
  return <Modal open={!!item} title={item?.title ?? 'Chi tiết thông báo'} onClose={onClose}>
    {item && <>
      <div className="notification-detail-summary">
        <span className={`notification-status notification-status--${item.statusTone}`}>{item.statusLabel}</span>
        {details?.paymentCode && <span>Mã hóa đơn: <strong>{details.paymentCode}</strong></span>}
        {details?.apartmentCode && <span>Căn hộ: <strong>{details.apartmentCode}</strong></span>}
        {details?.dueDate && <span>Hạn nộp: <strong>{details.dueDate}</strong></span>}
        {details?.reference && <span>Mã yêu cầu: <strong>{details.reference}</strong></span>}
      </div>
      {invoice ? <section className="notification-detail-lines" aria-label="Các khoản phí">
        {invoice.items.map(line => <div key={line.id}><span>{line.feeName}</span><span>{formatMoney(String(line.amount))}</span></div>)}
        <div className="notification-detail-total"><strong>Tổng cộng</strong><strong>{formatMoney(String(invoice.totalAmount))}</strong></div>
      </section> : details?.feeLines ? <section className="notification-detail-lines" aria-label="Các khoản phí">
        {details.feeLines.map(line => <div key={line.name}><span>{line.name}</span><span>{line.amount}</span></div>)}
        {details.totalAmount && <div className="notification-detail-total"><strong>Tổng cộng</strong><strong>{details.totalAmount}</strong></div>}
      </section> : <div className="notification-detail-description">
        <p>{details?.description ?? item.secondaryDetail}</p>
        {details?.processedAt && <p><strong>Thời gian xử lý:</strong> {details.processedAt}</p>}
        {!details?.processedAt && <p><strong>Thời gian gửi:</strong> {new Intl.DateTimeFormat('vi-VN', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(item.createdAt))}</p>}
      </div>}
      <div className="ui-modal-actions">
        <Button variant="secondary" onClick={onClose}>Đóng</Button>
        {canPay && <Button onClick={() => onPay(item)}>Thanh toán ngay</Button>}
      </div>
    </>}
  </Modal>
}
