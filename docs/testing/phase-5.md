# Phase 5 — Cấp và quản lý tài khoản

Ngày hoàn thành triển khai/kiểm thử: 14/11/2026. Nhánh `feat/phase5-user-management`. Chưa commit/push. Route `/users` dành riêng ADMIN; STAFF không thấy menu và bị chặn cả route lẫn API. Phase 5 DONE theo checklist triển khai; chờ người dùng kiểm tra giao diện trước khi chốt Git/chuyển phase.

Danh sách có tìm họ tên/username, lọc vai trò/trạng thái, sắp xếp, phân trang backend, loading/empty/error và Thử lại. Form cấp tài khoản mặc định STAFF; backend lưu BCrypt hash. Form sửa chỉ thay thông tin cá nhân. Đổi vai trò/khóa/mở cần xác nhận và thu hồi mọi phiên cũ. Không có thao tác xóa tài khoản, sửa username hoặc đặt lại mật khẩu người khác.

## Kiểm chứng tự động

| Kiểm tra | Kết quả |
| --- | --- |
| Maven verify và JAR trên MySQL `_test` riêng | PASS; 49 test, 0 failure/error/skip |
| 16 test mới UserManagementIntegrationTest | PASS |
| 33 test Phase 1–4 | Tiếp tục PASS |
| Frontend TypeScript và Vite production build | PASS |
| STAFF gọi GET/POST/PUT/PATCH quản lý; STAFF vẫn xem/sửa được `/api/users/me` | PASS |
| Chưa đăng nhập, thiếu CSRF | PASS; từ chối, không tạo tài khoản |
| Tìm username/họ tên, ký tự LIKE thường, role/status, trang 1/2, DTO không lộ mật khẩu/hash/version | PASS |
| Bộ lọc/sort/page/size/ID không hợp lệ | 400 PASS |
| Cấp STAFF mặc định, trim, BCrypt, tài khoản mới đăng nhập được | PASS |
| Cấp ADMIN, trùng username kể cả khác hoa/thường, tạo trùng đồng thời | PASS; đúng một tài khoản được tạo |
| Dữ liệu sai/quá 72 byte UTF-8, JSON chèn trường bảo mật | PASS; không ghi một phần |
| Sửa/xóa liên hệ, giữ username/quyền/trạng thái/hash/version, phiên đích còn hợp lệ | PASS |
| Nâng/hạ quyền thu hồi phiên; đăng nhập mới có quyền mới, tài khoản khác vẫn dùng được | PASS |
| Khóa chặn đăng nhập, mở lại đăng nhập được; phiên cũ không sống lại sau mở khóa | PASS |
| Thay đổi role/status không có hiệu lực thực tế | PASS; không tăng version hoặc updatedAt |
| Người thực hiện bị đổi version sau kiểm tra phiên nhưng trước ghi | PASS; 401, không thay đổi tài khoản đích |
| Khóa/hạ quyền ADMIN cuối cùng | 409 LAST_ACTIVE_ADMIN PASS |
| Hai ADMIN cùng tự khóa hoặc tự hạ quyền trong hai transaction đồng thời | PASS; đúng 1 thành công, 1 LAST_ACTIVE_ADMIN; vẫn còn 1 ADMIN hoạt động |

Test dùng tài khoản UUID riêng. Các ca ADMIN cuối cùng tạm vô hiệu ADMIN mẫu chỉ trên schema test rồi khôi phục trong finally; AfterEach xóa tài khoản vừa tạo. Không sửa tài khoản/mật khẩu dev. Migration V3 đã áp dụng/validate trên test và dev; sau khi khởi động lại backend dev đã kiểm tra flyway_schema_history version=3, success=1 và health MySQL UP. Web dev 5173 tiếp tục chạy, các server kiểm thử tạm 8081/5174 đã dừng.

## Chrome với backend/database test riêng

Instance backend test dùng cổng 8081, Vite 5174; test client tự kiểm tra TEST_DB_URL là `127.0.0.1:3307/bluemoon_test` trước khi thao tác. Không dùng database dev để tạo/khóa/đổi quyền tài khoản kiểm thử.

| Ca | Kết quả |
| --- | --- |
| Anonymous vào /users về login; STAFF menu ẩn, route 403 và GET API 403 | PASS |
| ADMIN đọc danh sách thật, title/header/menu hiện đúng | PASS |
| Cấp STAFF mặc định, lỗi trường trống/tên trùng, khóa form trong lúc gửi, hai submit chỉ 1 POST | PASS |
| Tài khoản vừa cấp đăng nhập được | PASS |
| Hủy sửa không lưu; sửa họ tên/liên hệ lưu và reload giữ dữ liệu | PASS |
| Mất mạng giữ bản nháp, hiện lỗi và cho thử lại | PASS |
| Tìm kiếm rỗng/có kết quả, lọc trạng thái, phân trang 10 bản ghi, đổi bộ lọc trở về trang 1 | PASS |
| Khóa cần xác nhận; Hủy không khóa; xác nhận khóa làm phiên độc lập nhận 401 | PASS |
| Mở khóa cập nhật danh sách; nâng quyền làm phiên cũ nhận 401, đăng nhập mới mở được màn ADMIN | PASS |
| Tự hạ quyền về STAFF xóa trạng thái frontend, hiện thông báo đăng nhập lại | PASS |
| Khóa ADMIN duy nhất hiển thị lỗi trong hộp xác nhận | PASS |
| Viewport 375px, form modal và bảng cuộn ngang trong vùng riêng | PASS; trang không tràn ngang |

Fixture trình duyệt có prefix thời gian riêng, tạo qua API thật và xóa bằng MySQL client trên đúng schema test trong finally. Không đổi tài khoản test_admin/test_staff. Lần chụp ảnh dùng dữ liệu test để kiểm tra bảng nhiều trang.

Bằng chứng local: `.local/phase5-build.log`, `.local/phase5-browser.log`, `.local/check-user-management.mjs`, `.local/phase5-users-desktop.png`, `.local/phase5-users-mobile.png`. File `.local/` không đưa vào Git.

## Người dùng kiểm tra

1. Mở `/users` và đăng nhập ADMIN; thử tìm/lọc/sắp xếp/phân trang.
2. Bấm Cấp tài khoản, tạo một STAFF với mật khẩu từ 12 ký tự. Mở cửa sổ riêng đăng nhập tài khoản mới; không có menu quản lý tài khoản.
3. Sửa họ tên/liên hệ, thử Hủy rồi Lưu và reload.
4. Khóa STAFF vừa tạo, kiểm tra phiên cũ bị từ chối và không đăng nhập được. Mở khóa rồi đăng nhập lại.
5. Đổi vai trò tài khoản vừa tạo, kiểm tra quyền mới sau đăng nhập lại. Thử khóa/hạ quyền ADMIN cuối cùng: phải nhận lỗi.
