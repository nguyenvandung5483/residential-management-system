import { Link, NavLink } from 'react-router'

type Props = { collapsed: boolean; onCollapse: () => void }

export function Sidebar({ collapsed, onCollapse }: Props) {
  return (
    <aside id="app-sidebar" className="app-sidebar" aria-label="Thanh điều hướng">
      <Link className="brand sidebar-brand" to="/dashboard" aria-label="BlueMoon — Tổng quan">
        <span className="brand-mark">B</span><span className="sidebar-label">BlueMoon</span>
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
      </nav>
      <div className="sidebar-bottom">
        <p className="sidebar-label">BlueMoon<br /><span>Hệ thống quản lý nội bộ</span></p>
        <button className="sidebar-collapse" type="button" onClick={onCollapse} aria-controls="app-sidebar"
          aria-expanded={!collapsed} aria-label={collapsed ? 'Mở rộng thanh điều hướng' : 'Thu gọn thanh điều hướng'}
          title={collapsed ? 'Mở rộng' : 'Thu gọn'}>
          <span aria-hidden="true">{collapsed ? '»' : '«'}</span><span className="sidebar-label">Thu gọn</span>
        </button>
      </div>
    </aside>
  )
}
