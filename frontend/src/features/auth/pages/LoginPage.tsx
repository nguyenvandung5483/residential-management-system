import { LoginForm } from '../components/LoginForm'
import { useAuth } from '../hooks/AuthProvider'
import { Link } from 'react-router'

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
      </section>
    </main>
  )
}
