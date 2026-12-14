import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { formatDate } from '../../../lib/format'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import { todayIsoVietnam } from '../../residents/types'
import { householdTitle } from '../types'
import type { HouseholdDetail } from '../types'

type Props = {
  household: HouseholdDetail
  onClose: () => void
  onSaved: (household: HouseholdDetail) => void
}

export function HouseholdMoveOutModal({ household, onClose, onSaved }: Props) {
  const [moveOutDate, setMoveOutDate] = useState(todayIsoVietnam())
  const [reason, setReason] = useState('')
  const [fields, setFields] = useState<{ moveOutDate?: string; reason?: string }>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const cancelBtn = useRef<HTMLButtonElement>(null)

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return

    const today = todayIsoVietnam()
    const next: { moveOutDate?: string; reason?: string } = {}
    if (!moveOutDate) {
      next.moveOutDate = 'Vui lòng nhập ngày chuyển đi.'
    } else if (moveOutDate > today) {
      next.moveOutDate = 'Ngày chuyển đi thực tế không được ở tương lai; chưa thể giải phóng căn hộ trước khi chuyển đi.'
    } else if (household.moveInDate && moveOutDate < household.moveInDate) {
      next.moveOutDate = `Ngày chuyển đi không được trước ngày chuyển vào (${formatDate(household.moveInDate)}).`
    }

    if (!reason.trim()) {
      next.reason = 'Vui lòng nhập lý do chuyển đi.'
    } else if (reason.trim().length > 500) {
      next.reason = 'Lý do tối đa 500 ký tự.'
    }

    setFields(next)
    setError('')
    if (Object.keys(next).length) return

    pending.current = true
    setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const updated = await api<HouseholdDetail>(`/households/${household.id}/move-out`, {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({
          moveOutDate,
          reason: reason.trim(),
        }),
      })
      onSaved(updated)
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không thể xác nhận hộ chuyển đi.')
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <Modal open title={`Xác nhận cả hộ chuyển đi — ${householdTitle(household)}`} onClose={onClose} busy={busy} initialFocus={cancelBtn}>
      <form onSubmit={submit} noValidate aria-busy={busy}>
        <div className="resident-modal-context">
          <strong>Căn hộ {household.apartment.code}</strong>
          <span>Ngày chuyển vào: {formatDate(household.moveInDate)}</span>
          <span>Nhân khẩu đang cư trú: {household.memberCount} người</span>
        </div>

        <p className="login-error" role="note">
          Cảnh báo: Thao tác này kết thúc đợt cư trú của toàn hộ, chuyển toàn bộ nhân khẩu đang hoạt động sang trạng thái đã rời hộ,{' '}
          <strong>khóa tài khoản cư dân {household.account?.username || ''}</strong> (thu hồi mọi phiên đăng nhập) và{' '}
          <strong>giải phóng căn hộ {household.apartment.code} về trạng thái Còn trống</strong>. Dữ liệu lịch sử vẫn được bảo toàn.
        </p>

        <div className="apartment-form-fields">
          <Input id="household-moveout-date" label="Ngày chuyển đi thực tế" type="date" required
            min={household.moveInDate || undefined} max={todayIsoVietnam()} value={moveOutDate} disabled={busy}
            error={fields.moveOutDate}
            hint="Chỉ xác nhận khi hộ đã thực sự chuyển đi. Chọn hôm nay: có hiệu lực khi lưu; nhập lùi ngày cần đối chiếu giờ nếu trùng ngày chốt phí."
            onChange={event => { setMoveOutDate(event.target.value); setFields(c => ({ ...c, moveOutDate: undefined })); setError('') }} />

          <div className="ui-field">
            <label htmlFor="household-moveout-reason">Lý do chuyển đi *</label>
            <textarea id="household-moveout-reason" className="ui-input" rows={3} required maxLength={500}
              disabled={busy} value={reason} aria-invalid={fields.reason ? true : undefined}
              placeholder="Ví dụ: Hộ gia đình chuyển sang nơi ở khác..."
              onChange={event => { setReason(event.target.value); setFields(c => ({ ...c, reason: undefined })); setError('') }} />
            {fields.reason && <p className="field-error" role="alert">{fields.reason}</p>}
          </div>
        </div>

        {error && <p className="login-error" role="alert">{error}</p>}
        <div className="ui-modal-actions">
          <Button ref={cancelBtn} variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          <Button type="submit" variant="danger" busy={busy} busyLabel="Đang xác nhận…">Xác nhận chuyển đi</Button>
        </div>
      </form>
    </Modal>
  )
}
