import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { formatArea } from '../../../lib/format'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import { todayIsoVietnam } from '../../residents/types'
import type { Gender } from '../../residents/types'
import type { ApartmentCandidate, HouseholdDetail } from '../types'

type RepDraft = {
  fullName: string
  birthDate: string
  gender: '' | Gender
  phone: string
  identityNumber: string
  email: string
  note: string
}

type Props = {
  initialApartmentId?: string
  initialApartmentCode?: string
  onClose: () => void
  onCreated: (household: HouseholdDetail) => void
}

export function HouseholdCreateModal({ initialApartmentId = '', initialApartmentCode, onClose, onCreated }: Props) {
  const [candidates, setCandidates] = useState<ApartmentCandidate[]>([])
  const [loadingApartments, setLoadingApartments] = useState(true)
  const [apartmentId, setApartmentId] = useState(initialApartmentId)
  const [moveInDate, setMoveInDate] = useState('')
  const [note, setNote] = useState('')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [rep, setRep] = useState<RepDraft>({
    fullName: '',
    birthDate: '',
    gender: '',
    phone: '',
    identityNumber: '',
    email: '',
    note: '',
  })
  const [fields, setFields] = useState<Record<string, string | undefined>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const pending = useRef(false)
  const firstFocus = useRef<HTMLSelectElement>(null)

  useEffect(() => {
    const controller = new AbortController()
    setLoadingApartments(true)
    api<{ items: ApartmentCandidate[] }>(
      '/household-intake/apartment-candidates' + (initialApartmentCode ? '?q=' + encodeURIComponent(initialApartmentCode) : ''),
      { signal: controller.signal },
    )
      .then(result => {
        if (!controller.signal.aborted) {
          setCandidates(result.items)
          const chosenId = initialApartmentId
            ? result.items.some(item => item.id === initialApartmentId) ? initialApartmentId : ''
            : result.items.length === 1 ? result.items[0].id : ''
          setApartmentId(chosenId)
          if (initialApartmentId && !chosenId) {
            setError('Căn hộ đã chọn không còn trong danh sách căn hộ trống. Vui lòng đóng biểu mẫu và tải lại danh sách.')
          }
        }
      })
      .catch(cause => {
        if (!controller.signal.aborted) setError(cause instanceof Error ? cause.message : 'Không tải được danh sách căn hộ trống.')
      })
      .finally(() => { if (!controller.signal.aborted) setLoadingApartments(false) })
    return () => controller.abort()
  }, [initialApartmentId, initialApartmentCode])

  function selectApartment(nextId: string) {
    setApartmentId(nextId)
    setFields(current => ({ ...current, apartmentId: undefined }))
    setError('')
  }

  function changeRep<K extends keyof RepDraft>(field: K, value: RepDraft[K]) {
    setRep(current => ({ ...current, [field]: value }))
    setFields(current => ({ ...current, [`representative.${field}`]: undefined, ...(field === 'email' ? { 'account.email': undefined } : {}) }))
    setError('')
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return

    const next: Record<string, string> = {}
    const today = todayIsoVietnam()
    if (!moveInDate) next.moveInDate = 'Vui lòng nhập ngày chuyển vào.'
    const fullName = rep.fullName.trim()
    const phone = rep.phone.trim()
    const identityNumber = rep.identityNumber.trim()
    const email = rep.email.trim()
    const repNote = rep.note.trim()
    const householdNote = note.trim()

    if (!/^[A-Za-z0-9][A-Za-z0-9._-]{2,63}$/.test(username.trim())) {
      next['account.username'] = 'Tên đăng nhập gồm 3–64 chữ, số hoặc dấu . _ -; bắt đầu bằng chữ hoặc số.'
    }
    if (password.length < 6 || !password.trim() || new TextEncoder().encode(password).length > 72) {
      next['account.password'] = 'Mật khẩu từ 6 ký tự, tối đa 72 byte UTF-8 và không chỉ gồm khoảng trắng.'
    }
    if (!apartmentId) next.apartmentId = 'Vui lòng chọn căn hộ trống đang hoạt động.'
    if (householdNote.length > 255) next.note = 'Ghi chú tối đa 255 ký tự.'
    if (!fullName || fullName.length > 120) next['representative.fullName'] = 'Họ tên chủ hộ cần từ 1 đến 120 ký tự.'
    if (!rep.birthDate) next['representative.birthDate'] = 'Vui lòng nhập ngày sinh chủ hộ.'
    else if (rep.birthDate > today) next['representative.birthDate'] = 'Ngày sinh không được ở tương lai.'
    if (!rep.gender) next['representative.gender'] = 'Vui lòng chọn giới tính chủ hộ.'
    if (phone && !/^\+?[0-9]{7,15}$/.test(phone)) next['representative.phone'] = 'Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'
    if (identityNumber && !/^[A-Za-z0-9]{8,20}$/.test(identityNumber)) next['representative.identityNumber'] = 'Số CCCD/định danh gồm 8–20 ký tự chữ hoặc số.'
    if (email && (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email))) next['account.email'] = 'Email chưa hợp lệ.'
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
          moveInDate,
          note: householdNote || null,
          account: { username: username.trim(), password, email: email || null },
          representative: {
            fullName,
            birthDate: rep.birthDate,
            gender: rep.gender,
            phone: phone || null,
            identityNumber: identityNumber || null,
            note: repNote || null,
          },
        }),
      })
      onCreated(created)
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không tiếp nhận được hộ gia đình. Vui lòng thử lại.')
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <Modal open title="Tiếp nhận hộ gia đình mới" onClose={onClose} busy={busy} initialFocus={firstFocus}>
      <form id="household-create-form" onSubmit={submit} noValidate aria-busy={busy}>
        <div className="apartment-form-fields">
          <p className="ui-hint">Hệ thống tạo đồng thời tài khoản cư dân, đợt cư trú của hộ tại căn hộ và nhân khẩu chủ hộ (HEAD) kèm lịch sử chuyển đến. Email lưu ở tài khoản; số điện thoại lưu ở nhân khẩu.</p>

          <div className="ui-field">
            <label htmlFor="household-apartmentId">Căn hộ</label>
            <select id="household-apartmentId" ref={firstFocus} className="ui-input"
              disabled={busy || loadingApartments || !!initialApartmentCode} value={apartmentId}
              aria-invalid={fields.apartmentId ? true : undefined}
              onChange={event => selectApartment(event.target.value)}>
              <option value="">{loadingApartments ? 'Đang tải căn hộ trống…' : '-- Chọn căn hộ trống --'}</option>
              {candidates.map(item => (
                <option key={item.id} value={item.id}>
                  {item.code} — Tầng {item.floor} ({formatArea(item.area)})
                </option>
              ))}
            </select>
            {fields.apartmentId && <p className="field-error" role="alert">{fields.apartmentId}</p>}
            {!loadingApartments && !candidates.length && (
              <p className="ui-hint">Không có căn hộ trống. Tạo căn hộ mới hoặc kiểm tra danh sách căn hộ.</p>
            )}
          </div>

          <div className="apartment-form-row">
            <Input id="household-moveInDate" label="Ngày chuyển vào" type="date" required value={moveInDate}
              disabled={busy} error={fields.moveInDate}
              onChange={event => { setMoveInDate(event.target.value); setFields(c => ({ ...c, moveInDate: undefined })); setError('') }} />
            <Input id="household-note" label="Ghi chú hộ" value={note} maxLength={255}
              disabled={busy} error={fields.note}
              onChange={event => { setNote(event.target.value); setFields(c => ({ ...c, note: undefined })); setError('') }} />
          </div>

          <fieldset className="apartment-payer-fields">
            <legend>Tài khoản chủ hộ</legend>
            <div className="apartment-form-row">
              <Input id="household-account-username" label="Tên đăng nhập chủ hộ" value={username} required maxLength={64} disabled={busy}
                error={fields['account.username']}
                onChange={event => { setUsername(event.target.value); setFields(c => ({ ...c, 'account.username': undefined })); setError('') }} />
              <Input id="household-account-password" label="Mật khẩu khởi tạo" type="password" autoComplete="new-password" value={password} required disabled={busy}
                error={fields['account.password']}
                onChange={event => { setPassword(event.target.value); setFields(c => ({ ...c, 'account.password': undefined })); setError('') }} />
            </div>
            <Input id="household-account-email" label="Email tài khoản chủ hộ" type="email" value={rep.email}
              maxLength={254} disabled={busy} error={fields['account.email'] || fields['representative.email']}
              onChange={event => changeRep('email', event.target.value)} />
          </fieldset>

          <fieldset className="apartment-payer-fields">
            <legend>Chủ hộ gia đình (HEAD)</legend>

            <Input id="household-representative-fullName" label="Họ và tên chủ hộ" value={rep.fullName}
              required maxLength={120} disabled={busy} error={fields['representative.fullName']}
              onChange={event => changeRep('fullName', event.target.value)} />

            <div className="apartment-form-row">
              <Input id="household-representative-birthDate" label="Ngày sinh" type="date" required value={rep.birthDate}
                max={todayIsoVietnam()} disabled={busy} error={fields['representative.birthDate']}
                onChange={event => changeRep('birthDate', event.target.value)} />
              <div className="ui-field">
                <label htmlFor="household-representative-gender">Giới tính *</label>
                <select id="household-representative-gender" className="ui-input" disabled={busy} value={rep.gender}
                  aria-invalid={fields['representative.gender'] ? true : undefined}
                  onChange={event => changeRep('gender', event.target.value as RepDraft['gender'])}>
                  <option value="">-- Chọn giới tính --</option>
                  <option value="MALE">Nam</option>
                  <option value="FEMALE">Nữ</option>
                  <option value="OTHER">Khác</option>
                </select>
                {fields['representative.gender'] && <p className="field-error" role="alert">{fields['representative.gender']}</p>}
              </div>
            </div>

            <div className="apartment-form-row">
              <Input id="household-representative-phone" label="Số điện thoại" type="tel" value={rep.phone}
                maxLength={20} disabled={busy} error={fields['representative.phone']}
                onChange={event => changeRep('phone', event.target.value)} />
              <Input id="household-representative-identityNumber" label="Số CCCD / Định danh" value={rep.identityNumber}
                maxLength={20} disabled={busy} error={fields['representative.identityNumber']}
                onChange={event => changeRep('identityNumber', event.target.value)} />
            </div>

            <Input id="household-representative-note" label="Ghi chú nhân khẩu" value={rep.note}
              maxLength={255} disabled={busy} error={fields['representative.note']}
              onChange={event => changeRep('note', event.target.value)} />
          </fieldset>
        </div>

        {error && <p className="login-error" role="alert">{error}</p>}
        <div className="ui-modal-actions">
          <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          <Button type="submit" busy={busy} busyLabel="Đang tiếp nhận…" disabled={loadingApartments || !candidates.length || !apartmentId}>
            Tiếp nhận hộ gia đình
          </Button>
        </div>
      </form>
    </Modal>
  )
}
