import { SelectControl } from '../../../components/ui/SelectControl'
import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import type { Household } from '../../households/types'
import { todayIsoVietnam } from '../types'
import type { Gender, Resident } from '../types'

type Draft = {
  householdId: string
  fullName: string
  birthDate: string
  gender: '' | Gender
  relationship: string
  phone: string
  identityNumber: string
  note: string
}

type Props = {
  resident: Resident | null
  fixedHousehold?: { id: string; label: string; apartmentCode?: string | null }
  onClose: () => void
  onSaved: (resident: Resident) => void
}

export function ResidentFormModal({ resident, fixedHousehold, onClose, onSaved }: Props) {
  const editing = !!resident
  const isRepresentative = !!resident?.representative
  const [households, setHouseholds] = useState<Household[]>([])
  const [loadingHouseholds, setLoadingHouseholds] = useState(!editing && !fixedHousehold)
  const [draft, setDraft] = useState<Draft>({
    householdId: resident?.householdId || fixedHousehold?.id || '',
    fullName: resident?.fullName || '',
    birthDate: resident?.birthDate || '',
    gender: resident?.gender || '',
    relationship: isRepresentative ? 'HEAD' : resident?.relationship || '',
    phone: resident?.phone || '',
    identityNumber: resident?.identityNumber || '',
    note: resident?.note || '',
  })
  const [fields, setFields] = useState<Partial<Record<keyof Draft, string>>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const firstInput = useRef<HTMLInputElement>(null)

  useEffect(() => {
    if (editing || fixedHousehold) return
    const controller = new AbortController()
    setLoadingHouseholds(true)
    api<{ items: Household[] }>('/households?active=true&size=100&sort=moveInDate,desc', { signal: controller.signal })
      .then(result => {
        if (!controller.signal.aborted) {
          setHouseholds(result.items)
          if (result.items.length === 1) {
            setDraft(current => current.householdId ? current : { ...current, householdId: result.items[0].id })
          }
        }
      })
      .catch(cause => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách hộ gia đình.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoadingHouseholds(false) })
    return () => controller.abort()
  }, [editing, fixedHousehold])

  function change<K extends keyof Draft>(field: K, value: Draft[K]) {
    setDraft(current => ({ ...current, [field]: value }))
    setFields(current => ({ ...current, [field]: undefined }))
    setError('')
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return

    const next: Partial<Record<keyof Draft, string>> = {}
    const fullName = draft.fullName.trim()
    const relationship = isRepresentative ? 'HEAD' : draft.relationship.trim()
    const phone = draft.phone.trim()
    const identityNumber = draft.identityNumber.trim()
    const note = draft.note.trim()

    if (!editing && !draft.householdId) next.householdId = 'Vui lòng chọn hộ gia đình.'
    if (!fullName || fullName.length > 120) next.fullName = 'Họ và tên cần từ 1 đến 120 ký tự.'
    if (!draft.birthDate) {
      next.birthDate = 'Vui lòng nhập ngày sinh.'
    } else if (draft.birthDate > todayIsoVietnam()) {
      next.birthDate = 'Ngày sinh không được ở tương lai.'
    }
    if (!draft.gender) next.gender = 'Vui lòng chọn giới tính.'
    if (!relationship || relationship.length > 60) {
      next.relationship = 'Quan hệ với chủ hộ cần từ 1 đến 60 ký tự.'
    } else if (!isRepresentative && relationship.toUpperCase() === 'HEAD') {
      next.relationship = 'Không gán trực tiếp quan hệ HEAD; hãy dùng chức năng Đổi chủ hộ.'
    }
    if (phone && !/^\+?[0-9]{7,15}$/.test(phone)) next.phone = 'Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'
    if (!/^[0-9]{12}$/.test(identityNumber)) {
      next.identityNumber = 'Số định danh phải gồm đúng 12 chữ số.'
    }
    if (note.length > 255) next.note = 'Ghi chú tối đa 255 ký tự.'

    setFields(next)
    setError('')
    const first = (Object.keys(next) as (keyof Draft)[])[0]
    if (first) {
      document.getElementById('resident-' + first)?.focus()
      return
    }

    pending.current = true
    setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const payload = {
        ...(editing ? {} : { householdId: Number(draft.householdId) }),
        fullName,
        birthDate: draft.birthDate,
        gender: draft.gender,
        relationship,
        phone: phone || null,
        identityNumber: identityNumber || null,
        note: note || null,
      }
      const saved = await api<Resident>(editing ? `/residents/${resident.id}` : '/residents', {
        method: editing ? 'PUT' : 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify(payload),
      })
      onSaved(saved)
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không lưu được nhân khẩu. Vui lòng thử lại.')
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <Modal open title={editing ? 'Sửa thông tin nhân khẩu' : 'Thêm thành viên hộ gia đình'} onClose={onClose} busy={busy} initialFocus={firstInput}>
      <form id="resident-form" onSubmit={submit} noValidate aria-busy={busy}>
        <div className="apartment-form-fields">
          {editing ? (
            <div className="ui-field">
              <label htmlFor="resident-household-display">Hộ gia đình</label>
              <input id="resident-household-display" className="ui-input" readOnly
                value={resident.apartmentCode ? `Căn ${resident.apartmentCode} (Hộ #${resident.householdId})` : `Hộ #${resident.householdId}`} />
              <p className="ui-hint">Không thể chuyển hộ gia đình trong biểu mẫu hồ sơ thông thường.</p>
            </div>
          ) : fixedHousehold ? (
            <div className="ui-field">
              <label htmlFor="resident-household-display">Hộ gia đình</label>
              <input id="resident-household-display" className="ui-input" readOnly
                value={fixedHousehold.apartmentCode ? `${fixedHousehold.label} — Căn ${fixedHousehold.apartmentCode}` : fixedHousehold.label} />
            </div>
          ) : (
            <div className="ui-field">
              <label htmlFor="resident-householdId">Hộ gia đình *</label>
              <SelectControl id="resident-householdId" className="ui-input" disabled={busy || loadingHouseholds}
                value={draft.householdId} aria-invalid={fields.householdId ? true : undefined}
                onChange={event => change('householdId', event.target.value)}>
                <option value="">{loadingHouseholds ? 'Đang tải hộ gia đình…' : '-- Chọn hộ gia đình đang cư trú --'}</option>
                {households.map(item => (
                  <option key={item.id} value={item.id}>
                    Căn {item.apartment.code}{item.representative ? ` — ${item.representative.fullName}` : ''}
                  </option>
                ))}
              </SelectControl>
              {fields.householdId && <p className="field-error" role="alert">{fields.householdId}</p>}
            </div>
          )}

          <Input id="resident-fullName" ref={firstInput} label="Họ và tên *" value={draft.fullName}
            required maxLength={120} disabled={busy} error={fields.fullName}
            onChange={event => change('fullName', event.target.value)} />

          <div className="apartment-form-row">
            <Input id="resident-birthDate" label="Ngày sinh *" type="date" required value={draft.birthDate}
              max={todayIsoVietnam()} disabled={busy} error={fields.birthDate}
              onChange={event => change('birthDate', event.target.value)} />
            <div className="ui-field">
              <label htmlFor="resident-gender">Giới tính *</label>
              <SelectControl id="resident-gender" className="ui-input" required disabled={busy} value={draft.gender}
                aria-invalid={fields.gender ? true : undefined}
                onChange={event => change('gender', event.target.value as Draft['gender'])}>
                <option value="">-- Chọn giới tính --</option>
                <option value="MALE">Nam</option>
                <option value="FEMALE">Nữ</option>
                <option value="OTHER">Khác</option>
              </SelectControl>
              {fields.gender && <p className="field-error" role="alert">{fields.gender}</p>}
            </div>
          </div>

          <Input id="resident-relationship" label="Quan hệ với chủ hộ *" value={draft.relationship}
            required maxLength={60} readOnly={isRepresentative} disabled={busy} error={fields.relationship}
            placeholder="Ví dụ: Vợ, Con, Cha, Mẹ, Thành viên"
            hint={isRepresentative ? 'Chủ hộ hiện tại giữ vai trò HEAD. Dùng Đổi chủ hộ để thay đổi.' : undefined}
            onChange={event => change('relationship', event.target.value)} />

          <div className="apartment-form-row">
            <Input id="resident-phone" label="Số điện thoại" type="tel" value={draft.phone}
              maxLength={20} disabled={busy} error={fields.phone}
              hint="Tùy chọn — không bắt buộc với trẻ nhỏ."
              onChange={event => change('phone', event.target.value)} />
            <Input id="resident-identityNumber" label="Số CCCD / Định danh" value={draft.identityNumber}
              maxLength={20} disabled={busy} error={fields.identityNumber}
              hint="Tùy chọn — duy nhất trong tập nhân khẩu đang hoạt động."
              onChange={event => change('identityNumber', event.target.value)} />
          </div>

          <Input id="resident-note" label="Ghi chú" value={draft.note}
            maxLength={255} disabled={busy} error={fields.note}
            onChange={event => change('note', event.target.value)} />
        </div>

        {error && <p className="login-error" role="alert">{error}</p>}
        <div className="ui-modal-actions">
          <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          <Button type="submit" busy={busy} busyLabel="Đang lưu…">{editing ? 'Lưu thay đổi' : 'Thêm nhân khẩu'}</Button>
        </div>
      </form>
    </Modal>
  )
}
