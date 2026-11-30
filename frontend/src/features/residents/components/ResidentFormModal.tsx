import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import type { Household } from '../../households/types'
import type { Gender, Resident, ResidentStatus } from '../types'

type Draft = {
  householdId: string
  fullName: string
  dateOfBirth: string
  gender: '' | Gender
  relationship: string
  phone: string
  nationalId: string
  email: string
  status: Exclude<ResidentStatus, 'MOVED_OUT'>
  note: string
}

type Props = {
  resident: Resident | null
  fixedHousehold?: { id: string; code: string; apartmentCode?: string | null }
  onClose: () => void
  onSaved: (resident: Resident) => void
}

function todayIsoVietnam(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date())
}

export function ResidentFormModal({ resident, fixedHousehold, onClose, onSaved }: Props) {
  const editing = !!resident
  const isRepresentative = !!resident?.representative
  const [households, setHouseholds] = useState<Household[]>([])
  const [loadingHouseholds, setLoadingHouseholds] = useState(!editing && !fixedHousehold)
  const [draft, setDraft] = useState<Draft>({
    householdId: resident?.householdId || fixedHousehold?.id || '',
    fullName: resident?.fullName || '',
    dateOfBirth: resident?.dateOfBirth || '',
    gender: resident?.gender || '',
    relationship: isRepresentative ? 'Chủ hộ' : resident?.relationship || '',
    phone: resident?.phone || '',
    nationalId: resident?.nationalId || '',
    email: resident?.email || '',
    status: resident && resident.status !== 'MOVED_OUT' ? resident.status : 'RESIDING',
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
    api<{ items: Household[] }>('/households?status=ACTIVE&size=100&sort=code,asc', { signal: controller.signal })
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
    const relationship = isRepresentative ? 'Chủ hộ' : draft.relationship.trim()
    const phone = draft.phone.trim()
    const nationalId = draft.nationalId.trim()
    const email = draft.email.trim()
    const note = draft.note.trim()

    if (!editing && !draft.householdId) next.householdId = 'Vui lòng chọn hộ gia đình.'
    if (!fullName || fullName.length > 120) next.fullName = 'Họ và tên cần từ 1 đến 120 ký tự.'
    if (!relationship || relationship.length > 60) next.relationship = 'Quan hệ với người đại diện cần từ 1 đến 60 ký tự.'
    if (draft.dateOfBirth && draft.dateOfBirth > todayIsoVietnam()) next.dateOfBirth = 'Ngày sinh không được ở tương lai.'
    if (phone && !/^\+?[0-9]{7,15}$/.test(phone)) next.phone = 'Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'
    if (nationalId && !/^[A-Za-z0-9]{8,20}$/.test(nationalId)) next.nationalId = 'Số CCCD/định danh gồm 8–20 ký tự chữ hoặc số.'
    if (email && (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email))) next.email = 'Email chưa hợp lệ.'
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
        dateOfBirth: draft.dateOfBirth || null,
        gender: draft.gender || null,
        relationship,
        phone: phone || null,
        nationalId: nationalId || null,
        email: email || null,
        status: draft.status,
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
      setError(cause instanceof Error ? cause.message : 'Không lưu được cư dân. Vui lòng thử lại.')
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <Modal open title={editing ? 'Sửa thông tin cư dân' : 'Thêm thành viên hộ gia đình'} onClose={onClose} busy={busy} initialFocus={firstInput}>
      <form id="resident-form" onSubmit={submit} noValidate aria-busy={busy}>
        <div className="apartment-form-fields">
          {editing ? (
            <div className="ui-field">
              <label htmlFor="resident-household-display">Hộ gia đình</label>
              <input id="resident-household-display" className="ui-input" readOnly
                value={resident.householdCode ? `${resident.householdCode}${resident.apartmentCode ? ` — Căn ${resident.apartmentCode}` : ''}` : 'Chưa gắn hộ'} />
              <p className="ui-hint">Không thể chuyển hộ gia đình trong biểu mẫu hồ sơ thông thường.</p>
            </div>
          ) : fixedHousehold ? (
            <div className="ui-field">
              <label htmlFor="resident-household-display">Hộ gia đình</label>
              <input id="resident-household-display" className="ui-input" readOnly
                value={`${fixedHousehold.code}${fixedHousehold.apartmentCode ? ` — Căn ${fixedHousehold.apartmentCode}` : ''}`} />
            </div>
          ) : (
            <div className="ui-field">
              <label htmlFor="resident-householdId">Hộ gia đình</label>
              <select id="resident-householdId" className="ui-input" disabled={busy || loadingHouseholds}
                value={draft.householdId} aria-invalid={fields.householdId ? true : undefined}
                onChange={event => change('householdId', event.target.value)}>
                <option value="">{loadingHouseholds ? 'Đang tải hộ gia đình…' : '-- Chọn hộ gia đình --'}</option>
                {households.map(item => (
                  <option key={item.id} value={item.id}>
                    {item.code}{item.apartment ? ` — Căn ${item.apartment.code}` : ''}{item.representative ? ` (${item.representative.fullName})` : ''}
                  </option>
                ))}
              </select>
              {fields.householdId && <p className="field-error" role="alert">{fields.householdId}</p>}
            </div>
          )}

          <Input id="resident-fullName" ref={firstInput} label="Họ và tên" value={draft.fullName}
            required maxLength={120} disabled={busy} error={fields.fullName}
            onChange={event => change('fullName', event.target.value)} />

          <div className="apartment-form-row">
            <Input id="resident-dateOfBirth" label="Ngày sinh" type="date" value={draft.dateOfBirth}
              max={todayIsoVietnam()} disabled={busy} error={fields.dateOfBirth}
              onChange={event => change('dateOfBirth', event.target.value)} />
            <div className="ui-field">
              <label htmlFor="resident-gender">Giới tính</label>
              <select id="resident-gender" className="ui-input" disabled={busy} value={draft.gender}
                onChange={event => change('gender', event.target.value as Draft['gender'])}>
                <option value="">Chưa xác định</option>
                <option value="MALE">Nam</option>
                <option value="FEMALE">Nữ</option>
                <option value="OTHER">Khác</option>
              </select>
            </div>
          </div>

          <div className="apartment-form-row">
            <Input id="resident-relationship" label="Quan hệ với người đại diện" value={draft.relationship}
              required maxLength={60} readOnly={isRepresentative} disabled={busy} error={fields.relationship}
              placeholder="Ví dụ: Vợ, Con, Thành viên"
              hint={isRepresentative ? 'Người đại diện giữ vai trò Chủ hộ.' : undefined}
              onChange={event => change('relationship', event.target.value)} />
            <div className="ui-field">
              <label htmlFor="resident-status">Trạng thái cư trú</label>
              <select id="resident-status" className="ui-input" disabled={busy} value={draft.status}
                onChange={event => change('status', event.target.value as Draft['status'])}>
                <option value="RESIDING">Thường trú</option>
                <option value="TEMPORARY_RESIDENT">Tạm trú</option>
                <option value="TEMPORARY_ABSENT">Tạm vắng</option>
              </select>
            </div>
          </div>

          <div className="apartment-form-row">
            <Input id="resident-phone" label="Số điện thoại" type="tel" value={draft.phone}
              maxLength={20} disabled={busy} error={fields.phone}
              hint="Tùy chọn — không bắt buộc với trẻ nhỏ."
              onChange={event => change('phone', event.target.value)} />
            <Input id="resident-nationalId" label="Số CCCD / Định danh" value={draft.nationalId}
              maxLength={20} disabled={busy} error={fields.nationalId}
              hint="Tùy chọn — không bắt buộc với trẻ nhỏ."
              onChange={event => change('nationalId', event.target.value)} />
          </div>

          <Input id="resident-email" label="Email" type="email" value={draft.email}
            maxLength={254} disabled={busy} error={fields.email}
            onChange={event => change('email', event.target.value)} />

          <Input id="resident-note" label="Ghi chú" value={draft.note}
            maxLength={255} disabled={busy} error={fields.note}
            onChange={event => change('note', event.target.value)} />
        </div>

        {error && <p className="login-error" role="alert">{error}</p>}
        <div className="ui-modal-actions">
          <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          <Button type="submit" busy={busy} busyLabel="Đang lưu…">{editing ? 'Lưu thay đổi' : 'Thêm cư dân'}</Button>
        </div>
      </form>
    </Modal>
  )
}
