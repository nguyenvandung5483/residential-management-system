import { useEffect, useState } from 'react'
import { api } from '../lib/api'
import { LoginPage } from '../features/auth/pages/LoginPage'
import { Link, Route, Routes, useLocation } from 'react-router'
import { AppLayout } from '../layouts/AppLayout'
import { DashboardPage } from '../features/dashboard/DashboardPage'
import { GuestRoute, ProtectedRoute } from './ProtectedRoute'
import { StatusPage, StatusRoute } from './StatusPage'
import { UiPreviewPage } from '../features/dev/UiPreviewPage'
import { ProfilePage } from '../features/profile/pages/ProfilePage'
import { UsersPage } from '../features/users/pages/UsersPage'
import { ApartmentsPage } from '../features/apartments/pages/ApartmentsPage'
import { ApartmentDetailPage } from '../features/apartments/pages/ApartmentDetailPage'
import { HouseholdsPage } from '../features/households/pages/HouseholdsPage'
import { HouseholdDetailPage } from '../features/households/pages/HouseholdDetailPage'
import { ResidentsPage } from '../features/residents/pages/ResidentsPage'

type Overview = {
  application: string
  database: string
  totalUsers: number
  activeUsers: number
  roles: { role: string; count: number }[]
}

export function App() {
  const location = useLocation()
  useEffect(() => {
    const path = location.pathname.replace(/\/+$/, '') || '/'
    document.title = `${path === '/dashboard' ? 'Tổng quan' : path === '/profile' ? 'Hồ sơ cá nhân' : path === '/users' ? 'Quản lý tài khoản' : path === '/apartments' ? 'Căn hộ' : /^\/apartments\/[^/]+$/.test(path) ? 'Chi tiết căn hộ' : path === '/households' ? 'Hộ gia đình' : /^\/households\/[^/]+$/.test(path) ? 'Chi tiết hộ gia đình' : path === '/residents' ? 'Cư dân' : path === '/login' ? 'Đăng nhập' : path === '/403' ? 'Không có quyền' : import.meta.env.DEV && path === '/dev/ui' ? 'Mẫu giao diện' : path === '/' ? 'Nền tảng' : 'Không tìm thấy trang'} | BlueMoon`
    window.scrollTo(0, 0)
    document.getElementById('main-content')?.focus()
  }, [location.pathname])
  return <Routes>
    <Route path="/" element={<FoundationPage />} />
    <Route path="/403" element={<StatusRoute code={403} />} />
    <Route element={<GuestRoute />}><Route path="/login" element={<LoginPage />} /></Route>
    <Route element={<ProtectedRoute />}>
      <Route element={<AppLayout />}>
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/profile" element={<ProfilePage />} />
        <Route element={<ProtectedRoute roles={['ADMIN', 'STAFF', 'OWNER']} />}>
          <Route path="/apartments" element={<ApartmentsPage />} />
          <Route path="/apartments/:id" element={<ApartmentDetailPage />} />
          <Route path="/households" element={<HouseholdsPage />} />
          <Route path="/households/:id" element={<HouseholdDetailPage />} />
          <Route path="/residents" element={<ResidentsPage />} />
        </Route>
        <Route element={<ProtectedRoute roles={['ADMIN']} />}>
          {import.meta.env.DEV && <Route path="/dev/ui" element={<UiPreviewPage />} />}
          <Route path="/users" element={<UsersPage />} />
          <Route path="/users/*" element={<StatusPage code={404} />} />
        </Route>
      </Route>
    </Route>
    <Route path="*" element={<StatusRoute code={404} />} />
  </Routes>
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
      <header className="brand"><span className="brand-mark">B</span> BlueMoon <Link className="login-link" to="/login">Đăng nhập →</Link></header>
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
