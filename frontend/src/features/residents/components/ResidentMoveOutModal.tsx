import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { formatDate } from '../../../lib/format'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import { todayIsoVietnam } from '../types'
import type { Resident } from '../types'

type Props = {
  resident: Resident
  onClose: () => void
  onSaved: (resident: Resident) => void
}

export function ResidentMoveOutModal({ resident, onClose, onSaved }: Props) {
  const isHead = resident.representative || resident.relationship === 'HEAD'
  const [effectiveDate, setEffectiveDate] = useState(todayIsoVietnam())
  const [reason, setReason] = useState('')
  const [fields, setFields] = useState<{ effectiveDate?: string; reason?: string }>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const cancelBtn = useRef<HTMLButtonElement>(null)

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current || isHead) return

    const today = todayIsoVietnam()
    const next: { effectiveDate?: string; reason?: string } = {}
    if (!effectiveDate) {
      next.effectiveDate = 'Vui lòng nhập ngày hiệu lực.'
    } else if (effectiveDate > today) {
      next.effectiveDate = 'Ngày hiệu lực không được ở tương lai.'
    } else if (resident.householdMoveInDate && effectiveDate < resident.householdMoveInDate) {
      next.effectiveDate = `Ngày hiệu lực không được trước ngày hộ chuyển vào (${formatDate(resident.householdMoveInDate)}).`
    }

    if (!reason.trim()) {
      next.reason = 'Vui lòng nhập lý do rời hộ / qua đời.'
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
      const saved = await api<Resident>(`/residents/${resident.id}/move-out`, {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({
          effectiveDate,
          reason: reason.trim(),
        }),
      })
      onSaved(saved)
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không thể ghi nhận thành viên rời hộ.')
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <Modal open title={`Ghi nhận rời hộ / qua đời — ${resident.fullName}`} onClose={onClose} busy={busy} initialFocus={cancelBtn}>
      <form onSubmit={submit} noValidate aria-busy={busy}>
        <div className="resident-modal-context">
          <strong>{resident.fullName}</strong>
          <span>Căn hộ {resident.apartmentCode}</span>
          <span>Quan hệ: {resident.relationship === 'HEAD' ? 'Chủ hộ' : resident.relationship}</span>
        </div>

        {isHead ? (
          <p className="login-error" role="alert">
            Nhân khẩu đang giữ vai trò Chủ hộ (HEAD) nên không thể rời hộ trực tiếp tại đây. Vui lòng dùng chức năng{' '}
            <strong>Đổi chủ hộ</strong> (có tùy chọn cho chủ hộ cũ rời hộ) hoặc <strong>Xác nhận cả hộ chuyển đi</strong>.
          </p>
        ) : (
          <p className="ui-hint" role="note">
            Bản ghi nhân khẩu không bị xóa mà được đánh dấu đã rời hộ (`active = false`) và lưu kèm biến động cư trú để tra cứu lịch sử.
          </p>
        )}

        <div className="apartment-form-fields">
          <Input id="resident-moveout-date" label="Ngày hiệu lực" type="date" required
            min={resident.householdMoveInDate || undefined} max={todayIsoVietnam()}
            value={effectiveDate} disabled={busy || isHead} error={fields.effectiveDate}
            onChange={event => { setEffectiveDate(event.target.value); setFields(c => ({ ...c, effectiveDate: undefined })); setError('') }} />

          <div className="ui-field">
            <label htmlFor="resident-moveout-reason">Lý do rời hộ / qua đời *</label>
            <textarea id="resident-moveout-reason" className="ui-input" rows={3} required maxLength={500}
              disabled={busy || isHead} value={reason} aria-invalid={fields.reason ? true : undefined}
              placeholder="Ví dụ: Chuyển ra ở riêng, đi học/làm xa, hoặc đã qua đời..."
              onChange={event => { setReason(event.target.value); setFields(c => ({ ...c, reason: undefined })); setError('') }} />
            {fields.reason && <p className="field-error" role="alert">{fields.reason}</p>}
          </div>
        </div>

        {error && <p className="login-error" role="alert">{error}</p>}
        <div className="ui-modal-actions">
          <Button ref={cancelBtn} variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          {!isHead && (
            <Button type="submit" variant="danger" busy={busy} busyLabel="Đang ghi nhận…">
              Xác nhận rời hộ
            </Button>
          )}
        </div>
      </form>
    </Modal>
  )
}
