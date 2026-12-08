import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { Tooltip } from '../components/ui/Tooltip'
import { AppIcon, type IconName } from '../components/ui/AppIcon'
import { Link, NavLink, useLocation } from 'react-router'
import { useAuth } from '../features/auth/hooks/AuthProvider'

type Item = { label: string; icon: IconName; to?: string; children?: Item[] }
type Props = { collapsed: boolean; onCollapse: () => void }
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
    {title:'TỔNG QUAN', items:[{to:'/dashboard',label:'Tổng quan',icon:'dashboard'},{to:'/news',label:'Tin tức',icon:'news'}]},
    {title:'QUẢN LÝ CƯ DÂN',items:[...(manage || resident ? [{to:'/apartments',label:'Căn hộ',icon:'building' as const}] : []),...(manage ? [
      {label:'Hồ sơ cư dân',icon:'residentRecords' as const,children:[{to:'/households',label:'Hộ gia đình',icon:'house' as const},{to:'/residents',label:'Nhân khẩu',icon:'people' as const}]},
      {label:'Quản lý cư trú',icon:'residencyManagement' as const,children:[{to:'/residence-requests',label:'Yêu cầu nhân khẩu',icon:'residenceRequest' as const},{to:'/residence-registrations',label:'Đăng ký cư trú',icon:'residenceRegistration' as const},{to:'/residence-events',label:'Lịch sử cư trú',icon:'history' as const}]}] : []),...(resident ? [{to:'/my-household',label:'Hộ gia đình',icon:'house' as const},{to:'/my-requests',label:'Yêu cầu của tôi',icon:'requests' as const}] : [])]},
    {title:'QUẢN LÝ THU PHÍ',items:[...(manage ? [{label:'Thiết lập thu phí',icon:'feeSetup' as const,children:[{to:'/fee-types',label:'Khoản phí',icon:'feeTypes' as const},{to:'/fee-periods',label:'Đợt thu',icon:'calendar' as const}]}] : []),...(manage || resident ? [{label:'Thu phí & thanh toán',icon:'wallet' as const,children:[{to:manage?'/invoices':'/my-invoices',label:manage?'Hóa đơn':'Hóa đơn của tôi',icon:'invoice' as const},{to:'/receipts',label:manage?'Phiếu thu':'Phiếu thu của tôi',icon:'paymentReceipt' as const},...(manage?[{to:'/payment-reconciliation',label:'Đối soát',icon:'reconciliation' as const}]:[]),{to:'/donation-campaigns',label:'Đóng góp tự nguyện',icon:'contributions' as const}]}] : []),...(manage ? [{to:'/statistics',label:'Thống kê',icon:'statistics' as const}] : [])]},
    {title:'HỆ THỐNG',items:[...(manage?[{to:'/users',label:'Quản lý tài khoản',icon:'accounts' as const}]:[]),...(user?.role==='ADMIN'?[{to:'/settings/integrations',label:'Cấu hình hệ thống',icon:'settings' as const}]:[])]},
  ]
  return <aside id="app-sidebar" className="app-sidebar" aria-label="Thanh điều hướng"><Link className="brand sidebar-brand" to="/dashboard" aria-label="BlueMoon — Tổng quan"><span className="brand-mark" aria-hidden="true"><svg width="36" height="36" viewBox="0 0 40 40" fill="none"><path d="M29.5 29.8A16 16 0 0 1 19.2 2.7a17 17 0 1 0 18.1 22.5 15.9 15.9 0 0 1-7.8 4.6Z" fill="currentColor"/><path d="M26 6v6m-3-3h6" stroke="currentColor" strokeWidth="2" strokeLinecap="round"/></svg></span><span className="sidebar-label">BlueMoon</span></Link><nav aria-label="Điều hướng chính">{groups.filter(g=>g.items.length).map(g=><div className="sidebar-group" key={g.title} role="group" aria-label={g.title}><h2 className="sidebar-section sidebar-label">{g.title}</h2>{g.items.map(item=><SidebarItem key={item.label} item={item} collapsed={collapsed}/>)}</div>)}</nav><div className="sidebar-bottom"><button className="sidebar-collapse" type="button" onClick={onCollapse} aria-controls="app-sidebar" aria-expanded={!collapsed} aria-label={collapsed?'Mở rộng thanh điều hướng':'Thu gọn thanh điều hướng'}><AppIcon name={collapsed?'sidebarExpand':'sidebarCollapse'}/></button></div></aside>
}
