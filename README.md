# BlueMoon

Website quản lý căn hộ, cư dân và thu phí nội bộ. Công nghệ dự kiến: React + Vite + TypeScript, Spring Boot + Maven, MySQL + Flyway.

## Trạng thái hiện tại

Đã dựng khung thư mục frontend/backend, nơi chứa database/tài liệu, cấu hình editor, Git ignore và biến môi trường mẫu. Ứng dụng Vite/Spring Boot, dependency và migration nghiệp vụ chưa được khởi tạo; hiện chưa có lệnh chạy/build/test ứng dụng.

Tài liệu chính: [Hướng dẫn triển khai và theo dõi dự án](./BlueMoon_Huong_dan_du_an.md). Cập nhật tiến độ, quy tắc và quyết định trong tài liệu này. Hai file phase/thư mục ban đầu được giữ để tham khảo lịch sử.

## Cấu trúc

```text
BlueMoon/
├── frontend/                         # React, giao diện theo feature
│   ├── public/
│   └── src/
│       ├── app/providers/
│       ├── layouts/
│       ├── components/ui/
│       ├── features/
│       ├── lib/
│       ├── assets/
│       └── styles/
├── backend/                          # Spring Boot, nghiệp vụ theo module
│   └── src/
│       ├── main/
│       │   ├── java/com/bluemoon/
│       │   │   ├── config/
│       │   │   ├── security/
│       │   │   ├── common/
│       │   │   └── modules/
│       │   └── resources/db/migration/
│       └── test/
│           ├── java/com/bluemoon/
│           └── resources/
├── database/                         # Tạo DB, seed demo và hướng dẫn
│   └── seeds/
├── docs/
│   ├── api/
│   ├── database/
│   ├── ui/
│   ├── testing/
│   └── report/
├── BlueMoon_Huong_dan_du_an.md
├── .editorconfig
└── .gitignore
```

Các thư mục chưa có mã nguồn được giữ bằng `.gitkeep`. Khi thêm file thật, có thể bỏ `.gitkeep` ở chính thư mục đó. Không cần tạo file component hoặc lớp Java rỗng để giữ cấu trúc.

## Nơi đặt mã nguồn và tài liệu

- [Frontend](./frontend/README.md): route, UI, feature và lớp gọi API.
- [Backend](./backend/README.md): module, transaction, bảo mật và migration.
- [Database](./database/README.md): tạo database và phân biệt schema/seed.
- [Tài liệu API](./docs/api/README.md), [dữ liệu](./docs/database/README.md), [giao diện](./docs/ui/README.md), [kiểm thử](./docs/testing/README.md), [báo cáo](./docs/report/README.md).

## Chuẩn bị môi trường

1. Hoàn thiện ERD lõi và hợp đồng API ở Phase 0.
2. Khởi tạo ứng dụng vào `frontend/` và `backend/`, giữ cấu trúc đã chuẩn bị; ghi phiên bản thực tế của Java, Node.js, MySQL và dependency tại đây.
3. Với frontend, sao chép `.env.example` thành `.env.local` trong `frontend/` khi bắt đầu cấu hình Vite.
4. Với backend, lấy tên biến từ `backend/.env.example` và đặt biến trong terminal/IDE. Spring Boot không tự nạp file `.env` nếu chưa cấu hình công cụ nạp.
5. Tạo database bằng [script ban đầu](./database/create_database.sql), sau đó dùng Flyway để quản lý cấu trúc bảng.
6. Bổ sung và chạy thử các lệnh cài dependency, chạy ứng dụng, build và test sau khi các tệp cấu hình tương ứng đã được tạo.

Không đưa mật khẩu thật hoặc file môi trường riêng vào Git. Nội dung `VITE_*` là dữ liệu công khai trên trình duyệt, chỉ dùng cho địa chỉ API và cấu hình công khai.

## Quy tắc cần giữ

- Hóa đơn chỉ có `UNPAID`/`PAID`, thu đủ một lần; không có thanh toán một phần hoặc module công nợ.
- Backend quyết định tiền, kiểm tra quyền, ghi phiếu thu và đổi trạng thái trong cùng transaction.
- Giữ thông tin người chịu phí độc lập với người đang cư trú; chứng từ lưu thông tin tại thời điểm phát hành/thu.
- Schema chỉ nằm trong `backend/src/main/resources/db/migration/`; không duy trì một bản tạo bảng riêng trong `database/`.
- Xem chi tiết và checklist Phase 0–16 trong [tài liệu chính](./BlueMoon_Huong_dan_du_an.md).
