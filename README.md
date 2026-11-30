# BlueMoon

Website quản lý căn hộ, cư dân và thu phí nội bộ. Công nghệ: React + Vite + TypeScript, Spring Boot + Maven, MySQL + Flyway.

## Trạng thái hiện tại

Đã có nền tảng Phase 1, xác thực Phase 2 và layout/router/UI dùng chung Phase 3. Mở `/login` để đăng nhập ADMIN/STAFF bằng session cookie + CSRF; `/dashboard` là trang chào và thông tin tài khoản. Có sidebar/header, giữ phiên khi reload, đăng xuất, bảo vệ route và trang 404/403. Nghiệp vụ quản lý thuộc các phase sau. Xem [kết quả Phase 2](./docs/testing/phase-2.md) và [Phase 3](./docs/testing/phase-3.md).

Phase 4 hoàn thành: `/profile` xem/sửa họ tên và thông tin liên hệ với Lưu/Hủy, validation và cập nhật tên header. Username/vai trò chỉ đọc. Đổi mật khẩu kiểm tra mật khẩu hiện tại, tăng `auth_version`, hủy phiên hiện tại và từ chối các phiên cũ ở backend; người dùng phải đăng nhập lại. Xem [kết quả Phase 4](./docs/testing/phase-4.md).

Phase 5 đã triển khai và kiểm thử: ADMIN mở `/users` để tìm/lọc/phân trang, cấp tài khoản, sửa thông tin, đổi quyền và khóa/mở. Mọi thay đổi quyền/trạng thái thu hồi phiên cũ; bảo vệ ADMIN hoạt động cuối cùng trong transaction và khi thao tác đồng thời. STAFF không truy cập menu/route/API quản lý tài khoản. Xem [kết quả Phase 5](./docs/testing/phase-5.md).

Phase 6 đã triển khai và kiểm thử: `/apartments` và `/apartments/:id` cho hai vai trò xem/tra cứu; ADMIN thêm/sửa và ngừng sử dụng. Tìm mã/lọc tầng/trạng thái/phân trang tại backend, diện tích thập phân và người chịu phí độc lập. Hộ/cư dân nối ở Phase 7. Xem [kết quả Phase 6](./docs/testing/phase-6.md).

Kế hoạch và checklist tiến độ: [Các phase lập trình theo từng trang](./BlueMoon_Phase_lap_trinh_theo_tung_trang.md), theo yêu cầu người dùng. Quy tắc nghiệp vụ, kiến trúc và quyết định kỹ thuật: [Hướng dẫn dự án](./BlueMoon_Huong_dan_du_an.md). File cấu trúc thư mục ban đầu giữ để tham khảo lịch sử.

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
│       │   └── resources/
│       └── test/
│           ├── java/com/bluemoon/
│           └── resources/
├── database/                         # Tạo DB, seed demo và hướng dẫn
│   └── seeds/
├── scripts/                          # Chuẩn bị/chạy/build/test local trên Windows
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

## Phiên bản đã chọn

| Thành phần | Phiên bản |
| --- | --- |
| Java | Target 17; đã kiểm tra bằng Temurin 17.0.17 |
| Spring Boot | 3.5.16 |
| Maven / Wrapper | 3.9.12 / 3.3.4 |
| MySQL portable | 8.4.13 |
| Flyway | 11.7.2, theo dependency management của Spring Boot |
| Node portable / npm | 22.23.5 / 10.9.9 |
| React / React DOM | 19.3.1 |
| React Router | 7.18.5 |
| Vite / React plugin | 8.3.8 / 6.3.0 |
| TypeScript | 5.9.3 |

Các script local dùng Node trong `.tools/`, giữ nguyên bản Node của hệ thống. Maven được Wrapper tự tải; dependency ở `.cache/`. Java cần được cài sẵn và `JAVA_HOME` trỏ tới JDK hợp lệ. Cấu hình local giới hạn heap JVM ở 256 MB, giảm bộ nhớ MySQL và chỉ bind các dịch vụ vào loopback.

## Chạy lần đầu trên Windows

Mở PowerShell tại thư mục gốc dự án. Chuẩn bị JDK 17 trở lên tương thích với Spring Boot đã chọn, đặt `JAVA_HOME`, có kết nối mạng và để trống cổng 3307/8080/5173.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/setup-local.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task install
```

`setup-local.ps1` tải Node/MySQL portable từ nguồn chính thức nếu chưa có, khởi tạo MySQL riêng, tạo database `bluemoon` và `bluemoon_test`, rồi ghi cấu hình/mật khẩu ngẫu nhiên vào `backend/.env.local`. Script giữ nguyên file đã có và không xóa dữ liệu khi chạy lại. Không cần cài MySQL thành Windows service hoặc thay đổi PATH hệ thống.

Mở hai terminal riêng tại gốc repo:

```powershell
# Terminal 1: API; lần đầu Maven sẽ tải dependency, Flyway tạo bảng và initializer tạo tài khoản.
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task dev
```

```powershell
# Terminal 2: giao diện
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task dev
```

Mở [giao diện local](http://127.0.0.1:5173/). Trang kiểm tra phải hiện `MySQL`, 2 tài khoản và hai vai trò ADMIN/STAFF. Truy cập trực tiếp [health API](http://127.0.0.1:8080/api/health) để kiểm tra backend/database.

## Chạy lại và dừng

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-mysql.ps1
# Chạy backend/frontend ở hai terminal như trên.
```

Dừng backend/frontend bằng `Ctrl+C` tại terminal tương ứng. Sau khi dừng ứng dụng, dừng riêng MySQL của dự án bằng:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/stop-mysql.ps1
```

MySQL không tự chạy sau khi khởi động lại Windows. Dữ liệu nằm trong `.local/mysql/data/`; không xóa thư mục này khi dọn cache hoặc tải lại source. `.tools/`, `.cache/` và `.local/` không được đưa vào Git.

## Cấu hình và tài khoản mẫu

- [Backend mẫu](./backend/.env.example) và [frontend mẫu](./frontend/.env.example) mô tả các biến cần dùng. File cấu hình riêng là `.env.local` tại từng ứng dụng.
- Các script backend đọc `backend/.env.local` và xuất biến vào process; Spring Boot không tự đọc `.env`. Khi chạy từ IDE, cấu hình IDE nạp các biến tương đương.
- ADMIN mặc định tên `admin`, STAFF mặc định tên `staff`. Xem mật khẩu đã tạo trong `backend/.env.local`, không gửi hoặc commit file này. Trong database chỉ lưu BCrypt hash.
- Seed chỉ chạy khi profile `dev` và `DEV_SEED_ENABLED=true`. Chạy lại không đổi mật khẩu/nhân đôi tài khoản đã tồn tại; sửa biến bootstrap không phải thao tác reset mật khẩu.
- Frontend gọi `/api`; Vite proxy tới `API_PROXY_TARGET` mặc định `http://127.0.0.1:8080`. Chỉ `VITE_*` được dùng trong mã trình duyệt; không đặt bí mật trong các biến đó.
- Hai cấu hình `useSSL=false`, `allowPublicKeyRetrieval=true` và cookie không Secure chỉ phục vụ MySQL/HTTP loopback local. Môi trường demo thực cần cấu hình TLS, cookie và seed tương ứng.

Nếu dùng MySQL có sẵn thay vì bản portable, tạo hai database và tài khoản có quyền cần thiết, tự điền `DB_*`, `TEST_DB_*` vào file môi trường. Không chạy setup portable với file kết nối tới database khác.

## Build và kiểm thử

Khởi động MySQL trước. Mọi lệnh dưới đây chạy tại thư mục gốc:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task typecheck
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task build
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task test
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task build
```

Backend `build` chạy Maven `verify`, bao gồm kiểm thử và đóng gói. Output: `frontend/dist/` và `backend/target/bluemoon-api-0.1.0-SNAPSHOT.jar`. Vite `preview` chỉ phục vụ bản frontend build, không có dev proxy; dùng `dev` để kiểm tra luồng API local, hoặc cấu hình reverse proxy cùng origin khi triển khai bản build.

Các test backend bắt buộc `TEST_DB_URL` trỏ tới schema có đuôi `_test`; bộ kiểm tra chặn URL khác trước khi Flyway khởi tạo. Không dùng database dev làm database test. Kết quả kiểm chứng: [Phase 1](./docs/testing/phase-1.md).

Flyway 11.7.2 có cảnh báo mức phiên bản với MySQL 8.4; migration và validate đã được kiểm tra thực tế trên 8.4.13. Chi tiết và giới hạn ghi trong [báo cáo Phase 1](./docs/testing/phase-1.md).

## Quy tắc cần giữ

- Hóa đơn chỉ có `UNPAID`/`PAID`, thu đủ một lần; không có thanh toán một phần hoặc module công nợ.
- Backend quyết định tiền, kiểm tra quyền, ghi phiếu thu và đổi trạng thái trong cùng transaction.
- Giữ thông tin người chịu phí độc lập với người đang cư trú; chứng từ lưu thông tin tại thời điểm phát hành/thu.
- Schema duy nhất nằm trong `database/database.sql`; ERD nằm trong `database/ERD.md`.
- Theo dõi các phase và checklist trong [kế hoạch theo từng trang](./BlueMoon_Phase_lap_trinh_theo_tung_trang.md); quy tắc chi tiết trong [hướng dẫn dự án](./BlueMoon_Huong_dan_du_an.md).

### Chạy backend và frontend trên Windows
Nhấp đúp Chay-BlueMoon.bat tại thư mục gốc. Script tự khởi động MySQL local, chờ backend sẵn sàng, chạy frontend và mở trình duyệt. Nếu cổng mặc định bận thì tự chọn cổng trống. Cần đã setup local và cài dependencies. Log: .local/start-backend.log, .local/start-frontend.log và các file *-error.log. Chạy scripts/start-all.ps1 -NoBrowser nếu không muốn mở trình duyệt.
# Database hiện tại

Toàn bộ DDL nằm trong [database/database.sql](database/database.sql).
Sơ đồ quan hệ: [database/ERD.md](database/ERD.md).
Backend dùng Spring SQL initialization để nạp file SQL duy nhất này; không dùng Flyway.
Các mô tả Flyway trong ghi chú tiến độ cũ là lịch sử triển khai.
Database local được tạo bởi setup-local.ps1; nếu chạy SQL thủ công, chọn database trước khi import.
