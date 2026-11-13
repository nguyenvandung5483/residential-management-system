# Kết quả Phase 1 — Nền tảng BlueMoon

Ngày thực hiện: 14/11/2026. Phạm vi: khởi tạo ứng dụng, MySQL, migration, seed dev, API mẫu và kết nối từ frontend. Không bao gồm đăng nhập hoặc nghiệp vụ các phase sau.

## Môi trường

Windows; Temurin Java 17.0.17; Maven 3.9.12; Spring Boot 3.5.16; MySQL 8.4.13 portable; Flyway 11.7.2; Node 22.23.5 portable; React 19.3.1; Vite 8.3.8; TypeScript 5.9.3.

- MySQL tại `127.0.0.1:3307`; dev dùng `bluemoon`, test dùng `bluemoon_test`.
- API tại `127.0.0.1:8080`; frontend tại `127.0.0.1:5173`, gọi qua Vite proxy `/api`.
- Mật khẩu không ghi vào tài liệu; nằm trong file local bị Git bỏ qua. Test dùng tài khoản/mật khẩu riêng chỉ phục vụ test.

## Kiểm thử tích hợp backend

Đã chạy 6 test, 0 failure, 0 error trên MySQL thật. Kết quả máy tại `backend/target/surefire-reports/`; đây là output build nên không commit.

| Test | Kiểm chứng | Kết quả |
| --- | --- | --- |
| `healthReadsRealMySql` | Health thực hiện truy vấn database và trả `UP` | PASS |
| `overviewReadsSeededAccountsWithoutExposingTheirDetails` | Có 2 tài khoản/2 vai trò, không trả username/hash/password | PASS |
| `seedHashesPasswordsAndIsIdempotent` | BCrypt khớp mật khẩu test, chạy lại không tăng số tài khoản hoặc đổi hash | PASS |
| `protectedEndpointsReturnConsistentJson` | API bảo vệ trả JSON `401 UNAUTHENTICATED` | PASS |
| `mutationsStillRequireCsrf` | POST thiếu CSRF bị chặn bằng JSON `403 CSRF_INVALID` | PASS |
| `devSeedAndSampleEndpointDoNotExistOutsideDevProfile` | Không có bean initializer/controller mẫu ở profile ngoài dev | PASS |

`TestDatabaseGuard` kiểm tra tên schema có đuôi `_test` trước khi tạo context/Flyway. Test không dùng H2 hoặc mock thay MySQL. Cấu hình test không dùng mật khẩu/tài khoản bootstrap của database dev.

## Kiểm tra luồng thực tế

| Hạng mục | Kết quả |
| --- | --- |
| MySQL portable khởi tạo từ data trống | PASS; tạo server riêng và hai database |
| Flyway lần đầu trên schema trống | PASS; migration V1 thành công |
| Khởi động lại backend | PASS; schema đã ở V1, không chạy lại tạo bảng; dev vẫn có 2 tài khoản |
| Chạy lại setup local | PASS; giữ dữ liệu và mật khẩu đã tạo |
| Frontend TypeScript + production build | PASS |
| Backend JAR Spring Boot | PASS; đã đóng gói executable JAR sau kiểm thử |
| HTTP health trực tiếp | PASS; `200`, `UP`, `MySQL` |
| HTTP overview qua Vite proxy | PASS; 2 tài khoản, ADMIN: 1, STAFF: 1 |
| Chrome headless render trang thật | PASS; hiển thị MySQL, 2 tài khoản và hai vai trò |
| Chrome khi backend tạm dừng | PASS; hiển thị lỗi API và nút “Thử lại” |
| Backend khởi động lại sau kiểm tra offline | PASS; API và dữ liệu được khôi phục |

Ảnh kiểm chứng: [giao diện desktop](../ui/phase-1-desktop.png). Các file HTML/log kiểm tra trên máy nằm trong `.local/`, không đưa vào Git.

## Cách chạy lại

Từ gốc repo, khởi động MySQL bằng `scripts/start-mysql.ps1`, sau đó:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task build
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task test
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task build
```

Chạy ứng dụng theo [README gốc](../../README.md); kiểm tra `/api/health`, trang frontend và số lượng tài khoản sau khi restart. Chỉ dùng schema test dành riêng; không xóa dữ liệu dev để chạy lại test.

## Giới hạn và ghi chú

- Lần chạy JVM đầu bị thiếu bộ nhớ khả dụng/pagefile của máy. Đã giới hạn heap, số CPU JVM và cấu hình MySQL local; sau điều chỉnh, sáu test chạy qua và ứng dụng chạy được đồng thời với frontend. Không thay đổi RAM/pagefile hoặc dừng ứng dụng khác của người dùng.
- Khi chạy lại test, cơ chế tự attach của Mockito trong Spring Boot test starter không ổn định trên môi trường chạy. Đã khai báo Mockito Java agent ngay lúc khởi động test JVM theo [hướng dẫn Mockito](https://javadoc.io/static/org.mockito/mockito-core/5.17.0/org.mockito/org/mockito/Mockito.html); không thay MySQL bằng mock hoặc bỏ qua test.
- Flyway 11.7.2 theo BOM Spring Boot cảnh báo chưa kiểm thử MySQL 8.4 ở mức khai báo phiên bản. Migration V1, validate và restart đã qua trên MySQL 8.4.13 thực tế. Giữ nguyên cảnh báo, không tắt validation hoặc tự ý thay thư viện để che cảnh báo. Theo dõi [issue MySQL 8.4 của Flyway](https://github.com/flyway/flyway/issues/4168) trước khi nâng cấp bộ dependency.
- API mẫu công khai chỉ trong profile dev, trả thống kê tổng hợp. Gỡ API này khi có màn hình thật; không bật dev/seed trên môi trường dữ liệu thật.
- Cookie/session/CSRF đã có cấu hình nền tảng; API login/logout và kiểm tra phiên theo `auth_version` thuộc Phase 2.
- Chưa có kiểm thử nghiệp vụ tính phí/thu tiền vì các nghiệp vụ đó chưa triển khai.
