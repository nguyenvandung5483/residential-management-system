# API BlueMoon

API sử dụng tiền tố `/api`, trao đổi JSON và xác thực bằng session cookie. Địa chỉ backend local mặc định là `http://127.0.0.1:8080`; khi chạy frontend qua Vite, gọi `/api` trên cùng origin của frontend.

## Xác thực và CSRF

| Phương thức | Endpoint | Chức năng |
|---|---|---|
| GET | `/api/health` | Kiểm tra backend |
| GET | `/api/auth/csrf` | Lấy tên header và token CSRF |
| POST | `/api/auth/login` | Đăng nhập bằng `username`, `password` |
| GET | `/api/auth/me` | Lấy thông tin tài khoản trong session |
| POST | `/api/auth/logout` | Đăng xuất |
| POST | `/api/auth/change-password` | Đổi mật khẩu tài khoản đang đăng nhập |
| POST | `/api/auth/forgot-password` | Yêu cầu khôi phục mật khẩu |
| POST | `/api/auth/reset-password` | Đặt lại mật khẩu bằng token khôi phục |

Client giữ cookie trong các lần gọi tiếp theo. Các thao tác POST, PUT, PATCH, DELETE cần token CSRF, ngoại trừ endpoint khôi phục mật khẩu và callback/webhook được cấu hình riêng. Lấy token mới sau khi đăng nhập vì quá trình xác thực thay đổi token.

Ví dụ PowerShell với tài khoản demo đã được tạo:

```powershell
$base = 'http://127.0.0.1:8080/api'
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrf = Invoke-RestMethod "$base/auth/csrf" -WebSession $session
$headers = @{}
$headers[$csrf.headerName] = $csrf.token
$body = @{ username='test_admin'; password='Admin@Test2026' } | ConvertTo-Json

Invoke-RestMethod "$base/auth/login" -Method Post -WebSession $session `
    -Headers $headers -ContentType 'application/json' -Body $body

$csrf = Invoke-RestMethod "$base/auth/csrf" -WebSession $session
$headers[$csrf.headerName] = $csrf.token
Invoke-RestMethod "$base/auth/me" -WebSession $session
Invoke-RestMethod "$base/auth/logout" -Method Post -WebSession $session -Headers $headers
```

## Phân quyền

| Vai trò | Phạm vi |
|---|---|
| ADMIN | Nghiệp vụ vận hành, quản lý tài khoản nội bộ, quyền quản trị và cấu hình tích hợp |
| STAFF | Nghiệp vụ vận hành và quản lý tài khoản cư dân trong phạm vi được cấp |
| RESIDENT | Dữ liệu hộ gia đình của mình, yêu cầu, phương tiện, hóa đơn và đóng góp |

ADMIN có các quyền vận hành của STAFF. Một số chức năng chỉ dành cho cư dân sử dụng endpoint riêng. Các endpoint dùng chung kiểm tra thêm vai trò, quyền sở hữu dữ liệu và trạng thái nghiệp vụ tại tầng service; đăng nhập thành công không đồng nghĩa với quyền truy cập mọi bản ghi.

## Quy ước dữ liệu

- Request có JSON body sử dụng `Content-Type: application/json`; nhập Excel dùng `multipart/form-data`.
- Ngày dùng định dạng `yyyy-MM-dd`; thời điểm trả về theo kiểu thời gian của từng DTO, chẳng hạn ISO 8601 với `Instant`.
- ID được truyền ở path/query theo endpoint; một số response biểu diễn ID dưới dạng chuỗi.
- Danh sách có phân trang dùng `page` bắt đầu từ `0`, `size` từ `1` đến `100` và `sort=field,asc` hoặc `sort=field,desc` theo danh sách trường được endpoint hỗ trợ. Một số endpoint trả mảng hoặc đối tượng thống kê trực tiếp.

Ví dụ cấu trúc danh sách phân trang:

```json
{
  "items": [],
  "page": 0,
  "size": 20,
  "totalElements": 0,
  "totalPages": 0
}
```

## Các nhóm endpoint

Các đường dẫn dưới đây tính từ tiền tố `/api`. Bảng mô tả các thao tác chính; DTO và controller tại các liên kết nguồn quy định đầy đủ trường dữ liệu, tham số và ràng buộc.

| Nhóm | Đường dẫn | Nội dung | Nguồn |
|---|---|---|---|
| Tài khoản | `/users`, `/users/me` | Danh sách tài khoản, tạo tài khoản nội bộ, sửa hồ sơ, đổi vai trò và trạng thái | [User](../backend/src/main/java/com/bluemoon/modules/user/) |
| Căn hộ | `/apartments` | Danh sách, chi tiết, tạo và cập nhật căn hộ | [Apartment](../backend/src/main/java/com/bluemoon/modules/apartment/) |
| Hộ gia đình | `/households`, `/household-intake` | Tiếp nhận hộ, quản lý thành viên, người đại diện và chuyển đi | [Household](../backend/src/main/java/com/bluemoon/modules/household/) |
| Hộ của cư dân | `/households/me`, `/household-contacts` | Tra cứu và xử lý thông tin liên hệ trong phạm vi cư dân | [Controller](../backend/src/main/java/com/bluemoon/modules/household/controller/) |
| Nhân khẩu | `/residents` | Hồ sơ cư dân và nghiệp vụ liên quan | [Resident](../backend/src/main/java/com/bluemoon/modules/resident/) |
| Cư trú | `/residence-registrations`, `/residence-events` | Đăng ký cư trú và lịch sử biến động | [Controller](../backend/src/main/java/com/bluemoon/modules/household/controller/) |
| Yêu cầu | `/residence-requests` | Gửi, xem, duyệt và hủy yêu cầu cư trú/phương tiện | [ResidenceRequestController](../backend/src/main/java/com/bluemoon/modules/household/controller/ResidenceRequestController.java) |
| Phương tiện | `/vehicles`, `/my-vehicles` | Quản lý xe, lịch sử gửi xe; phương tiện thuộc hộ cư dân | [Vehicle](../backend/src/main/java/com/bluemoon/modules/vehicle/) |
| Danh mục phí | `/fee-types` | Quản lý khoản phí và đơn vị tính | [Fee](../backend/src/main/java/com/bluemoon/modules/fee/) |
| Đợt thu | `/fee-periods` | Tạo đợt, cấu hình khoản phí, bắt đầu/tạm dừng/tiếp tục/đóng đợt | [FeePeriodController](../backend/src/main/java/com/bluemoon/modules/fee/controller/FeePeriodController.java) |
| Điện nước | `/utility-tariffs`, `/fee-periods/{periodId}/utility-readings` | Biểu giá, mẫu Excel, xem trước và xác nhận chỉ số | [Utility](../backend/src/main/java/com/bluemoon/modules/utility/) |
| Hóa đơn | `/invoices`, `/billing/invoices` | Tra cứu hóa đơn, thông tin thanh toán và nhắc phí | [Invoice](../backend/src/main/java/com/bluemoon/modules/invoice/), [Billing](../backend/src/main/java/com/bluemoon/modules/billing/) |
| Thanh toán | `/payment-transactions`, `/payment-reconciliation` | Trạng thái giao dịch và đối soát | [Receipt](../backend/src/main/java/com/bluemoon/modules/receipt/) |
| Phiếu thu | `/receipts` | Tra cứu chứng từ sau thanh toán | [ReceiptController](../backend/src/main/java/com/bluemoon/modules/receipt/controller/ReceiptController.java) |
| Đóng góp | `/donation-campaigns`, `/donations` | Đợt đóng góp tự nguyện và các khoản đóng góp | [Donation](../backend/src/main/java/com/bluemoon/modules/donation/), [Billing](../backend/src/main/java/com/bluemoon/modules/billing/) |
| Cộng đồng | `/community-articles` | Danh sách, chi tiết và quản lý bài viết | [Community](../backend/src/main/java/com/bluemoon/modules/community/) |
| Thống kê | `/invoice-statistics`, `/reports`, `/dashboard` | Thống kê hóa đơn, báo cáo vận hành và dashboard | [Invoice](../backend/src/main/java/com/bluemoon/modules/invoice/), [Report](../backend/src/main/java/com/bluemoon/modules/report/) |
| Tích hợp | `/admin/integration-settings` | Đọc/lưu cấu hình VietQR, SePay và Gmail; chỉ ADMIN | [IntegrationSettingsController](../backend/src/main/java/com/bluemoon/config/IntegrationSettingsController.java) |

## Các luồng thường dùng

### Tiếp nhận hộ và xử lý yêu cầu

1. ADMIN/STAFF tạo hoặc chọn căn hộ chưa có hộ đang cư trú.
2. Gọi `POST /api/household-intake` với căn hộ, ngày chuyển vào, người đại diện và tài khoản cư dân.
3. Cư dân lấy dữ liệu hộ qua `GET /api/households/me` và phương tiện qua `GET /api/my-vehicles`.
4. Cư dân gửi yêu cầu theo loại tại `/api/residence-requests`; quản lý xử lý bằng `PUT /api/residence-requests/{id}/review`.

### Thu phí và thanh toán

1. Tạo đợt thu qua `POST /api/fee-periods`, cấu hình khoản phí và đơn giá.
2. Với đợt điện nước, tải mẫu qua `GET /api/fee-periods/{periodId}/utility-readings/template`, xem trước bằng `POST .../preview`, rồi xác nhận bằng `POST .../confirm`.
3. Kiểm tra hộ chịu phí qua `GET /api/fee-periods/{id}/payer-check` và bắt đầu đợt bằng `POST /api/fee-periods/{id}/start`.
4. Tra cứu hóa đơn qua `GET /api/invoices` hoặc `GET /api/invoices/{id}`.
5. Thu tiền mặt qua `POST /api/invoices/{id}/cash-payment`, hoặc tạo giao dịch QR qua `POST /api/invoices/{id}/qr-payment`.
6. Theo dõi giao dịch qua `GET /api/payment-transactions/{id}` và tra cứu phiếu thu tại `/api/receipts`.

Các thao tác có thể yêu cầu mã yêu cầu chống trùng, xác nhận và điều kiện trạng thái; tham khảo DTO tương ứng trước khi gọi API ghi dữ liệu.

## Thanh toán và cấu hình bên ngoài

- `POST /api/payments/webhook` tiếp nhận dữ liệu qua adapter webhook với header `X-Webhook-Secret`.
- `POST /api/payments/qr/callback` thuộc luồng QR mô phỏng, dùng header chữ ký `X-Payment-Signature`.
- `POST /api/payment-transactions/{id}/simulate-success` dùng để thử nghiệm khi chế độ mô phỏng cho phép.
- Webhook/callback không dùng session/CSRF; cơ chế xác thực riêng và điều kiện cấu hình vẫn được kiểm tra.
- Endpoint cấu hình tích hợp không trả giá trị bí mật đã lưu. Bỏ qua hoặc để trống trường bí mật khi cập nhật sẽ giữ giá trị hiện tại.

QR mô phỏng và VietQR/SePay là các luồng riêng. Việc tạo mã QR không xác nhận đã nhận tiền. Profile production hiện yêu cầu tắt chế độ QR mô phỏng.

## Phản hồi lỗi

Cấu trúc lỗi chung:

```json
{
  "code": "VALIDATION_ERROR",
  "message": "Dữ liệu không hợp lệ",
  "fieldErrors": {},
  "details": {},
  "timestamp": "2026-01-01T00:00:00Z"
}
```

`code`, `message`, `fieldErrors` và `details` thay đổi theo lỗi. Client nên dùng `code` và `fieldErrors` để xử lý thay vì so khớp nguyên văn thông báo.

| HTTP status | Ý nghĩa thường gặp |
|---|---|
| 400 | Sai dữ liệu, tham số hoặc định dạng |
| 401 | Chưa đăng nhập hoặc session không còn hợp lệ |
| 403 | Thiếu quyền hoặc CSRF không hợp lệ |
| 404 | Không tìm thấy tài nguyên |
| 409 | Trùng dữ liệu hoặc xung đột trạng thái nghiệp vụ |
| 500 | Lỗi xử lý phía máy chủ |

Các endpoint có thể dùng mã trạng thái khác theo từng nghiệp vụ. Chi tiết bảo vệ đường dẫn nằm trong [SecurityConfig](../backend/src/main/java/com/bluemoon/security/SecurityConfig.java).
