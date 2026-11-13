# API Phase 2 — Xác thực bằng phiên

Đã triển khai và nối giao diện: CSRF, login, me và logout.

| Method | URL | Quyền | Kết quả |
| --- | --- | --- | --- |
| GET | `/api/auth/csrf` | Công khai | `{ "headerName": "X-CSRF-TOKEN", "token": "..." }` |
| POST | `/api/auth/login` | Công khai, bắt buộc CSRF | Hồ sơ người dùng, cookie phiên |
| GET | `/api/auth/me` | Có phiên hợp lệ | Hồ sơ người dùng hiện tại |
| POST | `/api/auth/logout` | Có phiên hợp lệ và CSRF | `204 No Content`, hủy phiên và xóa cookie JSESSIONID |

Login nhận JSON `{ "username": "admin", "password": "..." }`; dùng mật khẩu local trong cấu hình, không chép vào tài liệu hoặc log. Tên đăng nhập được trim; mật khẩu giữ nguyên.

Login và me trả `{ "id": 1, "username": "admin", "fullName": "Quản trị BlueMoon", "role": "ADMIN" }`. Không trả password/hash hoặc auth_version.

Luồng client: lấy CSRF và giữ cookie → POST login với header API trả về → lấy CSRF mới → GET me cùng cookie. Đăng nhập thành công đổi mã phiên và hủy CSRF cũ. Token có thể được mask khác nhau giữa các request; chỉ token trước login mới phải mất hiệu lực sau login.

| HTTP | Code | Trường hợp |
| --- | --- | --- |
| 400 | `VALIDATION_ERROR` | Trống trường hoặc vượt giới hạn; có fieldErrors |
| 401 | `INVALID_CREDENTIALS` | Sai mật khẩu, không có tài khoản hoặc tài khoản khóa; cùng thông báo |
| 401 | `UNAUTHENTICATED` | Me không có phiên hoặc phiên đã bị thu hồi |
| 403 | `CSRF_INVALID` | POST thiếu/sai CSRF hoặc dùng token trước login |

Phiên chỉ lưu định danh và phiên bản tài khoản, không lưu mật khẩu/hash. Mỗi request có phiên đối chiếu lại tài khoản trong MySQL; tài khoản mất, bị khóa hoặc auth_version thay đổi sẽ hủy phiên. Hồ sơ và quyền được lấy lại từ database.

Logout không cần body. Client lấy CSRF mới trước khi gọi POST logout; server hủy token, session và security context, đồng thời trả cookie JSESSIONID hết hạn. Gửi lại mã phiên cũ tới me nhận 401. Client xóa trạng thái tài khoản và quay về login; lấy token ẩn danh mới sau logout (login luôn lấy token mới trước khi gửi). Logout thiếu CSRF nhận 403 và giữ phiên; logout với token ẩn danh hợp lệ nhưng chưa đăng nhập nhận 401.

Triển khai lưu context tường minh và gọi chiến lược đổi mã phiên/CSRF khi đăng nhập, theo tài liệu [Spring Security về session](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html) và [CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html).

Chạy kiểm tra HTTP local: `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/check-auth.ps1`. Dùng `-Port 5173` để kiểm tra qua Vite proxy khi cả frontend/backend đang chạy. Script đọc mật khẩu bootstrap từ file local vào process; không in mật khẩu/token/cookie.
