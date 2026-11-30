# ERD BlueMoon

Đây là thiết kế đầy đủ cho v1.0. DDL thực thi nằm trong [database.sql](database.sql). Các cột `*_snapshot` trong hóa đơn/phiếu thu là bản chụp tại thời điểm phát sinh, vì vậy lịch sử không bị thay đổi khi căn hộ, hộ hoặc đơn giá hiện tại đổi.

```mermaid
erDiagram
  USERS ||--o{ APARTMENTS : owns
  USERS ||--o{ HOUSEHOLDS : manages
  APARTMENTS ||--o{ HOUSEHOLDS : has_history
  HOUSEHOLDS o|--o{ RESIDENTS : current_members
  RESIDENTS o|--o{ HOUSEHOLDS : representative
  RESIDENTS ||--o{ TEMPORARY_REGISTRATIONS : has
  HOUSEHOLDS o|--o{ TEMPORARY_REGISTRATIONS : concerns
  APARTMENTS o|--o{ TEMPORARY_REGISTRATIONS : concerns
  RESIDENTS o|--o{ RESIDENCE_EVENTS : changes
  HOUSEHOLDS o|--o{ RESIDENCE_EVENTS : changes
  APARTMENTS o|--o{ RESIDENCE_EVENTS : changes
  USERS ||--o{ RESIDENCE_EVENTS : records
  USERS ||--o{ FEE_PERIODS : creates
  FEE_PERIODS ||--o{ PERIOD_FEE_ITEMS : contains
  FEE_TYPES ||--o{ PERIOD_FEE_ITEMS : priced_in
  APARTMENTS ||--o{ INVOICES : billed
  HOUSEHOLDS o|--o{ INVOICES : snapshot_reference
  FEE_PERIODS ||--o{ INVOICES : issues
  INVOICES ||--|{ INVOICE_ITEMS : contains
  FEE_TYPES ||--o{ INVOICE_ITEMS : source_type
  INVOICES o|--o| RECEIPTS : paid_by
  CONTRIBUTION_CAMPAIGNS o|--o{ RECEIPTS : donation_source
  HOUSEHOLDS o|--o{ RECEIPTS : donor
  USERS ||--o{ RECEIPTS : collects
```

## 1. Nhóm tài khoản và căn hộ

| Bảng | Vai trò | Khóa/ràng buộc quan trọng |
|---|---|---|
| `users` | Tài khoản đăng nhập và quyền `ADMIN`, `STAFF`, `OWNER`, `RESIDENT`. | `username` duy nhất; `auth_version` dùng vô hiệu hóa phiên cũ. |
| `apartments` | Danh mục căn hộ, diện tích và người chịu phí hiện tại. | `code` duy nhất; `area > 0`; `owner_user_id` có thể rỗng. |
| `households` | Hộ hiện tại hoặc lịch sử của một căn. | `code` duy nhất; `active_apartment_id` là cột sinh để mỗi căn chỉ có tối đa một hộ active. Hộ chuyển đi giữ lại nhưng `apartment_id` có thể rỗng. |
| `residents` | Hồ sơ người thuộc hộ. | `household_id` rỗng khi đã chuyển đi; `representative_id` phải trỏ tới cư dân cùng hộ và còn active (kiểm tra ở service/transaction). |
| `account_management_lock`, `apartment_code_sequence` | Bảng kỹ thuật cho khóa đồng thời và cấp mã `CH-000001`. | Không tham gia quan hệ nghiệp vụ. |

`users` và `residents` cố ý không có FK trực tiếp: tài khoản phần mềm không đồng nghĩa hồ sơ cư dân. `payer_*` tại căn hộ là người chịu phí hiện tại; không bắt buộc là chủ hộ hay cư dân.

## 2. Nhóm cư trú và lịch sử

- `temporary_registrations`: đăng ký tạm trú/tạm vắng của một cư dân, có thể gắn hộ/căn liên quan. `start_date`, `end_date` hợp lệ; không được chồng thời gian cùng loại của một cư dân do service kiểm tra trong transaction.
- `residence_events`: nhật ký chỉ thêm cho chuyển đến, chuyển đi, chuyển hộ/căn. `before_snapshot` và `after_snapshot` lưu JSON trước/sau để tra cứu dù bản ghi hiện tại đã thay đổi. Không xóa sự kiện lịch sử.

Tạm vắng không làm `residents.household_id` thành NULL; chỉ chuyển đi mới giải phóng liên kết hiện tại.

## 3. Nhóm phí và hóa đơn

- `fee_types` là danh mục khoản thu; v1.0 dùng `BY_AREA`.
- `fee_periods` là kỳ theo tháng/năm, duy nhất trên toàn hệ thống. Kỳ `OPEN` có thể sửa cho tới khi `pricing_locked_at` được ghi; `CLOSED` không sửa.
- `period_fee_items` là bảng nối nhiều-nhiều giữa kỳ và loại phí, đồng thời lưu đơn giá của riêng kỳ đó. Một loại phí chỉ xuất hiện một lần trong một kỳ.
- `invoices` là hóa đơn của một căn trong một kỳ, duy nhất bởi `(apartment_id, fee_period_id)`. Hộ, mã căn, diện tích và người chịu phí được chụp tại lúc phát hành.
- `invoice_items` là các dòng tiền đã chốt. `amount = ROUND(area_snapshot * unit_price_snapshot, 0)`; không đọc lại đơn giá hiện tại để sửa hóa đơn cũ.

Quan hệ quan trọng: `FEE_PERIODS` —< `PERIOD_FEE_ITEMS` >— `FEE_TYPES`; `FEE_PERIODS` —< `INVOICES` —< `INVOICE_ITEMS`.

## 4. Nhóm đóng góp và phiếu thu

- `contribution_campaigns` là đợt đóng góp tự nguyện, có khoảng ngày và trạng thái.
- `receipts` là chứng từ tiền thực thu. Với `INVOICE`, bắt buộc `invoice_id` và duy nhất một phiếu cho một hóa đơn. Với `DONATION`, bắt buộc `campaign_id`, `household_id`, `request_id`; một hộ có thể đóng nhiều lần cho cùng đợt.
- `payer_name` là người thực tế nộp tiền; `collected_by` là tài khoản nhân viên thu. Hai người này độc lập với payer snapshot trên hóa đơn.

## 5. Quy tắc không thể chỉ nhìn ERD

1. Tạo hộ + cư dân + người đại diện, chuyển hộ/cư dân, phát hành hóa đơn và thu tiền đều phải chạy trong transaction.
2. Khi gán `households.representative_id`, backend phải khóa hộ và kiểm tra cư dân thuộc chính hộ đó, còn active.
3. Khi thu hóa đơn, khóa dòng `invoices`, kiểm tra `UNPAID`, tạo `receipts` và đổi `PAID` cùng transaction. Unique `receipts.invoice_id` là lớp bảo vệ cuối cùng.
4. Khi phát hành, chỉ nhận căn `ACTIVE`, có người chịu phí hợp lệ và có ít nhất một dòng phí; không tự miễn phí căn trống.
5. Không xóa dữ liệu đã được hóa đơn/phiếu thu/lịch sử tham chiếu; chuyển trạng thái hoặc giữ bản ghi lịch sử.
