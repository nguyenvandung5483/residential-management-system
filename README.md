# BlueMoon

Ứng dụng quản lý chung cư: React + Vite + TypeScript, Spring Boot + Maven, MySQL 8.4, Flyway.

## Team đọc file nào?

| Nội dung | Nguồn duy nhất |
|---|---|
| Cách cài, chạy và cấu trúc dự án | README này |
| Nghiệp vụ v1.0 và quyết định đã chốt | [BlueMoon_v1.0_Codex_Spec.md](BlueMoon_v1.0_Codex_Spec.md) |
| Tiến độ hiện tại, toàn bộ phase và phân công | [TIEN_DO.md](TIEN_DO.md) |
| Schema hiện tại để tạo database mới | [database/database.sql](database/database.sql) |
| Cách quản lý database, nâng cấp và ERD hiện tại | [database/README.md](database/README.md) |
| Hợp đồng API đang triển khai | [docs/API.md](docs/API.md) |
| Cách kiểm thử và kết quả gần nhất | [docs/TESTING.md](docs/TESTING.md) |

Đây là toàn bộ bộ tài liệu Markdown dùng chung. Khi sửa nghiệp vụ, cập nhật spec; khi nhận/hoàn thành công việc, cập nhật TIEN_DO.md; khi sửa API, cập nhật API.md; kết quả kiểm chứng cập nhật TESTING.md. Không tạo thêm bản hướng dẫn, checklist phase hoặc schema song song. Lịch sử thay đổi được quản lý bằng Git.

## Trạng thái triển khai

Xem [TIEN_DO.md](TIEN_DO.md) để biết phase đang làm, các chức năng đã có, phần cần điều chỉnh theo spec và công việc tiếp theo. Spec là thiết kế mục tiêu; không mặc định mọi chức năng trong đó đã được triển khai.

## Cấu trúc mã nguồn

```text
BlueMoon/
├── README.md
├── BlueMoon_v1.0_Codex_Spec.md
├── TIEN_DO.md
├── database/
│   ├── database.sql            # Một schema hiện tại
│   └── README.md              # Vận hành database và ERD
├── docs/
│   ├── API.md
│   └── TESTING.md
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/bluemoon/
│       │   ├── common/        # DTO, ngoại lệ, tiện ích
│       │   ├── config/        # Cấu hình và initializer dev
│       │   ├── security/      # Session, CSRF, phân quyền
│       │   └── modules/       # Controller/service/repository/entity/DTO
│       ├── main/resources/db/migration/ # Lịch sử nâng cấp, không phải schema thay thế
│       └── test/              # Test tích hợp và cấu hình test
├── frontend/src/
│   ├── app/                   # Router và bảo vệ route
│   ├── layouts/
│   ├── components/ui/
│   ├── features/
│   ├── lib/                   # API client và định dạng
│   └── styles/
├── scripts/
└── Chay-BlueMoon.bat
```

Controller nhận DTO, service điều phối transaction và nghiệp vụ, repository truy cập dữ liệu; không trả entity ra API. Frontend gọi API qua `frontend/src/lib/api.ts`, giữ session bằng cookie, không lưu mật khẩu/token trong localStorage. Các feature dùng component chung trong `components/ui/`; định dạng tiền/ngày trong `lib/format.ts`.

## Chuẩn bị và chạy trên Windows

Cần JDK 17 trở lên với JAVA_HOME hợp lệ. Node/MySQL portable được setup tải vào `.tools/`; Maven Wrapper tải Maven và dependency vào `.cache/`. Phiên bản đang khai báo: Java target 17, Spring Boot 3.5.16, Maven 3.9.12, MySQL portable 8.4.13, Node portable 22.23.5, React 19.3.1, Vite 8.3.8, TypeScript 5.9.3.

Từ thư mục gốc trong PowerShell, chạy lần đầu:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/setup-local.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task install
```

Sau đó nhấp đúp `Chay-BlueMoon.bat`, hoặc chạy:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-all.ps1
```

BlueMoon chỉ dùng **http://127.0.0.1:5173**, kết nối backend cố định tại 127.0.0.1:8080; MySQL riêng ở 127.0.0.1:3307. Nhấp đúp BAT nhiều lần sẽ mở lại cùng phiên, không tạo thêm cổng. Khi mã backend/cấu hình thay đổi, launcher khởi động lại phiên đã ghi nhận; nếu cổng bị ứng dụng không được ghi nhận chiếm, script báo lỗi và không tự đổi cổng hoặc dừng ứng dụng khác. Thêm `-NoBrowser` để không mở trình duyệt, `-Restart` để chủ động khởi động lại. Log ở `.local/start-*.log`; thông tin tiến trình nằm trong `.local/bluemoon-runtime.json`. Chạy `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/stop-all.ps1` để dừng đúng phiên BlueMoon, giữ nguyên MySQL và dữ liệu.

`Chay-BlueMoon.bat -CheckOnly` kiểm tra công cụ/kết nối và phiên bản database, không khởi động backend/frontend hoặc áp migration. Khi DB thiếu migration, launcher dừng và báo rõ. Nếu đã đồng ý nâng cấp, chạy `Chay-BlueMoon.bat -AllowMigrations`: script sao lưu tại `.local/mysql/backups/` trước, rồi mới cho Flyway áp migration khi backend khởi động. Sao lưu thất bại thì dừng; không tự repair, baseline hoặc xóa dữ liệu. Khi schema đã khớp code, lần sau chỉ cần nhấp đúp file BAT bình thường.

Chạy riêng từng dịch vụ trong hai terminal:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-mysql.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task dev
# Terminal khác:
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task dev
```

Dừng dịch vụ chạy foreground bằng Ctrl+C. Dừng MySQL sau khi dừng ứng dụng bằng `scripts/stop-mysql.ps1`. Không xóa `.local/mysql/data/` khi dọn cache.

## Cấu hình và tài khoản

Admin có thể mở **Tài khoản & hệ thống → Cấu hình thanh toán & Gmail** (hoặc từ Hồ sơ cá nhân) để đổi tài khoản nhận VietQR, API token SePay và Gmail gửi thông báo. Nhập mật khẩu ứng dụng Gmail, bật gửi email rồi lưu; trường bí mật để trống sẽ giữ nguyên. Cấu hình có hiệu lực cho thao tác tiếp theo, không cần khởi động lại. File cấu hình và khóa được lưu tại `.local/integrations/` tương đối với thư mục chạy backend; cần giữ thư mục này khi triển khai và sao lưu cả hai file. Chi tiết trong [API.md](docs/API.md).

- Mẫu cấu hình: [backend/.env.example](backend/.env.example), [frontend/.env.example](frontend/.env.example).
- Setup tạo `backend/.env.local` với mật khẩu ngẫu nhiên và không ghi đè file đã có. Script local hỗ trợ tên schema test khác kết thúc `_test` tại 127.0.0.1:3307 theo TEST_DB_URL; giữ nguyên schema cũ nếu chuyển cấu hình sang tên test mới. Script backend nạp biến từ file này; khi chạy bằng IDE phải nạp biến tương đương.
- ADMIN/STAFF dev được initializer tạo khi profile dev và `DEV_SEED_ENABLED=true`. Xem username/password trong cấu hình local; không commit hoặc chia sẻ file bí mật. Chạy lại không reset mật khẩu.
- Frontend gọi `/api`; Vite proxy tới `API_PROXY_TARGET`, mặc định http://127.0.0.1:8080. Không đặt bí mật trong biến `VITE_*`.
- Profile dev và cấu hình HTTP/MySQL loopback chỉ dùng local. Không mở endpoint `/api/dev/overview` trên môi trường thật.
- `.tools/`, `.cache/`, `.local/`, file môi trường thật, log và backup không đưa vào Git.

### Chuẩn bị cấu hình triển khai

Backend có profile `prod` trong `backend/src/main/resources/application-prod.yml`. Môi trường triển khai phải đặt `SPRING_PROFILES_ACTIVE=prod`, URL/tài khoản MySQL riêng, `SESSION_COOKIE_SECURE=true`, `DEV_SEED_ENABLED=false`, `QR_PAYMENT_MODE=disabled` và `QR_CALLBACK_SECRET` ngẫu nhiên riêng tối thiểu 32 ký tự qua secret manager. Backend sẽ dừng khi cookie không Secure, bật seed dev, bật QR mock, chạy chung profile `dev`, hoặc thiếu secret callback đủ mạnh. Không đưa các giá trị bí mật vào Git.

Profile `prod` mặc định chỉ bind backend tại `127.0.0.1`, phù hợp reverse proxy chạy cùng máy; nếu proxy ở container/máy khác, đặt `SERVER_ADDRESS=0.0.0.0` và chỉ cho phép lưu lượng backend từ mạng nội bộ. TLS phải kết thúc tại reverse proxy tin cậy; proxy phục vụ frontend build, chuyển tiếp `/api` tới backend cùng origin, xóa header `Forwarded`/`X-Forwarded-*` do client gửi rồi tự đặt lại. Không public trực tiếp cổng backend. MySQL triển khai cần kết nối TLS có xác minh chứng thư và backup/restore đã diễn tập.

QR production hiện được tắt có chủ đích: repo chưa có adapter thanh toán provider thật. Không đổi sang `mock` hoặc xem VietQR image/SePay sandbox là giao dịch thật. Thu tiền mặt vẫn là luồng được xác nhận riêng; chỉ mở QR khi adapter provider, đối soát, credential và kiểm thử giao dịch thành công đã được nghiệm thu. Cấu hình Gmail/VietQR/SePay lưu mã hóa ở `.local/integrations`; khi triển khai, dùng thư mục bền vững, hạn chế quyền truy cập và backup cả khóa lẫn dữ liệu mã hóa.

## Build và kiểm thử

Khởi động MySQL trước, rồi chạy từ gốc dự án:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task build
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task lint
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:format
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task build
```

Backend build chạy Maven verify, gồm test và đóng gói. Output ở `backend/target/` và `frontend/dist/`. Vite preview không có dev proxy; cấu hình reverse proxy khi triển khai bản build. Test backend bắt buộc database riêng có tên kết thúc bằng `_test`; xem [hướng dẫn kiểm thử](docs/TESTING.md).

## Tài khoản test dùng chung

Sau khi khởi động ứng dụng, chạy `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/create-test-accounts.ps1` để tạo và kiểm tra ba tài khoản ADMIN, STAFF, RESIDENT. Xem [tên đăng nhập, mật khẩu và hướng dẫn test](docs/TAI_KHOAN_TEST.md).
