# Database BlueMoon

## Phân chia trách nhiệm

- `database.sql`: file SQL duy nhất chứa toàn bộ cấu trúc bảng, khóa và dữ liệu khởi tạo kỹ thuật.
- `ERD.md`: sơ đồ quan hệ database hiện tại.
- `seeds/`: dữ liệu phát triển/demo theo module, chỉ thêm khi bảng liên quan đã tồn tại.

Backend tự nạp database.sql qua Spring SQL initialization. Khi import thủ công, chọn database trước khi chạy.

## MySQL portable trên Windows

Chạy `scripts/setup-local.ps1` từ gốc repo theo [README](../README.md). Script tạo server riêng tại `127.0.0.1:3307`, database `bluemoon`/`bluemoon_test`, tài khoản ứng dụng và cấu hình bí mật bị Git bỏ qua. Dữ liệu nằm trong `.local/mysql/data/`; binary trong `.tools/`. Không cài Windows service hoặc thay đổi MySQL khác trên máy.

`scripts/start-mysql.ps1` và `scripts/stop-mysql.ps1` kiểm tra process của dự án khi chạy/dừng. Khởi động backend sẽ nạp database.sql, sau đó validate entity với schema.

## Thứ tự chuẩn bị

1. Chuẩn bị MySQL và database qua scripts/setup-local.ps1.
2. Tạo hoặc cấu hình tài khoản ứng dụng có quyền phù hợp với database; tên/mật khẩu được đặt qua biến môi trường backend.
3. Chạy backend để nạp cấu trúc từ database.sql.
4. Chạy initializer dev để tạo ADMIN/STAFF, rồi nạp seed của các module đã triển khai theo hướng dẫn thực tế.

Chỉ cập nhật cấu trúc trong database.sql. CREATE TABLE IF NOT EXISTS không tự sửa bảng đã tồn tại; thay đổi cấu trúc database cũ cần được xử lý rõ ràng và sao lưu trước.

Sao lưu và kiểm thử dùng database/cấu hình riêng. Thư mục `database/backups/` bị Git bỏ qua; không đưa dữ liệu cá nhân hoặc mật khẩu thật vào repo.

Tham chiếu: [mô hình và quy tắc trong hướng dẫn dự án](../BlueMoon_Huong_dan_du_an.md).
