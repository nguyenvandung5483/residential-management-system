# Phase 2 — Kiểm tra từng phần

## Phần 1: Form đăng nhập

Ngày triển khai: 14/11/2026. Trạng thái: đã triển khai, chờ người dùng kiểm tra.

- URL: `/login`; trang nền tảng Phase 1 vẫn ở `/`.
- Có nhãn trường, autocomplete, hiện/ẩn mật khẩu, gửi bằng Enter và lỗi nhập liệu tại trường.
- Bỏ khoảng trắng hai đầu tên đăng nhập; giữ nguyên mật khẩu.
- Có khóa gửi lặp và trạng thái đang gửi để dùng khi nối API.
- Chưa gọi API hoặc tạo phiên. Gửi form hợp lệ hiển thị thông báo chức năng đang hoàn thiện; không chuyển trang hoặc giả lập đăng nhập thành công.
- Kiểm chứng tự động: `scripts/frontend.ps1 -Task build` PASS (bao gồm TypeScript).

Người dùng kiểm tra:

1. Mở `/login` trực tiếp rồi reload: form vẫn hiển thị.
2. Gửi form trống: hiện lỗi hai trường, focus về tên đăng nhập.
3. Chỉ điền một trường hoặc nhập tên toàn dấu cách: báo trường còn thiếu.
4. Nhập mật khẩu, bấm Hiện/Ẩn: giá trị không đổi; nút không gửi form.
5. Điền cả hai trường, nhấn Enter: hiện thông báo đang hoàn thiện, không đăng nhập.
6. Dùng Tab để đi qua các điều khiển; kiểm tra màn hình rộng và màn hình 375px không cuộn ngang.

Trạng thái đang gửi qua mạng, lỗi tài khoản và phiên sẽ kiểm tra sau khi nối backend ở các phần tiếp theo.

## Phần 2: Backend CSRF, login và me

Đã triển khai; chờ người dùng kiểm tra. Form `/login` vẫn chưa nối API.

Maven verify PASS: 13 test, 0 failure, 0 error, không skip. Trong đó `AuthIntegrationTest` có 7 test dùng database `bluemoon_test` qua guard, controller/service/filter thật:

- ADMIN/STAFF đăng nhập và gọi me bằng phiên; response không có bí mật.
- Mã phiên đổi khi login; CSRF trước login mất hiệu lực; lấy token mới dùng được.
- Thiếu/sai CSRF bị chặn.
- Sai mật khẩu và không tồn tại tài khoản có cùng lỗi; không tạo phiên xác thực.
- Trống trường trả lỗi validation; me chưa đăng nhập trả 401 JSON.
- Khóa tài khoản chặn login mới và hủy phiên cũ.
- Tăng auth_version thu hồi phiên cũ.

Các test thay đổi trạng thái/phiên bản tài khoản chỉ sửa schema test và khôi phục trong finally. Không sửa tài khoản dev.

Để tự kiểm tra, chạy backend theo README rồi chạy từ thư mục gốc:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/check-auth.ps1
# Khi frontend cũng chạy, kiểm tra cùng luồng qua proxy:
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/check-auth.ps1 -Port 5173
```

Script kiểm tra HTTP thật cho cả ADMIN/STAFF: me chưa login, thiếu CSRF, sai mật khẩu, login đúng, đổi mã cookie phiên, me, CSRF cũ và CSRF mới. Chỉ in PASS; mật khẩu đọc từ backend/.env.local. Nếu tài khoản local đã đổi mật khẩu khác bootstrap, dùng mật khẩu hiện tại khi kiểm tra thủ công.

Đã chạy thực tế cả hai lệnh: PASS trực tiếp cổng 8080 và qua Vite proxy cổng 5173, cho cả ADMIN và STAFF. Backend đang chạy phục vụ người dùng kiểm tra.

Hợp đồng: [API Phase 2](../api/phase-2.md). Build log local: `.local/phase2-backend-build.log`.

## Phần 3: Đăng nhập trên web

Đã nối form với CSRF/login và thêm AuthProvider kiểm tra me khi tải ứng dụng. Trang `/dashboard` tạm hiển thị tên, username và vai trò; chưa có số liệu nghiệp vụ. Khi phiên không hợp lệ, chuyển về `/login`; lỗi mạng hiển thị nút thử lại. Không lưu thông tin đăng nhập trong localStorage.

Đã đổi mật khẩu tài khoản `admin` theo yêu cầu người dùng, chỉ tại database dev local và file môi trường bị Git bỏ qua. Password dùng BCrypt; tăng auth_version để thu hồi phiên cũ. Không ghi mật khẩu vào source hoặc tài liệu.

Kiểm chứng:

- Frontend TypeScript + build: PASS.
- HTTP qua Vite proxy cho ADMIN và STAFF: PASS sau đổi mật khẩu local.
- Chrome headless: dashboard chưa đăng nhập chuyển về login; form trống có lỗi; sai mật khẩu báo lỗi API; ADMIN login thành công và hiện đúng vai trò.
- Chrome reload dashboard giữ phiên; mở login khi đã đăng nhập chuyển lại dashboard.
- Chrome với cookie mới hiển thị login; viewport 375px không tràn ngang.
- Ảnh local: `.local/phase3-dashboard.png`; kịch bản Chrome: `.local/check-web-login.mjs` (không đưa vào Git).

Người dùng mở `http://127.0.0.1:5173/login`, dùng tài khoản admin và mật khẩu đã yêu cầu. Reload sau đăng nhập để kiểm tra giữ phiên. Phần 3 đã được người dùng kiểm tra và cho tiếp tục.

## Phần 4: Logout và hoàn thành Phase 2

Ngày hoàn thành: 14/11/2026. Người thực hiện: Codex. Chưa tạo commit/PR. Phase 2 DONE về triển khai và kiểm thử; dừng chờ người dùng kiểm tra phần cuối trước Phase 3.

Backend có POST logout bảo vệ bằng phiên và CSRF, hủy token/context/session và trả cookie JSESSIONID hết hạn. Frontend có nút Đăng xuất, trạng thái đang gửi, chặn bấm lặp; lỗi mạng giữ màn hình với thông báo và cho thử lại. Thành công xóa trạng thái tài khoản và chuyển về login. Trang phục hồi từ bộ nhớ lịch sử trình duyệt kiểm tra lại phiên.

Kiểm chứng cuối:

- Maven verify + JAR: PASS, 14 test, không failure/error/skip; gồm 8 test auth và 6 test Phase 1. Test logout kiểm tra thiếu CSRF không mất phiên, logout hợp lệ hủy phiên/cookie, phiên cũ bị chặn và đăng nhập lại được.
- Frontend TypeScript + production build: PASS.
- HTTP qua Vite proxy: ADMIN/STAFF login/logout, cookie bị xóa, me 401 và gửi lại cookie phiên cũ vẫn 401 — PASS.
- Chrome: ADMIN/STAFF đăng nhập/đăng xuất; reload giữ phiên; me sau logout 401; mở lại dashboard quay về login — PASS.
- Chrome: login khóa form khi API chậm; logout khóa nút và hai lần bấm chỉ gửi một request — PASS.
- Chrome: logout khi offline báo lỗi và bật lại nút; có mạng lại thử thành công — PASS.
- Chrome: login 375px không tràn ngang — PASS.
- LoginRequest che thông tin trong toString để log debug không lộ mật khẩu; có assertion bảo vệ. Log local cũ có mật khẩu admin được che lại.

Log build: `.local/phase2-final-build.log`; kịch bản Chrome: `.local/check-web-login.mjs`. Backend/frontend đang chạy để người dùng thử.

Kiểm tra thủ công: đăng nhập → reload → Đăng xuất → thử mở `/dashboard` hoặc reload → phải trở về login. Đăng nhập lại bằng tài khoản cũ phải thành công. Layout/menu và dashboard nghiệp vụ chưa thuộc Phase 2.
