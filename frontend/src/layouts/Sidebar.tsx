import { Tooltip } from '../components/ui/Tooltip'
import { AppIcon } from '../components/ui/AppIcon'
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
        <Tooltip label="Tổng quan"><NavLink className="sidebar-link" to="/dashboard" end aria-label="Tổng quan">
          <AppIcon name="dashboard" />
          <span className="sidebar-label">Tổng quan</span>
        </NavLink></Tooltip>
        <Tooltip label="Hồ sơ cá nhân"><NavLink className="sidebar-link" to="/profile" end aria-label="Hồ sơ cá nhân">
          <AppIcon name="profile" /><span className="sidebar-label">Hồ sơ cá nhân</span>
        </NavLink></Tooltip>
        {(user?.role === 'ADMIN' || user?.role === 'STAFF') && <Tooltip label="Quản lý tài khoản"><NavLink className="sidebar-link" to="/users" end aria-label="Quản lý tài khoản">
          <AppIcon name="role" /><span className="sidebar-label">Quản lý tài khoản</span>
        </NavLink></Tooltip>}
        {(user?.role === 'ADMIN' || user?.role === 'STAFF' || user?.role === 'RESIDENT') &&
          <Tooltip label="Căn hộ"><NavLink className="sidebar-link" to="/apartments" aria-label="Căn hộ">
            <AppIcon name="building" /><span className="sidebar-label">Căn hộ</span>
          </NavLink></Tooltip>}
        {user?.role === 'RESIDENT' && <Tooltip label="Hộ gia đình"><NavLink className="sidebar-link" to="/my-household" aria-label="Hộ gia đình"><AppIcon name="house" /><span className="sidebar-label">Hộ gia đình</span></NavLink></Tooltip>}
        {user?.role !== 'RESIDENT' && <>
          <Tooltip label="Hộ gia đình"><NavLink className="sidebar-link" to="/households" aria-label="Hộ gia đình">
            <AppIcon name="house" /><span className="sidebar-label">Hộ gia đình</span>
          </NavLink></Tooltip>
          <Tooltip label="Nhân khẩu"><NavLink className="sidebar-link" to="/residents" aria-label="Nhân khẩu">
            <AppIcon name="people" /><span className="sidebar-label">Nhân khẩu</span>
          </NavLink></Tooltip>
        </>}
        {(user?.role === 'ADMIN' || user?.role === 'STAFF' || user?.role === 'RESIDENT') &&
          <Tooltip label={user?.role === 'RESIDENT' ? 'Yêu cầu của tôi' : 'Yêu cầu nhân khẩu'}><NavLink className="sidebar-link" to={user?.role === 'RESIDENT' ? '/my-requests' : '/residence-requests'} aria-label={user?.role === 'RESIDENT' ? 'Yêu cầu của tôi' : 'Yêu cầu nhân khẩu'}>
            <AppIcon name="requests" /><span className="sidebar-label">{user?.role === 'RESIDENT' ? 'Yêu cầu của tôi' : 'Yêu cầu nhân khẩu'}</span>
          </NavLink></Tooltip>}
      </nav>
      <div className="sidebar-bottom">
        <p className="sidebar-label">BlueMoon<br /><span>Hệ thống quản lý nội bộ</span></p>
        <Tooltip label={collapsed ? 'Mở rộng' : 'Thu gọn'}><button className="sidebar-collapse" type="button" onClick={onCollapse} aria-controls="app-sidebar"
          aria-expanded={!collapsed} aria-label={collapsed ? 'Mở rộng thanh điều hướng' : 'Thu gọn thanh điều hướng'}
         >
          <AppIcon className="sidebar-collapse-icon" name={collapsed ? 'chevronRight' : 'chevronLeft'} /><span className="sidebar-label">Thu gọn</span>
        </button></Tooltip>
      </div>
    </aside>
  )
}
