# Backend BlueMoon

Spring Boot 3.5.16, target Java 17, Maven Wrapper 3.3.4/Maven 3.9.12. Đã có cấu hình Web, Security, Validation, JPA, Flyway và MySQL driver; migration bảng `users`, initializer dev và API kiểm tra nền tảng.

## Cách đặt mã nguồn

| Thư mục | Nội dung |
| --- | --- |
| `src/main/java/com/bluemoon/` | Package gốc; đặt `BlueMoonApplication.java` tại đây khi khởi tạo |
| `config/` | Cấu hình chung và initializer dành riêng cho môi trường dev |
| `security/` | Xác thực, phiên, CSRF và phân quyền |
| `common/exception/` | Ngoại lệ và xử lý lỗi chung |
| `common/dto/` | DTO chung, ví dụ kết quả phân trang |
| `modules/` | Module nghiệp vụ |
| `src/main/resources/db/migration/` | Nơi duy nhất quản lý schema bằng Flyway |
| `src/test/java/com/bluemoon/` | Kiểm thử theo package/module |
| `src/test/resources/` | Cấu hình và dữ liệu dành riêng cho test |

Các module đã có chỗ đặt: `auth`, `user`, `apartment`, `household`, `resident`, `residence`, `fee`, `invoice`, `payment`, `contribution`, `report`.

Khi bắt đầu module, tạo các package `controller`, `service`, `repository`, `entity`, `dto` thực sự cần dùng. Module `auth` đã có khung controller/service/dto; `user` và `apartment` có khung năm tầng để tham khảo. `auth` dùng tài khoản của `user`, không tạo entity tài khoản riêng.

## Ranh giới xử lý

- Controller nhận DTO và gọi service; service kiểm tra nghiệp vụ và điều phối transaction; repository truy cập database.
- `invoice` phát hành và chốt dữ liệu hóa đơn. `payment` sở hữu phiếu thu, điều phối thu đủ tiền và đổi trạng thái hóa đơn.
- `contribution` kiểm tra đợt đóng góp và sử dụng nghiệp vụ tạo phiếu thu chung của `payment`.
- `report` chỉ đọc/tổng hợp. Không tạo vòng gọi giữa các service hoặc chuyển nghiệp vụ riêng vào `common/`.
- Không trả entity JPA trực tiếp ra API.

## Cấu hình môi trường

Tên biến nằm trong `.env.example`. Setup local ở README gốc tạo `backend/.env.local` với mật khẩu ngẫu nhiên; script backend nạp file này vào môi trường của process. Không commit hoặc in các mật khẩu ra log.

`application.yml` tham chiếu biến môi trường; Spring Boot không tự đọc `.env` khi chạy ngoài các script. Initializer chỉ chạy khi profile `dev` và seed bật, tạo ADMIN/STAFF còn thiếu qua `PasswordEncoder`; không ghi đè tài khoản có sẵn.

Đã bật CSRF, session login/logout và JPA `ddl-auto=validate`. Mỗi request kiểm tra active/auth_version của tài khoản. `/api/users/me` dành cho hai vai trò; `/api/users` và các API quản lý tài khoản yêu cầu ADMIN. Migration V3 tạo bản ghi khóa cố định để tuần tự hóa thao tác quản lý và bảo vệ ADMIN hoạt động cuối cùng. Ngoài health, CSRF, login và API mẫu trong profile dev, các API yêu cầu xác thực và trả lỗi JSON thay vì form login mặc định. Chi tiết: [API Phase 5](../docs/api/phase-5.md).

Tại gốc repo: `scripts/backend.ps1 -Task dev|test|build`; xem câu lệnh PowerShell đầy đủ trong [README gốc](../README.md). `test` dùng MySQL riêng qua `TEST_DB_*`, bị chặn trước khi khởi tạo nếu tên schema không kết thúc bằng `_test`.

`GET /api/dev/overview` và initializer được tách khỏi profile thông thường. Gỡ endpoint mẫu khi có chức năng thay thế; không mở profile dev ở môi trường dữ liệu thật.

Tham chiếu: [hướng dẫn dự án](../BlueMoon_Huong_dan_du_an.md).
