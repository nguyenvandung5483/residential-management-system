import { AppIcon } from '../../../components/ui/AppIcon'
import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import { householdTitle } from '../types'
import type { Household, HouseholdDetail } from '../types'

type Props = {
  household: Household
  onClose: () => void
  onSaved: (household: HouseholdDetail) => void
}

export function HouseholdEditModal({ household, onClose, onSaved }: Props) {
  const [moveInDate, setMoveInDate] = useState(household.moveInDate || '')
  const [note, setNote] = useState(household.note || '')
  const [fields, setFields] = useState<{ moveInDate?: string; note?: string }>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const firstInput = useRef<HTMLInputElement>(null)

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return
    const next: { moveInDate?: string; note?: string } = {}
    if (!moveInDate) next.moveInDate = 'Vui lòng nhập ngày chuyển vào.'
    if (note.trim().length > 255) next.note = 'Ghi chú tối đa 255 ký tự.'
    setFields(next)
    setError('')
    if (Object.keys(next).length) return

    pending.current = true
    setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const updated = await api<HouseholdDetail>(`/households/${household.id}`, {
        method: 'PUT',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({
          moveInDate,
          note: note.trim() || null,
        }),
      })
      onSaved(updated)
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không cập nhật được hộ gia đình.')
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <Modal open title={`Sửa thông tin — ${householdTitle(household)}`} onClose={onClose} busy={busy} initialFocus={firstInput}>
      <form id="household-edit-form" onSubmit={submit} noValidate aria-busy={busy}>
        <div className="apartment-form-fields">
          <div className="apartment-form-row">
            <Input id="household-edit-apartment" label="Căn hộ" value={`${household.apartment.code} (Tầng ${household.apartment.floor})`} readOnly />
            <Input id="household-edit-head" label="Chủ hộ hiện tại" value={household.representative?.fullName || 'Chưa ghi nhận'} readOnly />
          </div>
          <p className="ui-hint">Mỗi bản ghi hộ đại diện cho một đợt cư trú tại căn hộ. Thao tác kết thúc cư trú dùng nút “Xác nhận cả hộ chuyển đi”.</p>
          <Input id="household-edit-moveInDate" ref={firstInput} label="Ngày chuyển vào" type="date" required
            value={moveInDate} disabled={busy} error={fields.moveInDate}
            onChange={event => { setMoveInDate(event.target.value); setFields(c => ({ ...c, moveInDate: undefined })); setError('') }} />
          <Input id="household-edit-note" label="Ghi chú" value={note} maxLength={255}
            disabled={busy} error={fields.note}
            onChange={event => { setNote(event.target.value); setFields(c => ({ ...c, note: undefined })); setError('') }} />
        </div>
        {error && <p className="login-error" role="alert">{error}</p>}
        <div className="ui-modal-actions">
          <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          <Button type="submit" busy={busy} busyLabel="Đang lưu…"><AppIcon name="save" />Lưu thay đổi</Button>
        </div>
      </form>
    </Modal>
  )
}
