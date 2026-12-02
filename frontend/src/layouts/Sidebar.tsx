import { Link, NavLink } from 'react-router'
import { useAuth } from '../features/auth/hooks/AuthProvider'

type Props = { collapsed: boolean; onCollapse: () => void }

export function Sidebar({ collapsed, onCollapse }: Props) {
  const { user } = useAuth()
  return (
    <aside id="app-sidebar" className="app-sidebar" aria-label="Thanh điều hướng">
      <Link className="brand sidebar-brand" to="/dashboard" aria-label="BlueMoon — Tổng quan">
        <span className="brand-mark" aria-hidden="true">
          <svg width="36" height="36" viewBox="0 0 40 40" fill="none">
            <path d="M29.5 29.8A16 16 0 0 1 19.2 2.7a17 17 0 1 0 18.1 22.5 15.9 15.9 0 0 1-7.8 4.6Z" fill="currentColor" />
            <path d="M26 6v6m-3-3h6" stroke="currentColor" strokeWidth="2" strokeLinecap="round" />
          </svg>
        </span><span className="sidebar-label">BlueMoon</span>
      </Link>
      <div className="sidebar-section sidebar-label">KHÔNG GIAN LÀM VIỆC</div>
      <nav aria-label="Điều hướng chính">
        <NavLink className="sidebar-link" to="/dashboard" end aria-label="Tổng quan" title="Tổng quan">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
            <rect x="3" y="3" width="7" height="7" rx="1.5" /><rect x="14" y="3" width="7" height="7" rx="1.5" />
            <rect x="3" y="14" width="7" height="7" rx="1.5" /><rect x="14" y="14" width="7" height="7" rx="1.5" />
          </svg>
          <span className="sidebar-label">Tổng quan</span>
        </NavLink>
        <NavLink className="sidebar-link" to="/profile" end aria-label="Hồ sơ cá nhân" title="Hồ sơ cá nhân">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
            <circle cx="12" cy="8" r="4" /><path d="M4 21v-2a8 8 0 0 1 16 0v2" />
          </svg><span className="sidebar-label">Hồ sơ cá nhân</span>
        </NavLink>
        {(user?.role === 'ADMIN' || user?.role === 'STAFF') && <NavLink className="sidebar-link" to="/users" end aria-label="Quản lý tài khoản" title="Quản lý tài khoản">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
            <circle cx="9" cy="8" r="3" /><path d="M3 21v-3a6 6 0 0 1 12 0v3M16 5a3 3 0 0 1 0 6M18 15a5 5 0 0 1 3 5" />
          </svg><span className="sidebar-label">Quản lý tài khoản</span>
        </NavLink>}
        {(user?.role === 'ADMIN' || user?.role === 'STAFF' || user?.role === 'RESIDENT') &&
          <NavLink className="sidebar-link" to="/apartments" aria-label="Căn hộ" title="Căn hộ">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
              <rect x="5" y="3" width="14" height="18" rx="1.5" /><path d="M9 7h2M13 7h2M9 11h2M13 11h2M10 21v-6h4v6" />
            </svg><span className="sidebar-label">Căn hộ</span>
          </NavLink>}
        {user?.role === 'RESIDENT' && <NavLink className="sidebar-link" to="/my-household" aria-label="Hộ gia đình" title="Hộ gia đình"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true"><circle cx="9" cy="8" r="3" /><path d="M3 21v-3a6 6 0 0 1 12 0v3M16 5a3 3 0 0 1 0 6M18 15a5 5 0 0 1 3 5" /></svg><span className="sidebar-label">Hộ gia đình</span></NavLink>}
        {user?.role !== 'RESIDENT' && <>
          <NavLink className="sidebar-link" to="/households" aria-label="Hộ gia đình" title="Hộ gia đình">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
              <path d="M3 10.5 12 3l9 7.5" /><path d="M5 9.5V20a1 1 0 0 0 1 1h12a1 1 0 0 0 1-1V9.5" /><path d="M9.5 21v-6h5v6" />
            </svg><span className="sidebar-label">Hộ gia đình</span>
          </NavLink>
          <NavLink className="sidebar-link" to="/residents" aria-label="Cư dân" title="Cư dân">
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
              <circle cx="9" cy="8" r="3" /><path d="M3 20v-2a5 5 0 0 1 10 0v2" /><circle cx="17" cy="9" r="2.5" /><path d="M16 14.5a4.5 4.5 0 0 1 5 4.5v1" />
            </svg><span className="sidebar-label">Cư dân</span>
          </NavLink>
        </>}
        {(user?.role === 'ADMIN' || user?.role === 'STAFF' || user?.role === 'RESIDENT') &&
          <NavLink className="sidebar-link" to={user?.role === 'RESIDENT' ? '/my-requests' : '/residence-requests'} aria-label={user?.role === 'RESIDENT' ? 'Yêu cầu của tôi' : 'Yêu cầu nhân khẩu'} title={user?.role === 'RESIDENT' ? 'Yêu cầu của tôi' : 'Yêu cầu nhân khẩu'}>
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" aria-hidden="true">
              <rect x="5" y="3" width="14" height="18" rx="2" /><path d="M9 7h6M9 11h6M9 15h4" />
            </svg><span className="sidebar-label">{user?.role === 'RESIDENT' ? 'Yêu cầu của tôi' : 'Yêu cầu nhân khẩu'}</span>
          </NavLink>}
      </nav>
      <div className="sidebar-bottom">
        <p className="sidebar-label">BlueMoon<br /><span>Hệ thống quản lý nội bộ</span></p>
        <button className="sidebar-collapse" type="button" onClick={onCollapse} aria-controls="app-sidebar"
          aria-expanded={!collapsed} aria-label={collapsed ? 'Mở rộng thanh điều hướng' : 'Thu gọn thanh điều hướng'}
          title={collapsed ? 'Mở rộng' : 'Thu gọn'}>
          <svg className="sidebar-collapse-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
            <path d={collapsed ? 'm9 6 6 6-6 6' : 'm15 6-6 6 6 6'} />
          </svg><span className="sidebar-label">Thu gọn</span>
        </button>
      </div>
    </aside>
  )
}
