import { SelectControl } from '../../../components/ui/SelectControl'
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

const PREVIOUS_HEAD_RELATIONSHIPS = ['Vợ', 'Chồng', 'Cha', 'Mẹ', 'Con', 'Anh', 'Chị', 'Em', 'Ông', 'Bà', 'Cháu', 'Thành viên']

type Props = {
  household: HouseholdDetail
  onClose: () => void
  onSaved: (household: HouseholdDetail) => void
}

function isHeadRelationshipValue(value: string): boolean {
  const normalized = value.trim().toUpperCase()
  return normalized === 'HEAD' || normalized === 'CHỦ HỘ' || normalized === 'CHU HO'
}

export function ChangeRepresentativeModal({ household, onClose, onSaved }: Props) {
  const currentRepId = household.representative?.id || ''
  const candidates = household.members.filter(member => member.active)
  const selectable = candidates.filter(member => member.id !== currentRepId)
  const [selectedId, setSelectedId] = useState(selectable.length === 1 ? selectable[0].id : '')
  const [previousHeadMoveOut, setPreviousHeadMoveOut] = useState(false)
  const [previousHeadRelationship, setPreviousHeadRelationship] = useState('Thành viên')
  const [effectiveDate, setEffectiveDate] = useState(todayIsoVietnam())
  const [reason, setReason] = useState('')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [email, setEmail] = useState('')
  const [fields, setFields] = useState<Record<string, string | undefined>>({})
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const pending = useRef(false)
  const cancelBtn = useRef<HTMLButtonElement>(null)

  const selectedMember = candidates.find(item => item.id === selectedId) || null

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return

    const today = todayIsoVietnam()
    const next: Record<string, string> = {}
    if (!selectedId || selectedId === currentRepId) {
      next.residentId = 'Vui lòng chọn thành viên đang cư trú làm chủ hộ mới.'
    }
    if (!previousHeadMoveOut) {
      if (!previousHeadRelationship.trim()) {
        next.previousHeadRelationship = 'Vui lòng nhập hoặc chọn quan hệ mới cho chủ hộ cũ.'
      } else if (isHeadRelationshipValue(previousHeadRelationship)) {
        next.previousHeadRelationship = 'Chủ hộ cũ ở lại hộ không thể giữ vai trò Chủ hộ.'
      }
    }
    if (!effectiveDate) {
      next.effectiveDate = 'Vui lòng nhập ngày hiệu lực.'
    } else if (effectiveDate > today) {
      next.effectiveDate = 'Ngày hiệu lực không được sau ngày hiện tại.'
    } else if (household.moveInDate && effectiveDate < household.moveInDate) {
      next.effectiveDate = 'Ngày hiệu lực không được trước ngày hộ chuyển vào.'
    }
    if (!reason.trim()) {
      next.reason = 'Vui lòng nhập lý do đổi chủ hộ.'
    } else if (reason.trim().length > 500) {
      next.reason = 'Lý do tối đa 500 ký tự.'
    }
    if (!/^[A-Za-z0-9][A-Za-z0-9._-]{2,63}$/.test(username.trim())) {
      next['account.username'] = 'Tên đăng nhập gồm 3–64 chữ/số hoặc dấu . _ -; bắt đầu bằng chữ/số.'
    }
    if (password.length < 6 || !password.trim() || new TextEncoder().encode(password).length > 72) {
      next['account.password'] = 'Mật khẩu từ 6 ký tự, tối đa 72 byte UTF-8 và không chỉ gồm khoảng trắng.'
    }
    if (email.trim() && (email.trim().length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim()))) {
      next['account.email'] = 'Email chưa hợp lệ.'
    }

    setFields(next)
    setError('')
    if (Object.keys(next).length) return

    pending.current = true
    setBusy(true)
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const updated = await api<HouseholdDetail>(`/households/${household.id}/representative`, {
        method: 'PUT',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({
          residentId: Number(selectedId),
          account: {
            username: username.trim(),
            password,
            email: email.trim() || null,
          },
          previousHeadMoveOut,
          previousHeadRelationship: previousHeadMoveOut ? null : previousHeadRelationship.trim(),
          effectiveDate,
          reason: reason.trim(),
        }),
      })
      onSaved(updated)
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không đổi được chủ hộ.')
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <Modal open title={`Đổi chủ hộ — ${householdTitle(household)}`} onClose={onClose} busy={busy} initialFocus={cancelBtn}>
      <form onSubmit={save} noValidate autoComplete="off" aria-busy={busy}>
        <div className="resident-modal-context">
          <strong>Căn hộ {household.apartment.code}</strong>
          <span>Chủ hộ hiện tại: {household.representative?.fullName || 'Chưa ghi nhận'}</span>
          {household.account && <span>Tài khoản cũ sẽ bị khóa: {household.account.username}</span>}
        </div>

        <div className="apartment-form-fields">
          <fieldset className="owner-options" disabled={busy}>
            <legend>1. Chọn thành viên đang cư trú làm chủ hộ mới</legend>
            {candidates.map(member => (
              <label key={member.id} className="owner-option">
                <input type="radio" name="household-representative" value={member.id}
                  disabled={member.id === currentRepId}
                  checked={selectedId === member.id}
                  onChange={() => { setSelectedId(member.id); setFields(c => ({ ...c, residentId: undefined })); setError('') }} />
                <span>
                  <strong>{member.fullName}</strong>{member.id === currentRepId && ' (Chủ hộ hiện tại)'}
                  <span className="muted">
                    {member.relationship} · Ngày sinh: {formatDate(member.birthDate)} · SĐT: {member.phone || 'Chưa có'}
                  </span>
                </span>
              </label>
            ))}
            {fields.residentId && <p className="field-error" role="alert">{fields.residentId}</p>}
          </fieldset>

          {selectedMember && selectedMember.id !== currentRepId && (
            <p className="profile-success" role="status">Chủ hộ mới sẽ là <strong>{selectedMember.fullName}</strong>.</p>
          )}

          <fieldset className="apartment-payer-fields" disabled={busy}>
            <legend>2. Xử lý chủ hộ cũ ({household.representative?.fullName || 'Chủ hộ cũ'})</legend>
            <label className="owner-option">
              <input type="radio" name="previous-head-action" checked={!previousHeadMoveOut}
                onChange={() => { setPreviousHeadMoveOut(false); setError('') }} />
              <span>Chủ hộ cũ tiếp tục cư trú trong hộ với quan hệ mới</span>
            </label>
            {!previousHeadMoveOut && (
              <div className="ui-field">
                <label htmlFor="previous-head-relationship">Quan hệ mới so với chủ hộ mới *</label>
                <SelectControl id="previous-head-relationship" className="ui-input" value={previousHeadRelationship}
                  aria-invalid={fields.previousHeadRelationship ? true : undefined}
                  onChange={event => { setPreviousHeadRelationship(event.target.value); setFields(c => ({ ...c, previousHeadRelationship: undefined })); setError('') }}>
                  {PREVIOUS_HEAD_RELATIONSHIPS.map(rel => <option key={rel} value={rel}>{rel}</option>)}
                </SelectControl>
                {fields.previousHeadRelationship && <p className="field-error" role="alert">{fields.previousHeadRelationship}</p>}
              </div>
            )}
            <label className="owner-option">
              <input type="radio" name="previous-head-action" checked={previousHeadMoveOut}
                onChange={() => { setPreviousHeadMoveOut(true); setFields(c => ({ ...c, previousHeadRelationship: undefined })); setError('') }} />
              <span>Chủ hộ cũ đã rời hộ / qua đời (kết thúc cư trú trong cùng giao dịch)</span>
            </label>
          </fieldset>

          <fieldset className="apartment-payer-fields" disabled={busy}>
            <legend>3. Tài khoản riêng cho chủ hộ mới</legend>
            <p className="ui-hint">Không bàn giao tài khoản cá nhân cũ. Hệ thống sẽ khóa tài khoản cũ và thu hồi phiên đăng nhập cũ ngay sau khi lưu.</p>
            <div className="apartment-form-row">
              <Input id="new-head-username" label="Tên đăng nhập mới" autoComplete="off" value={username} required maxLength={64} disabled={busy}
                error={fields['account.username']}
                onChange={event => { setUsername(event.target.value); setFields(c => ({ ...c, 'account.username': undefined })); setError('') }} />
              <Input id="new-head-password" label="Mật khẩu khởi tạo" type="password" autoComplete="new-password" data-lpignore="true" required value={password} disabled={busy}
                error={fields['account.password']}
                onChange={event => { setPassword(event.target.value); setFields(c => ({ ...c, 'account.password': undefined })); setError('') }} />
            </div>
            <Input id="new-head-email" label="Email tài khoản mới (tùy chọn)" type="email" autoComplete="off" value={email} maxLength={254} disabled={busy}
              error={fields['account.email']}
              onChange={event => { setEmail(event.target.value); setFields(c => ({ ...c, 'account.email': undefined })); setError('') }} />
          </fieldset>

          <div className="apartment-form-row">
            <Input id="change-rep-effectiveDate" label="Ngày hiệu lực" type="date" required
              hint="Chọn hôm nay: có hiệu lực khi lưu. Nhập lùi ngày: cần đối chiếu giờ thực tế nếu trùng ngày chốt phí."
              min={household.moveInDate || undefined} max={todayIsoVietnam()} value={effectiveDate} disabled={busy}
              error={fields.effectiveDate}
              onChange={event => { setEffectiveDate(event.target.value); setFields(c => ({ ...c, effectiveDate: undefined })); setError('') }} />
            <Input id="change-rep-reason" label="Lý do đổi chủ hộ" autoComplete="off" required maxLength={500} value={reason} disabled={busy}
              placeholder="Ví dụ: Chuyển quyền chủ hộ, chủ hộ cũ chuyển đi..."
              error={fields.reason}
              onChange={event => { setReason(event.target.value); setFields(c => ({ ...c, reason: undefined })); setError('') }} />
          </div>
        </div>

        {error && <p className="login-error" role="alert">{error}</p>}
        <div className="ui-modal-actions">
          <Button ref={cancelBtn} variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
          <Button type="submit" disabled={!selectedId || selectedId === currentRepId} busy={busy} busyLabel="Đang lưu…">
            Xác nhận đổi chủ hộ
          </Button>
        </div>
      </form>
    </Modal>
  )
}
