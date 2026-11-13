import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError } from '../../../lib/api'

export type LoginCredentials = { username: string; password: string }

type Props = { onSubmit: (credentials: LoginCredentials) => Promise<void> }

export function LoginForm({ onSubmit }: Props) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [visible, setVisible] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')
  const [fields, setFields] = useState<{ username?: string; password?: string }>({})
  const usernameInput = useRef<HTMLInputElement>(null)
  const passwordInput = useRef<HTMLInputElement>(null)
  const pending = useRef(false)

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return
    const next = {
      username: username.trim() ? undefined : 'Vui lòng nhập tên đăng nhập.',
      password: password ? undefined : 'Vui lòng nhập mật khẩu.',
    }
    setFields(next)
    setError('')
    if (next.username || next.password) {
      if (next.username) usernameInput.current?.focus()
      else passwordInput.current?.focus()
      return
    }
    pending.current = true
    setSubmitting(true)
    try {
      await onSubmit({ username: username.trim(), password })
    } catch (cause: unknown) {
      if (cause instanceof ApiError) setFields(cause.fieldErrors)
      setError(cause instanceof Error ? cause.message : 'Không đăng nhập được. Vui lòng thử lại.')
    } finally {
      pending.current = false
      setSubmitting(false)
    }
  }

  return (
    <form className="login-form" onSubmit={submit} noValidate aria-busy={submitting}>
      <div className="login-field">
        <label htmlFor="username">Tên đăng nhập</label>
        <input id="username" name="username" ref={usernameInput} autoComplete="username"
          autoCapitalize="none" spellCheck={false} required maxLength={64}
          value={username} disabled={submitting} aria-invalid={!!fields.username}
          aria-describedby={fields.username ? 'username-error' : undefined}
          onChange={event => { setUsername(event.target.value); setFields(value => ({ ...value, username: undefined })); setError('') }} />
        {fields.username && <p id="username-error" className="field-error" role="alert">{fields.username}</p>}
      </div>
      <div className="login-field">
        <label htmlFor="password">Mật khẩu</label>
        <div className="password-control">
          <input id="password" name="password" ref={passwordInput} type={visible ? 'text' : 'password'}
            autoComplete="current-password" required value={password} disabled={submitting}
            aria-invalid={!!fields.password} aria-describedby={fields.password ? 'password-error' : undefined}
            onChange={event => { setPassword(event.target.value); setFields(value => ({ ...value, password: undefined })); setError('') }} />
          <button type="button" className="password-toggle" disabled={submitting}
            aria-label={visible ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'} aria-pressed={visible}
            aria-controls="password" onClick={() => setVisible(value => !value)}>{visible ? 'Ẩn' : 'Hiện'}</button>
        </div>
        {fields.password && <p id="password-error" className="field-error" role="alert">{fields.password}</p>}
      </div>
      {error && <p className="login-error" role="alert">{error}</p>}
      <button className="login-submit" type="submit" disabled={submitting}>{submitting ? 'Đang đăng nhập…' : 'Đăng nhập'}</button>
      <p className="login-help">Sử dụng tài khoản do ban quản lý cấp. Liên hệ quản trị viên nếu bạn cần hỗ trợ truy cập.</p>
    </form>
  )
}
