# Backend BlueMoon

Khung chuẩn Maven cho Java Spring Boot. Chưa tạo `pom.xml`, Maven Wrapper, lớp khởi động, dependency hoặc cấu hình ứng dụng.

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

Tên biến dự kiến nằm trong `.env.example`; mật khẩu để trống để người chạy tự điền bằng cấu hình terminal/IDE hoặc công cụ nạp môi trường được chọn sau này.

Spring Boot không tự đọc `.env`. File mẫu hiện chỉ mô tả tên biến; khi tạo `application.yml` phải tham chiếu chúng rõ ràng. Các biến `BOOTSTRAP_*` là đầu vào cho initializer dev được triển khai tại Phase 1, chưa có hiệu lực ở thời điểm dựng thư mục.

Định hướng: session cookie + CSRF, Flyway, JPA `ddl-auto=validate`, database test riêng. Các lệnh Maven sẽ được cập nhật sau khi có `pom.xml` và Maven Wrapper.

Tham chiếu: [hướng dẫn dự án](../BlueMoon_Huong_dan_du_an.md).
