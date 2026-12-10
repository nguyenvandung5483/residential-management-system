import { useCallback, useEffect, useRef, useState } from 'react'
import { Modal } from '../../../components/ui/Modal'
import { Button } from '../../../components/ui/Button'
import { formatDate, formatDateTime, formatMoney } from '../../../lib/format'
import type { FeePeriod, StartFeePeriodResult } from '../types'
import { startFeePeriod } from '../start'
import { api, ApiError } from '../../../lib/api'
import { BillingCutoffReview, type CutoffCheck } from './BillingCutoffReview'

export function PeriodStartDialog({ period, onClose, onStarted, onRecheck }: { period: FeePeriod; onClose: () => void; onStarted: (result: StartFeePeriodResult) => void; onRecheck: () => void }) {
  const mounted = useRef(false)
  const [check, setCheck] = useState<CutoffCheck | null>(null)
  const [checking, setChecking] = useState(true)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [choices, setChoices] = useState<Record<string, string>>({})
  const needsChoice = !check || check.issues.some(issue => !(issue.options || []).some(option => option.key === choices[issue.apartmentId]))
  const starting = useRef(false)
  const recheck = useCallback(async () => {
    setChecking(true); setError('')
    try { const result = await api<CutoffCheck>(`/fee-periods/${period.id}/payer-check`); if (mounted.current) setCheck(result) }
    catch (cause) { if (mounted.current) { setCheck(null); setError(cause instanceof Error ? cause.message : 'Không đối chiếu được hộ chịu phí.') } }
    finally { if (mounted.current) setChecking(false) }
  }, [period.id])
  useEffect(() => { mounted.current = true; void recheck(); return () => { mounted.current = false } }, [recheck])
  async function start() {
      if (starting.current || checking || !check || needsChoice) return
      starting.current = true; setBusy(true); setError('')
      try { const result = await startFeePeriod(period.id, check.issues.map(issue => ({ apartmentId: issue.apartmentId, optionKey: choices[issue.apartmentId] }))); if (mounted.current) { onStarted(result); onClose() } }
      catch (cause) {
        if (mounted.current) {
          onRecheck()
          await recheck()
          if (mounted.current) setError(cause instanceof ApiError && cause.status === 0
            ? 'Chưa xác nhận được kết quả do mất kết nối. Hãy kiểm tra dữ liệu đã tải lại hoặc thử lại; hệ thống sẽ không tạo trùng hóa đơn.'
            : cause instanceof Error ? cause.message : 'Không bắt đầu được đợt thu phí.')
        }
      }
      finally { starting.current = false; if (mounted.current) setBusy(false) }
  }
  return <Modal open title="Bắt đầu thu phí" busy={busy} onClose={onClose}>
    <p className="description">{period.periodType === 'UTILITY' ? 'Hệ thống khóa cấu hình đợt thu Điện – Nước và gửi thông báo thanh toán cho các hóa đơn đã nhập chỉ số trong đợt.' : period.periodType === 'SPECIAL' ? 'Hệ thống tạo hóa đơn cho các hộ đang cư trú theo khoản phí riêng đã cấu hình và gửi thông báo thanh toán. Khoản phí, đơn giá và hạn thanh toán được khóa khi bắt đầu.' : period.householdMonthlyBilling === false ? 'Hệ thống tạo hóa đơn và gửi thông báo cho hộ chịu phí đã đối chiếu. Khoản phí, đơn giá và hạn thanh toán được khóa khi bắt đầu.' : <>Hệ thống tạo hóa đơn cho tháng sử dụng {String(period.month).padStart(2, '0')}/{period.year}, thu từ tháng tiếp theo. Phí xe tính đủ tháng nếu đăng ký có hiệu lực ít nhất một ngày và thuộc đúng hộ theo lịch sử. Khoản phí, đơn giá và hạn thanh toán được khóa khi bắt đầu.</>}</p>
    <dl className="fee-detail"><div><dt>Đợt thu</dt><dd>{period.name}</dd></div><div><dt>Hạn thanh toán</dt><dd>{formatDate(period.dueDate)}</dd></div></dl>
    {checking && <p role="status" className="ui-hint">Đang đối chiếu lịch sử cư trú…</p>}
    {check && <BillingCutoffReview check={check} disabled={busy || checking} choices={choices} onChoose={(apartmentId, optionKey) => setChoices(previous => ({ ...previous, [apartmentId]: optionKey }))} />}
    {error && <p className="login-error" role="alert">{error}</p>}
    <div className="ui-modal-actions">
      <Button variant="secondary" disabled={busy || checking} onClick={() => void recheck()}>Kiểm tra lại</Button>
      <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
      <Button busy={busy} disabled={checking || needsChoice} onClick={() => void start()}>Bắt đầu thu phí</Button>
    </div>
  </Modal>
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
