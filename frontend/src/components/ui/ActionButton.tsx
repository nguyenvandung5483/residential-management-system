import { useState, type ComponentProps } from 'react'
import { WarningDialog } from './Modal'
import { Button } from './Button'
import { AppIcon } from './AppIcon'
import type { IconName } from './AppIcon'
import { Tooltip } from './Tooltip'
import { Link } from 'react-router'

type Tone = 'primary' | 'permission' | 'success' | 'warning' | 'danger' | 'neutral'
const actions = {
  statistics: ['statistics', 'primary'],
  view: ['eye', 'primary'], edit: ['pencil', 'primary'], role: ['role', 'permission'],
  lock: ['lock', 'danger'], unlock: ['unlock', 'success'], key: ['key', 'warning'],
  createUser: ['createUser', 'primary'], addMember: ['addMember', 'primary'], moveOut: ['moveOut', 'danger'],
  delete: ['delete', 'danger'], approve: ['approve', 'success'], reject: ['reject', 'danger'],
  cancel: ['minusCircle', 'neutral'],
  history: ['history', 'neutral'], search: ['search', 'neutral'], filter: ['filter', 'neutral'],
  clearFilters: ['clearFilters', 'neutral'], refresh: ['refresh', 'neutral'], logout: ['logout', 'neutral'],
  settings: ['settings', 'neutral'], qr: ['qr', 'primary'], cash: ['cash', 'success'], invoice: ['invoice', 'primary'],
  addApartment: ['building', 'primary'], more: ['more', 'neutral'], back: ['back', 'neutral'], close: ['close', 'neutral'],
  deactivate: ['pause', 'warning'], activate: ['play', 'success'],
  closePeriod: ['lock', 'warning'], addPrice: ['plus', 'primary'],
  startPeriod: ['play', 'success'],
  editTime: ['calendarCog', 'primary'], removeFee: ['minusCircle', 'danger'],
} satisfies Record<string, readonly [IconName, Tone]>
export type ActionName = keyof typeof actions
type Props = ComponentProps<typeof Button> & { action: ActionName; blockedReason?: string }

export function ActionButton({ action, className = '', children, blockedReason, onClick, title: _title, ...props }: Props) {
  const [warning, setWarning] = useState(false)
  const [icon, tone] = actions[action]
  return <><Button variant="secondary" {...props} aria-disabled={blockedReason ? true : props['aria-disabled']}
    onClick={event => { if (blockedReason) { setWarning(true); return }; onClick?.(event) }}
    className={`ui-action-button ui-action--${tone} ${className}`}>
    <AppIcon name={icon} />{children}
  </Button>{warning && <WarningDialog description={blockedReason || ''} onClose={() => setWarning(false)} />}</>
}

const labels: Record<ActionName, string> = {
  statistics: 'Xem thống kê',
  view: 'Xem chi tiết', edit: 'Chỉnh sửa', role: 'Đổi vai trò', lock: 'Khóa tài khoản', unlock: 'Mở khóa tài khoản',
  key: 'Đặt lại mật khẩu', createUser: 'Cấp tài khoản', addMember: 'Thêm thành viên', moveOut: 'Ghi nhận rời hộ',
  delete: 'Xóa', approve: 'Phê duyệt', reject: 'Từ chối', cancel: 'Hủy', history: 'Lịch sử', search: 'Tìm kiếm',
  filter: 'Lọc', clearFilters: 'Xóa bộ lọc', refresh: 'Làm mới', logout: 'Đăng xuất', settings: 'Cài đặt',
  qr: 'Xem mã QR', cash: 'Thanh toán', invoice: 'Xem hóa đơn', addApartment: 'Thêm căn hộ', more: 'Thêm thao tác',
  back: 'Quay lại', close: 'Đóng hộp thoại',
  deactivate: 'Ngừng sử dụng', activate: 'Kích hoạt lại',
  closePeriod: 'Kết thúc đợt thu', addPrice: 'Bổ sung khoản phí',
  startPeriod: 'Bắt đầu thu phí',
  editTime: 'Chỉnh sửa thời gian', removeFee: 'Loại bỏ khoản phí',
}

export function IconButton({ label: _label, title: _title, children, disabled, busy, className = '', to, tooltipLabel, ...props }: Props & { label: string; to?: string; tooltipLabel?: string }) {
  const label = tooltipLabel || labels[props.action]
  const [icon, tone] = actions[props.action]
  if (to && !disabled && !busy && !props.blockedReason) return <Tooltip label={label}>
    <Link to={to} className={`ui-button ui-action-button ui-icon-button ui-action--${tone} ${className}`} aria-label={label}>
      <AppIcon name={icon} /><span className="ui-visually-hidden">{label}</span>
    </Link>
  </Tooltip>
  return <Tooltip label={label} disabled={disabled || busy}>
    <ActionButton {...props} disabled={disabled} busy={busy} className={`ui-icon-button ${className}`} aria-label={label}>
      <span className="ui-visually-hidden">{children || label}</span>
    </ActionButton>
  </Tooltip>
}
