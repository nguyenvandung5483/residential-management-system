# API Phase 1

Ngày kiểm tra: 14/11/2026. Prefix `/api`. API trả JSON UTF-8.

## GET /api/health

Công khai. Thực hiện `SELECT 1` qua kết nối database trước khi trả thành công. Không trả tên người dùng database, mật khẩu hoặc chuỗi kết nối.

```json
{
  "status": "UP",
  "application": "BlueMoon API",
  "database": "MySQL"
}
```

Database lỗi trong khi ứng dụng đang chạy trả `503 DATABASE_UNAVAILABLE`. Nếu database chưa sẵn sàng ngay từ lúc khởi động, backend có thể chưa khởi động được do Flyway/validate; frontend hiển thị lỗi kết nối.

## GET /api/dev/overview

Chỉ được đăng ký và cho phép đọc khi profile `dev` hoạt động. Đây là API tạm cho Phase 1, sẽ gỡ khi có màn hình nghiệp vụ thay thế. Ngoài dev không có controller/initializer tương ứng; request chưa xác thực nhận `401` từ lớp bảo vệ API.

Truy vấn số tài khoản, số đang hoạt động và thống kê vai trò từ bảng `users` trong transaction read-only. Không trả entity hoặc thông tin định danh/mật khẩu của từng tài khoản.

```json
{
  "application": "BlueMoon",
  "database": "MySQL",
  "totalUsers": 2,
  "activeUsers": 2,
  "roles": [
    { "role": "ADMIN", "count": 1 },
    { "role": "STAFF", "count": 1 }
  ]
}
```

## Lỗi chung và bảo mật

```json
{
  "code": "UNAUTHENTICATED",
  "message": "Vui lòng đăng nhập",
  "fieldErrors": {},
  "details": {},
  "timestamp": "2026-11-14T03:30:00Z"
}
```

- API còn lại yêu cầu xác thực: `401 UNAUTHENTICATED` khi chưa có phiên.
- Request thay đổi dữ liệu thiếu token CSRF: `403 CSRF_INVALID`.
- Lỗi database: `503 DATABASE_UNAVAILABLE`; lỗi ngoài dự kiến: `500 INTERNAL_ERROR`, không lộ stack trace/SQL trong response.
- Login, token CSRF cho giao diện và vòng đời phiên hoàn chỉnh thuộc Phase 2; Phase 1 chưa có endpoint đăng nhập.
