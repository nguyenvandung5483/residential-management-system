# Database BlueMoon

## Một schema hiện tại

[**database.sql**](database.sql) là file duy nhất mô tả đầy đủ cấu trúc **hiện tại sau V17**, với role `ADMIN`/`STAFF`/`RESIDENT`, căn hộ độc lập, vòng đời cư trú theo đợt (`move_in_date`, `move_out_date`), nhân khẩu chuẩn hóa (`birth_date`, `birth_date`, `identity_number`, `active`), yêu cầu cư trú 8 loại (`ADD_RESIDENT`, `UPDATE_RESIDENT`, `REMOVE_RESIDENT`, `CHANGE_REPRESENTATIVE`, `PERMANENT_RESIDENCE`, `TEMPORARY_RESIDENCE`, `TEMPORARY_ABSENCE`, `MOVE_OUT_HOUSEHOLD`), đăng ký cư trú `residence_registrations` và lịch sử sự kiện `residence_events`. Không chứa bảng dự kiến, tài khoản mẫu hay dữ liệu cá nhân. Thiết kế mục tiêu v1.0 nằm trong [spec](../BlueMoon_v1.0_Codex_Spec.md).

File nguồn luôn tên `database.sql`. Maven sinh `B17__database.sql` trong `target/JAR` bằng nguyên bytes file này. Database mới dùng `B17`; database đã có lịch sử dùng `V1–V17` để nâng cấp. Không import `database.sql` lên database đang có dữ liệu.

`V1–V17`, `B10`, `B12`, `B13` và `B14` trong `backend/src/main/resources/db/migration/` là lịch sử kỹ thuật, không phải schema hiện tại để team chọn/sửa. Các baseline cũ giữ nguyên bytes/checksum để database đã cài tiếp tục validate được. Chỉ sửa `database/database.sql` khi thiết kế schema hiện tại, đồng thời thêm migration nâng cấp; không sửa lịch sử đã áp dụng.

Các mốc nâng cấp chính:
- **V11:** dừng với lỗi rõ ràng nếu còn user role `OWNER`, không tự chuyển tài khoản hoặc xóa dữ liệu.
- **V12 (`V12__independent_apartments.sql`):** chuẩn hóa `apartments` về đúng 6 cột (`id`, `code`, `floor` 1–30, `area` `DECIMAL(10,2) > 0`, `created_at`, `updated_at`), bỏ `status`, `payer_*`, `owner_user_id` và `apartment_code_sequence`.
- **V13–V14:** mở rộng `residence_requests.request_type` cho `ADD_RESIDENT` (`resident_id` nullable trước khi duyệt) và tạo bảng `residence_events`.
- **V15 (`V15__household_residency_lifecycle.sql`):** chuẩn hóa mô hình mỗi hộ gia đình là một đợt cư trú tại căn hộ (`move_in_date NOT NULL`, thêm `move_out_date`, `CHECK (move_out_date IS NULL OR move_out_date >= move_in_date)`, cột sinh `current_apartment_id` stored unique để tại một thời điểm mỗi căn hộ chỉ có tối đa một hộ đang cư trú và `user_id NOT NULL UNIQUE`); chuẩn hóa `residents` (`birth_date NOT NULL`, `gender NOT NULL`, `identity_number`, `active BOOLEAN NOT NULL DEFAULT TRUE`, hai cột sinh `active_head_household_id` unique và `active_identity_number` unique); bỏ `households.code`, `households.status`, `households.representative_resident_id`, cột `residents.status` cũ và bảng `household_code_sequence`. Migration chặn rõ ràng nếu còn hộ có `move_in_date IS NULL` (không tự suy diễn từ `created_at`) hoặc dữ liệu vi phạm khóa duy nhất.
- **V16 (`V16__intake_identity_constraints.sql`):** chuẩn hóa `residents.identity_number` thành `VARCHAR(12) NOT NULL`, `UNIQUE uk_residents_identity_number` toàn hệ thống và `CHECK (REGEXP_LIKE(identity_number, '^[0-9]{12}$', 'c'))`; bỏ `active_identity_number`.
- **V17 (`V17__residence_registrations_and_requests.sql`):** mở rộng `residence_requests.request_type` thành 8 loại (`UPDATE_RESIDENT`, `ADD_RESIDENT`, `REMOVE_RESIDENT`, `CHANGE_REPRESENTATIVE`, `PERMANENT_RESIDENCE`, `TEMPORARY_RESIDENCE`, `TEMPORARY_ABSENCE`, `MOVE_OUT_HOUSEHOLD`); tạo bảng `residence_registrations` cho thường trú / tạm trú / tạm vắng kèm `start_date`, `end_date` (`end_date >= start_date`, bắt buộc có `end_date` khi không phải `PERMANENT_RESIDENCE`), `address_or_destination`, `reason`, `registered_by`, `ended_by`, `status` (`ACTIVE`/`ENDED`/`CANCELLED`).

Cơ chế baseline: [tài liệu Flyway](https://documentation.red-gate.com/fd/baseline-migrations-273973336.html).

## Khởi tạo và vận hành

Dùng `scripts/setup-local.ps1` theo [README](../README.md). Script tạo database `bluemoon`, database test riêng theo `TEST_DB_URL` (mặc định `bluemoon_test`), tài khoản ứng dụng và server MySQL portable tại `127.0.0.1:3307`. Backend tự chạy Flyway, sau đó Hibernate validate. Không bật đồng thời Spring SQL initialization hoặc tự import schema trước Flyway.

Nếu dùng MySQL khác, tạo database rỗng `utf8mb4` với collation `utf8mb4_unicode_ci`, cấp quyền và cấu hình `DB_*`/`TEST_DB_*` theo mẫu môi trường. Không cần một file `create_database.sql` riêng: setup script đã quản lý việc tạo database local.

Dữ liệu thật ở `.local/mysql/data/`; backup ở `database/backups/` và bị Git bỏ qua. Sao lưu trước khi nâng cấp; không sửa lịch sử hoặc reset database để xử lý lỗi checksum. Không nạp seed viết theo schema cũ vào database hiện tại. Tài khoản dev do `DevDataInitializer` tạo từ biến môi trường; dữ liệu hộ/cư dân tạo qua API/UI để giữ transaction và liên kết tài khoản đúng.

Database kiểm thử có schema riêng kết thúc `_test`, khác tên schema ứng dụng cả khi đổi hoa/thường hoặc host. Cùng một MySQL server local có thể chứa cả hai schema. Bộ chặn đối chiếu `DB_URL`/`TEST_DB_URL` trước khi Spring khởi tạo; không cho Flyway dùng kết nối khác datasource test. Test migration còn phải dùng schema rỗng khác cả hai. Chi tiết và lệnh kiểm tra bộ chặn trong [docs/TESTING.md](../docs/TESTING.md).

## Quy tắc liên hệ, vòng đời cư trú và dữ liệu cũ

- Email chỉ ở `users.email`. `users.phone` chỉ dành cho `ADMIN`/`STAFF`; `RESIDENT` phải `NULL`.
- Điện thoại cư dân chỉ ở `residents.phone`. Hồ sơ `RESIDENT` đọc từ `HEAD` đang `active = TRUE` của hộ có `move_out_date IS NULL` qua `households.user_id`.
- V9 giữ email/điện thoại cũ cần đối chiếu trong `legacy_contact_archive` trước khi bỏ `residents.email` và xóa điện thoại trùng trong `users`. Bảng này không có API cho cư dân.
- Sau V15, `households.user_id` là `NOT NULL UNIQUE`: mỗi đợt cư trú mới cấp một tài khoản `RESIDENT` riêng; khi đổi chủ hộ hoặc hộ chuyển đi, tài khoản cũ bị khóa và thu hồi phiên. Một hộ mới (hoặc hộ chuyển đến ở đợt mới) tạo bản ghi `households` mới mà không ghi đè dữ liệu lịch sử hộ trước.
- V10/V13 lưu yêu cầu `UPDATE_RESIDENT` và `ADD_RESIDENT`, snapshot trước thay đổi và kết quả xét duyệt. Duyệt và sửa dữ liệu chính thức trong cùng transaction; điện thoại/email không nằm trong payload xét duyệt.
- Thành viên rời hộ/qua đời đặt `active = FALSE` thay vì xóa bản ghi; nhờ `active_identity_number` chỉ xét `active = TRUE`, CCCD của người đã rời hộ có thể tiếp nhận lại ở hộ/đợt cư trú mới.

## ERD của schema hiện tại

```mermaid
erDiagram
  USERS ||--o| HOUSEHOLDS : login
  APARTMENTS ||--o{ HOUSEHOLDS : residency_stints
  HOUSEHOLDS ||--o{ RESIDENTS : members
  HOUSEHOLDS ||--o{ RESIDENCE_REQUESTS : requests
  RESIDENTS o|--o{ RESIDENCE_REQUESTS : target
  USERS ||--o{ RESIDENCE_REQUESTS : requester
  USERS o|--o{ RESIDENCE_REQUESTS : reviewer
  RESIDENTS o|--o{ RESIDENCE_EVENTS : subject
  HOUSEHOLDS o|--o{ RESIDENCE_EVENTS : household
  APARTMENTS o|--o{ RESIDENCE_EVENTS : context
  USERS ||--o{ RESIDENCE_EVENTS : actor
  RESIDENTS ||--o{ RESIDENCE_REGISTRATIONS : resident
  HOUSEHOLDS ||--o{ RESIDENCE_REGISTRATIONS : household
  USERS ||--o{ RESIDENCE_REGISTRATIONS : registered_by
  USERS o|--o{ RESIDENCE_REGISTRATIONS : ended_by
```

Tổng cộng có **9 bảng**: 7 bảng nghiệp vụ (`users`, `apartments`, `households`, `residents`, `residence_requests`, `residence_events`, `residence_registrations`) và 2 bảng kỹ thuật (`account_management_lock`, `legacy_contact_archive`; đã bỏ `household_code_sequence` ở V15 và `apartment_code_sequence` ở V12). Flyway tự quản lý bảng lịch sử của nó. Các bảng kỹ thuật không phải dữ liệu nghiệp vụ hiển thị cho cư dân. ERD mục tiêu v1.0 nằm trong spec, không được dùng để khẳng định các module tài chính đã triển khai.

## Database test có lịch sử của nhánh cũ

Không sửa checksum hoặc reset schema cũ để làm test qua. Có thể cấu hình `TEST_DB_URL` sang một tên mới kết thúc `_test` trên server local, rồi chạy `setup-local.ps1 -SkipDownloads` để tạo/cấp quyền schema đó. Setup portable dùng chung tài khoản local cho hai schema, nên `DB_USERNAME`/`TEST_DB_USERNAME` và password tương ứng phải khớp; dùng tài khoản test riêng thì tự chuẩn bị quyền thay vì dùng setup portable.

Trong đợt Phase 1 trên máy hiện tại, cấu hình test đã chuyển sang `bluemoon_v1_test` và giữ nguyên `bluemoon_test` mang lịch sử cũ. File `.env.local` không commit; thành viên mới với cấu hình mặc định vẫn dùng `bluemoon_test` được tạo rỗng trên máy của họ.


## Cập nhật tiếp nhận hộ gia đình (02/12/2026)

Ban quản trị tiếp nhận chủ hộ và toàn bộ thành viên trong một transaction qua `POST /api/household-intake`. Payload giữ `representative`, `account`, `apartmentId`, `moveInDate`, bổ sung `members` (mặc định rỗng). Mỗi thành viên có fullName, birthDate, gender, relationship, identityNumber và phone tùy chọn; không có email hoặc tài khoản riêng. Chủ hộ được gán HEAD, tài khoản RESIDENT. Mỗi nhân khẩu có MOVE_IN trong residence_events, không tạo residence_requests hay đăng ký thường trú tự động. Khóa căn hộ và unique current_apartment_id bảo vệ tiếp nhận đồng thời.

Giao diện có bốn bước: cư trú, chủ hộ/tài khoản, thành viên, xác nhận. Giữ dữ liệu khi quay lại; chủ hộ không thể bị xóa. Tổng nhân khẩu gồm chủ hộ. Yêu cầu nhân khẩu dùng cho thay đổi sau tiếp nhận; cập nhật số điện thoại tiếp tục dùng API liên hệ hiện có và kiểm tra phạm vi hộ.

V16 kiểm tra dữ liệu cũ trước ALTER; identity_number VARCHAR(12) NOT NULL, UNIQUE toàn hệ thống và CHECK đúng 12 chữ số; phone vẫn NULL. Không tạo định danh giả, không xóa hoặc ghi đè dữ liệu cũ. Chạy truy vấn rà soát NULL, sai định dạng và GROUP BY identity_number HAVING COUNT(*) > 1 trước triển khai; sửa bằng giấy tờ xác thực và sao lưu trước migration.

Giới hạn: mô hình residents gắn một household chưa hỗ trợ đầy đủ tái tiếp nhận/chuyển hộ qua nhiều đợt. Khi định danh đã có trong lịch sử, từ chối tạo bản ghi trùng. Cần thiết kế luồng tái sử dụng nhân khẩu và liên kết các đợt cư trú, giữ events của hộ cũ, trước khi mở chức năng tái tiếp nhận.
