# Database BlueMoon

## Phân chia trách nhiệm

- `create_database.sql`: tạo database trống `bluemoon` khi môi trường cần chạy thủ công.
- `../backend/src/main/resources/db/migration/`: schema chính thức, được quản lý bằng Flyway sau khi khởi tạo backend.
- `seeds/`: dữ liệu phát triển/demo theo module, chỉ thêm khi bảng liên quan đã tồn tại.

Chưa có bảng nghiệp vụ hoặc migration. Script tạo database không tạo tài khoản MySQL, không cấp quyền và không tạo bảng.

## Thứ tự chuẩn bị

1. Chuẩn bị MySQL và chạy `create_database.sql` bằng công cụ quản lý MySQL đang sử dụng.
2. Tạo hoặc cấu hình tài khoản ứng dụng có quyền phù hợp với database; tên/mật khẩu được đặt qua biến môi trường backend.
3. Sau khi có backend, chạy migration qua cấu hình Flyway của ứng dụng.
4. Chạy initializer dev để tạo ADMIN/STAFF, rồi nạp seed của các module đã triển khai theo hướng dẫn thực tế.

Không tạo thêm `schema.sql` tại đây để duy trì một bản cấu trúc độc lập. Không sửa migration đã chia sẻ/chạy ở môi trường chung; tạo migration mới.

Sao lưu và kiểm thử dùng database/cấu hình riêng. Thư mục `database/backups/` bị Git bỏ qua; không đưa dữ liệu cá nhân hoặc mật khẩu thật vào repo.

Tham chiếu: [mô hình và quy tắc trong hướng dẫn dự án](../BlueMoon_Huong_dan_du_an.md).
