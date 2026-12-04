import { useState } from 'react'
import { LoginForm } from '../components/LoginForm'
import { useAuth } from '../hooks/AuthProvider'
import { Link } from 'react-router'
import { api } from '../../../lib/api'

export function LoginPage() {
  const { login, sessionNotice } = useAuth()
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
        <h2 id="login-title">Đăng nhập</h2>
        <p className="description">Nhập thông tin tài khoản để tiếp tục.</p>
        {sessionNotice && <p className="profile-success" role="status">{sessionNotice}</p>}
        <LoginForm onSubmit={login} />
        <ForgotPasswordBox />
      </section>
    </main>
  )
}

function ForgotPasswordBox() {
  const [open, setOpen] = useState(false)
  const [email, setEmail] = useState('')
  const [busy, setBusy] = useState(false)
  const [sent, setSent] = useState(false)
  const [error, setError] = useState('')

  async function handleSend(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    setBusy(true)
    try {
      await api('/auth/forgot-password', { method: 'POST', body: JSON.stringify({ email }) })
      setSent(true)
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Không gửi được yêu cầu')
    } finally {
      setBusy(false)
    }
  }

  return (
    <div style={{ marginTop: '14px', textAlign: 'center' }}>
      <button type="button" onClick={() => { setOpen((p) => !p); setSent(false); setError('') }} style={{ background: 'none', border: 'none', color: '#2563eb', fontSize: '13px', fontWeight: 500, cursor: 'pointer' }}>
        {open ? 'Đóng quên mật khẩu' : 'Quên mật khẩu?'}
      </button>
      {open && (
        <form onSubmit={handleSend} style={{ marginTop: '10px', padding: '12px', borderRadius: '10px', backgroundColor: '#f8fafc', border: '1px solid #e2e8f0', textAlign: 'left', display: 'flex', flexDirection: 'column', gap: '8px' }}>
          {sent ? (
            <p style={{ margin: 0, fontSize: '13px', color: '#059669' }}>
              Nếu email tồn tại trong hệ thống, liên kết đặt lại mật khẩu đã được gửi về Gmail của bạn!
            </p>
          ) : (
            <>
              <label style={{ fontSize: '12px', fontWeight: 500, color: '#334155' }}>Nhập Gmail tài khoản của bạn:</label>
              <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} placeholder="example@gmail.com" style={{ padding: '8px 10px', borderRadius: '6px', border: '1px solid #cbd5e1', fontSize: '13px' }} />
              {error && <span style={{ fontSize: '12px', color: '#dc2626' }}>{error}</span>}
              <button type="submit" className="btn btn-primary" disabled={busy} style={{ fontSize: '13px', padding: '7px 12px' }}>
                {busy ? 'Đang gửi...' : 'Gửi link đặt lại mật khẩu'}
              </button>
            </>
          )}
        </form>
      )}
    </div>
  )
}
