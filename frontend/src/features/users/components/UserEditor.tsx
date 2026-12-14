import { AppIcon } from '../../../components/ui/AppIcon'
﻿import { SelectControl } from '../../../components/ui/SelectControl'
import { useAuth } from '../../auth/hooks/AuthProvider'
import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Modal } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { Button } from '../../../components/ui/Button'
import type { ManagedUser, ManagementRole } from '../types'

type Draft = { username: string; fullName: string; email: string; phone: string; password: string; role: ManagementRole }
type Props = { account: ManagedUser | null; onClose: () => void; onSaved: (account: ManagedUser) => void }

export function UserEditor({ account, onClose, onSaved }: Props) {
  const { user } = useAuth()
  const [draft, setDraft] = useState<Draft>({ username: account?.username || '', fullName: account?.fullName || '',
    email: account?.email || '', phone: account?.phone || '', password: '', role: account?.role === 'ADMIN' ? 'ADMIN' : 'STAFF' })
  const [fields, setFields] = useState<Partial<Record<keyof Draft, string>>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [visible, setVisible] = useState(false)
  const pending = useRef(false)
  const firstInput = useRef<HTMLInputElement>(null)
  function change(field: keyof Draft, value: string) {
    setDraft(current => ({ ...current, [field]: value }))
    setFields(current => ({ ...current, [field]: undefined }))
    setError('')
  }
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return
    if (!account && user?.role !== 'ADMIN') { setError('Chỉ Quản trị viên được cấp tài khoản trực tiếp.'); return }
    const next: Partial<Record<keyof Draft, string>> = {}
    const fullName = draft.fullName.trim()
    const username = draft.username.trim()
    const email = draft.email.trim()
    const phone = draft.phone.trim()
    if (!fullName || fullName.length > 120) next.fullName = 'Họ và tên cần từ 1 đến 120 ký tự.'
    if (!account) {
      if (draft.role !== 'ADMIN' && draft.role !== 'STAFF') next.role = 'Chỉ được chọn Quản trị viên hoặc Nhân viên.'
      if (!/^[A-Za-z0-9][A-Za-z0-9._-]{2,63}$/.test(username)) next.username = 'Cần 3–64 chữ/số hoặc dấu . _ -; bắt đầu bằng chữ/số.'
      if (!draft.password.trim() || draft.password.length < 6 || new TextEncoder().encode(draft.password).length > 72) next.password = 'Mật khẩu cần ít nhất 6 ký tự và tối đa 72 byte UTF-8.'
    } else {
      if (email && (email.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email))) next.email = 'Email chưa hợp lệ.'
      if (phone && !/^\+?[0-9]{7,15}$/.test(phone)) next.phone = 'Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +.'
    }
    setFields(next)
    setError('')
    const first = (Object.keys(next) as (keyof Draft)[])[0]
    if (first) { document.getElementById('managed-' + first)?.focus(); return }
    pending.current = true
    setBusy(true)
    try {
      const token = await api<{ headerName: string; token: string }>('/auth/csrf')
      const updated = await api<ManagedUser>(account ? '/users/' + account.id : '/users', {
        method: account ? 'PUT' : 'POST', headers: { [token.headerName]: token.token },
        body: JSON.stringify(account ? { fullName, email: email || null, phone: account?.role === 'RESIDENT' ? null : phone || null }
          : { username, fullName, role: draft.role, password: draft.password }),
      })
      if (account && user?.role === 'ADMIN' && draft.password.trim()) {
        await api(`/users/${account.id}/admin-reset-password`, {
          method: 'POST',
          headers: { [token.headerName]: token.token },
          body: JSON.stringify({ newPassword: draft.password }),
        })
      }
      setDraft(current => ({ ...current, password: '' }))
      onSaved(updated)
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không lưu được tài khoản. Vui lòng thử lại.')
    } finally { pending.current = false; setBusy(false) }
  }
  if (!account && user?.role !== 'ADMIN') return null
  return <Modal open title={account ? 'Sửa thông tin tài khoản' : 'Cấp tài khoản mới'} onClose={onClose} busy={busy} initialFocus={firstInput}>
    <form id="managed-user-form" onSubmit={submit} noValidate aria-busy={busy}>
      <div className="user-form-fields">
        <Input id="managed-username" ref={account ? undefined : firstInput} label="Tên đăng nhập" autoComplete="off"
          value={draft.username} readOnly={!!account} disabled={busy} required maxLength={64} error={fields.username}
          hint={account ? 'Tên đăng nhập không thay đổi.' : 'Tên riêng cho mỗi tài khoản; không chứa khoảng trắng.'}
          onChange={event => change('username', event.target.value)} />
        <Input id="managed-fullName" ref={account ? firstInput : undefined} label="Họ và tên" value={draft.fullName}
          required maxLength={120} readOnly={account?.role === 'RESIDENT'} disabled={busy} error={fields.fullName} onChange={event => change('fullName', event.target.value)} />
        {account ? <>
          <Input id="managed-email" label="Email" type="email" value={draft.email} maxLength={254} disabled={busy}
            error={fields.email} onChange={event => change('email', event.target.value)} />
          <Input readOnly={account?.role === 'RESIDENT'} hint={account?.role === 'RESIDENT' ? 'Sửa số điện thoại tại hồ sơ nhân khẩu.' : undefined} id="managed-phone" label="Số điện thoại" type="tel" value={draft.phone} maxLength={20} disabled={busy}
            error={fields.phone} onChange={event => change('phone', event.target.value)} />
        </> : <>
          <div className="ui-field"><label htmlFor="managed-role">Vai trò</label><SelectControl id="managed-role" className="ui-input" value={draft.role}
            disabled={busy} aria-invalid={fields.role ? true : undefined} aria-describedby={fields.role ? 'managed-role-error' : undefined}
            onChange={event => change('role', event.target.value)}><option value="ADMIN">Quản trị viên</option><option value="STAFF">Nhân viên</option></SelectControl>
            {fields.role && <p id="managed-role-error" className="field-error" role="alert">{fields.role}</p>}
            <p className="ui-hint">Tài khoản cư dân được tạo tự động khi tiếp nhận hộ gia đình.</p></div>
          <Input id="managed-password" label="Mật khẩu khởi tạo" autoComplete="new-password" type={visible ? 'text' : 'password'}
            value={draft.password} required maxLength={72} disabled={busy} error={fields.password} hint="Ít nhất 6 ký tự, tối đa 72 byte UTF-8."
            onChange={event => change('password', event.target.value)} endAdornment={<button type="button" className="password-toggle"
              disabled={busy} aria-controls="managed-password" aria-label={visible ? 'Ẩn mật khẩu khởi tạo' : 'Hiện mật khẩu khởi tạo'} aria-pressed={visible}
              onClick={() => setVisible(value => !value)}><AppIcon name={visible ? 'passwordHide' : 'passwordShow'} />{visible ? 'Ẩn' : 'Hiện'}</button>} />
        </>}
        {account && user?.role === 'ADMIN' && (
          <Input id="managed-reset-password" label="Đặt lại mật khẩu mới (tùy chọn)" autoComplete="new-password" type={visible ? 'text' : 'password'}
            value={draft.password} maxLength={72} disabled={busy} error={fields.password} hint="Để trống nếu không muốn đổi mật khẩu; tối thiểu 6 ký tự."
            onChange={event => change('password', event.target.value)} endAdornment={<button type="button" className="password-toggle"
              disabled={busy} aria-controls="managed-reset-password" aria-label={visible ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'} aria-pressed={visible}
              onClick={() => setVisible(value => !value)}><AppIcon name={visible ? 'passwordHide' : 'passwordShow'} />{visible ? 'Ẩn' : 'Hiện'}</button>} />
        )}
      </div>
      {error && <p className="login-error" role="alert">{error}</p>}
      <div className="ui-modal-actions"><Button variant="secondary" disabled={busy} onClick={onClose}>Hủy</Button>
        <Button type="submit" busy={busy} busyLabel="Đang lưu…">{account ? 'Lưu thay đổi' : 'Cấp tài khoản'}</Button></div>
    </form>
  </Modal>
}
