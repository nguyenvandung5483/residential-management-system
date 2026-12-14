# Tài khoản demo

BlueMoon cung cấp script tạo ba vai trò để trải nghiệm ứng dụng trên môi trường local. Mỗi người chạy script trên database của mình sau khi clone và cài đặt dự án.

## Chuẩn bị

- Hoàn thành [cài đặt và khởi động](../README.md).
- Backend đang chạy, mặc định tại `http://127.0.0.1:8080`.
- `backend/.env.local` sử dụng profile `dev` và có thông tin ADMIN khởi tạo hợp lệ trong `BOOTSTRAP_ADMIN_USERNAME`, `BOOTSTRAP_ADMIN_PASSWORD`.

## Tạo tài khoản

Mở PowerShell tại thư mục gốc repository:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/create-test-accounts.ps1
```

| Vai trò | Tên đăng nhập | Mật khẩu | Có thể trải nghiệm |
|---|---|---|---|
| ADMIN | `test_admin` | `Admin@Test2026` | Nghiệp vụ vận hành, quản lý tài khoản và cấu hình |
| STAFF | `test_staff` | `Staff@Test2026` | Quản lý cư trú, phương tiện, thu phí và yêu cầu |
| RESIDENT | `test_resident` | `Resident@Test2026` | Cổng cư dân, thông tin hộ và gửi yêu cầu |

Đăng nhập tại http://127.0.0.1:5173. Dùng cửa sổ ẩn danh hoặc trình duyệt khác nhau để thử nhiều vai trò đồng thời.

## Dữ liệu được tạo

Script tạo một căn hộ mới diện tích 70 m², hộ gia đình và người đại diện liên kết với `test_resident`. Mã căn hộ được chọn từ các mã chưa tồn tại và in ra khi chạy, không cố định giữa các máy.

Hóa đơn, phương tiện và yêu cầu không được tạo sẵn. Đăng nhập ADMIN/STAFF để thêm dữ liệu và kiểm tra luồng nghiệp vụ. Script xác minh đăng nhập cả ba vai trò và kiểm tra cư dân lấy được thông tin hộ của mình.

## Chạy lại và xử lý lỗi

| Tình huống | Cách xử lý |
|---|---|
| Tài khoản đã tồn tại | Script giữ nguyên, không tạo trùng hoặc đặt lại mật khẩu. |
| Mật khẩu ADMIN khởi tạo đã thay đổi | Cập nhật `BOOTSTRAP_ADMIN_PASSWORD` trong file môi trường local. |
| Tài khoản demo đổi mật khẩu, sai vai trò hoặc bị khóa | Dùng ADMIN kiểm tra tài khoản trong giao diện; script sẽ báo lỗi thay vì ghi đè. |
| Không kết nối được API | Kiểm tra backend và địa chỉ/cổng. Có thể truyền `-BaseUrl http://127.0.0.1:8080/api` khi chạy script. |

Script chỉ chấp nhận API HTTP trên `localhost` hoặc `127.0.0.1`, không có query/fragment, với profile `dev`. Đây là thông tin đăng nhập công khai dành cho thử nghiệm local; không dùng các tài khoản này trên môi trường công khai hoặc lưu dữ liệu cá nhân thật vào dữ liệu demo.
