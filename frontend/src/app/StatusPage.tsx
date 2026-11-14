import { Link } from 'react-router'
import { useAuth } from '../features/auth/hooks/AuthProvider'
import { AppLayout } from '../layouts/AppLayout'
import { SessionCheck } from './ProtectedRoute'

export function StatusPage({ code }: { code: 403 | 404 }) {
  const { user } = useAuth()
  return (
    <section className="route-status" aria-labelledby="route-status-title">
      <p className="route-status-code">{code}</p>
      <h1 id="route-status-title">{code === 403 ? 'Bạn không có quyền truy cập' : 'Không tìm thấy trang'}</h1>
      <p className="description">{code === 403
        ? 'Tài khoản hiện tại không được phép mở trang này. Liên hệ quản trị viên nếu bạn cần hỗ trợ.'
        : 'Đường dẫn này chưa có hoặc không còn tồn tại. Bạn có thể quay về để tiếp tục làm việc.'}</p>
      <Link className="status-page-link" to={user ? '/dashboard' : '/login'}>{user ? 'Về tổng quan' : 'Đến trang đăng nhập'}</Link>
    </section>
  )
}

export function StatusRoute({ code }: { code: 403 | 404 }) {
  const { user, loading, error } = useAuth()
  if (loading || error) return <SessionCheck />
  return user ? <AppLayout><StatusPage code={code} /></AppLayout> : <main className="shell"><StatusPage code={code} /></main>
}
