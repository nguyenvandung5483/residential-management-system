import { useEffect, useRef } from 'react'
import { ConfirmDialog, Modal } from '../../../components/ui/Modal'
import { Button } from '../../../components/ui/Button'
import { formatDate, formatDateTime, formatMoney } from '../../../lib/format'
import type { FeePeriod, StartFeePeriodResult } from '../types'
import { startFeePeriod } from '../start'
import { ApiError } from '../../../lib/api'

export function PeriodStartDialog({ period, onClose, onStarted, onRecheck }: { period: FeePeriod; onClose: () => void; onStarted: (result: StartFeePeriodResult) => void; onRecheck: () => void }) {
  const mounted = useRef(false)
  useEffect(() => { mounted.current = true; return () => { mounted.current = false } }, [])
  return <ConfirmDialog open title="Bắt đầu thu phí" confirmLabel="Bắt đầu thu phí" onClose={() => { if (mounted.current) onClose() }}
    description="Sau khi bắt đầu, hệ thống sẽ phát hành hóa đơn cho các căn hộ có hộ chịu trách nhiệm tại thời điểm chốt, gửi email thanh toán đến địa chỉ email của tài khoản hộ gia đình và khóa khoản phí, đơn giá cùng hạn thanh toán. Bạn vẫn có thể chỉnh ngày kết thúc dự kiến khi đợt đang mở."
    onConfirm={async () => {
      try { const result = await startFeePeriod(period.id); if (mounted.current) onStarted(result) }
      catch (cause) {
        if (mounted.current) onRecheck()
        if (cause instanceof ApiError && cause.status === 0) throw new Error('Chưa xác nhận được kết quả do mất kết nối. Hãy kiểm tra dữ liệu đã tải lại hoặc thử lại; hệ thống sẽ không tạo trùng hóa đơn.')
        throw cause
      }
    }}>
    <dl className="fee-detail"><div><dt>Đợt thu</dt><dd>{period.name}</dd></div><div><dt>Hạn thanh toán</dt><dd>{formatDate(period.dueDate)}</dd></div></dl>
    <p className="ui-hint">Căn hộ trống tại thời điểm chốt sẽ được bỏ qua. Nếu có dữ liệu không hợp lệ, thao tác sẽ báo lỗi để đối chiếu.</p>
  </ConfirmDialog>
}

export function PeriodStartResult({ result, onClose }: { result: StartFeePeriodResult; onClose: () => void }) {
  return <Modal open title="Đã bắt đầu thu phí" onClose={onClose}>
    <dl className="fee-detail period-start-result" role="status">
      <div><dt>Thời điểm bắt đầu thu</dt><dd>{formatDateTime(result.collectionStartedAt)}</dd></div>
      <div><dt>Hóa đơn phát hành</dt><dd>{result.invoiceCount.toLocaleString('vi-VN')}</dd></div>
      <div><dt>Căn hộ bỏ qua</dt><dd>{result.skippedApartmentCount.toLocaleString('vi-VN')}</dd></div>
      <div><dt>Tổng tiền phải thu</dt><dd>{formatMoney(result.totalAmount)}</dd></div>
    </dl>
    <p className="ui-hint">Email thanh toán được gửi sau khi bắt đầu thành công nếu hệ thống đã cấu hình gửi email và tài khoản hộ gia đình có địa chỉ email. Bắt đầu lại hoặc tiếp tục thu phí không gửi lại email.</p>
    <div className="ui-modal-actions"><Button onClick={onClose}>Đã hiểu</Button></div>
  </Modal>
}
