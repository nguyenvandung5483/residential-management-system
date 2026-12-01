# Database BlueMoon

## Một schema hiện tại

[**database.sql**](database.sql) là file duy nhất mô tả đầy đủ cấu trúc **hiện tại sau V14**, với role ADMIN/STAFF/RESIDENT, căn hộ độc lập, yêu cầu thêm/sửa nhân khẩu và lịch sử sự kiện đã duyệt. Không chứa bảng dự kiến, tài khoản mẫu hay dữ liệu cá nhân. Thiết kế mục tiêu v1.0 nằm trong [spec](../BlueMoon_v1.0_Codex_Spec.md).

File nguồn luôn tên database.sql. Maven sinh `B14__database.sql` trong target/JAR bằng nguyên bytes file này. Database mới dùng B14; database đã có lịch sử dùng V1–V14 để nâng cấp. Không import database.sql lên database đang có dữ liệu.

V1–V14, B10, B12 và B13 trong `backend/src/main/resources/db/migration/` là lịch sử kỹ thuật, không phải schema hiện tại để team chọn/sửa. Các baseline cũ giữ nguyên bytes/checksum để database đã cài tiếp tục validate được. Chỉ sửa database/database.sql khi thiết kế schema hiện tại, đồng thời thêm migration nâng cấp; không sửa lịch sử đã áp dụng.

V11 dừng với lỗi rõ ràng nếu còn user role OWNER, không tự chuyển tài khoản hoặc xóa dữ liệu. Phải xác định và xử lý từng tài khoản trước khi nâng cấp; nếu lần migration đã thất bại, kiểm tra lỗi/dữ liệu rồi mới repair mục thất bại và chạy lại. V12 (`V12__independent_apartments.sql`) chuẩn hóa `apartments` về đúng 6 cột (`id`, `code`, `floor` 1–30, `area` `DECIMAL(10,2) > 0`, `created_at`, `updated_at`), bỏ các cột `status`, `payer_*`, `owner_user_id` cùng khóa ngoại `fk_apartment_owner` và bỏ bảng kỹ thuật `apartment_code_sequence` (trước khi áp dụng trên database local đã sao lưu tại `database/backups/bluemoon-before-phase6-independent-apartments.sql` và xóa bản ghi test `CH-000002` tầng 32).

Cơ chế baseline: [tài liệu Flyway](https://documentation.red-gate.com/fd/baseline-migrations-273973336.html).

## Khởi tạo và vận hành

Dùng `scripts/setup-local.ps1` theo [README](../README.md). Script tạo database `bluemoon`, database test riêng theo TEST_DB_URL (mặc định bluemoon_test), tài khoản ứng dụng và server MySQL portable tại 127.0.0.1:3307. Backend tự chạy Flyway, sau đó Hibernate validate. Không bật đồng thời Spring SQL initialization hoặc tự import schema trước Flyway.

Nếu dùng MySQL khác, tạo database rỗng utf8mb4 với collation utf8mb4_unicode_ci, cấp quyền và cấu hình DB_*/TEST_DB_* theo mẫu môi trường. Không cần một file create_database.sql riêng: setup script đã quản lý việc tạo database local.

Dữ liệu thật ở `.local/mysql/data/`; backup ở `database/backups/` và bị Git bỏ qua. Sao lưu trước khi nâng cấp; không sửa lịch sử hoặc reset database để xử lý lỗi checksum. Không nạp seed viết theo schema cũ vào database hiện tại. Tài khoản dev do DevDataInitializer tạo từ biến môi trường; dữ liệu hộ/cư dân tạo qua API/UI để giữ transaction và liên kết tài khoản đúng.

Database kiểm thử có schema riêng kết thúc `_test`, khác tên schema ứng dụng cả khi đổi hoa/thường hoặc host. Cùng một MySQL server local có thể chứa cả hai schema. Bộ chặn đối chiếu DB_URL/TEST_DB_URL trước khi Spring khởi tạo; không cho Flyway dùng kết nối khác datasource test. Test migration còn phải dùng schema rỗng khác cả hai. Chi tiết và lệnh kiểm tra bộ chặn trong [docs/TESTING.md](../docs/TESTING.md).

## Quy tắc liên hệ và dữ liệu cũ

- Email chỉ ở users.email. users.phone chỉ dành cho ADMIN/STAFF; RESIDENT phải NULL.
- Điện thoại cư dân chỉ ở residents.phone. Hồ sơ RESIDENT đọc từ HEAD qua households.user_id.
- V9 giữ email/điện thoại cũ cần đối chiếu trong legacy_contact_archive trước khi bỏ residents.email và xóa điện thoại trùng trong users. Bảng này không có API cho cư dân.
- households.user_id còn nullable cho dữ liệu cũ chưa xác định tài khoản. Tiếp nhận mới luôn tạo RESIDENT; không tự chuyển OWNER hoặc đoán liên kết bằng họ tên. Hộ cũ chưa có liên kết cần được kiểm tra trước khi cấp quyền cư dân.
- V10 lưu yêu cầu UPDATE_RESIDENT, snapshot trước thay đổi và kết quả xét duyệt. Duyệt và sửa dữ liệu chính thức trong cùng transaction; điện thoại/email không nằm trong payload xét duyệt.

## ERD của schema hiện tại

```mermaid
erDiagram
  USERS o|--o| HOUSEHOLDS : login
  APARTMENTS o|--o| HOUSEHOLDS : apartment
  HOUSEHOLDS o|--o{ RESIDENTS : members
  RESIDENTS o|--o| HOUSEHOLDS : representative
  HOUSEHOLDS ||--o{ RESIDENCE_REQUESTS : requests
  RESIDENTS o|--o{ RESIDENCE_REQUESTS : target
  USERS ||--o{ RESIDENCE_REQUESTS : requester
  USERS o|--o{ RESIDENCE_REQUESTS : reviewer
  RESIDENTS o|--o{ RESIDENCE_EVENTS : subject
  HOUSEHOLDS o|--o{ RESIDENCE_EVENTS : household
  APARTMENTS o|--o{ RESIDENCE_EVENTS : context
  USERS ||--o{ RESIDENCE_EVENTS : actor
```

Ngoài 6 bảng nghiệp vụ users/apartments/households/residents/residence_requests/residence_events, schema có account_management_lock, household_code_sequence và legacy_contact_archive. Flyway tự quản lý bảng lịch sử của nó. Các bảng kỹ thuật không phải dữ liệu nghiệp vụ hiển thị cho cư dân. ERD mục tiêu v1.0 nằm trong spec, không được dùng để khẳng định các module tài chính đã triển khai.

## Database test có lịch sử của nhánh cũ

Không sửa checksum hoặc reset schema cũ để làm test qua. Có thể cấu hình TEST_DB_URL sang một tên mới kết thúc `_test` trên server local, rồi chạy setup-local.ps1 -SkipDownloads để tạo/cấp quyền schema đó. Setup portable dùng chung tài khoản local cho hai schema, nên DB_USERNAME/TEST_DB_USERNAME và password tương ứng phải khớp; dùng tài khoản test riêng thì tự chuẩn bị quyền thay vì dùng setup portable.

Trong đợt Phase 1 trên máy hiện tại, cấu hình test đã chuyển sang bluemoon_v1_test và giữ nguyên bluemoon_test mang lịch sử cũ. File .env.local không commit; thành viên mới với cấu hình mặc định vẫn dùng bluemoon_test được tạo rỗng trên máy của họ.

V13 mở rộng residence_requests.request_type cho ADD_RESIDENT và cho resident_id NULL khi chưa duyệt; khi duyệt tạo nhân khẩu và gắn ID trong cùng transaction. V14 tạo residence_events đúng thiết kế spec (đối tượng, loại, ngày hiệu lực, lý do, snapshot, người ghi nhận/thời điểm). Không thêm start_date hoặc note trùng vào residents: ngày bắt đầu và ghi chú nằm trong request_data trước duyệt; khi duyệt dùng events.effective_date và residents.note đã có. Không dùng các enum nhân khẩu để chỉnh đăng ký thường trú/tạm trú/tạm vắng qua luồng sửa hồ sơ. Sao lưu trước nâng cấp; bản sao local trước V14 tại database/backups/bluemoon-before-v14-resident-ui.sql (ignored).
