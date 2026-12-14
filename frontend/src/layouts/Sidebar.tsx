import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { Tooltip } from '../components/ui/Tooltip'
import { AppIcon, type IconName } from '../components/ui/AppIcon'
import { Link, NavLink, useLocation } from 'react-router'
import { useAuth } from '../features/auth/hooks/AuthProvider'

type Item = { label: string; icon: IconName; to?: string; children?: Item[] }
type Props = { collapsed: boolean; onCollapse: () => void }
function ResidentSidebarArt() {
  return <div className="sidebar-resident-art" aria-hidden="true"><svg viewBox="0 0 240 150" fill="none">
    <path d="M6 137c45-39 169-42 228 0-47 15-179 14-228 0Z" fill="#edf3ff" />
    <ellipse cx="121" cy="132" rx="88" ry="8" fill="#dbe7ff" />
    <path d="m76 32 45-15 27 17v95H76V32Z" fill="#c4d7ff" />
    <path d="m121 17 27 17v95h-27V17Z" fill="#9cbcff" />
    <path d="m149 69 34-8 22 12v57h-56V69Z" fill="#d6e3ff" />
    <path d="m183 61 22 12v57h-22V61Z" fill="#bad0ff" />
    {[42, 65, 88].map(y => <g key={y}><rect x="86" y={y} width="11" height="14" rx="2" fill="#f4f8ff" /><rect x="104" y={y - 5} width="10" height="14" rx="2" fill="#f4f8ff" /><rect x="130" y={y} width="9" height="13" rx="2" fill="#dce8ff" /></g>)}
    {[79, 100].map(y => <g key={y}><rect x="157" y={y} width="10" height="12" rx="2" fill="#f5f8ff" /><rect x="174" y={y - 3} width="9" height="12" rx="2" fill="#f5f8ff" /></g>)}
    <path d="M44 119v14m176-15v14" stroke="#bad0ff" strokeWidth="4" strokeLinecap="round" />
    <path d="M27 107c-5-17 9-30 23-24 12-2 23 13 17 24 10 19-2 25-19 23-17 4-29-8-21-23Z" fill="#c5d8ff" />
    <path d="M207 111c-4-14 8-24 18-19 10-1 17 11 12 21 6 12-4 19-15 17-14 3-23-8-15-19Z" fill="#d4e2ff" />
  </svg></div>
}
function SidebarItem({ item, collapsed }: { item: Item; collapsed: boolean }) {
  const { pathname } = useLocation()
  const active = (entry: Item): boolean => !!entry.to && (pathname === entry.to || pathname.startsWith(entry.to + '/')) || !!entry.children?.some(active)
  const containsActive = active(item)
  const [expanded, setExpanded] = useState(containsActive)
  const popup = useRef<HTMLDivElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const [floating, setFloating] = useState(false)
  const id = `sidebar-${item.icon}`
  useEffect(() => { if (containsActive && !collapsed) setExpanded(true); popup.current?.hidePopover(); setFloating(false) }, [pathname, collapsed, containsActive])
  useEffect(() => {
    if (!floating || !popup.current || !trigger.current) return
    const panel = popup.current
    panel.showPopover()
    const position = () => {
      const rect = trigger.current!.getBoundingClientRect()
      panel.style.left = `${rect.right + 12}px`
      panel.style.top = `${Math.max(8, Math.min(rect.top, innerHeight - panel.offsetHeight - 8))}px`
    }
    position()
    panel.querySelector<HTMLElement>('a')?.focus()
    const close = () => { panel.hidePopover(); setFloating(false) }
    window.addEventListener('resize', close)
    window.addEventListener('scroll', close, true)
    return () => { window.removeEventListener('resize', close); window.removeEventListener('scroll', close, true) }
  }, [floating])
  const link = (entry: Item, child = false) => <NavLink key={entry.to} to={entry.to!} end={entry.to === '/dashboard'} className={`sidebar-link${child ? ' sidebar-child' : ''}`} aria-label={entry.label}><AppIcon name={entry.icon} /><span className={child ? '' : 'sidebar-label'}>{entry.label}</span></NavLink>
  if (!item.children) return collapsed ? <Tooltip label={item.label}>{link(item)}</Tooltip> : link(item)
  const button = <button ref={trigger} type="button" className={`sidebar-link sidebar-parent${containsActive ? ' is-active' : ''}`} aria-label={item.label} aria-expanded={collapsed ? floating : expanded} aria-controls={id} onClick={() => collapsed ? setFloating(v => !v) : setExpanded(v => !v)}><AppIcon name={item.icon} /><span className="sidebar-label">{item.label}</span><AppIcon name="chevronDown" className={`sidebar-chevron sidebar-label${expanded ? ' is-open' : ''}`} /></button>
  return <div className="sidebar-branch">{collapsed ? <Tooltip label={item.label}>{button}</Tooltip> : button}{!collapsed && expanded && <div id={id} className="sidebar-children">{item.children.map(entry => link(entry, true))}</div>}{collapsed && createPortal(<div ref={popup} id={id} popover="auto" className="sidebar-flyout" onToggle={e => { if (e.newState === 'closed') setFloating(false) }}><h3>{item.label}</h3>{item.children.map(entry => link(entry, true))}</div>, document.body)}</div>
}
export function Sidebar({ collapsed, onCollapse }: Props) {
  const { user } = useAuth()
  const manage = user?.role === 'ADMIN' || user?.role === 'STAFF', resident = user?.role === 'RESIDENT'
  const groups: {title: string; items: Item[]}[] = [
    {title:'TỔNG QUAN', items:[{to:'/dashboard',label:'Tổng quan',icon:'dashboard'},{to:'/news',label:'Tin tức',icon:'news'},{to:'/notifications',label:'Thông báo',icon:'bell'}]},
    {title:resident?'THÔNG TIN CƯ TRÚ':'QUẢN LÝ CƯ DÂN',items:[...(manage || resident ? [{to:'/apartments',label:'Căn hộ',icon:'building' as const}] : []),...(manage ? [
      {label:'Hồ sơ cư dân',icon:'residentRecords' as const,children:[{to:'/households',label:'Hộ gia đình',icon:'house' as const},{to:'/residents',label:'Nhân khẩu',icon:'people' as const},{to:'/vehicle-requests',label:'Yêu cầu phương tiện',icon:'requests' as const},{to:'/vehicles',label:'Phương tiện',icon:'vehicle' as const}]},
      {label:'Quản lý cư trú',icon:'residencyManagement' as const,children:[{to:'/residence-requests',label:'Yêu cầu nhân khẩu',icon:'residenceRequest' as const},{to:'/residence-registrations',label:'Đăng ký cư trú',icon:'residenceRegistration' as const},{to:'/residence-events',label:'Lịch sử cư trú',icon:'history' as const}]}] : []),...(resident ? [{to:'/my-vehicles',label:'Phương tiện',icon:'vehicle' as const},{to:'/my-household',label:'Hộ gia đình',icon:'house' as const},{to:'/my-requests',label:'Yêu cầu của tôi',icon:'requests' as const}] : [])]},
    {title:resident?'TÀI CHÍNH':'QUẢN LÝ THU PHÍ',items:[...(manage ? [{label:'Thiết lập thu phí',icon:'feeSetup' as const,children:[{to:'/fee-types',label:'Khoản phí',icon:'feeTypes' as const},{to:'/fee-periods',label:'Đợt thu',icon:'calendar' as const},{to:'/utility-tariffs',label:'Biểu giá điện & nước',icon:'layers' as const}]}] : []),...(manage || resident ? [{label:'Thu phí & thanh toán',icon:'wallet' as const,children:[{to:manage?'/invoices':'/my-invoices',label:manage?'Hóa đơn':'Hóa đơn của tôi',icon:'invoice' as const},{to:'/receipts',label:manage?'Phiếu thu':'Phiếu thu của tôi',icon:'paymentReceipt' as const},...(manage?[{to:'/payment-reconciliation',label:'Đối soát',icon:'reconciliation' as const}]:[]),{to:'/donation-campaigns',label:'Đóng góp tự nguyện',icon:'contributions' as const}]}] : []),...(manage ? [{to:'/statistics',label:'Thống kê',icon:'statistics' as const}] : [])]},
    {title:'HỆ THỐNG',items:[...(manage?[{to:'/users',label:'Quản lý tài khoản',icon:'accounts' as const}]:[]),...(user?.role==='ADMIN'?[{to:'/settings/integrations',label:'Cấu hình hệ thống',icon:'settings' as const}]:[])]},
  ]
  return <aside id="app-sidebar" className={`app-sidebar${resident ? " sidebar-resident" : ""}`} aria-label="Thanh điều hướng"><Link className="brand sidebar-brand" to="/dashboard" aria-label="BlueMoon — Tổng quan"><span className="brand-mark" aria-hidden="true"><svg width="36" height="36" viewBox="0 0 40 40" fill="none"><path d="M29.5 29.8A16 16 0 0 1 19.2 2.7a17 17 0 1 0 18.1 22.5 15.9 15.9 0 0 1-7.8 4.6Z" fill="currentColor"/><path d="M26 6v6m-3-3h6" stroke="currentColor" strokeWidth="2" strokeLinecap="round"/></svg></span><span className="sidebar-label">BlueMoon</span></Link><nav aria-label="Điều hướng chính">{groups.filter(g=>g.items.length).map(g=><div className="sidebar-group" key={g.title} role="group" aria-label={g.title}><h2 className="sidebar-section sidebar-label">{g.title}</h2>{g.items.map(item=><SidebarItem key={item.label} item={item} collapsed={collapsed}/>)}</div>)}</nav>{resident && !collapsed && <ResidentSidebarArt />}<div className="sidebar-bottom"><button className="sidebar-collapse" type="button" onClick={onCollapse} aria-controls="app-sidebar" aria-expanded={!collapsed} aria-label={collapsed?'Mở rộng thanh điều hướng':'Thu gọn thanh điều hướng'}><AppIcon name={collapsed?'sidebarExpand':'sidebarCollapse'}/></button></div></aside>
}
