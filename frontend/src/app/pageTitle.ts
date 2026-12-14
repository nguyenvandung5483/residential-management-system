// Shared by the browser tab and the application header.
export function pageTitle(pathname: string, dev = false): string {
  const path = pathname.replace(/\/+$/, '') || '/'
  const titles: Record<string, string> = {
    '/vehicles': 'Quản lý phương tiện',
    '/my-vehicles': 'Phương tiện của hộ',
    '/vehicle-requests': 'Yêu cầu phương tiện',
    '/settings/integrations': 'Cấu hình hệ thống',
    '/': 'Giới thiệu', '/login': 'Đăng nhập', '/dashboard': 'Tổng quan', '/notifications': 'Thông báo',
    '/profile': 'Hồ sơ cá nhân', '/users': 'Quản lý tài khoản',
    '/apartments': 'Căn hộ', '/households': 'Hộ gia đình',
    '/residents': 'Nhân khẩu', '/residence-requests': 'Yêu cầu nhân khẩu',
    '/residence-registrations': 'Đăng ký cư trú', '/residence-events': 'Lịch sử cư trú',
    '/my-household': 'Hộ gia đình', '/my-requests': 'Yêu cầu của tôi',
    '/403': 'Không có quyền',
    '/fee-types': 'Danh mục khoản phí',
    '/utility-tariffs': 'Biểu giá Điện & Nước',
    '/fee-periods': 'Đợt thu phí',
    '/invoices': 'Hóa đơn',
    '/invoice-statistics': 'Thống kê thu phí',
    '/statistics': 'Thống kê',
    '/statistics/donations': 'Thống kê',
    '/statistics/fees': 'Thống kê',
    '/statistics/residency': 'Thống kê',
    '/payment-reconciliation': 'Đối soát thanh toán',
    '/my-invoices': 'Hóa đơn của tôi',
    '/donations': 'Thống kê quyên góp',
    '/news': 'Tin tức & Sự kiện',
    '/sepay-invoices': 'Hóa đơn & thanh toán QR',
    '/my-sepay-invoices': 'Hóa đơn của tôi',
    '/receipts': 'Phiếu thu',
    '/donation-campaigns': 'Đóng góp tự nguyện',
  }
  if (titles[path]) return titles[path]
  if (/^\/news\/[^/]+$/.test(path)) return 'Chi tiết tin tức'
  if (/^\/apartments\/[^/]+$/.test(path)) return 'Chi tiết căn hộ'
  if (/^\/households\/[^/]+$/.test(path)) return 'Chi tiết hộ gia đình'
  if (/^\/residents\/[^/]+$/.test(path)) return 'Chi tiết nhân khẩu'
  if (/^\/fee-periods\/[^/]+$/.test(path)) return 'Chi tiết đợt thu'
  if (/^\/invoices\/[^/]+$/.test(path)) return 'Chi tiết hóa đơn'
  if (/^\/my-invoices\/[^/]+$/.test(path)) return 'Chi tiết hóa đơn'
  if (dev && path === '/dev/ui') return 'Mẫu giao diện'
  return 'Không tìm thấy trang'
}
