import { useRef, useState } from 'react'
import { api } from '../../../lib/api'
import { formatDate } from '../../../lib/format'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import type { HouseholdDetail } from '../types'

type Props = {
  household: HouseholdDetail
  onClose: () => void
  onSaved: (household: HouseholdDetail) => void
}

export function ChangeRepresentativeModal({ household, onClose, onSaved }: Props) {
  const currentRepId = household.representative?.id || ''
  const [selectedId, setSelectedId] = useState(currentRepId)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [email, setEmail] = useState('')
  const pending = useRef(false)
  const cancelBtn = useRef<HTMLButtonElement>(null)

  const candidates = household.members.filter(member => member.status !== 'MOVED_OUT')
  const selectedMember = candidates.find(item => item.id === selectedId) || null

  async function save() {
    if (!selectedId || pending.current) return
    if (!/^[A-Za-z0-9._-]{3,64}$/.test(username.trim()) || password.length < 6 || new TextEncoder().encode(password).length > 72) { setError('Nhập tên đăng nhập 3–64 ký tự và mật khẩu từ 6 ký tự, tối đa 72 byte cho chủ hộ mới.'); return }
    pending.current = true
    setBusy(true)
    setError('')
    try {
      const csrf = await api<{ headerName: string; token: string }>('/auth/csrf')
      const updated = await api<HouseholdDetail>(`/households/${household.id}/representative`, {
        method: 'PUT',
        headers: { [csrf.headerName]: csrf.token },
        body: JSON.stringify({ residentId: Number(selectedId), account: { username: username.trim(), password, email: email.trim() || null } }),
      })
      onSaved(updated)
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Không đổi được người đại diện.')
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return (
    <Modal open title={`Đổi người đại diện — ${household.code}`} onClose={onClose} busy={busy} initialFocus={cancelBtn}>
      <p className="description">Chọn một thành viên hiện tại thuộc hộ để làm người đại diện.</p>
      <fieldset className="owner-options" disabled={busy}>
        <legend>Thành viên hiện tại</legend>
        {candidates.map(member => (
          <label key={member.id} className="owner-option">
            <input type="radio" name="household-representative" value={member.id}
              checked={selectedId === member.id}
              onChange={() => { setSelectedId(member.id); setError('') }} />
            <span>
              <strong>{member.fullName}</strong>{member.id === currentRepId && ' (Đại diện hiện tại)'}
              <span className="muted">
                {member.relationship} · Ngày sinh: {formatDate(member.dateOfBirth)} · SĐT: {member.phone || 'Chưa có'}
              </span>
            </span>
          </label>
        ))}
      </fieldset>
      {selectedMember && selectedMember.id !== currentRepId && (
        <p role="status">Người đại diện mới sẽ là <strong>{selectedMember.fullName}</strong>.</p>
      )}
      <p className="ui-hint">Cấp tài khoản riêng cho chủ hộ mới. Tài khoản cũ sẽ bị khóa và thu hồi phiên đăng nhập.</p>
      <Input id="new-head-username" label="Tên đăng nhập mới" value={username} maxLength={64} disabled={busy} onChange={event => setUsername(event.target.value)} />
      <Input id="new-head-password" label="Mật khẩu khởi tạo" type="password" autoComplete="new-password" value={password} disabled={busy} onChange={event => setPassword(event.target.value)} />
      <Input id="new-head-email" label="Email tài khoản mới" type="email" value={email} maxLength={254} disabled={busy} onChange={event => setEmail(event.target.value)} />
      {error && <p className="login-error" role="alert">{error}</p>}
      <div className="ui-modal-actions">
        <Button ref={cancelBtn} variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
        <Button disabled={!selectedId || selectedId === currentRepId} busy={busy} busyLabel="Đang lưu…" onClick={() => void save()}>
          Xác nhận đổi đại diện
        </Button>
      </div>
    </Modal>
  )
}
