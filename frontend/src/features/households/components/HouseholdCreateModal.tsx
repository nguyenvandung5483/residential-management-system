import { AppIcon } from '../../../components/ui/AppIcon'
import { ActionButton } from '../../../components/ui/ActionButton'
import { SelectControl } from '../../../components/ui/SelectControl'
import { DropdownSelect } from '../../../components/ui/DropdownSelect'
import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { formatArea } from '../../../lib/format'
import './intake.css'
import { WorkspacePage } from '../../../components/ui/WorkspacePage'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import { todayIsoVietnam } from '../../residents/types'
import type { Gender } from '../../residents/types'
import type { ApartmentCandidate, HouseholdDetail } from '../types'
import { validateIntake, validateMember, intakeErrorStep, intakeFieldLabel, normalizeIntakeErrors } from '../intakeValidation'
import type { IntakeErrors } from '../intakeValidation'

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
  const [moveInDate, setMoveInDate] = useState(todayIsoVietnam())
  const [registrationType, setRegistrationType] = useState<'PERMANENT_RESIDENCE' | 'TEMPORARY_RESIDENCE'>('PERMANENT_RESIDENCE')
  const [registrationEndDate, setRegistrationEndDate] = useState('')
  const [step, setStep] = useState(0)
  const [members, setMembers] = useState<(RepDraft & { relationship: string })[]>([])
  const [editing, setEditing] = useState<number | null>(null)
  const emptyMember = { fullName: '', birthDate: '', gender: '' as RepDraft['gender'], phone: '', identityNumber: '', email: '', note: '', relationship: 'Con' }
  const [draft, setDraft] = useState(emptyMember)
  const [memberFields, setMemberFields] = useState<IntakeErrors>({})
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
  const firstFocus = useRef<HTMLButtonElement>(null)
  const pageRef = useRef<HTMLElement>(null)
  const errorFieldRef = useRef('')
  const [focusError, setFocusError] = useState(0)

  useEffect(() => {
    if (!focusError) return
    const field = errorFieldRef.current
    const fieldId = field.startsWith('members[') ? 'intake-member-' + field.split('.').at(-1) : 'household-' + field.replace('.', '-')
    const preferred = document.getElementById(fieldId)
    const target = preferred?.getClientRects().length ? preferred
      : Array.from(pageRef.current?.querySelectorAll<HTMLElement>('[aria-invalid="true"]') || []).find(node => node.getClientRects().length)
        || pageRef.current?.querySelector<HTMLElement>('.intake-error-summary')
    target?.focus()
    target?.scrollIntoView({ block: 'center', behavior: 'smooth' })
  }, [focusError, step, editing])

  useEffect(() => {
    const controller = new AbortController()
    setLoadingApartments(true)
    async function loadCandidates() {
      const items: ApartmentCandidate[] = []
      for (let page = 0; ; page++) {
        const result = await api<{ items: ApartmentCandidate[]; totalPages: number }>(
          '/household-intake/apartment-candidates?page=' + page + (initialApartmentCode ? '&q=' + encodeURIComponent(initialApartmentCode) : ''),
          { signal: controller.signal },
        )
        items.push(...result.items)
        if (!result.items.length || page + 1 >= result.totalPages) return { items }
      }
    }
    loadCandidates()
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

  function formDraft() {
    return { apartmentId, moveInDate, note, representative: rep, account: { username, password }, members }
  }

  function payload(throughStep = 3) {
    return {
      apartmentId: Number(apartmentId), moveInDate: moveInDate || null, note: note.trim() || null,
      registrationType,
      registrationEndDate: registrationType === 'TEMPORARY_RESIDENCE' ? (registrationEndDate || null) : null,
      account: throughStep >= 1 ? { username: username.trim(), password, email: rep.email.trim() || null } : null,
      representative: throughStep >= 1 ? {
        fullName: rep.fullName.trim(), birthDate: rep.birthDate || null, gender: rep.gender || null,
        phone: rep.phone.trim() || null, identityNumber: rep.identityNumber.trim(), note: rep.note.trim() || null,
      } : null,
      members: throughStep >= 2 ? members.map(({ fullName, birthDate, gender, relationship, identityNumber, phone }) => ({
        fullName: fullName.trim(), birthDate: birthDate || null, gender: gender || null,
        relationship: relationship.trim(), identityNumber: identityNumber.trim(), phone: phone.trim() || null,
      })) : [],
    }
  }

  function showErrors(next: IntakeErrors, targetKey?: string) {
    setFields(next)
    const keys = Object.keys(next)
    if (!keys.length) return
    const targetStep = targetKey ? intakeErrorStep(targetKey) : Math.min(...keys.map(intakeErrorStep))
    errorFieldRef.current = targetKey || keys.find(key => intakeErrorStep(key) === targetStep) || ''
    setStep(targetStep)
    if (targetStep === 2) {
      const memberKey = targetKey && /^members\[\d+\]\./.test(targetKey)
        ? targetKey : keys.find(key => /^members\[\d+\]\./.test(key))
      if (memberKey) {
        const index = Number(memberKey.match(/^members\[(\d+)\]/)![1])
        const member = members[index]
        if (member) {
          setDraft(member)
          setEditing(index)
          setMemberFields(Object.fromEntries(Object.entries(next).filter(([key]) => key.startsWith(`members[${index}].`)).map(([key, message]) => [key.slice(key.indexOf('].') + 2), message])))
        }
      }
    }
    setFocusError(current => current + 1)
  }

  function handleError(cause: unknown) {
    const next = cause instanceof ApiError ? normalizeIntakeErrors(cause.fieldErrors) : {}
    showErrors(next)
    setError(Object.keys(next).length ? 'Vui lòng sửa các thông tin được đánh dấu trước khi tiếp tục.' : cause instanceof Error ? cause.message : 'Không kiểm tra được thông tin. Vui lòng thử lại.')
    setFocusError(current => current + 1)
  }

  async function nextStep() {
    if (pending.current) return
    setError('')
    if (step === 2 && editing !== null) {
      setError('Vui lòng lưu hoặc hủy phần chỉnh sửa thành viên trước khi tiếp tục.')
      setFocusError(current => current + 1)
      return
    }
    const next = validateIntake(formDraft(), step, todayIsoVietnam())
    if (Object.keys(next).length) { showErrors(next); return }
    pending.current = true
    setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api<void>('/household-intake/validate?step=' + step, {
        method: 'POST', headers: { [csrf.headerName]: csrf.token }, body: JSON.stringify(payload(step)),
      })
      setFields({})
      setStep(step + 1)
      document.getElementById('main-content')?.scrollTo({ top: 0, behavior: 'smooth' })
    } catch (cause) { handleError(cause) }
    finally { pending.current = false; setBusy(false) }
  }

  function changeDraft(field: keyof typeof draft, value: string) {
    setDraft(current => ({ ...current, [field]: value }))
    setMemberFields(current => { const next = { ...current }; delete next[field]; return next })
    setError('')
  }

  function saveMember() {
    if (editing === null || pending.current) return
    const next = validateMember(draft, todayIsoVietnam())
    if (draft.identityNumber.trim() === rep.identityNumber.trim() || members.some((member, index) => index !== editing && member.identityNumber.trim() === draft.identityNumber.trim())) next.identityNumber = 'Số định danh trùng trong danh sách.'
    setMemberFields(next)
    if (Object.keys(next).length) {
      errorFieldRef.current = `members[${editing}].${Object.keys(next)[0]}`
      setFocusError(current => current + 1)
      return
    }
    setMembers(current => editing < 0 ? [...current, draft] : current.map((member, index) => index === editing ? draft : member))
    setEditing(null)
    setFields({})
    setError('')
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    // Enter and navigation buttons never submit the intake before confirmation.
    if (pending.current) return
    if (step < 3) { await nextStep(); return }
    const next = validateIntake(formDraft(), 3, todayIsoVietnam())
    if (Object.keys(next).length) { showErrors(next); return }

    pending.current = true
    setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const created = await api<HouseholdDetail>('/household-intake', {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify(payload()),
      })
      onCreated(created)
    } catch (cause) {
      handleError(cause)
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <WorkspacePage><section ref={pageRef} className="intake-page" aria-label="Tiếp nhận hộ gia đình">
      <h1>Tiếp nhận hộ gia đình</h1><p>Đăng ký hộ gia đình mới vào chung cư BlueMoon.</p>
      <ol className="intake-steps">{['Thông tin cư trú', 'Chủ hộ', 'Thành viên', 'Xác nhận'].map((label, index) => <li key={label} aria-current={step === index ? 'step' : undefined} className={index <= step ? 'active' : ''}><span>{index < step ? <AppIcon name="check" /> : index + 1}</span>{label}</li>)}</ol>
      {(error || Object.values(fields).some(Boolean)) && <div className="login-error intake-error-summary" role="alert" tabIndex={-1}>
        <p>{error || 'Vui lòng sửa các thông tin sau trước khi tiếp tục:'}</p>
        <ul>{Object.entries(fields).filter(([, message]) => message).map(([key, message]) => <li key={key}>
          <button type="button" disabled={busy} className="intake-error-link" onClick={() => showErrors(Object.fromEntries(Object.entries(fields).filter((entry): entry is [string, string] => !!entry[1])), key)}>{intakeFieldLabel(key)}: {message}</button>
        </li>)}</ul>
      </div>}
      <form id="household-create-form" onSubmit={submit} noValidate autoComplete="off" aria-busy={busy}>
        <fieldset className="intake-fields" disabled={busy}><div className="apartment-form-fields">
          <div hidden={step !== 0}><h2>Thông tin cư trú</h2>
          <div className="ui-field">
            <label htmlFor="household-apartmentId">Căn hộ</label>
            <SelectControl id="household-apartmentId" ref={firstFocus} className="ui-input"
              disabled={busy || loadingApartments || !!initialApartmentCode} value={apartmentId}
              aria-invalid={fields.apartmentId ? true : undefined}
              onChange={event => selectApartment(event.target.value)}>
              <option value="">{loadingApartments ? 'Đang tải căn hộ trống…' : '-- Chọn căn hộ trống --'}</option>
              {candidates.map(item => (
                <option key={item.id} value={item.id}>
                  {item.code} — Tầng {item.floor} ({formatArea(item.area)})
                </option>
              ))}
            </SelectControl>
            {fields.apartmentId && <p className="field-error" role="alert">{fields.apartmentId}</p>}
            {!loadingApartments && !candidates.length && (
              <p className="ui-hint">Không có căn hộ trống. Tạo căn hộ mới hoặc kiểm tra danh sách căn hộ.</p>
            )}
          </div>

          <div className="apartment-form-row">
            <Input id="household-moveInDate" label="Ngày chuyển vào" type="date" required value={moveInDate}
              hint="Chọn hôm nay: có hiệu lực khi lưu. Nhập lùi ngày: giờ thực tế cần được đối chiếu nếu trùng ngày chốt phí."
              disabled={busy} error={fields.moveInDate}
              onChange={event => { setMoveInDate(event.target.value); setFields(c => ({ ...c, moveInDate: undefined })); setError('') }} />
            <Input id="household-note" label="Ghi chú hộ" value={note} maxLength={255}
              disabled={busy} error={fields.note}
              onChange={event => { setNote(event.target.value); setFields(c => ({ ...c, note: undefined })); setError('') }} />
          </div>
          <div className="apartment-form-row">
            <DropdownSelect
              id="household-registrationType"
              label="Loại đăng ký cư trú (Chủ hộ)"
              value={registrationType}
              disabled={busy}
              onValueChange={value => setRegistrationType(value as 'PERMANENT_RESIDENCE' | 'TEMPORARY_RESIDENCE')}
              options={[
                { value: 'PERMANENT_RESIDENCE', label: 'Thường trú' },
                { value: 'TEMPORARY_RESIDENCE', label: 'Tạm trú' },
              ]}
            />
            {registrationType === 'TEMPORARY_RESIDENCE' && (
              <Input
                id="household-registrationEndDate"
                label="Tạm trú đến ngày *"
                type="date"
                required
                value={registrationEndDate}
                disabled={busy}
                onChange={event => { setRegistrationEndDate(event.target.value); setError('') }}
              />
            )}
          </div>

          {candidates.filter(item => item.id === apartmentId).map(item => <div className="intake-summary" key={item.id}><strong>Căn hộ {item.code}</strong><span>Tầng {item.floor}</span><span>Diện tích {formatArea(item.area)}</span></div>)}
          </div><div hidden={step !== 1}>
          <fieldset className="apartment-payer-fields">
            <legend>Tài khoản chủ hộ</legend>
            <div className="apartment-form-row">
              <Input id="household-account-username" label="Tên đăng nhập chủ hộ" value={username} required maxLength={64} disabled={busy}
                autoComplete="off" error={fields['account.username']}
                onChange={event => { setUsername(event.target.value); setFields(c => ({ ...c, 'account.username': undefined })); setError('') }} />
              <Input id="household-account-password" label="Mật khẩu khởi tạo" type="password" autoComplete="new-password" value={password} required disabled={busy}
                error={fields['account.password']}
                onChange={event => { setPassword(event.target.value); setFields(c => ({ ...c, 'account.password': undefined })); setError('') }} />
            </div>
            <Input id="household-account-email" label="Email tài khoản chủ hộ" type="email" required value={rep.email}
              autoComplete="off" maxLength={254} disabled={busy} error={fields['account.email'] || fields['representative.email']}
              onChange={event => changeRep('email', event.target.value)} />
          </fieldset>

          <fieldset className="apartment-payer-fields">
            <legend>Chủ hộ gia đình (HEAD)</legend>

            <Input id="household-representative-fullName" label="Họ và tên chủ hộ" value={rep.fullName}
              required maxLength={120} autoComplete="off" disabled={busy} error={fields['representative.fullName']}
              onChange={event => changeRep('fullName', event.target.value)} />

            <div className="apartment-form-row">
              <Input id="household-representative-birthDate" label="Ngày sinh" type="date" required value={rep.birthDate}
                max={todayIsoVietnam()} disabled={busy} error={fields['representative.birthDate']}
                onChange={event => changeRep('birthDate', event.target.value)} />
              <div className="ui-field">
                <label htmlFor="household-representative-gender">Giới tính *</label>
                <SelectControl id="household-representative-gender" className="ui-input" disabled={busy} value={rep.gender}
                  aria-invalid={fields['representative.gender'] ? true : undefined}
                  onChange={event => changeRep('gender', event.target.value as RepDraft['gender'])}>
                  <option value="">-- Chọn giới tính --</option>
                  <option value="MALE">Nam</option>
                  <option value="FEMALE">Nữ</option>
                  <option value="OTHER">Khác</option>
                </SelectControl>
                {fields['representative.gender'] && <p className="field-error" role="alert">{fields['representative.gender']}</p>}
              </div>
            </div>

            <div className="apartment-form-row">
              <Input id="household-representative-phone" label="Số điện thoại" type="tel" value={rep.phone}
                maxLength={20} disabled={busy} error={fields['representative.phone']}
                onChange={event => changeRep('phone', event.target.value)} />
              <Input id="household-representative-identityNumber" label="Số CCCD / Số định danh cá nhân" required value={rep.identityNumber}
                maxLength={12} disabled={busy} error={fields['representative.identityNumber']}
                onChange={event => changeRep('identityNumber', event.target.value)} />
            </div>

            <Input id="household-representative-note" label="Ghi chú nhân khẩu" value={rep.note}
              maxLength={255} disabled={busy} error={fields['representative.note']}
              onChange={event => changeRep('note', event.target.value)} />
          </fieldset></div>
          <div hidden={step !== 2}>
            <div className="intake-toolbar"><div><h2>Thành viên trong hộ</h2><p>Nhập thông tin các thành viên cùng sinh sống trong căn hộ.</p></div><Button disabled={editing !== null} onClick={() => { setDraft(emptyMember); setEditing(-1); setMemberFields({}) }}>+ Thêm thành viên</Button></div>
            {editing !== null && <fieldset className="apartment-payer-fields"><legend>{editing < 0 ? 'Thêm thành viên' : 'Chỉnh sửa thành viên'}</legend>
              <div className="intake-grid">
              <Input label="Họ và tên" required value={draft.fullName} maxLength={120} error={memberFields.fullName} id="intake-member-fullName" onChange={e => changeDraft('fullName', e.target.value)} />
              <Input label="Ngày sinh" type="date" required max={todayIsoVietnam()} value={draft.birthDate} error={memberFields.birthDate} id="intake-member-birthDate" onChange={e => changeDraft('birthDate', e.target.value)} />
              <label>Giới tính *<SelectControl id="intake-member-gender" className="ui-input" value={draft.gender} aria-invalid={!!memberFields.gender} aria-describedby={memberFields.gender ? "intake-member-gender-error" : undefined} onChange={e => changeDraft('gender', e.target.value)}><option value="">Chọn giới tính</option><option value="MALE">Nam</option><option value="FEMALE">Nữ</option><option value="OTHER">Khác</option></SelectControl>{memberFields.gender && <p id="intake-member-gender-error" className="field-error">{memberFields.gender}</p>}</label>
              <label>Quan hệ với chủ hộ *<SelectControl id="intake-member-relationship" className="ui-input" value={draft.relationship} aria-invalid={!!memberFields.relationship} aria-describedby={memberFields.relationship ? "intake-member-relationship-error" : undefined} onChange={e => changeDraft('relationship', e.target.value)}>{['Vợ', 'Chồng', 'Con', 'Cha', 'Mẹ', 'Anh', 'Chị', 'Em', 'Khác'].map(value => <option key={value}>{value}</option>)}</SelectControl>{memberFields.relationship && <p id="intake-member-relationship-error" className="field-error">{memberFields.relationship}</p>}</label>
              <Input label="Số CCCD / Số định danh cá nhân" required maxLength={12} value={draft.identityNumber} error={memberFields.identityNumber} id="intake-member-identityNumber" onChange={e => changeDraft('identityNumber', e.target.value)} />
              <Input label="Số điện thoại (không bắt buộc)" type="tel" value={draft.phone} error={memberFields.phone} id="intake-member-phone" onChange={e => changeDraft('phone', e.target.value)} />
              </div>
              <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={() => { setEditing(null); setMemberFields({}) }}>Hủy</Button><Button disabled={busy} onClick={saveMember}>Lưu thành viên</Button></div>
            </fieldset>}
          </div>
          {step === 3 && <><h2>Xác nhận tiếp nhận hộ gia đình</h2><p>Vui lòng kiểm tra toàn bộ thông tin trước khi xác nhận tiếp nhận.</p><div className="intake-summary"><span>Căn hộ <strong>{candidates.find(item => item.id === apartmentId)?.code}</strong></span><span>Ngày chuyển vào <strong>{moveInDate.split('-').reverse().join('/')}</strong></span><span>Chủ hộ <strong>{rep.fullName}</strong></span><span>Tài khoản <strong>{username}</strong></span></div></>}
          {step >= 2 && <><div className="intake-table" role="region" aria-label="Danh sách thành viên tiếp nhận" tabIndex={0}><table><thead><tr><th>Họ và tên</th><th>Quan hệ</th><th>Ngày sinh</th><th>Số CCCD / Số định danh cá nhân</th><th>Số điện thoại</th>{step === 2 && <th>Thao tác</th>}</tr></thead><tbody>{[{ ...rep, relationship: 'Chủ hộ' }, ...members].map((member, index) => <tr key={index}><td><strong>{member.fullName}</strong></td><td><span className="intake-badge">{member.relationship}</span></td><td>{member.birthDate.split('-').reverse().join('/')}</td><td>{member.identityNumber}</td><td>{member.phone || 'Chưa cập nhật'}</td>{step === 2 && <td>{index ? <><ActionButton action="edit" variant="secondary" disabled={editing !== null} onClick={() => { setDraft(members[index - 1]); setEditing(index - 1); setMemberFields({}) }}>Sửa</ActionButton><ActionButton action="delete" variant="secondary" disabled={editing !== null} onClick={() => { setMembers(current => current.filter((_, i) => i !== index - 1)); setFields({}); setError('') }}>Xóa</ActionButton></> : 'Chủ hộ'}</td>}</tr>)}</tbody></table></div><div className="intake-summary"><strong>Tổng số nhân khẩu: {members.length + 1} người</strong><span>{step === 3 ? 'Sau khi xác nhận, hộ gia đình và toàn bộ thành viên sẽ được ghi nhận chính thức trên hệ thống.' : 'Số định danh cá nhân là bắt buộc; số điện thoại không bắt buộc.'}</span></div></>}
        </div>

        </fieldset>
        <div className="ui-modal-actions">
          <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          {step > 0 && <Button variant="secondary" disabled={busy} onClick={() => { setStep(step - 1); setError(''); setFields({}); setEditing(null); setMemberFields({}) }}><AppIcon name="back" />Quay lại</Button>}
          {step < 3 ? <Button key="next" type="button" onClick={event => { event.preventDefault(); void nextStep() }} busy={busy} busyLabel="Đang kiểm tra…" disabled={loadingApartments}>
            Tiếp tục<AppIcon name="next" />
          </Button> : <Button key="confirm" type="submit" busy={busy} busyLabel="Đang tiếp nhận…"><AppIcon name="house" />Tiếp nhận hộ gia đình</Button>}

        </div>
      </form>
    </section></WorkspacePage>
  )
}
