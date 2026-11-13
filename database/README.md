# Database BlueMoon

## Phân chia trách nhiệm

- `create_database.sql`: tạo database trống `bluemoon` khi môi trường cần chạy thủ công.
- `../backend/src/main/resources/db/migration/`: schema chính thức, được quản lý bằng Flyway.
- `seeds/`: dữ liệu phát triển/demo theo module, chỉ thêm khi bảng liên quan đã tồn tại.

Đã có `V1__create_users.sql` cho bảng tài khoản. Script `create_database.sql` chỉ tạo database trống, không tạo tài khoản MySQL, không cấp quyền và không tạo bảng.

## MySQL portable trên Windows

Chạy `scripts/setup-local.ps1` từ gốc repo theo [README](../README.md). Script tạo server riêng tại `127.0.0.1:3307`, database `bluemoon`/`bluemoon_test`, tài khoản ứng dụng và cấu hình bí mật bị Git bỏ qua. Dữ liệu nằm trong `.local/mysql/data/`; binary trong `.tools/`. Không cài Windows service hoặc thay đổi MySQL khác trên máy.

`scripts/start-mysql.ps1` và `scripts/stop-mysql.ps1` kiểm tra process của dự án khi chạy/dừng. Khởi động backend sẽ chạy Flyway, sau đó validate entity với schema. Chạy lại setup/migration/initializer không nhân đôi tài khoản.

## Thứ tự chuẩn bị

1. Chuẩn bị MySQL và chạy `create_database.sql` bằng công cụ quản lý MySQL đang sử dụng.
2. Tạo hoặc cấu hình tài khoản ứng dụng có quyền phù hợp với database; tên/mật khẩu được đặt qua biến môi trường backend.
3. Chạy backend để thực hiện migration qua cấu hình Flyway của ứng dụng.
4. Chạy initializer dev để tạo ADMIN/STAFF, rồi nạp seed của các module đã triển khai theo hướng dẫn thực tế.

Không tạo thêm `schema.sql` tại đây để duy trì một bản cấu trúc độc lập. Không sửa migration đã chia sẻ/chạy ở môi trường chung; tạo migration mới.

Sao lưu và kiểm thử dùng database/cấu hình riêng. Thư mục `database/backups/` bị Git bỏ qua; không đưa dữ liệu cá nhân hoặc mật khẩu thật vào repo.

Tham chiếu: [mô hình và quy tắc trong hướng dẫn dự án](../BlueMoon_Huong_dan_du_an.md).
