import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { formatArea } from '../../../lib/format'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import type { Gender, ResidentStatus } from '../../residents/types'
import type { ApartmentCandidate, HouseholdDetail } from '../types'

type RepDraft = {
  fullName: string
  dateOfBirth: string
  gender: '' | Gender
  phone: string
  nationalId: string
  email: string
  status: Exclude<ResidentStatus, 'MOVED_OUT'>
  note: string
}

type Props = {
  initialApartmentId?: string
  onClose: () => void
  onCreated: (household: HouseholdDetail) => void
}

function todayIsoVietnam(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date())
}

export function HouseholdCreateModal({ initialApartmentId = '', onClose, onCreated }: Props) {
  const [candidates, setCandidates] = useState<ApartmentCandidate[]>([])
  const [loadingApartments, setLoadingApartments] = useState(true)
  const [apartmentId, setApartmentId] = useState(initialApartmentId)
  const [moveInDate, setMoveInDate] = useState('')
  const [note, setNote] = useState('')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [rep, setRep] = useState<RepDraft>({
    fullName: '',
    dateOfBirth: '',
    gender: '',
    phone: '',
    nationalId: '',
    email: '',
    status: 'RESIDING',
    note: '',
  })
  const [repTouched, setRepTouched] = useState(false)
  const [fields, setFields] = useState<Record<string, string | undefined>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const firstFocus = useRef<HTMLSelectElement>(null)

  useEffect(() => {
    const controller = new AbortController()
    setLoadingApartments(true)
    api<{ items: ApartmentCandidate[] }>('/household-intake/apartment-candidates', { signal: controller.signal })
      .then(result => {
        if (!controller.signal.aborted) {
          setCandidates(result.items)
          const chosenId = initialApartmentId && result.items.some(item => item.id === initialApartmentId)
            ? initialApartmentId
            : result.items.length === 1 ? result.items[0].id : ''
          if (chosenId) {
            setApartmentId(chosenId)
            const apt = result.items.find(item => item.id === chosenId)
            if (apt?.owner && !repTouched) {
              setRep(current => ({
                ...current,
                fullName: apt.owner?.fullName || '',
                phone: apt.owner?.phone || '',
                email: apt.owner?.email || '',
              }))
            }
          }
        }
      })
      .catch(cause => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách căn hộ trống.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoadingApartments(false) })
    return () => controller.abort()
  }, [initialApartmentId])

  const selectedApartment = candidates.find(item => item.id === apartmentId) || null

  function selectApartment(nextId: string) {
    setApartmentId(nextId)
    setFields(current => ({ ...current, apartmentId: undefined }))
    setError('')
    const apt = candidates.find(item => item.id === nextId)
    if (apt?.owner && !repTouched) {
      setRep(current => ({
        ...current,
        fullName: apt.owner?.fullName || '',
        phone: apt.owner?.phone || '',
        email: apt.owner?.email || '',
      }))
    }
  }

  function applyOwnerSuggestion() {
    if (!selectedApartment?.owner) return
    setRep(current => ({
      ...current,
      fullName: selectedApartment.owner?.fullName || '',
      phone: selectedApartment.owner?.phone || '',
      email: selectedApartment.owner?.email || '',
    }))
    setRepTouched(false)
    setFields(current => ({ ...current, 'representative.fullName': undefined, 'representative.phone': undefined, 'representative.email': undefined }))
  }

  function changeRep<K extends keyof RepDraft>(field: K, value: RepDraft[K]) {
    setRepTouched(true)
    setRep(current => ({ ...current, [field]: value }))
    setFields(current => ({ ...current, [`representative.${field}`]: undefined }))
    setError('')
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return

    const next: Record<string, string> = {}
    const fullName = rep.fullName.trim()
    const phone = rep.phone.trim()
    const nationalId = rep.nationalId.trim()
    const email = rep.email.trim()
    const repNote = rep.note.trim()
    const householdNote = note.trim()

    if (!/^[A-Za-z0-9._-]{3,64}$/.test(username.trim())) next['account.username'] = 'Tên đăng nhập gồm 3–64 chữ, số hoặc dấu . _ -.'
    if (password.length < 6 || new TextEncoder().encode(password).length > 72) next['account.password'] = 'Mật khẩu từ 6 ký tự, tối đa 72 byte UTF-8.'
    if (!apartmentId) next.apartmentId = 'Vui lòng chọn căn hộ trống đang hoạt động.'
    if (householdNote.length > 255) next.note = 'Ghi chú tối đa 255 ký tự.'
    if (!fullName || fullName.length > 120) next['representative.fullName'] = 'Họ tên người đại diện cần từ 1 đến 120 ký tự.'
    if (rep.dateOfBirth && rep.dateOfBirth > todayIsoVietnam()) next['representative.dateOfBirth'] = 'Ngày sinh không được ở tương lai.'
    if (phone && !/^\+?[0-9]{7,15}$/.test(phone)) next['representative.phone'] = 'Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'
    if (nationalId && !/^[A-Za-z0-9]{8,20}$/.test(nationalId)) next['representative.nationalId'] = 'Số CCCD/định danh gồm 8–20 ký tự chữ hoặc số.'
    if (email && (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email))) next['representative.email'] = 'Email chưa hợp lệ.'
    if (repNote.length > 255) next['representative.note'] = 'Ghi chú tối đa 255 ký tự.'

    setFields(next)
    setError('')
    const firstKey = Object.keys(next)[0]
    if (firstKey) {
      document.getElementById('household-' + firstKey.replace('.', '-'))?.focus()
      return
    }

    pending.current = true
    setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const created = await api<HouseholdDetail>('/household-intake', {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({
          apartmentId: Number(apartmentId),
          moveInDate: moveInDate || null,
          note: householdNote || null,
          account: { username: username.trim(), password, email: email || null },
          representative: {
            fullName,
            dateOfBirth: rep.dateOfBirth || null,
            gender: rep.gender || null,
            phone: phone || null,
            nationalId: nationalId || null,
            status: rep.status,
            note: repNote || null,
          },
        }),
      })
      onCreated(created)
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không tạo được hộ gia đình. Vui lòng thử lại.')
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <Modal open title="Tạo hộ gia đình" onClose={onClose} busy={busy} initialFocus={firstFocus}>
      <form id="household-create-form" onSubmit={submit} noValidate aria-busy={busy}>
        <div className="apartment-form-fields">
          <p className="ui-hint">Mã hộ gia đình được cấp tự động (ví dụ HG-000001). Hệ thống tạo tài khoản cư dân, hộ và nhân khẩu chủ hộ trong cùng giao dịch. Email lưu ở tài khoản, số điện thoại lưu ở nhân khẩu.</p>

          <div className="ui-field">
            <label htmlFor="household-apartmentId">Căn hộ</label>
            <select id="household-apartmentId" ref={firstFocus} className="ui-input"
              disabled={busy || loadingApartments} value={apartmentId}
              aria-invalid={fields.apartmentId ? true : undefined}
              onChange={event => selectApartment(event.target.value)}>
              <option value="">{loadingApartments ? 'Đang tải căn hộ trống…' : '-- Chọn căn hộ trống đang hoạt động --'}</option>
              {candidates.map(item => (
                <option key={item.id} value={item.id}>
                  {item.code} — Tầng {item.floor} ({formatArea(item.area)}){item.owner ? ` · Chủ hộ: ${item.owner.fullName}` : ''}
                </option>
              ))}
            </select>
            {fields.apartmentId && <p className="field-error" role="alert">{fields.apartmentId}</p>}
            {!loadingApartments && !candidates.length && (
              <p className="ui-hint">Không có căn hộ trống đang hoạt động. Tạo căn hộ mới hoặc kiểm tra danh sách căn hộ.</p>
            )}
          </div>

          <div className="apartment-form-row">
            <Input id="household-moveInDate" label="Ngày chuyển vào" type="date" value={moveInDate}
              disabled={busy} error={fields.moveInDate}
              onChange={event => { setMoveInDate(event.target.value); setError('') }} />
            <Input id="household-note" label="Ghi chú hộ" value={note} maxLength={255}
              disabled={busy} error={fields.note}
              onChange={event => { setNote(event.target.value); setFields(c => ({ ...c, note: undefined })); setError('') }} />
          </div>

          <fieldset className="apartment-payer-fields">
            <legend>Tài khoản chủ hộ</legend>
            <Input id="household-account-username" label="Tên đăng nhập chủ hộ" value={username} required maxLength={64} disabled={busy} error={fields['account.username']} onChange={event => setUsername(event.target.value)} />
            <Input id="household-account-password" label="Mật khẩu khởi tạo" type="password" autoComplete="new-password" value={password} required disabled={busy} error={fields['account.password']} onChange={event => setPassword(event.target.value)} />
          </fieldset>
          <fieldset className="apartment-payer-fields">
            <legend>Người đại diện hộ gia đình</legend>
            {selectedApartment?.owner && (
              <div className="household-owner-hint" role="status">
                <p className="ui-hint">
                  Căn hộ gắn tài khoản Chủ hộ <strong>{selectedApartment.owner.fullName}</strong> ({selectedApartment.owner.username}).
                  Thông tin được gợi ý vào biểu mẫu và lưu độc lập trong hồ sơ cư dân.
                </p>
                <Button variant="secondary" disabled={busy} onClick={applyOwnerSuggestion}>Điền lại từ tài khoản chủ hộ</Button>
              </div>
            )}

            <Input id="household-representative-fullName" label="Họ và tên người đại diện" value={rep.fullName}
              required maxLength={120} disabled={busy} error={fields['representative.fullName']}
              onChange={event => changeRep('fullName', event.target.value)} />

            <div className="apartment-form-row">
              <Input id="household-representative-dateOfBirth" label="Ngày sinh" type="date" value={rep.dateOfBirth}
                max={todayIsoVietnam()} disabled={busy} error={fields['representative.dateOfBirth']}
                onChange={event => changeRep('dateOfBirth', event.target.value)} />
              <div className="ui-field">
                <label htmlFor="household-representative-gender">Giới tính</label>
                <select id="household-representative-gender" className="ui-input" disabled={busy} value={rep.gender}
                  onChange={event => changeRep('gender', event.target.value as RepDraft['gender'])}>
                  <option value="">Chưa xác định</option>
                  <option value="MALE">Nam</option>
                  <option value="FEMALE">Nữ</option>
                  <option value="OTHER">Khác</option>
                </select>
              </div>
            </div>

            <div className="apartment-form-row">
              <Input id="household-representative-phone" label="Số điện thoại" type="tel" value={rep.phone}
                maxLength={20} disabled={busy} error={fields['representative.phone']}
                onChange={event => changeRep('phone', event.target.value)} />
              <Input id="household-representative-nationalId" label="Số CCCD / Định danh" value={rep.nationalId}
                maxLength={20} disabled={busy} error={fields['representative.nationalId']}
                onChange={event => changeRep('nationalId', event.target.value)} />
            </div>

            <div className="apartment-form-row">
              <Input id="household-representative-email" label="Email tài khoản chủ hộ" type="email" value={rep.email}
                maxLength={254} disabled={busy} error={fields['account.email'] || fields['representative.email']}
                onChange={event => changeRep('email', event.target.value)} />
              <div className="ui-field">
                <label htmlFor="household-representative-status">Trạng thái cư trú</label>
                <select id="household-representative-status" className="ui-input" disabled={busy} value={rep.status}
                  onChange={event => changeRep('status', event.target.value as RepDraft['status'])}>
                  <option value="RESIDING">Thường trú</option>
                  <option value="TEMPORARY_RESIDENT">Tạm trú</option>
                  <option value="TEMPORARY_ABSENT">Tạm vắng</option>
                </select>
              </div>
            </div>

            <Input id="household-representative-note" label="Ghi chú cư dân" value={rep.note}
              maxLength={255} disabled={busy} error={fields['representative.note']}
              onChange={event => changeRep('note', event.target.value)} />
          </fieldset>
        </div>

        {error && <p className="login-error" role="alert">{error}</p>}
        <div className="ui-modal-actions">
          <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          <Button type="submit" busy={busy} busyLabel="Đang tạo hộ…" disabled={loadingApartments || !candidates.length}>Tạo hộ gia đình</Button>
        </div>
      </form>
    </Modal>
  )
}
