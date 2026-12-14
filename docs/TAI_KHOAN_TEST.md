# Tài khoản test BlueMoon

Sau khi clone, cài đặt và khởi động ứng dụng theo [README](../README.md), mở PowerShell tại thư mục gốc và chạy một lần:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/create-test-accounts.ps1
```

Script đăng nhập bằng tài khoản ADMIN khởi tạo trong `backend/.env.local`, tạo các tài khoản sau và kiểm tra đăng nhập từng vai trò:

| Vai trò | Tên đăng nhập | Mật khẩu |
|---|---|---|
| Quản trị viên | `test_admin` | `Admin@Test2026` |
| Nhân viên | `test_staff` | `Staff@Test2026` |
| Cư dân | `test_resident` | `Resident@Test2026` |

Đăng nhập tại http://127.0.0.1:5173. Có thể dùng cửa sổ ẩn danh hoặc các trình duyệt khác nhau để kiểm tra nhiều vai trò cùng lúc.

Tài khoản cư dân được liên kết với một hộ gia đình, người đại diện và căn hộ mẫu diện tích 70 m². Script chọn mã căn hộ chưa tồn tại và in mã được tạo ra. Hóa đơn, phương tiện và yêu cầu chưa được tạo sẵn; dùng ADMIN hoặc STAFF để thêm dữ liệu cho hộ mẫu.

Chạy lại script không tạo trùng tài khoản và không đặt lại mật khẩu. Nếu tài khoản đã đổi mật khẩu, bị khóa hoặc đổi vai trò, script báo lỗi; ADMIN xử lý tài khoản trong giao diện rồi chạy lại. Nếu mật khẩu ADMIN khởi tạo đã đổi, cập nhật `BOOTSTRAP_ADMIN_PASSWORD` trong `backend/.env.local` cho đúng trước khi chạy.

Các tài khoản và mật khẩu trên chỉ dùng để thử nghiệm local. Script chỉ chấp nhận API HTTP trên `localhost` hoặc `127.0.0.1` và cấu hình profile `dev`. Dữ liệu được tạo qua API vào database của máy chạy; clone repository không sao chép database của người khác.
