import { AppIcon } from '../../components/ui/AppIcon'
import { SearchInput } from '../../components/ui/ListPageLayout'
import { SelectControl } from '../../components/ui/SelectControl'
import { Input } from '../../components/ui/Input'
import type { NotificationKind } from './notificationModels'

export type NotificationTab = 'ALL' | 'UNREAD' | NotificationKind
export type NotificationCounts = Record<NotificationTab, number>
export type NotificationMonth = { value: string; label: string }

const tabs: { value: NotificationTab; label: string }[] = [
  { value: 'ALL', label: 'Tất cả' },
  { value: 'UNREAD', label: 'Chưa đọc' },
  { value: 'INVOICE', label: 'Hóa đơn & Phí' },
  { value: 'SYSTEM', label: 'Hệ thống' },
  { value: 'NEWS', label: 'Tin tức' },
  { value: 'REQUEST', label: 'Yêu cầu' },
]

export function NotificationFilterBar({ search, onSearch, activeTab, onTabChange, counts, status, onStatusChange,
  month, onMonthChange, months, advanced, fromDate, toDate, onFromDateChange, onToDateChange }: {
  search: string
  onSearch: (value: string) => void
  activeTab: NotificationTab
  onTabChange: (value: NotificationTab) => void
  counts: NotificationCounts
  status: string
  onStatusChange: (value: string) => void
  month: string
  onMonthChange: (value: string) => void
  months: NotificationMonth[]
  advanced: boolean
  fromDate: string
  toDate: string
  onFromDateChange: (value: string) => void
  onToDateChange: (value: string) => void
}) {
  return <div className="notification-filter-wrap">
    <div className="notification-toolbar">
      <SearchInput label="Tìm kiếm thông báo" placeholder="Tìm kiếm theo tiêu đề, mã hóa đơn..." value={search} onChange={event => onSearch(event.target.value)} />
      <div className="notification-tabs" role="tablist" aria-label="Lọc theo loại thông báo">
        {tabs.map(tab => <button key={tab.value} type="button" role="tab" aria-selected={activeTab === tab.value}
          className={`notification-tab ${activeTab === tab.value ? 'is-active' : ''}`} onClick={() => onTabChange(tab.value)}>
          {tab.label}<span>{counts[tab.value]}</span>
        </button>)}
      </div>
      <div className="notification-selects">
        <SelectControl aria-label="Tất cả trạng thái" value={status} onChange={event => onStatusChange(event.target.value)}>
          <option value="ALL">Tất cả trạng thái</option>
          <option value="UNREAD">Chưa đọc</option>
          <option value="ACTION">Cần hành động</option>
          <option value="READ">Đã đọc</option>
        </SelectControl>
        <SelectControl aria-label="Lọc theo tháng" value={month} onChange={event => onMonthChange(event.target.value)}>
          <option value="ALL">Tất cả thời gian</option>
          {months.map(item => <option key={item.value} value={item.value}>{item.label}</option>)}
        </SelectControl>
      </div>
    </div>
    {advanced && <div className="notification-advanced-filter">
      <div className="notification-advanced-title"><AppIcon name="filter" />Lọc theo ngày gửi</div>
      <Input type="date" label="Từ ngày" value={fromDate} onChange={event => onFromDateChange(event.target.value)} />
      <Input type="date" label="Đến ngày" value={toDate} onChange={event => onToDateChange(event.target.value)} />
    </div>}
  </div>
}
