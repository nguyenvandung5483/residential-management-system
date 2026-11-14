# Phase 3 — Kiểm tra từng phần

## Phần 1: Layout nội bộ

Ngày triển khai: 14/11/2026. Trạng thái: hoàn thành phần 1, chờ người dùng kiểm tra; toàn Phase 3 vẫn DOING.

- Tách AppLayout, Sidebar và Header vào frontend/src/layouts; dashboard tạm vào features/dashboard.
- Desktop có sidebar xanh đậm, menu Tổng quan đang chọn, nút thu gọn/mở rộng; header có tên/vai trò và đăng xuất.
- Mobile có nút mở/đóng menu; Escape đóng menu và trả focus về nút mở. Có liên kết bỏ qua menu tới nội dung chính cho bàn phím.
- Menu chỉ liên kết tới dashboard đã có; các chức năng các phase sau chưa tạo link.
- Thông tin tài khoản lấy từ phiên thật; không hiển thị số liệu nghiệp vụ giả.

Kiểm chứng:

- TypeScript và Vite production build: PASS.
- Chrome ADMIN: header đúng tên/vai trò, sidebar thu gọn còn 88px và mở rộng 248px.
- Chrome STAFF: header hiện Nhân viên, menu chỉ có chức năng đã triển khai.
- Chrome mobile 375px: menu mặc định đóng, mở được, Escape đóng và phục hồi focus, không tràn ngang.
- Kiểm tra lại luồng Phase 2 bằng Chrome: login lỗi/đúng, khóa form khi chờ API, reload, chuyển route theo phiên, logout ADMIN/STAFF, thiếu mạng và bấm lặp — PASS.
- Ảnh desktop: `.local/phase3-dashboard.png`; mobile: `.local/phase3-dashboard-mobile.png`. Kịch bản local: `.local/check-web-login.mjs`.

Người dùng kiểm tra trên http://127.0.0.1:5173/dashboard (đăng nhập trước nếu cần):

1. Xem bố cục và tên/vai trò tài khoản trên header.
2. Bấm Thu gọn rồi mở rộng sidebar; Tổng quan vẫn truy cập được.
3. Thu cửa sổ xuống 375px, mở menu bằng nút ở góc trái; đóng bằng nút hoặc Escape.
4. Reload, sau đó thử đăng xuất và đăng nhập lại.

Phần 1 đã được người dùng kiểm tra và cho tiếp tục. Bộ UI dùng chung và định dạng dữ liệu còn ở phần 3.

## Phần 2: Router, ProtectedRoute và trang 404/403

Đã triển khai; chờ người dùng kiểm tra. Dùng React Router 7.18.5, pin phiên bản trong package.json và package-lock.json. Theo hướng dẫn [declarative routing](https://reactrouter.com/start/declarative/routing).

| URL | Chưa đăng nhập | ADMIN | STAFF |
| --- | --- | --- | --- |
| `/` | Trang nền tảng | Trang nền tảng | Trang nền tảng |
| `/login` | Form đăng nhập | Chuyển dashboard | Chuyển dashboard |
| `/dashboard` | Chuyển login | Dashboard | Dashboard |
| `/403` | Thông báo không có quyền, có nút tới login | Thông báo không có quyền | Thông báo không có quyền |
| `/users`, `/users/*` | Chuyển login | 404: chưa có trang Phase 5 | Chuyển 403 |
| URL khác | 404 công khai | 404 trong layout nội bộ | 404 trong layout nội bộ |

Route /users chỉ giữ chỗ để kiểm tra guard ADMIN theo ma trận quyền; chưa có danh sách/quản lý tài khoản hoặc link menu. Các route nghiệp vụ khác được đăng ký khi triển khai phase tương ứng. Guard frontend điều khiển trải nghiệm; quyền API tiếp tục do backend kiểm tra khi API nghiệp vụ được triển khai. Trang 404/403 là trạng thái giao diện SPA; không phải HTTP status trả từ API.

ProtectedRoute chờ me khi khởi động; lỗi mạng giữ thông báo/thử lại thay vì chuyển nhầm về login hoặc hiển thị nội dung bảo vệ. Thiếu phiên chuyển login bằng replace; sai vai trò chuyển 403. GuestRoute chuyển người đã đăng nhập khỏi login. Link/NavLink điều hướng không tải lại toàn bộ trang; menu tự đóng trên mobile khi đổi route và chỉ đánh dấu Tổng quan khi đúng URL.

Sửa theo phản hồi người dùng: tách `/403` khỏi nhóm bắt buộc đăng nhập để thông báo giữ nguyên ngay cả khi không có phiên hoặc phiên hết hạn. Chỉ khi bấm Đến trang đăng nhập mới chuyển login. Người có phiên vẫn thấy 403 trong layout nội bộ. Không thay đổi guard của dashboard/users.

Kiểm chứng Chrome PASS:

- Truy cập trực tiếp dashboard và users/12 khi chưa có phiên → login.
- URL không tồn tại → 404; nút tới login hoạt động bằng điều hướng client.
- ADMIN qua guard users → 404 vì trang chưa triển khai; menu Tổng quan không bị đánh dấu nhầm.
- STAFF truy cập trực tiếp users/12 → 403; reload vẫn hiển thị 403, nút về tổng quan hoạt động.
- Chặn riêng request me → thông báo lỗi phiên, chưa render form login/nội dung nội bộ; mở mạng và bấm Thử lại → dashboard.
- Back/Forward cập nhật đúng route; liên kết về dashboard giữ nguyên document, cập nhật menu đang chọn.
- Kiểm tra lại login, reload phiên, sidebar, mobile, logout ADMIN/STAFF, mất mạng và bấm lặp: PASS.
- TypeScript + production build: PASS; npm install không báo lỗ hổng trong bộ dependency hiện tại.

Ảnh 403: `.local/phase3-forbidden.png`; kịch bản `.local/check-web-login.mjs`. Dev server đã được khởi động lại sau khi thêm dependency router.

Người dùng kiểm tra:

1. Đăng nhập rồi mở `/duong-dan-khong-co`: phải thấy 404; bấm Về tổng quan.
2. Mở `/403`: xem thông báo và bấm Về tổng quan.
3. Dùng cửa sổ ẩn danh mở `/dashboard`: phải chuyển về login.
4. Sau khi đăng nhập, thử reload và nút Back/Forward.

Phần 2 đã được người dùng kiểm tra và cho tiếp tục sau bản sửa 403.

## Phần 3: UI dùng chung, trạng thái và định dạng

Hoàn thành triển khai ngày 14/11/2026 bởi Codex; chưa tạo commit/PR. Phase 3 DONE về triển khai và kiểm thử; dừng chờ người dùng kiểm tra phần cuối trước Phase 4.

Đã thêm trong `frontend/src/components/ui/`:

- Button: primary/secondary/danger, đang gửi và khóa nút; mặc định type=button.
- Input: label, hint, lỗi trường, liên kết aria-describedby và ref; dùng ngay trong form login.
- Badge: nhãn trạng thái có chữ, các tông neutral/success/warning/danger; dùng tại dashboard.
- PageState: tải/rỗng/lỗi, thử lại; dùng khi kiểm tra phiên và trong Table.
- Table: cột typed, khóa dòng, caption, header scope, trạng thái tải/rỗng/lỗi, vùng cuộn ngang trên mobile.
- Pagination: trang trước/sau, tổng số bản ghi, chặn vượt đầu/cuối, xử lý tổng bằng 0. Component không tự tải dữ liệu; các danh sách nghiệp vụ sẽ nối phân trang backend khi triển khai.
- Modal/ConfirmDialog: dialog native, Hủy/Xác nhận, Escape, focus ban đầu ở Hủy và trả focus về nút mở; khóa thao tác khi đang xác nhận, chặn gửi lặp, hiển thị lỗi callback.

`frontend/src/lib/format.ts` hiển thị VND nguyên đồng (chuỗi số lớn dùng BigInt để giữ đủ chữ số), diện tích theo vi-VN, ngày nghiệp vụ YYYY-MM-DD giữ nguyên ngày lịch, timestamp hiển thị Asia/Ho_Chi_Minh. Giá trị thiếu/sai hiện dấu —; không âm thầm làm tròn số tiền lẻ đồng hoặc số JS đã mất độ chính xác. Hàm chỉ định dạng hiển thị, không tính nghiệp vụ phí.

Trang `/dev/ui` cho ADMIN trong Vite dev có bảng dữ liệu ghi rõ minh họa, ô tìm kiếm, phân trang, nút đổi trạng thái tải/rỗng/lỗi và hộp xác nhận. Không có link menu nghiệp vụ; không gọi API thay đổi dữ liệu. Route và dữ liệu mẫu không có trong production build.

Kết quả cuối:

| Kiểm tra | Kết quả |
| --- | --- |
| TypeScript + Vite production build | PASS |
| 6 test định dạng: số tiền lớn, dữ liệu sai, diện tích, năm nhuận, UTC qua ngày Việt Nam, timestamp thiếu timezone/sai lịch | PASS |
| Maven verify + JAR với MySQL test riêng | PASS; 14 test, không failure/error/skip |
| Chrome: tìm kiếm đặt lại trang, trang đầu/cuối, lọc không có kết quả, tải khóa phân trang, lỗi/thử lại | PASS |
| Chrome: modal focus Hủy, Tab không chuyển tới điều khiển nền, Escape đóng và trả focus, mở lại/xác nhận | PASS |
| Chrome: mẫu UI 375px không tràn ngang trang; bảng cuộn trong vùng riêng | PASS |
| Chrome: ADMIN vào mẫu UI, STAFF bị chuyển 403 | PASS |
| Chrome: toàn bộ kiểm tra login, phiên, logout, sidebar/mobile, router, 404/403 và Back/Forward từ hai phần trước | PASS |

Đã sửa lỗi phát hiện khi kiểm tra: focus ban đầu của modal chưa đặt đúng ở Hủy; bổ sung ref focus sau showModal và kiểm chứng lại.

Lệnh kiểm tra formatter:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:format
```

Nguồn test: `frontend/tests/format.test.ts`. Node test runner dùng tính năng strip types của Node portable 22.23.5. Log backend: `.local/phase3-backend-build.log`; kịch bản Chrome `.local/check-web-login.mjs`; ảnh `.local/phase3-ui-desktop.png` và `.local/phase3-ui-mobile.png`.

Người dùng mở http://127.0.0.1:5173/dev/ui bằng tài khoản admin, thử tìm A101, bấm Trước/Sau, chuyển Trống/Lỗi/Đang tải, bấm Thử lại và mở hộp xác nhận. Thao tác xác nhận chỉ đổi thông báo trên trang mẫu.

Chưa chuyển Phase 4. Hồ sơ, đổi mật khẩu, quản lý tài khoản và các nghiệp vụ căn hộ/thu phí vẫn thuộc các phase sau.
