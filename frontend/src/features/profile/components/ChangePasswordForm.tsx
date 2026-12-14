import { AppIcon } from '../../../components/ui/AppIcon'
import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { api, ApiError } from '../../../lib/api'
import { Button } from '../../../components/ui/Button'
import { ModalForm } from '../../../components/ui/Modal'
import { Input } from '../../../components/ui/Input'
import { useAuth } from '../../auth/hooks/AuthProvider'

type Passwords = { currentPassword: string; newPassword: string; confirmPassword: string }
const empty: Passwords = { currentPassword: '', newPassword: '', confirmPassword: '' }
const inputs = [
  { field: 'currentPassword', id: 'password-current', label: 'Mật khẩu hiện tại', autoComplete: 'current-password' },
  { field: 'newPassword', id: 'password-new', label: 'Mật khẩu mới', autoComplete: 'new-password' },
  { field: 'confirmPassword', id: 'password-confirm', label: 'Xác nhận mật khẩu mới', autoComplete: 'new-password' },
] as const

export function ChangePasswordForm({ disabled = false, onBusyChange, onCancel }: { disabled?: boolean; onBusyChange?: (busy: boolean) => void; onCancel?: () => void }) {
  const [values, setValues] = useState<Passwords>(empty)
  const [visible, setVisible] = useState<Partial<Record<keyof Passwords, boolean>>>({})
  const [fields, setFields] = useState<Partial<Record<keyof Passwords, string>>>({})
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const sending = useRef(false)
  const { clearSession } = useAuth()
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (sending.current || disabled) return
    const next: Partial<Record<keyof Passwords, string>> = {}
    const bytes = (value: string) => new TextEncoder().encode(value).length
    if (!values.currentPassword.trim()) next.currentPassword = 'Vui lòng nhập mật khẩu hiện tại.'
    else if (bytes(values.currentPassword) > 72) next.currentPassword = 'Mật khẩu hiện tại tối đa 72 byte UTF-8.'
    if (!values.newPassword.trim() || values.newPassword.length < 6) next.newPassword = 'Mật khẩu mới cần ít nhất 6 ký tự.'
    else if (bytes(values.newPassword) > 72) next.newPassword = 'Mật khẩu mới tối đa 72 byte UTF-8.'
    else if (values.newPassword === values.currentPassword) next.newPassword = 'Mật khẩu mới phải khác mật khẩu hiện tại.'
    if (!values.confirmPassword || values.confirmPassword !== values.newPassword) next.confirmPassword = 'Mật khẩu xác nhận chưa khớp.'
    setFields(next)
    setError('')
    const first = inputs.find(input => next[input.field])
    if (first) { document.getElementById(first.id)?.focus(); return }
    sending.current = true
    setBusy(true)
    onBusyChange?.(true)
    try {
      const token = await api<{ headerName: string; token: string }>('/auth/csrf')
      await api('/auth/change-password', { method: 'POST', headers: { [token.headerName]: token.token }, body: JSON.stringify(values) })
      setValues(empty)
      clearSession('Đổi mật khẩu thành công. Vui lòng đăng nhập lại.')
    } catch (cause) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không đổi được mật khẩu. Vui lòng thử lại.')
    } finally { sending.current = false; setBusy(false); onBusyChange?.(false) }
  }
  return <ModalForm id="change-password-form" aria-label="Biểu mẫu đổi mật khẩu" onSubmit={submit} noValidate aria-busy={busy}>
    <p className="description">Sau khi đổi thành công, bạn cần đăng nhập lại trên mọi thiết bị.</p>
    {disabled && <p className="ui-hint">Hoàn tất hoặc hủy chỉnh sửa hồ sơ trước khi đổi mật khẩu.</p>}

      <div className="profile-fields">{inputs.map(input => <Input key={input.field} id={input.id} label={input.label} required
        type={visible[input.field] ? 'text' : 'password'} autoComplete={input.autoComplete} value={values[input.field]}
        disabled={busy || disabled} maxLength={input.field === 'currentPassword' ? 256 : 72} error={fields[input.field]}
        hint={input.field === 'newPassword' ? 'Ít nhất 6 ký tự, tối đa 72 byte UTF-8; không cắt khoảng trắng.' : undefined}
        onChange={event => { setValues(current => ({ ...current, [input.field]: event.target.value })); setFields(current => ({ ...current, [input.field]: undefined })); setError('') }}
        endAdornment={<button type="button" className="password-toggle" disabled={busy || disabled} aria-controls={input.id}
          aria-label={`${visible[input.field] ? 'Ẩn' : 'Hiện'} ${input.label.toLocaleLowerCase('vi')}`} aria-pressed={!!visible[input.field]}
          onClick={() => setVisible(current => ({ ...current, [input.field]: !current[input.field] }))}><AppIcon name={visible[input.field] ? 'passwordHide' : 'passwordShow'} />{visible[input.field] ? 'Ẩn' : 'Hiện'}</button>} />)}</div>
      {error && <p className="login-error" role="alert">{error}</p>}
      <div className="profile-actions"><Button variant="secondary" disabled={busy || disabled} onClick={() => {
        setValues(empty); setVisible({}); setFields({}); setError(''); onCancel?.()
      }}>Hủy</Button><Button type="submit" busy={busy} busyLabel="Đang đổi…" disabled={disabled}><AppIcon name="key" />Đổi mật khẩu</Button></div>
  </ModalForm>
}
