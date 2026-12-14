# Cơ sở dữ liệu BlueMoon

BlueMoon sử dụng MySQL 8.4 và Flyway để quản lý phiên bản schema. Hibernate chạy với `ddl-auto=validate` để kiểm tra cấu trúc khi khởi động.

## Nguồn schema

- [database.sql](database.sql): schema chuẩn được Maven đóng gói thành baseline `B43__database.sql` cho database mới.
- [Migration](../backend/src/main/resources/db/migration): các phiên bản nâng cấp và snapshot baseline.
- Phiên bản migration mới nhất hiện tại: **V45**. Database mới áp dụng baseline phù hợp rồi các migration tiếp theo; database đã có lịch sử được nâng theo các migration còn thiếu.

Giữ nguyên các migration và snapshot đã phát hành để Flyway kiểm tra checksum và hỗ trợ database cũ. Không xóa file migration chỉ vì có baseline mới hơn.

## Khởi tạo local

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/setup-local.ps1
.\Chay-BlueMoon.bat -AllowMigrations
```

Chạy lệnh từ thư mục gốc dự án. Setup tạo hai schema riêng trên MySQL local `127.0.0.1:3307`:

| Schema mặc định | Mục đích |
|---|---|
| `bluemoon` | Dữ liệu ứng dụng |
| `bluemoon_test` | Kiểm thử backend |

Thông tin kết nối nằm trong `backend/.env.local`, không đưa lên Git. Tài khoản ứng dụng được khởi tạo bởi backend trong profile `dev`; dữ liệu ba vai trò test được tạo bằng `scripts/create-test-accounts.ps1` theo [hướng dẫn](../docs/TAI_KHOAN_TEST.md).

## Nâng cấp và sao lưu

```powershell
.\Chay-BlueMoon.bat -CheckOnly
.\Chay-BlueMoon.bat -AllowMigrations
```

`-CheckOnly` kiểm tra kết nối và phiên bản, không áp dụng migration. `-AllowMigrations` cho phép launcher sao lưu trước khi nâng schema; bản sao lưu nằm trong `.local/mysql/backups/`.

Không import lại `database.sql` vào database đang sử dụng và không tự sửa checksum trong `flyway_schema_history`. Khi nâng cấp thất bại, kiểm tra log và bản sao lưu trước khi xử lý; không reset database để bỏ qua lỗi.

## Kiểm thử

Các biến `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD` phải trỏ đến schema kiểm thử riêng có tên kết thúc `_test`. Không dùng database ứng dụng để chạy kiểm thử. Xem [Hướng dẫn kiểm thử](../docs/TESTING.md).
