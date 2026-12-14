import { useMemo, useState } from 'react'
import { Button } from '../../../components/ui/Button'
import { Input } from '../../../components/ui/Input'
import { Modal } from '../../../components/ui/Modal'
import { Select } from '../../../components/ui/Select'
import { api, ApiError } from '../../../lib/api'
import { maskIdentityNumber } from '../../../lib/format'
import { useAuth } from '../../auth/hooks/AuthProvider'
import type { HouseholdDetail } from '../../households/types'
import {
  GENDER_LABELS,
  REGISTRATION_TYPE_LABELS,
  todayIsoVietnam,
} from '../types'
import type { Gender, RegistrationType, Resident } from '../types'

export type LifecycleRequestModalState =
  | { kind: 'removeMember'; member: Resident }
  | { kind: 'changeRepresentative' }
  | { kind: 'moveOutHousehold' }
  | { kind: 'registration'; member?: Resident | null }

type Props = {
  household: HouseholdDetail
  state: LifecycleRequestModalState
  onClose: () => void
  onSaved: (message: string) => void
}

export function OwnLifecycleRequestModal({ household, state, onClose, onSaved }: Props) {
  const { user } = useAuth()
  const today = todayIsoVietnam()
  const activeMembers = useMemo(() => household.members.filter(m => m.active), [household.members])
  const candidateMembers = useMemo(
    () => activeMembers.filter(m => !m.representative),
    [activeMembers],
  )

  const [residentId, setResidentId] = useState(
    state.kind === 'removeMember'
      ? state.member.id
      : state.kind === 'changeRepresentative'
        ? (candidateMembers[0]?.id || '')
        : state.kind === 'registration'
          ? (state.member?.id || activeMembers[0]?.id || '')
          : '',
  )
  const [previousHeadMoveOut, setPreviousHeadMoveOut] = useState('false')
  const [previousHeadRelationship, setPreviousHeadRelationship] = useState('Thành viên')
  const [effectiveDate, setEffectiveDate] = useState(today)
  const [moveOutDate, setMoveOutDate] = useState(today)

  const [registrationType, setRegistrationType] = useState<RegistrationType>('TEMPORARY_ABSENCE')
  const [subjectMode, setSubjectMode] = useState<'existing' | 'newGuest'>('existing')
  const [startDate, setStartDate] = useState(today)
  const [endDate, setEndDate] = useState(today)
  const [addressOrDestination, setAddressOrDestination] = useState('')

  const [guestFullName, setGuestFullName] = useState('')
  const [guestBirthDate, setGuestBirthDate] = useState('')
  const [guestGender, setGuestGender] = useState<Gender | ''>('')
  const [guestRelationship, setGuestRelationship] = useState('Khách tạm trú')
  const [guestIdentityNumber, setGuestIdentityNumber] = useState('')
  const [guestPhone, setGuestPhone] = useState('')
  const [guestNote, setGuestNote] = useState('')

  const [reason, setReason] = useState('')
  const [fields, setFields] = useState<Record<string, string>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const title = state.kind === 'removeMember'
    ? `Báo rời hộ — ${state.member.fullName}`
    : state.kind === 'changeRepresentative'
      ? 'Yêu cầu đổi chủ hộ'
      : state.kind === 'moveOutHousehold'
        ? 'Yêu cầu xác nhận cả hộ chuyển đi'
        : 'Gửi yêu cầu đăng ký thường trú / tạm trú / tạm vắng'

  function validateAndBuild(): { path: string; body: unknown; successMessage: string } | null {
    const next: Record<string, string> = {}
    const trimmedReason = reason.trim()
    if (!trimmedReason) next.reason = 'Vui lòng nhập lý do yêu cầu.'

    if (state.kind === 'removeMember') {
      if (!effectiveDate) next.effectiveDate = 'Vui lòng chọn ngày hiệu lực.'
      if (effectiveDate && effectiveDate > today) next.effectiveDate = 'Ngày hiệu lực không được ở tương lai.'
      if (effectiveDate && household.moveInDate && effectiveDate < household.moveInDate) {
        next.effectiveDate = 'Ngày hiệu lực không được trước ngày hộ chuyển vào.'
      }
      if (Object.keys(next).length) { setFields(next); return null }
      return {
        path: '/residence-requests/remove-member',
        body: { residentId: Number(state.member.id), effectiveDate, reason: trimmedReason },
        successMessage: 'Đã gửi yêu cầu báo rời hộ chờ Ban quản trị duyệt.',
      }
    }

    if (state.kind === 'changeRepresentative') {
      const movingOut = previousHeadMoveOut === 'true'
      if (!residentId) next.residentId = 'Vui lòng chọn thành viên làm chủ hộ mới.'
      if (!movingOut) {
        const rel = previousHeadRelationship.trim()
        if (!rel) next.previousHeadRelationship = 'Vui lòng nhập quan hệ mới của chủ hộ cũ.'
        else if (rel.toLowerCase() === 'head' || rel.toLowerCase() === 'chủ hộ') {
          next.previousHeadRelationship = 'Quan hệ mới của chủ hộ cũ không thể là Chủ hộ.'
        }
      }
      if (!effectiveDate) next.effectiveDate = 'Vui lòng chọn ngày hiệu lực.'
      if (effectiveDate && effectiveDate > today) next.effectiveDate = 'Ngày hiệu lực không được ở tương lai.'
      if (effectiveDate && household.moveInDate && effectiveDate < household.moveInDate) {
        next.effectiveDate = 'Ngày hiệu lực không được trước ngày hộ chuyển vào.'
      }
      if (Object.keys(next).length) { setFields(next); return null }
      return {
        path: '/residence-requests/change-representative',
        body: {
          residentId: Number(residentId),
          previousHeadMoveOut: movingOut,
          previousHeadRelationship: movingOut ? null : previousHeadRelationship.trim(),
          effectiveDate,
          reason: trimmedReason,
        },
        successMessage: 'Đã gửi yêu cầu đổi chủ hộ chờ Ban quản trị xét duyệt và cấp tài khoản mới.',
      }
    }

    if (state.kind === 'moveOutHousehold') {
      if (!moveOutDate) next.moveOutDate = 'Vui lòng nhập ngày chuyển đi dự kiến.'
      if (moveOutDate && household.moveInDate && moveOutDate < household.moveInDate) {
        next.moveOutDate = 'Ngày chuyển đi không được trước ngày hộ chuyển vào.'
      }
      if (Object.keys(next).length) { setFields(next); return null }
      return {
        path: '/residence-requests/move-out-household',
        body: { moveOutDate, reason: trimmedReason },
        successMessage: 'Đã gửi yêu cầu chuyển đi cho cả hộ chờ Ban quản trị xác nhận.',
      }
    }

    if (!startDate) next.startDate = 'Vui lòng nhập ngày bắt đầu.'
    if (registrationType !== 'PERMANENT_RESIDENCE' && !endDate) {
      next.endDate = 'Đăng ký tạm trú / tạm vắng bắt buộc có ngày kết thúc.'
    }
    if (endDate && startDate && endDate < startDate) {
      next.endDate = 'Ngày kết thúc không được nhỏ hơn ngày bắt đầu.'
    }

    const usingNewGuest = registrationType === 'TEMPORARY_RESIDENCE' && subjectMode === 'newGuest'
    if (!usingNewGuest && !residentId) {
      next.residentId = 'Vui lòng chọn nhân khẩu.'
    }
    if (usingNewGuest) {
      if (!guestFullName.trim()) next['newResident.fullName'] = 'Vui lòng nhập họ và tên.'
      if (!guestBirthDate) next['newResident.birthDate'] = 'Vui lòng nhập ngày sinh.'
      else if (guestBirthDate > today) next['newResident.birthDate'] = 'Ngày sinh không được ở tương lai.'
      if (!guestGender) next['newResident.gender'] = 'Vui lòng chọn giới tính.'
      const rel = guestRelationship.trim()
      if (!rel) next['newResident.relationship'] = 'Vui lòng nhập quan hệ với chủ hộ.'
      else if (rel.toLowerCase() === 'head' || rel.toLowerCase() === 'chủ hộ') {
        next['newResident.relationship'] = 'Nhân khẩu tạm trú mới không thể làm chủ hộ.'
      }
      if (!/^[0-9]{12}$/.test(guestIdentityNumber.trim())) {
        next['newResident.identityNumber'] = 'Số CCCD/định danh phải gồm đúng 12 chữ số.'
      }
    }

    if (Object.keys(next).length) { setFields(next); return null }
    return {
      path: '/residence-requests/registrations',
      body: {
        registrationType,
        residentId: usingNewGuest ? null : Number(residentId),
        newResident: usingNewGuest
          ? {
              fullName: guestFullName.trim(),
              birthDate: guestBirthDate,
              gender: guestGender,
              relationship: guestRelationship.trim(),
              phone: guestPhone.trim() || null,
              identityNumber: guestIdentityNumber.trim(),
              note: guestNote.trim() || null,
            }
          : null,
        startDate,
        endDate: endDate || null,
        addressOrDestination: addressOrDestination.trim() || null,
        reason: trimmedReason,
      },
      successMessage: `Đã gửi yêu cầu ${REGISTRATION_TYPE_LABELS[registrationType].toLowerCase()} chờ Ban quản trị duyệt.`,
    }
  }

  async function submit(event: React.FormEvent) {
    event.preventDefault()
    setFields({}); setError('')
    const built = validateAndBuild()
    if (!built) return
    setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api(built.path, {
        method: 'POST',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify(built.body),
      })
      onSaved(built.successMessage)
    } catch (cause) {
      if (cause instanceof ApiError) {
        setError(cause.message)
        setFields(cause.fieldErrors)
      } else {
        setError(cause instanceof Error ? cause.message : 'Không gửi được yêu cầu.')
      }
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal open title={title} busy={busy} onClose={onClose}>
      <form onSubmit={submit} noValidate aria-busy={busy}>
        {error && <p className="login-error" role="alert">{error}</p>}

      {state.kind === 'removeMember' && (
        <>
          <div className="resident-modal-context">
            <strong>{state.member.fullName}</strong>
            <span>Quan hệ: {state.member.relationship}</span>
            <span>CCCD: {user?.role === 'ADMIN' ? state.member.identityNumber || 'Chưa cập nhật' : maskIdentityNumber(state.member.identityNumber)}</span>
          </div>
          <Input
            id="own-remove-effectiveDate"
            label="Ngày hiệu lực rời hộ *"
            type="date"
            min={household.moveInDate || undefined}
            max={today}
            value={effectiveDate}
            error={fields.effectiveDate}
            disabled={busy}
            onChange={e => setEffectiveDate(e.target.value)}
          />
        </>
      )}

      {state.kind === 'changeRepresentative' && (
        <>
          <p className="ui-hint">
            Khi Ban quản trị duyệt đổi chủ hộ, hệ thống sẽ tạo tài khoản mới cho chủ hộ mới và khóa tài khoản chủ hộ hiện tại.
          </p>
          <Select
            id="own-rep-candidate"
            label="Thành viên làm chủ hộ mới *"
            value={residentId}
            error={fields.residentId}
            disabled={busy}
            onChange={e => setResidentId(e.target.value)}
          >
            {candidateMembers.length === 0 && <option value="">Không có thành viên khác đang cư trú</option>}
            {candidateMembers.map(m => (
              <option key={m.id} value={m.id}>{m.fullName} ({m.relationship})</option>
            ))}
          </Select>
          <Select
            id="own-rep-prev-moveout"
            label="Tình trạng chủ hộ hiện tại *"
            value={previousHeadMoveOut}
            disabled={busy}
            onChange={e => setPreviousHeadMoveOut(e.target.value)}
          >
            <option value="false">Vẫn tiếp tục cư trú trong hộ</option>
            <option value="true">Chủ hộ cũ rời hộ cùng thời điểm bàn giao</option>
          </Select>
          {previousHeadMoveOut === 'false' && (
            <Input
              id="own-rep-prev-rel"
              label="Quan hệ mới của chủ hộ cũ với chủ hộ mới *"
              maxLength={60}
              value={previousHeadRelationship}
              error={fields.previousHeadRelationship}
              disabled={busy}
              onChange={e => setPreviousHeadRelationship(e.target.value)}
            />
          )}
          <Input
            id="own-rep-effectiveDate"
            label="Ngày hiệu lực *"
            type="date"
            min={household.moveInDate || undefined}
            max={today}
            value={effectiveDate}
            error={fields.effectiveDate}
            disabled={busy}
            onChange={e => setEffectiveDate(e.target.value)}
          />
        </>
      )}

      {state.kind === 'moveOutHousehold' && (
        <>
          <p className="ui-hint">
            Bạn có thể đề xuất ngày chuyển đi dự kiến (kể cả trong tương lai). Ban quản trị chỉ xác nhận hoàn tất chuyển đi kể từ ngày chuyển đi thực tế.
          </p>
          <Input
            id="own-moveout-date"
            label="Ngày chuyển đi dự kiến *"
            type="date"
            min={household.moveInDate || undefined}
            value={moveOutDate}
            error={fields.moveOutDate}
            disabled={busy}
            onChange={e => setMoveOutDate(e.target.value)}
          />
        </>
      )}

      {state.kind === 'registration' && (
        <>
          <Select
            id="own-reg-type"
            label="Loại đăng ký *"
            value={registrationType}
            disabled={busy}
            onChange={e => {
              const nextType = e.target.value as RegistrationType
              setRegistrationType(nextType)
              if (nextType !== 'TEMPORARY_RESIDENCE') setSubjectMode('existing')
              if (nextType === 'PERMANENT_RESIDENCE') setEndDate('')
              else if (!endDate) setEndDate(startDate || today)
            }}
          >
            <option value="PERMANENT_RESIDENCE">Đăng ký thường trú</option>
            <option value="TEMPORARY_RESIDENCE">Đăng ký tạm trú</option>
            <option value="TEMPORARY_ABSENCE">Khai báo tạm vắng</option>
          </Select>

          {registrationType === 'TEMPORARY_RESIDENCE' && (
            <Select
              id="own-reg-subject-mode"
              label="Đối tượng đăng ký *"
              value={subjectMode}
              disabled={busy}
              onChange={e => setSubjectMode(e.target.value as 'existing' | 'newGuest')}
            >
              <option value="existing">Nhân khẩu đang có trong hộ</option>
              <option value="newGuest">Tiếp nhận người tạm trú mới chưa có hồ sơ</option>
            </Select>
          )}

          {!(registrationType === 'TEMPORARY_RESIDENCE' && subjectMode === 'newGuest') ? (
            <Select
              id="own-reg-resident"
              label="Nhân khẩu trong hộ *"
              value={residentId}
              error={fields.residentId}
              disabled={busy}
              onChange={e => setResidentId(e.target.value)}
            >
              {activeMembers.map(m => (
                <option key={m.id} value={m.id}>
                  {m.fullName} ({m.representative ? 'Chủ hộ' : m.relationship})
                </option>
              ))}
            </Select>
          ) : (
            <>
              <Input id="guest-fullName" label="Họ và tên người tạm trú *" maxLength={120} value={guestFullName} error={fields['newResident.fullName']} disabled={busy} onChange={e => setGuestFullName(e.target.value)} />
              <Input id="guest-birthDate" label="Ngày sinh *" type="date" max={today} value={guestBirthDate} error={fields['newResident.birthDate']} disabled={busy} onChange={e => setGuestBirthDate(e.target.value)} />
              <Select
                id="guest-gender"
                label="Giới tính *"
                value={guestGender}
                error={fields['newResident.gender']}
                disabled={busy}
                onChange={e => setGuestGender(e.target.value as Gender | '')}
              >
                <option value="">Chọn giới tính</option>
                {(Object.keys(GENDER_LABELS) as Gender[]).map(g => <option key={g} value={g}>{GENDER_LABELS[g]}</option>)}
              </Select>
              <Input id="guest-relationship" label="Quan hệ với chủ hộ *" maxLength={60} value={guestRelationship} error={fields['newResident.relationship']} disabled={busy} onChange={e => setGuestRelationship(e.target.value)} />
              <Input id="guest-identityNumber" label="Số CCCD / Định danh (12 số) *" maxLength={12} value={guestIdentityNumber} error={fields['newResident.identityNumber']} disabled={busy} onChange={e => setGuestIdentityNumber(e.target.value)} />
              <Input id="guest-phone" label="Số điện thoại" type="tel" maxLength={20} value={guestPhone} error={fields['newResident.phone']} disabled={busy} onChange={e => setGuestPhone(e.target.value)} />
              <Input id="guest-note" label="Ghi chú nhân khẩu" maxLength={255} value={guestNote} error={fields['newResident.note']} disabled={busy} onChange={e => setGuestNote(e.target.value)} />
            </>
          )}

          <Input id="own-reg-start" label="Từ ngày *" type="date" value={startDate} error={fields.startDate} disabled={busy} onChange={e => setStartDate(e.target.value)} />
          <Input
            id="own-reg-end"
            label={registrationType === 'PERMANENT_RESIDENCE' ? 'Đến ngày (để trống nếu không xác định)' : 'Đến ngày *'}
            type="date"
            value={endDate}
            error={fields.endDate}
            disabled={busy}
            onChange={e => setEndDate(e.target.value)}
          />
          <Input
            id="own-reg-address"
            label={registrationType === 'TEMPORARY_ABSENCE' ? 'Nơi đến / địa chỉ tạm vắng' : 'Địa chỉ thường trú / nơi ở trước đây'}
            maxLength={255}
            value={addressOrDestination}
            error={fields.addressOrDestination}
            disabled={busy}
            onChange={e => setAddressOrDestination(e.target.value)}
          />
        </>
      )}

      <Input
        id="own-lifecycle-reason"
        label="Lý do *"
        maxLength={500}
        value={reason}
        error={fields.reason}
        disabled={busy}
        onChange={e => setReason(e.target.value)}
      />
        <div className="ui-modal-actions">
          <Button variant="secondary" disabled={busy} onClick={onClose}>Hủy bỏ</Button>
          <Button type="submit" busy={busy}>Gửi Ban quản trị xét duyệt</Button>
        </div>
      </form>
    </Modal>
  )
}
