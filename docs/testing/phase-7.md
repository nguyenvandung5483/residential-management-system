# Phase 7 — Hộ gia đình, người đại diện và cư dân

Ngày kiểm chứng: 30/11/2026. Hoàn thành các mục 7.1–7.4 của `BlueMoon_Phase_lap_trinh_theo_tung_trang.md`. Chưa commit/push.

Đã triển khai migration `V7__create_households_and_residents.sql`, module backend `household` và `resident`, liên kết hộ/cư dân vào API căn hộ và giao diện `/households`, `/households/:id`, `/residents`, `ApartmentDetailPage.tsx`.

## Kết quả

| Kiểm tra | Kết quả |
| --- | --- |
| Maven `verify` và đóng gói JAR (`scripts/backend.ps1 -Task build`) | PASS: 72 test, 0 failure/error/skip |
| 6 test mới `HouseholdResidentIntegrationTest` trên `bluemoon_test`; 66 test Phase 1–6 | PASS |
| Frontend `typecheck` (`tsc -b --pretty false`) | PASS |
| Frontend `vite build` (56 modules) | PASS |
| Frontend `test:format` (`tests/format.test.ts`) | PASS: 6/6 test |

## Chi tiết các ca kiểm thử tự động (`HouseholdResidentIntegrationTest`)

Chạy trên MySQL 8.4.13 (`bluemoon_test`) với Flyway V1–V7 và Hibernate `ddl-auto=validate`:

| Ca kiểm thử | Nội dung kiểm chứng | Kết quả |
| --- | --- | --- |
| Lập hộ 3+ thành viên & đồng bộ dữ liệu | Tìm căn hộ trống có `owner`, tạo hộ kèm người đại diện (mã `HG-000001`), thêm vợ + 2 con nhỏ (không SĐT, không CCCD, `TEMPORARY_ABSENT`), kiểm tra `memberCount`, `GET /api/apartments/{id}` (`occupied=true`, `members`), `copy-representative-payer`, lọc/phân trang `/api/residents`, escape ký tự `%` | PASS |
| Rollback khi lỗi giữa chừng | Lỗi validation đại diện (`dateOfBirth` tương lai) và lỗi runtime giả lập sau khi `households.saveAndFlush` đã chạy; xác nhận transaction rollback hoàn toàn, 0 bản ghi hộ/cư dân mồ côi trong MySQL | PASS |
| Chặn gán 2 hộ vào 1 căn hộ | Chặn lập hộ vào căn hộ `INACTIVE` (`422`), chặn lập hộ thứ 2 vào căn đã có hộ (`409`), chạy 2 luồng đồng thời lập hộ vào cùng căn hộ trống → đúng 1 luồng thành công và chỉ có 1 bản ghi trong DB | PASS |
| Đổi người đại diện hợp lệ / không hợp lệ | Chặn chọn cư dân hộ khác ở cả API (`422`) và composite FK `fk_households_representative_member` trong MySQL, chặn ID không tồn tại (`404`); đổi sang thành viên cùng hộ cập nhật quan hệ `Chủ hộ` / `Thành viên` và idempotent khi lặp | PASS |
| Không đổi liên kết cư trú khi sửa hồ sơ | `PUT /api/households/{id}` từ chối `apartmentId`/`code`/`status`/`representativeResidentId` (`400 INVALID_REQUEST`); `PUT /api/residents/{id}` từ chối `householdId` (`400 INVALID_REQUEST`); sửa hồ sơ và xóa SĐT/CCCD về `null` giữ đúng liên kết cũ | PASS |
| Phân quyền `ADMIN` / `STAFF` / `OWNER` & thu hồi phiên | `STAFF` chỉ xem, bị `403` với mọi API ghi và `apartment-candidates`; `OWNER` chỉ xem được hộ và cư dân thuộc căn hộ của mình (`404` với hộ/cư dân khác, `403` mọi API ghi); khóa tài khoản thu hồi phiên `401` ngay lập tức; anonymous `401`; `DELETE` trả `405` | PASS |

> [!NOTE]
> Chưa chạy bộ kiểm thử giao diện tự động trên trình duyệt Chrome cho Phase 7; giao diện mới đã qua kiểm tra biên dịch TypeScript (`typecheck`) và đóng gói production (`vite build`).

## Hướng dẫn kiểm tra thủ công

1. Đăng nhập `ADMIN`, mở `/apartments`, chọn hoặc tạo căn hộ `ACTIVE` (có gắn tài khoản `OWNER` nếu muốn kiểm tra gợi ý).
2. Mở `/households`, bấm **Tạo hộ gia đình**, chọn căn hộ vừa tạo, kiểm tra thông tin gợi ý từ tài khoản `OWNER` và lưu tạo hộ.
3. Trong `/households/:id`, bấm **Thêm thành viên** để thêm 2 thành viên (thử 1 trẻ nhỏ để trống SĐT và CCCD), sau đó thử **Đổi người đại diện** và **Sửa thông tin hộ**.
4. Mở `/residents`, kiểm tra tìm kiếm theo tên, lọc theo căn hộ/hộ/trạng thái cư trú và phân trang.
5. Mở lại `/apartments/:id`, kiểm tra trạng thái **Có hộ đang ở**, danh sách thành viên và nút **Dùng người đại diện** ở khung Người chịu phí.
6. Đăng nhập `STAFF` và `OWNER` để kiểm tra phạm vi xem dữ liệu và ẩn các nút chỉnh sửa.
