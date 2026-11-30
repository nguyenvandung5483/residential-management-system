# Phase 6 — Quản lý căn hộ

Ngày kiểm chứng: 14/11/2026. Nhánh `feat/phase6-apartments`, giữ nguyên thay đổi Phase 5 chưa commit. Chưa commit/push. Hoàn thành các mục 6.1–6.3 của `BlueMoon_Phase_lap_trinh_theo_tung_trang.md`.

Đã có danh sách tìm mã/lọc tầng/lọc trạng thái/sắp xếp/phân trang backend; form thêm/sửa; trang chi tiết; thông tin người chịu phí; ngừng sử dụng có xác nhận. ADMIN thêm/sửa, STAFF chỉ xem/tra cứu. Hộ và cư dân nối ở Phase 7; không cho nhập tình trạng có người ở/trống riêng với liên kết hộ.

## Kết quả

| Kiểm tra | Kết quả |
| --- | --- |
| Maven verify và đóng gói JAR | PASS: 64 test, 0 failure/error/skip |
| 15 test mới ApartmentIntegrationTest; 49 test Phase 1–5 | PASS |
| Frontend TypeScript và Vite production build | PASS |
| ADMIN/STAFF list/detail, ID/diện tích dạng chuỗi, tầng/trạng thái, nhiều trang, sort diện tích theo số | PASS |
| Tạo 70 m², đọc lại 70.00; cập nhật 70.25 và biên 0.01/100000.00 không mất độ chính xác | PASS |
| Mã trim/in hoa, trùng mã khi tạo/sửa và hai ADMIN tạo đồng thời | PASS; một bản ghi duy nhất, từ chối bản trùng |
| Diện tích âm/0/quá trần/thừa chữ số, tầng 0/101/số thực, mã sai/trống, enum sai/số thứ tự | 400 PASS; không ghi một phần |
| Người chịu phí tùy chọn, trim/xóa NULL, độ dài/điện thoại, readiness theo trạng thái và dữ liệu | PASS |
| JSON chèn id/occupied/householdId/billingReady/timestamp hoặc trường lạ | 400 PASS |
| STAFF ghi, anonymous đọc/ghi, thiếu CSRF; người thực hiện bị thu hồi trước ghi | PASS; không đổi dữ liệu |
| Ngừng sử dụng vẫn tra cứu được; giữ ID/createdAt, không có DELETE | PASS |
| MySQL unique mã, CHECK diện tích và tầng | PASS |
| Tham số/sort/ID sai và ID không tồn tại | 400/404 PASS |

Đã sửa handler chung để phương thức không hỗ trợ trả 405 thay vì bị handler tổng quát đổi thành 500. MySQL trả mã 3819 cho CHECK violation; test kiểm tra SQLException gốc và đúng tên constraint, không phụ thuộc lớp dịch lỗi JDBC.

## Chrome

Chạy backend 8081/Vite 5174, chỉ dùng database `bluemoon_test`; script kiểm tra TEST_DB_URL trước thao tác. Fixture căn hộ có prefix thời gian và xóa trong finally bằng MySQL client trên đúng schema test; không tạo căn giả trên dev.

| Luồng | Kết quả |
| --- | --- |
| Chưa đăng nhập vào danh sách chuyển login, ADMIN menu/title/header đúng | PASS |
| Form trống/diện tích âm, trùng mã có lỗi trường; đang lưu khóa form, gửi lặp chỉ một POST | PASS |
| Thêm 70 m², chi tiết/reload đọc đúng, nhắc thiếu người chịu phí | PASS |
| Sửa điền sẵn, Hủy không ghi, mất mạng giữ bản nháp/cho thử lại | PASS |
| Nhập 70,25 m² và người chịu phí, lưu cập nhật chi tiết ngay | PASS |
| Ngừng sử dụng cần xác nhận; Hủy không ghi, xác nhận vẫn giữ chi tiết | PASS |
| ID không có hiện thông báo và đường về danh sách | PASS |
| Nhiều trang, đổi lọc về trang 1, lọc tầng/trạng thái, kết quả rỗng | PASS |
| Reload giữ trang/bộ lọc qua URL | PASS |
| Màn hình 375px, bảng cuộn trong vùng riêng và form không gây tràn trang | PASS |
| STAFF menu/danh sách/chi tiết xem được, ẩn thêm/sửa, POST/PUT API bị 403 | PASS |

Bằng chứng local của lần kiểm thử ban đầu không đưa vào Git. Các log, ảnh và script trình duyệt cũ đã được dọn; script cũ dùng form nhập mã/người chịu phí không còn phù hợp giao diện hiện tại. Kiểm thử backend được lưu trong `backend/src/test/java/com/bluemoon/ApartmentIntegrationTest.java`.

Sau kiểm thử đã dừng backend/Vite test 8081/5174 và khởi động web dev 8080/5173 để kiểm tra thủ công. Migration V4 trên database dev đã xác nhận success=1, health trả MySQL UP. Không nạp dữ liệu căn hộ thử vào dev.

## Kiểm tra thủ công

1. Đăng nhập ADMIN ở `/apartments`, thêm A101/tầng 1/70 m², thử mã trùng và diện tích âm.
2. Mở chi tiết, sửa thành 70,25 m², bổ sung người chịu phí; reload kiểm tra dữ liệu.
3. Tìm mã/lọc tầng/trạng thái, thử ngừng sử dụng rồi xem lại chi tiết.
4. Đăng nhập STAFF bằng phiên riêng: xem/tra cứu được, không có nút thêm/sửa.

Bổ sung chủ hộ: backend verify 68 tests pass (19 tests căn hộ), frontend production build pass. Kiểm tra tìm OWNER active, phân quyền, phạm vi dữ liệu, phiên bị thu hồi khi khóa, idempotency, bảo toàn liên kết khi sửa và từ chối ghi đè/đổi vai trò. Chưa chạy browser test cho phần bổ sung chủ hộ.
