import { useState } from 'react'
import { LoginForm } from '../components/LoginForm'
import { useAuth } from '../hooks/AuthProvider'
import { Link } from 'react-router'
import { api } from '../../../lib/api'
import { AppIcon } from '../../../components/ui/AppIcon'

export function LoginPage() {
  const { login, sessionNotice } = useAuth()
  const [forgotPassword, setForgotPassword] = useState(false)
  return (
    <main className="login-shell">
      <section className="login-intro" aria-labelledby="welcome-title">
        <Link className="brand" to="/" aria-label="BlueMoon — trang chủ"><span className="brand-mark">B</span> BlueMoon</Link>
        <div className="login-welcome">
          <p className="eyebrow">QUẢN LÝ CHUNG CƯ</p>
          <h1 id="welcome-title">Chào mừng<br />bạn trở lại.</h1>
          <p className="description">Một nơi để quản lý căn hộ, cư dân<br className="desktop-break" /> và các khoản thu của BlueMoon.</p>
        </div>
        <p className="login-caption">Đồng hành cùng ban quản lý mỗi ngày.</p>
      </section>
      <section className="login-card" aria-labelledby="login-title">
        <p className="eyebrow">CỔNG NỘI BỘ BLUEMOON</p>
        <h2 id="login-title">{forgotPassword ? 'Quên mật khẩu?' : 'Đăng nhập'}</h2>
        <p className="description">{forgotPassword ? 'Nhập email đã liên kết với tài khoản để nhận hướng dẫn đặt lại mật khẩu.' : 'Nhập thông tin tài khoản để tiếp tục.'}</p>
        {forgotPassword ? <ForgotPasswordBox onBack={() => setForgotPassword(false)} /> : <>
          {sessionNotice && <p className="profile-success" role="status">{sessionNotice}</p>}
          <LoginForm onSubmit={login} />
          <div className="forgot-password-entry"><button className="forgot-password-link" type="button" onClick={() => setForgotPassword(true)}>Quên mật khẩu?</button></div>
        </>}
      </section>
    </main>
  )
}

function ForgotPasswordBox({ onBack }: { onBack: () => void }) {
  const [email, setEmail] = useState('')
  const [busy, setBusy] = useState(false)
  const [sent, setSent] = useState(false)
  const [error, setError] = useState('')

  async function handleSend(e: React.FormEvent) {
    e.preventDefault()
    if (busy) return
    setError('')
    setBusy(true)
    try {
      await api('/auth/forgot-password', { method: 'POST', body: JSON.stringify({ email: email.trim() }) })
      setSent(true)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không gửi được yêu cầu')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="forgot-password-content">
      {sent ? <div className="forgot-password-success" role="status">
        <AppIcon name="approve" />
        <h3>Kiểm tra hộp thư của bạn</h3>
        <p>Nếu email khớp với tài khoản trong hệ thống, bạn sẽ nhận được liên kết đặt lại mật khẩu.</p>
        <p>Hãy kiểm tra cả thư mục thư rác nếu chưa thấy email.</p>
      </div> : <form className="login-form" onSubmit={handleSend} aria-busy={busy}>
        <div className="login-field">
          <label htmlFor="forgot-password-email">Email tài khoản</label>
          <input id="forgot-password-email" type="email" autoComplete="email" autoFocus required maxLength={254} disabled={busy} value={email} onChange={event => { setEmail(event.target.value); setError('') }} placeholder="Nhập email của bạn" />
        </div>
        {error && <p className="login-error" role="alert">{error}</p>}
        <button type="submit" className="login-submit" disabled={busy}>{busy ? 'Đang gửi yêu cầu…' : 'Gửi liên kết đặt lại mật khẩu'}</button>
      </form>}
      <button className="forgot-password-link forgot-password-back" type="button" disabled={busy} onClick={onBack}><AppIcon name="back" /> Quay lại đăng nhập</button>
    </div>
  )
}
