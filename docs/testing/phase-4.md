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

## Phần 3: Đổi mật khẩu và vô hiệu hóa phiên cũ — hoàn thành

Ngày 14/11/2026, người dùng yêu cầu hoàn thiện phần còn lại. Phase 4 DONE; chưa commit/push. Các trạng thái chờ kiểm tra ở phần 1–2 phía trên là nhật ký tại thời điểm triển khai.

Đã nối form mật khẩu hiện tại/mới/xác nhận với POST /api/auth/change-password. Backend kiểm tra BCrypt, độ dài UTF-8, xác nhận và mật khẩu mới khác mật khẩu cũ; UPDATE nguyên tử hash/auth_version/updated_at, hủy phiên hiện tại và cookie/CSRF. Phiên khác bị backend từ chối ngay ở request tiếp theo; tài khoản khác không bị ảnh hưởng. Không thay schema hoặc mật khẩu tài khoản dev.

| Kiểm tra | Kết quả |
| --- | --- |
| Maven verify, đóng gói JAR, MySQL test riêng | PASS: 33 test, 0 failure/error/skip |
| Frontend TypeScript và Vite production build | PASS |
| 6 test định dạng dùng chung | PASS; chạy ngoài sandbox do Node test runner bị spawn EPERM trong sandbox |
| ADMIN/STAFF đổi mật khẩu, chỉ hash/version/thời điểm đổi; phiên hiện tại bị hủy, cookie bị xóa | PASS |
| Phiên độc lập cũ đọc hồ sơ nhận 401; request ghi dùng CSRF cũ bị chặn 403, không đổi dữ liệu | PASS |
| Mật khẩu cũ bị từ chối; mật khẩu mới đăng nhập được, giữ chính xác khoảng trắng | PASS |
| Sai mật khẩu hiện tại, xác nhận lệch, trùng mật khẩu cũ, trống, ngắn/dài, quá 72 byte UTF-8 | PASS; không ghi thay đổi một phần |
| Đúng biên 72 byte UTF-8 đăng nhập/đổi được | PASS |
| Thiếu CSRF, chưa đăng nhập, JSON có trường bảo mật/ID/username ngoài phạm vi | PASS; không đổi tài khoản khác |
| auth_version đổi trước khi ghi; hai yêu cầu đồng thời từ cùng phiên bản | PASS; phiên cũ không ghi được, đúng một yêu cầu đồng thời thành công |
| Chrome ADMIN/STAFF: validation, hiện/ẩn, Hủy xóa ô và khôi phục kiểu password | PASS |
| Chrome ADMIN/STAFF: lỗi mạng cho thử lại, gửi lặp chỉ 1 POST, khóa form/nút sửa hồ sơ khi đang đổi | PASS |
| Chrome: về login có thông báo thành công, phiên độc lập nhận 401, mật khẩu cũ sai/mật khẩu mới đúng, reload giữ phiên mới | PASS |
| Chrome viewport 375px | PASS; không tràn ngang |

9 test mới trong `backend/src/test/java/com/bluemoon/PasswordIntegrationTest.java` tạo tài khoản riêng theo UUID trên database `_test` và xóa trong AfterEach; 24 test cũ tiếp tục PASS. Chrome dùng instance backend tạm ở 8081 và Vite 5174, cấu hình chỉ tới database test. Mật khẩu test_admin/test_staff được khôi phục qua API trong finally; auth_version và updated_at tăng đúng theo các lần đổi. Không chạy đổi mật khẩu trên tài khoản dev.

Đã phát hiện và sửa lỗi mất thông báo thành công do điều hướng login cạnh tranh với ProtectedRoute. Thông báo nay được giữ ở AuthProvider; ProtectedRoute chuyển trang sau khi xóa trạng thái phiên. Chrome chạy lại cả hai vai trò PASS.

Bằng chứng local: `.local/phase4-part3-build.log`, `.local/phase4-part3-browser.log`, `.local/check-password-flow.mjs`, `.local/phase4-password-admin-mobile.png`, `.local/phase4-password-staff-mobile.png`. Các artifact local không đưa vào Git.

Kiểm tra thủ công trên ứng dụng dev sau khi khởi động lại backend để nạp mã mới:

1. Đăng nhập cùng tài khoản ở hai trình duyệt/phiên độc lập, mở Hồ sơ cá nhân.
2. Thử mật khẩu hiện tại sai và xác nhận lệch: hiển thị lỗi, không đổi mật khẩu.
3. Nhập mật khẩu mới hợp lệ rồi đổi: về login với thông báo thành công; mật khẩu cũ không đăng nhập được.
4. Ở phiên còn lại, reload hồ sơ: phiên bị từ chối và về login. Đăng nhập bằng mật khẩu mới hoạt động.
