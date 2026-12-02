import { useAuth } from '../auth/hooks/AuthProvider'
import { Badge } from '../../components/ui/Badge'
import { ManagementDashboard } from './ManagementDashboard'

export function DashboardPage() {
  const { user } = useAuth()
  if (!user) return null
  if (user.role === 'ADMIN' || user.role === 'STAFF') return <ManagementDashboard fullName={user.fullName} />
  return (
    <>
      <section className="dashboard-intro">
        <p className="eyebrow">KHÔNG GIAN LÀM VIỆC</p>
        <h1>Xin chào, {user.fullName}.</h1>
        <p className="description">Bạn đã đăng nhập thành công vào BlueMoon.</p>
      </section>
      <div className="dashboard-grid">
        <section className="panel account-panel" aria-labelledby="account-title">
          <div className="panel-heading"><h2 id="account-title">Thông tin tài khoản</h2><Badge>{user.role}</Badge></div>
          <dl className="account-details"><div><dt>Họ và tên</dt><dd>{user.fullName}</dd></div>
            <div><dt>Tên đăng nhập</dt><dd>{user.username}</dd></div>
            <div><dt>Vai trò</dt><dd>Cư dân</dd></div></dl>
        </section>
        <section className="workspace-note" aria-labelledby="workspace-title">
          <span className="workspace-symbol" aria-hidden="true">B</span>
          <h2 id="workspace-title">Quản lý từ một nơi.</h2>
          <p>Các chức năng quản lý căn hộ, cư dân và khoản thu sẽ được bổ sung trong những bước tiếp theo.</p>
          <p>Menu bên trái sẽ hiển thị các chức năng khi sẵn sàng sử dụng.</p>
        </section>
      </div>
    </>
  )
}
