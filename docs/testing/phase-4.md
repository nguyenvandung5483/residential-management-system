# Phase 4 — Kiểm tra từng phần

## Phần 1: Xem hồ sơ cá nhân

Ngày triển khai: 14/11/2026. Thực hiện: Codex. Đã triển khai, chờ người dùng kiểm tra; Phase 4 DOING. Chưa tạo commit/PR.

- Route /profile có trong menu cho ADMIN và STAFF. Header/menu/title phản ánh đúng trang hiện tại.
- GET /api/users/me lấy hồ sơ từ MySQL theo ID của phiên, trả DTO riêng.
- Migration V2 thêm email/phone tùy chọn, giữ nguyên tài khoản cũ. Đã chạy trên cả database test và dev khi khởi động lại backend.
- Hiển thị username, họ tên, email, số điện thoại, vai trò và thời điểm tạo/cập nhật. Liên hệ trống hiện Chưa cập nhật; thời điểm hiển thị theo giờ Việt Nam.
- Các trường đều chỉ đọc ở phần này; không có nút lưu hoặc đổi mật khẩu chưa hoạt động.

Kiểm chứng:

| Kiểm tra | Kết quả |
| --- | --- |
| Frontend TypeScript + Vite build | PASS |
| Backend Maven verify + JAR trên MySQL test riêng | PASS; 18 test, 0 failure/error/skip |
| Chưa đăng nhập đọc API hồ sơ | 401 PASS |
| ADMIN/STAFF đọc đúng hồ sơ của mình, DTO không lộ thông tin mật khẩu/phiên | PASS |
| Query id/username của người khác không đổi tài khoản đang được đọc | PASS |
| Email/phone đọc đúng dữ liệu MySQL; hỗ trợ NULL | PASS |
| Chrome truy cập profile chưa có phiên | Chuyển login PASS |
| Chrome ADMIN/STAFF: dữ liệu và vai trò đúng, 5 trường chỉ đọc, menu và title đúng | PASS |
| Chrome mở trực tiếp/reload, lỗi mạng và Thử lại | PASS |
| Chrome điều hướng từ profile về dashboard không tải lại document | PASS |
| Chrome viewport 375px | Không tràn ngang PASS |
| Kiểm tra lại toàn luồng login/logout, sidebar, 404/403, guard vai trò và trang mẫu UI | PASS |

4 test mới ở `backend/src/test/java/com/bluemoon/ProfileIntegrationTest.java`; 14 test cũ tiếp tục PASS. Test liên hệ chỉ sửa schema test và khôi phục giá trị email/phone trong finally; không sửa dữ liệu dev.

Log build local: `.local/phase4-part1-build.log`; API: `.local/phase4-api.log`; kịch bản Chrome: `.local/check-web-login.mjs`; ảnh `.local/phase4-profile-desktop.png` và `.local/phase4-profile-mobile.png`. Kịch bản Chrome được bổ sung chờ document load hoàn tất sau reload để tránh đọc DOM của trang trước.

Người dùng kiểm tra:

1. Mở http://127.0.0.1:5173/profile, đăng nhập bằng tài khoản cũ nếu cần.
2. Xem tên đăng nhập, họ tên, email/số điện thoại chưa cập nhật, vai trò và thời điểm tài khoản.
3. Thử click/Tab qua các trường: thông tin hiện chỉ đọc.
4. Reload, chuyển về Tổng quan rồi bấm menu Hồ sơ cá nhân.
5. Thu nhỏ cửa sổ để kiểm tra bố cục.

Phần 1 đã được người dùng kiểm tra và cho tiếp tục.

## Phần 2: Sửa hồ sơ với Lưu/Hủy

Ngày triển khai: 14/11/2026. Đã triển khai và kiểm thử, chờ người dùng kiểm tra; Phase 4 vẫn DOING. Chưa tạo commit/PR.

Trang profile mặc định ở chế độ xem. Chỉnh sửa hồ sơ mở ba trường họ tên/email/số điện thoại, focus vào họ tên. Username và vai trò luôn chỉ đọc. Hủy khôi phục các giá trị đã lưu, không gọi API; Lưu kiểm tra frontend rồi lấy CSRF và PUT đúng ba trường được phép. Trong lúc gửi, khóa form, Hủy và Lưu, chặn gửi lặp. Thành công cập nhật hồ sơ và tên header ngay, trở về chế độ xem; lỗi giữ bản nháp để thử lại.

Không có migration mới. Email/phone cho phép xóa trống thành NULL. Quy tắc và phản hồi ở [API Phase 4](../api/phase-4.md).

Kiểm chứng:

| Kiểm tra | Kết quả |
| --- | --- |
| Frontend TypeScript + production build | PASS |
| Maven verify + JAR | PASS; 24 test, 0 failure/error/skip |
| ADMIN/STAFF sửa đúng hồ sơ của mình, trim dữ liệu, không đổi trường bảo mật/tài khoản khác | PASS |
| Email/phone trống hoặc null có thể xóa | PASS |
| Fullname trống/vượt 120, email/phone sai, thiếu fullname | 400 và không ghi thay đổi một phần — PASS |
| Payload thêm ID/username/role/active/passwordHash/password/authVersion hoặc trường lạ | 400 INVALID_REQUEST; giữ nguyên cả hai tài khoản — PASS |
| PUT thiếu CSRF hoặc không đăng nhập | 403/401 — PASS |
| auth_version đổi giữa kiểm tra phiên và ghi hồ sơ | Không ghi được bằng phiên cũ — PASS |
| Chrome ADMIN/STAFF: chỉnh sửa chỉ mở trường cá nhân, Hủy không gọi PUT, validation tại trường | PASS |
| Chrome: gửi lặp chỉ có một PUT; form khóa trong lúc lưu | PASS |
| Chrome: lưu thành công cập nhật header ngay, reload giữ thông tin mới | PASS |
| Chrome: mất mạng giữ bản nháp, bật lại điều khiển để thử lại/Hủy | PASS |
| Kiểm tra lại login/logout, guard, 404/403, menu/mobile và trang UI mẫu | PASS |

6 test backend mới nâng ProfileIntegrationTest lên 10 test; 14 test auth/nền tảng cũ tiếp tục qua. Test backend chỉ sửa database test và khôi phục trong finally. Chrome dùng tài khoản dev để kiểm tra ghi thật, khôi phục họ tên/email/phone ban đầu cho cả ADMIN/STAFF bằng PUT trong finally; updatedAt phản ánh thời điểm khôi phục. Không thay mật khẩu hay vai trò.

Log build: `.local/phase4-part2-build.log`; API: `.local/phase4-part2-api.log`; kịch bản Chrome: `.local/check-web-login.mjs`.

Người dùng kiểm tra:

1. Mở http://127.0.0.1:5173/profile và bấm Chỉnh sửa hồ sơ.
2. Đổi tên hoặc liên hệ rồi bấm Hủy: dữ liệu trở lại như trước, header không đổi.
3. Thử tên trống, email sai hoặc điện thoại chứa chữ: phải có lỗi ngay tại trường.
4. Nhập dữ liệu hợp lệ, bấm Lưu thay đổi: xuất hiện Đã lưu hồ sơ, tên trên header đổi ngay.
5. Reload và kiểm tra thông tin vừa lưu còn đúng. Username và vai trò vẫn không chỉnh sửa được.

Dừng chờ người dùng kiểm tra trước phần 3: đổi mật khẩu, hủy các phiên cũ và kiểm thử toàn Phase 4.
