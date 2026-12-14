# Kiểm thử

BlueMoon có các kiểm tra frontend, kiểm thử backend và tiện ích kiểm tra xác thực. Chạy lệnh tại thư mục gốc repository sau khi hoàn thành [cài đặt môi trường](../README.md).

## Frontend

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task lint
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task build
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:format
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:intake
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:periods
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:excel
```

| Lệnh | Nội dung |
|---|---|
| `lint` | Kiểm tra mã nguồn bằng ESLint |
| `build` | Kiểm tra TypeScript và tạo bản build Vite |
| `test:format` | Định dạng dữ liệu |
| `test:intake` | Kiểm tra dữ liệu tiếp nhận hộ |
| `test:periods` | Tính toán và quy tắc giá đợt thu |
| `test:excel` | Xuất dữ liệu Excel và các kiểm tra UI tương ứng trong bộ test |

Bản build nằm trong `frontend/dist/`. Các script này không thay thế kiểm thử trình duyệt toàn bộ ứng dụng.

## Backend

### Cấu hình database kiểm thử

Thiết lập các biến trong `backend/.env.local`:

| Biến | Yêu cầu |
|---|---|
| `DB_URL` | Database ứng dụng, dùng làm căn cứ kiểm tra tách biệt |
| `TEST_DB_URL` | Schema riêng, tên kết thúc `_test`, khác database ứng dụng |
| `TEST_DB_USERNAME` | Tài khoản có quyền trên schema kiểm thử |
| `TEST_DB_PASSWORD` | Mật khẩu tài khoản kiểm thử |

Setup local mặc định tạo `bluemoon` và `bluemoon_test`. Luôn dùng schema kiểm thử riêng vì các bộ test có thể tạo, cập nhật hoặc xóa dữ liệu fixture.

### Chạy kiểm thử

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/start-mysql.ps1

# Chạy test bằng Maven
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task test

# Chạy một lớp kiểm thử
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task test -TestClass ResidentResidenceStatusTest

# Chạy Maven verify và đóng gói
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task build
```

Báo cáo nằm trong `backend/target/surefire-reports/` và `backend/target/failsafe-reports/` nếu Failsafe được thực thi. Xem kết quả, lỗi và số test bỏ qua trong báo cáo của từng lần chạy; không suy ra trạng thái kiểm thử chỉ từ việc ứng dụng khởi động được.

## Kiểm tra xác thực

Với backend đang chạy:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/create-test-accounts.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/check-auth.ps1
```

Lệnh đầu tạo/xác minh tài khoản demo ADMIN, STAFF, RESIDENT và quyền lấy thông tin hộ của cư dân. Lệnh sau kiểm tra xác thực bằng ADMIN/STAFF khởi tạo từ file môi trường. Xem [Tài khoản demo](TAI_KHOAN_TEST.md) để chuẩn bị dữ liệu.

## Kiểm thử trên giao diện

Dùng các phiên trình duyệt riêng cho từng vai trò. Các luồng nên kiểm tra khi có thay đổi:

| Luồng | Kết quả cần đối chiếu |
|---|---|
| Đăng nhập, đăng xuất, đổi mật khẩu | Session và quyền truy cập được cập nhật đúng |
| Phân quyền | ADMIN dùng được quyền vận hành và quyền riêng; STAFF bị giới hạn quyền quản trị; RESIDENT chỉ truy cập dữ liệu thuộc phạm vi mình |
| Tiếp nhận hộ và biến động cư trú | Căn hộ, thành viên, người đại diện và lịch sử nhất quán |
| Đăng ký/ngừng gửi xe | Yêu cầu, trạng thái phương tiện và lịch sử gửi xe cập nhật đúng |
| Phát hành hóa đơn | Đơn giá, chỉ số, người chịu phí và tổng tiền đúng với dữ liệu đầu vào |
| Thanh toán | Trạng thái hóa đơn, giao dịch và phiếu thu nhất quán; yêu cầu gửi lại không ghi nhận thu trùng |
| Tra cứu và xuất dữ liệu | Bộ lọc, phân trang và dữ liệu xuất khớp màn hình |
| Trạng thái giao diện | Xử lý dữ liệu rỗng, lỗi nhập liệu, lỗi API và các kích thước màn hình |

## Tích hợp bên ngoài

Kiểm thử QR mô phỏng chỉ xác nhận luồng mô phỏng. VietQR/SePay và Gmail cần cấu hình hợp lệ và kiểm tra riêng với dịch vụ thực tế. Tạo được mã QR hoặc gọi API thành công chưa đủ xác nhận giao dịch ngân hàng đã hoàn tất.

## Khi gửi thay đổi

Chạy kiểm tra phù hợp với phần sửa, ghi rõ lệnh và kết quả trong pull request. Nếu chưa chạy được một nhóm test hoặc có lỗi, nêu điều kiện môi trường và phạm vi ảnh hưởng. Không commit file môi trường chứa mật khẩu, database, log hoặc output build.
