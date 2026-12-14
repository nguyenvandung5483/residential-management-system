# BlueMoon — Hệ thống quản lý chung cư

BlueMoon là ứng dụng web quản lý chung cư, hỗ trợ ban quản lý vận hành tòa nhà và cung cấp cổng thông tin trực tuyến cho cư dân. Hệ thống tập trung dữ liệu căn hộ, cư trú, phương tiện, thu phí và hoạt động cộng đồng trên cùng một nền tảng.

## Chức năng chính

- **Căn hộ và hộ gia đình:** quản lý danh mục căn hộ, tiếp nhận hộ mới, đổi chủ hộ và xác nhận chuyển đi.
- **Cư dân và cư trú:** quản lý hồ sơ nhân khẩu, đăng ký thường trú, tạm trú, tạm vắng và lịch sử biến động; tiếp nhận, xử lý yêu cầu của cư dân.
- **Phương tiện:** quản lý xe máy, ô tô, đăng ký/ngừng gửi xe, lịch sử gửi xe và thống kê.
- **Thu phí:** quản lý danh mục phí, đợt thu định kỳ, điện nước và khoản thu riêng; nhập/import chỉ số công tơ, cấu hình đơn giá và phát hành hóa đơn theo hộ.
- **Thanh toán:** xác nhận thu tiền mặt, tạo mã QR, theo dõi trạng thái thanh toán, phiếu thu và đối soát.
- **Cộng đồng:** quản lý bài viết, thông báo và các đợt đóng góp tự nguyện.
- **Thống kê và xuất dữ liệu:** tra cứu, lọc và xuất dữ liệu tại các màn hình có hỗ trợ.
- **Tài khoản:** đăng nhập bằng session, phân quyền theo vai trò, quản lý tài khoản và đổi/đặt lại mật khẩu.

## Vai trò sử dụng

| Vai trò | Phạm vi sử dụng |
|---|---|
| **ADMIN — Quản trị viên** | Có các quyền vận hành của STAFF; quản lý tài khoản nội bộ, đổi vai trò quản trị, cập nhật biểu giá điện nước và cấu hình tích hợp thanh toán/Gmail. |
| **STAFF — Cán bộ quản lý** | Quản lý căn hộ, hộ gia đình, nhân khẩu, cư trú, phương tiện, yêu cầu, thu phí, hóa đơn, thanh toán, đóng góp và thống kê; quản lý tài khoản cư dân theo quy tắc nghiệp vụ. |
| **RESIDENT — Cư dân** | Xem thông tin hộ gia đình, phương tiện và hóa đơn thuộc phạm vi của mình; gửi và theo dõi yêu cầu, thanh toán và tham gia đóng góp. |

Quyền truy cập được kiểm tra ở cả giao diện và backend. Dữ liệu riêng của cư dân được giới hạn theo tài khoản và hộ gia đình.

## Công nghệ

| Thành phần | Công nghệ |
|---|---|
| Frontend | React 19, TypeScript 5.9, Vite 8, React Router 7 |
| Backend | Java 17, Spring Boot 3.5, Spring Security, Spring Data JPA |
| Cơ sở dữ liệu | MySQL 8.4, Flyway |
| Công cụ | Maven Wrapper, npm, PowerShell |
| Tích hợp | VietQR, SePay, Gmail SMTP |

Frontend gọi API qua proxy `/api`; backend xác thực bằng session cookie và bảo vệ các thao tác ghi bằng CSRF.

## Cài đặt và chạy

Hướng dẫn dưới đây dành cho Windows có **JDK 17 trở lên**, `JAVA_HOME` trỏ đến JDK và kết nối Internet trong lần cài đầu. Script chuẩn bị Node.js, MySQL portable và cấu hình local; Maven được tải qua Maven Wrapper.

### 1. Clone dự án

```powershell
git clone https://github.com/nguyenvandung5483/residential-management-system.git
cd residential-management-system
```

### 2. Chuẩn bị môi trường

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/setup-local.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task install
```

Setup tạo database `bluemoon`, database kiểm thử `bluemoon_test` và file `backend/.env.local` với mật khẩu riêng từng máy. File cấu hình đã tồn tại được giữ nguyên.

### 3. Khởi động ứng dụng

```powershell
.\Chay-BlueMoon.bat -AllowMigrations
```

Launcher kiểm tra phiên bản database, sao lưu trước khi áp dụng migration còn thiếu và khởi động backend/frontend. Khi schema đã khớp code, những lần sau chỉ cần mở **Chay-BlueMoon.bat**.

| Dịch vụ | Địa chỉ |
|---|---|
| Giao diện | http://127.0.0.1:5173 |
| Backend | http://127.0.0.1:8080 |
| Health check | http://127.0.0.1:8080/api/health |
| MySQL local | `127.0.0.1:3307` |

### 4. Tạo tài khoản test

Sau khi backend khởi động, mở PowerShell khác tại thư mục gốc:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/create-test-accounts.ps1
```

| Vai trò | Tên đăng nhập | Mật khẩu |
|---|---|---|
| ADMIN | `test_admin` | `Admin@Test2026` |
| STAFF | `test_staff` | `Staff@Test2026` |
| RESIDENT | `test_resident` | `Resident@Test2026` |

Script tạo cả căn hộ và hộ gia đình cho cư dân mẫu, kiểm tra đăng nhập từng vai trò và không tạo trùng khi chạy lại. Hóa đơn, phương tiện và yêu cầu có thể thêm từ giao diện quản lý. Chi tiết tại [Tài khoản test](docs/TAI_KHOAN_TEST.md).

Các tài khoản này chỉ dành cho môi trường local. Tài khoản ADMIN/STAFF khởi tạo riêng của từng máy vẫn dùng thông tin `BOOTSTRAP_ADMIN_*`, `BOOTSTRAP_STAFF_*` trong `backend/.env.local`.

## Quản lý phiên chạy

```powershell
# Kiểm tra công cụ và database
.\Chay-BlueMoon.bat -CheckOnly

# Khởi động lại ứng dụng
.\Chay-BlueMoon.bat -Restart

# Dừng backend và frontend
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/stop-all.ps1

# Dừng MySQL sau khi dừng ứng dụng
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/stop-mysql.ps1
```

Log launcher nằm trong `.local/start-*.log`. Nếu cổng cố định đang bị ứng dụng khác chiếm, cần giải phóng cổng trước khi chạy. Thêm `-NoBrowser` để chạy mà không tự mở trình duyệt.

## Cấu hình tích hợp

Các mẫu cấu hình nằm tại [backend/.env.example](backend/.env.example) và [frontend/.env.example](frontend/.env.example). Script backend nạp `backend/.env.local`; khi chạy bằng IDE, cần nạp các biến môi trường tương ứng.

ADMIN có thể cấu hình tài khoản nhận tiền VietQR, token SePay và Gmail tại **Cấu hình thanh toán & Gmail** (`/settings/integrations`). Gửi email cần bật cấu hình mail và sử dụng mật khẩu ứng dụng Gmail. SePay chỉ truy vấn giao dịch khi có token hợp lệ.

Chế độ QR mô phỏng (`QR_PAYMENT_MODE=mock`) dùng cho phát triển. Profile `prod` hiện yêu cầu tắt QR mô phỏng, tắt seed, bật Secure cookie và cấu hình secret riêng; không dùng tài khoản test cho triển khai thực tế.

## Build và kiểm thử

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task lint
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task build
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:format
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:intake
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:periods
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:excel

powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-mysql.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task test
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task build
```

Kiểm thử backend dùng schema riêng có tên kết thúc `_test`, khác database ứng dụng. Xem [Hướng dẫn kiểm thử](docs/TESTING.md).

## Cấu trúc dự án

```text
BlueMoon/
├── backend/                  # API, nghiệp vụ, bảo mật và migration
├── frontend/                 # Giao diện quản lý và cổng cư dân
├── database/
│   ├── database.sql          # Schema chuẩn dùng khi tạo baseline
│   └── README.md             # Hướng dẫn database
├── docs/
│   ├── API.md                # Tài liệu API
│   ├── TAI_KHOAN_TEST.md      # Tài khoản và cách test các vai trò
│   └── TESTING.md            # Hướng dẫn kiểm thử
├── scripts/                  # Cài đặt, khởi động và tiện ích local
├── Chay-BlueMoon.bat          # Launcher Windows
└── README.md
```

Các thư mục `.tools/`, `.cache/`, `.local/`, dependency, output build và file cấu hình chứa mật khẩu được giữ ngoài Git.

[Tài liệu dự án](docs/README.md): API, tài khoản demo, kiểm thử và cơ sở dữ liệu.
