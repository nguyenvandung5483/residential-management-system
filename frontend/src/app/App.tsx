import { useEffect, useRef, useState } from 'react'
import { api } from '../lib/api'
import { LoginPage } from '../features/auth/pages/LoginPage'
import { useAuth } from '../features/auth/hooks/AuthProvider'

type Overview = {
  application: string
  database: string
  totalUsers: number
  activeUsers: number
  roles: { role: string; count: number }[]
}

export function App() {
  const { user, loading, error, refresh, logout } = useAuth()
  const [loggingOut, setLoggingOut] = useState(false)
  const [logoutError, setLogoutError] = useState('')
  const logoutPending = useRef(false)
  async function signOut() {
    if (logoutPending.current) return
    logoutPending.current = true
    setLoggingOut(true)
    setLogoutError('')
    try { await logout() }
    catch (cause) { setLogoutError(cause instanceof Error ? cause.message : 'Không đăng xuất được. Vui lòng thử lại.') }
    finally { logoutPending.current = false; setLoggingOut(false) }
  }
  const path = window.location.pathname.replace(/\/$/, '') || '/'
  const authPage = path === '/login' || path === '/dashboard'
  const redirect = !loading && !error && authPage
    ? path === '/login' && user ? '/dashboard' : path === '/dashboard' && !user ? '/login' : null
    : null
  useEffect(() => { if (redirect) window.location.replace(redirect) }, [redirect])
  if (authPage && (loading || redirect)) return <main className="shell"><p role="status">Đang kiểm tra phiên đăng nhập…</p></main>
  if (authPage && error) return <main className="shell"><div role="alert"><p>{error}</p><button onClick={() => void refresh()}>Thử lại</button></div></main>
  if (path === '/login') return <LoginPage />
  if (path === '/dashboard' && user) return (
    <main className="shell">
      <header className="brand"><span className="brand-mark">B</span> BlueMoon
        <button className="logout-button" onClick={() => void signOut()} disabled={loggingOut}>{loggingOut ? 'Đang đăng xuất…' : 'Đăng xuất'}</button>
      </header>
      {logoutError && <p className="login-error" role="alert">{logoutError}</p>}
      <section className="intro"><p className="eyebrow">TỔNG QUAN</p><h1>Xin chào, {user.fullName}.</h1>
        <p className="description">Bạn đã đăng nhập thành công vào BlueMoon.</p></section>
      <section className="panel"><h2>Thông tin tài khoản</h2><p>Tên đăng nhập: <strong>{user.username}</strong></p>
        <p>Vai trò: <strong>{user.role}</strong></p><p className="muted">Các chức năng quản lý sẽ được bổ sung ở những phần tiếp theo.</p></section>
    </main>
  )
  return <FoundationPage />
}

function FoundationPage() {
  const [data, setData] = useState<Overview | null>(null)
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(true)
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const controller = new AbortController()
    setLoading(true)
    setError('')
    api<Overview>('/dev/overview', { signal: controller.signal })
      .then(setData)
      .catch((cause: unknown) => {
        if (!controller.signal.aborted) {
          setError(cause instanceof Error ? cause.message : 'Không tải được dữ liệu.')
        }
      })
      .finally(() => { if (!controller.signal.aborted) setLoading(false) })
    return () => controller.abort()
  }, [attempt])

  return (
    <main className="shell">
      <header className="brand"><span className="brand-mark">B</span> BlueMoon <a className="login-link" href="/login">Đăng nhập →</a></header>
      <section className="intro">
        <p className="eyebrow">QUẢN LÝ CHUNG CƯ</p>
        <h1>Một khởi đầu rõ ràng<br />cho ngôi nhà chung.</h1>
        <p className="description">Nền tảng quản lý căn hộ, cư dân và các khoản thu của BlueMoon.</p>
      </section>
      <section className="panel" aria-labelledby="status-title" aria-busy={loading}>
        <div className="panel-heading">
          <div><p className="eyebrow">MÔI TRƯỜNG PHÁT TRIỂN</p><h2 id="status-title">Kết nối hệ thống</h2></div>
          <span className={`status ${error ? 'status-error' : ''}`}>{loading ? 'Đang kiểm tra' : error ? 'Cần kiểm tra' : 'Đã kết nối'}</span>
        </div>
        {loading ? <p role="status">Đang đọc dữ liệu từ máy chủ…</p> : error ? (
          <div className="error" role="alert">
            <p>{error}</p>
            <p className="muted">Trang kiểm tra dữ liệu hoạt động khi backend chạy với profile dev.</p>
            <button onClick={() => setAttempt(value => value + 1)}>Thử lại</button>
          </div>
        ) : data && (
          <>
            <div className="stats">
              <article><span>Database</span><strong>{data.database}</strong><small>Đã đọc dữ liệu thực</small></article>
              <article><span>Tài khoản</span><strong>{data.totalUsers}</strong><small>{data.activeUsers} đang hoạt động</small></article>
              <article><span>Vai trò</span><strong>{data.roles.length}</strong><small>{data.roles.map(item => `${item.role}: ${item.count}`).join(' · ')}</small></article>
            </div>
            <p className="footnote">Dữ liệu được đọc qua Spring Boot từ MySQL. Đây là trang kiểm tra nền tảng trước khi xây dựng các chức năng quản lý.</p>
          </>
        )}
      </section>
      <footer>BlueMoon · Phase 1</footer>
    </main>
  )
}
