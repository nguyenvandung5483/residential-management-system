import { Tooltip } from '../components/ui/Tooltip'
import { AppIcon, type IconName } from '../components/ui/AppIcon'
import { Link, NavLink } from 'react-router'
import { useAuth } from '../features/auth/hooks/AuthProvider'

type Props = { collapsed: boolean; onCollapse: () => void }

export function Sidebar({ collapsed, onCollapse }: Props) {
  const { user } = useAuth()
  const manage = user?.role === 'ADMIN' || user?.role === 'STAFF'
  const groups: { title: string; links: { to: string; label: string; icon: IconName; end?: boolean }[] }[] = [
    { title: 'TỔNG QUAN', links: [{ to: '/dashboard', label: 'Tổng quan', icon: 'dashboard', end: true }, { to: '/news', label: 'Tin tức', icon: 'requests', end: true }] },
    { title: 'QUẢN LÝ CƯ DÂN', links: [
      ...(manage || user?.role === 'RESIDENT' ? [{ to: '/apartments', label: 'Căn hộ', icon: 'building' as const }] : []),
      ...(manage ? [{ to: '/households', label: 'Hộ gia đình', icon: 'house' as const }, { to: '/residents', label: 'Nhân khẩu', icon: 'people' as const }, { to: '/residence-requests', label: 'Yêu cầu nhân khẩu', icon: 'requests' as const }] : []),
      ...(manage ? [{ to: '/residence-registrations', label: 'Đăng ký cư trú', icon: 'registrations' as const }, { to: '/residence-events', label: 'Biến động cư trú', icon: 'history' as const }] : []),
      ...(user?.role === 'RESIDENT' ? [{ to: '/my-household', label: 'Hộ gia đình', icon: 'house' as const }, { to: '/my-requests', label: 'Yêu cầu của tôi', icon: 'requests' as const }] : []),
    ] },
    { title: manage ? 'QUẢN LÝ THU PHÍ' : 'HÓA ĐƠN', links: manage ? [{ to: '/fee-types', label: 'Danh mục khoản phí', icon: 'invoice' }, { to: '/fee-periods', label: 'Đợt thu phí', icon: 'calendar' }, { to: '/invoices', label: 'Hóa đơn', icon: 'invoice' }, { to: '/sepay-invoices', label: 'Hóa đơn & QR SePay', icon: 'invoice' }, { to: '/donations', label: 'Thống kê quyên góp', icon: 'invoice' }, { to: '/invoice-statistics', label: 'Thống kê thu phí', icon: 'statistics' }, { to: '/payment-reconciliation', label: 'Đối soát thanh toán', icon: 'history' }] : user?.role === 'RESIDENT' ? [{ to: '/my-sepay-invoices', label: 'Hóa đơn SePay', icon: 'invoice' }, { to: '/my-invoices', label: 'Hóa đơn của tôi', icon: 'invoice' }] : [] },
    { title: 'QUẢN LÝ THU PHÍ', links: [
      ...(manage || user?.role === 'RESIDENT' ? [{ to: '/receipts', label: manage ? 'Phiếu thu' : 'Phiếu thu của tôi', icon: 'wallet' as const }] : []),
      ...(manage || user?.role === 'RESIDENT' ? [{ to: '/donation-campaigns', label: 'Đóng góp tự nguyện', icon: 'wallet' as const }] : []),
    ] },
    { title: 'TÀI KHOẢN & HỆ THỐNG', links: [...(manage ? [{ to: '/users', label: 'Quản lý tài khoản', icon: 'role' as const, end: true }] : []), { to: '/profile', label: 'Hồ sơ cá nhân', icon: 'profile', end: true }] },
  ]
  const collapseButton = <button className="sidebar-collapse" type="button" onClick={onCollapse} aria-controls="app-sidebar"
    aria-expanded={!collapsed} aria-label={collapsed ? 'Mở rộng thanh điều hướng' : 'Thu gọn thanh điều hướng'}>
    <AppIcon className="sidebar-collapse-icon" name={collapsed ? 'sidebarExpand' : 'sidebarCollapse'} />
  </button>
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
      <nav aria-label="Điều hướng chính">
        {groups.filter(group => group.links.length).map(group => <div className="sidebar-group" key={group.title} role="group" aria-label={group.title}>
          <h2 className="sidebar-section sidebar-label">{group.title}</h2>
          {group.links.map(link => {
            const item = <NavLink key={link.to} className="sidebar-link" to={link.to} end={link.end} aria-label={link.label}>
              <AppIcon name={link.icon} /><span className="sidebar-label">{link.label}</span>
            </NavLink>
            return collapsed ? <Tooltip key={link.to} label={link.label}>{item}</Tooltip> : item
          })}
        </div>)}
      </nav>
      <div className="sidebar-bottom">
        {collapseButton}
      </div>
    </aside>
  )
}
