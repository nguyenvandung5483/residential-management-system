// Shared by the browser tab and the application header.
export function pageTitle(pathname: string, dev = false): string {
  const path = pathname.replace(/\/+$/, '') || '/'
  const titles: Record<string, string> = {
    '/': 'Nền tảng', '/login': 'Đăng nhập', '/dashboard': 'Tổng quan',
    '/profile': 'Hồ sơ cá nhân', '/users': 'Quản lý tài khoản',
    '/apartments': 'Căn hộ', '/households': 'Hộ gia đình',
    '/residents': 'Cư dân', '/residence-requests': 'Yêu cầu nhân khẩu',
    '/residence-registrations': 'Đăng ký cư trú', '/residence-events': 'Biến động cư trú',
    '/my-household': 'Hộ gia đình', '/my-requests': 'Yêu cầu của tôi',
    '/403': 'Không có quyền',
  }
  if (titles[path]) return titles[path]
  if (/^\/apartments\/[^/]+$/.test(path)) return 'Chi tiết căn hộ'
  if (/^\/households\/[^/]+$/.test(path)) return 'Chi tiết hộ gia đình'
  if (dev && path === '/dev/ui') return 'Mẫu giao diện'
  return 'Không tìm thấy trang'
}
