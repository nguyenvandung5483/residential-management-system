# Tài liệu cập nhật kỹ thuật sau mốc V32 (`demo_sample_v30.sql` → `V38` hiện tại)

> **Phạm vi đối chiếu mã nguồn:** Từ sau mốc `V32` / `ae2e266` qua `68d55b3` (`V37`) đến triển khai mới nhất **`V38` (`B38__database.sql` — Điện & Nước bậc thang)**.
> **Tổng quan các đợt nâng cấp sau V32:**
> - **Mốc `V33`–`V37`:** Quản lý phương tiện & Phí gửi xe theo hộ (`BY_VEHICLE`), tách hóa đơn hàng tháng theo từng hộ (`billing_version = 2`), quy trình yêu cầu phương tiện & hộp thư thông báo kết quả, QR cho Đóng góp tự nguyện, đăng ký cư trú khi tiếp nhận hộ, Admin đặt lại mật khẩu, đồng bộ UI Thông báo / Chi tiết hộ / Tổng quan cư dân và Xuất Excel OOXML.
> - **Mốc `V38` (Mới hoàn thiện):** Quản lý chỉ số & Thanh toán **Điện – Nước theo bậc thang (`BY_METER`)**, biểu giá bậc thang động (`utility_tariffs`), nhập/xuất Excel 2 bước (`preview` → `confirm`), gộp thẳng vào `invoices` / `invoice_items` / VietQR-SePay / `ReceiptService` hiện có và xem chi tiết từng bậc thang trên hóa đơn.

---

## 1. Cơ sở dữ liệu (Flyway migration mới `V33`–`V38`)

Baseline đóng gói trong [`backend/pom.xml`](file:///d:/residential-management-system-main/backend/pom.xml) và file schema hợp nhất [`database/database.sql`](file:///d:/residential-management-system-main/database/database.sql) đã được nâng đồng bộ lên **`V38` / `B38__database.sql`**.

### 1.1. Các bảng tạo mới

#### a) `vehicles` — [`V33__vehicles_and_parking_registrations.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V33__vehicles_and_parking_registrations.sql)
Lưu danh tính lịch sử bất biến của phương tiện gắn với một hộ gia đình.

| Cột | Kiểu dữ liệu | Ràng buộc / Ghi chú |
| --- | --- | --- |
| `id` | `BIGINT AUTO_INCREMENT` | `PRIMARY KEY` |
| `household_id` | `BIGINT NOT NULL` | FK `fk_vehicle_household` → `households(id)` |
| `license_plate` | `VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL` | Biển số đã chuẩn hóa (viết hoa, bỏ khoảng trắng/dấu chấm/gạch ngang) |
| `vehicle_type` | `VARCHAR(20) NOT NULL` | `MOTORBIKE` hoặc `CAR` |
| `created_at` | `DATETIME(6) NOT NULL` | `DEFAULT CURRENT_TIMESTAMP(6)` |

- **Khóa & Ràng buộc:**
  - `CONSTRAINT ck_vehicle_type CHECK (vehicle_type IN ('MOTORBIKE', 'CAR'))`
  - `CONSTRAINT ck_vehicle_plate CHECK (license_plate REGEXP '^[A-Z0-9]+$')`
  - `CONSTRAINT uq_vehicle_identity UNIQUE (id, license_plate)`
  - `INDEX ix_vehicle_household (household_id)`

#### b) `parking_registrations` — [`V33`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V33__vehicles_and_parking_registrations.sql) & [`V34`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V34__parking_registration_snapshots.sql) & [`V36`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V36__vehicle_tariffs_and_invoice_quantities.sql)
Lưu từng giai đoạn đăng ký gửi xe (lịch sử `ACTIVE` / `INACTIVE`) của mỗi phương tiện và đảm bảo mỗi biển số chỉ được gửi hoạt động tại một thời điểm duy nhất.

| Cột | Kiểu dữ liệu | Ràng buộc / Ghi chú |
| --- | --- | --- |
| `id` | `BIGINT AUTO_INCREMENT` | `PRIMARY KEY` |
| `vehicle_id` | `BIGINT NOT NULL` | FK `fk_parking_vehicle_identity` → `vehicles(id)` (cập nhật ở `V34`) |
| `household_id` | `BIGINT NOT NULL` | Bổ sung ở `V34`; FK `fk_parking_household` → `households(id)` |
| `license_plate` | `VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin NOT NULL` | Snapshot biển số của lượt đăng ký |
| `vehicle_type` | `VARCHAR(20) NOT NULL` | Bổ sung ở `V34`; `MOTORBIKE` hoặc `CAR` |
| `start_date` | `DATE NOT NULL` | Ngày bắt đầu gửi |
| `end_date` | `DATE NULL` | Ngày ngừng gửi (`NULL` khi đang `ACTIVE`) |
| `status` | `VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'` | `ACTIVE` hoặc `INACTIVE` |
| `active_license_plate` | `VARCHAR(20) CHARACTER SET ascii COLLATE ascii_bin GENERATED ALWAYS AS (CASE WHEN status = 'ACTIVE' THEN license_plate ELSE NULL END) STORED` | Cột sinh tự động để khóa trùng biển số đang hoạt động |
| `created_at` | `DATETIME(6) NOT NULL` | `DEFAULT CURRENT_TIMESTAMP(6)` |
| `updated_at` | `DATETIME(6) NOT NULL` | `DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6)` |

- **Khóa, Ràng buộc & Chỉ mục:**
  - `CONSTRAINT ck_parking_status CHECK (status IN ('ACTIVE', 'INACTIVE'))`
  - `CONSTRAINT ck_parking_dates CHECK (end_date IS NULL OR end_date >= start_date)`
  - `CONSTRAINT ck_parking_lifecycle CHECK ((status = 'ACTIVE' AND end_date IS NULL) OR (status = 'INACTIVE' AND end_date IS NOT NULL))`
  - `CONSTRAINT ck_parking_type CHECK (vehicle_type IN ('MOTORBIKE', 'CAR'))` (`V34`)
  - `CONSTRAINT ck_parking_plate CHECK (license_plate REGEXP '^[A-Z0-9]+$')` (`V34`)
  - `CONSTRAINT uq_parking_active_plate UNIQUE (active_license_plate)` — chặn 2 xe cùng biển số đồng thời `ACTIVE` trên toàn chung cư; sau khi kết thúc (`INACTIVE`) có thể tái sử dụng biển số.
  - `INDEX ix_parking_vehicle_history (vehicle_id, start_date, id)`, `INDEX ix_parking_status_start (status, start_date)` (`V33`), `INDEX ix_parking_household (household_id, start_date)` (`V34`), `INDEX ix_parking_monthly (household_id, vehicle_type, start_date, end_date, license_plate)` (`V36`).

#### c) `request_result_notifications` — [`V35__vehicle_requests.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V35__vehicle_requests.sql)
Lưu thông báo riêng cho tài khoản cư dân khi Ban quản trị duyệt/từ chối yêu cầu phương tiện.

| Cột | Kiểu dữ liệu | Ràng buộc / Ghi chú |
| --- | --- | --- |
| `request_id` | `BIGINT NOT NULL` | `PRIMARY KEY`, FK `fk_request_result_request` → `residence_requests(id)` |
| `recipient_user_id` | `BIGINT NOT NULL` | FK `fk_request_result_user` → `users(id)` |
| `message` | `VARCHAR(1000) NOT NULL` | Nội dung thông báo kết quả xét duyệt |
| `created_at` | `DATETIME(6) NOT NULL` | `DEFAULT CURRENT_TIMESTAMP(6)` |

- **Chỉ mục:** `INDEX ix_request_result_recipient (recipient_user_id, created_at, request_id)`

---

### 1.2. Các bảng cũ được sửa đổi

1. **`residence_requests`** ([`V35__vehicle_requests.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V35__vehicle_requests.sql)):
   - Mở rộng `request_type` `ENUM`: thêm `'REGISTER_VEHICLE'`, `'STOP_VEHICLE'` vào danh sách cũ (`ADD_RESIDENT`, `UPDATE_RESIDENT`, `REMOVE_RESIDENT`, `CHANGE_REPRESENTATIVE`, `PERMANENT_RESIDENCE`, `TEMPORARY_RESIDENCE`, `TEMPORARY_ABSENCE`, `MOVE_OUT_HOUSEHOLD`).
   - Thêm `vehicle_id BIGINT NULL` (`FK fk_request_vehicle` → `vehicles(id)`).
   - Thêm `parking_registration_id BIGINT NULL` (`FK fk_request_parking` → `parking_registrations(id)`).
   - Thêm `INDEX ix_requests_type_status (request_type, status, id)`.

2. **`fee_types`** ([`V36__vehicle_tariffs_and_invoice_quantities.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V36__vehicle_tariffs_and_invoice_quantities.sql)):
   - Mở rộng `calculation_method` `ENUM('BY_AREA', 'BY_VEHICLE') NOT NULL DEFAULT 'BY_AREA'`.
   - Thêm `default_unit_price DECIMAL(15,2) NULL`.
   - Thay ràng buộc cũ bằng `ck_fee_types_code_v36` (`code IN ('SERVICE','MANAGEMENT','PARKING_MOTORBIKE','PARKING_CAR')`), `ck_fee_types_method_v36` (`SERVICE`/`MANAGEMENT` ↔ `BY_AREA`; `PARKING_MOTORBIKE`/`PARKING_CAR` ↔ `BY_VEHICLE`), `ck_fee_types_default_price` (`default_unit_price IS NULL OR default_unit_price > 0`).
   - Seed sẵn 2 khoản phí mặc định: `PARKING_MOTORBIKE` (`70000.00`, `BY_VEHICLE`) và `PARKING_CAR` (`1200000.00`, `BY_VEHICLE`).

3. **`period_fee_items`** ([`V36__vehicle_tariffs_and_invoice_quantities.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V36__vehicle_tariffs_and_invoice_quantities.sql)):
   - Thay ràng buộc `ck_period_fee_items_unit` bằng `ck_period_fee_items_unit_v36 CHECK (unit IN ('VND/M2/MONTH', 'VND/VEHICLE/MONTH'))`.

4. **`fee_periods`** ([`V37__monthly_household_invoice_snapshots.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V37__monthly_household_invoice_snapshots.sql)):
   - Thêm `billing_version INT NOT NULL DEFAULT 1` cùng `CONSTRAINT ck_fee_period_billing_version CHECK (billing_version IN (1, 2))` (`V37` đặt `1` cho dữ liệu lịch sử cũ; entity Java tạo kỳ mới mặc định `2`).

5. **`invoices`** ([`V37__monthly_household_invoice_snapshots.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V37__monthly_household_invoice_snapshots.sql)):
   - Thêm `INDEX ix_invoices_apartment_period (apartment_id, fee_period_id)`.
   - Gỡ ràng buộc duy nhất cũ `uk_invoices_apartment_period` và thay bằng `CONSTRAINT uk_invoices_household_period UNIQUE (household_id, fee_period_id)` để mỗi hộ cư trú trong cùng tháng tại một căn hộ được lập hóa đơn riêng.

6. **`invoice_items`** ([`V36`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V36__vehicle_tariffs_and_invoice_quantities.sql) & [`V37`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V37__monthly_household_invoice_snapshots.sql)):
   - Thêm `calculation_method_snapshot ENUM('BY_AREA', 'BY_VEHICLE') NOT NULL DEFAULT 'BY_AREA'`.
   - Thêm `quantity_snapshot DECIMAL(10,2) NULL` (với `ck_invoice_items_quantity CHECK (quantity_snapshot IS NULL OR quantity_snapshot > 0)`).
   - Thay `ck_invoice_items_unit` / `ck_invoice_items_amount` bằng `ck_invoice_items_unit_v36` (`unit_snapshot IN ('VND/M2/MONTH','VND/VEHICLE/MONTH')`) và `ck_invoice_items_amount_v36 CHECK (amount = ROUND(COALESCE(quantity_snapshot, area_snapshot) * unit_price_snapshot, 0))`.
   - Bổ sung `vehicles_snapshot JSON NULL` (`V37`) lưu mảng đối chứng biển số đã tính tiền gửi xe trên từng dòng hóa đơn.

---

## 2. Backend Classes & Luồng xử lý

### 2.1. Danh sách lớp mới và lớp cập nhật chính

| Phân hệ | Controller | Service | Repository | Entity / DTO mới & cập nhật |
| --- | --- | --- | --- | --- |
| **Phương tiện (`vehicle`)** | [`VehicleController`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/vehicle/controller/VehicleController.java), [`OwnVehicleController`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/vehicle/controller/OwnVehicleController.java) | [`VehicleService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/vehicle/service/VehicleService.java), [`VehicleRequestWorkflow`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/vehicle/service/VehicleRequestWorkflow.java), [`VehicleHouseholdLifecycle`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/vehicle/service/VehicleHouseholdLifecycle.java) | [`VehicleRepository`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/vehicle/repository/VehicleRepository.java), [`ParkingRegistrationRepository`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/vehicle/repository/ParkingRegistrationRepository.java) | `Vehicle`, `ParkingRegistration`, `VehicleType`, `ParkingStatus`, `LicensePlate`, `VehicleRequest`, `VehicleResponse`, `ParkingHistoryResponse`, `VehicleStatisticsResponse` |
| **Phí & Hóa đơn (`fee`, `invoice`)** | [`FeePeriodController`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/fee/controller/FeePeriodController.java), [`InvoiceStatisticsController`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/invoice/statistics/InvoiceStatisticsController.java) | [`FeeTypeService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/fee/service/FeeTypeService.java), [`FeePeriodService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/fee/service/FeePeriodService.java), [`FeePeriodTimingService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/fee/service/FeePeriodTimingService.java), [`FeePeriodCollectionService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/fee/service/FeePeriodCollectionService.java), [`InvoiceCalculationService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/invoice/service/InvoiceCalculationService.java), [`InvoiceIssuanceService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/invoice/service/InvoiceIssuanceService.java), [`InvoiceResponsibilityService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/invoice/service/InvoiceResponsibilityService.java), [`PeriodPayerChoiceService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/invoice/service/PeriodPayerChoiceService.java), [`InvoiceStatisticsService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/invoice/statistics/InvoiceStatisticsService.java) | `InvoiceRepository`, `InvoiceStatisticsRepository` | `CalculationMethod` (`BY_AREA`, `BY_VEHICLE`), `FeeType` (`defaultUnitPrice`), `PeriodFeeItem` (`VEHICLE_UNIT`), `FeePeriod` (`billingVersion = 2`), `InvoiceItem` (`calculationMethodSnapshot`, `quantitySnapshot`, `vehiclesSnapshot`), [`VehicleChargeSnapshot`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/invoice/dto/VehicleChargeSnapshot.java), `InvoiceResponse`, `FeePeriodResponse`, `CashFlowReportResponse` |
| **Thanh toán, Phiếu thu & Đóng góp (`billing`, `receipt`, `donation`)** | [`DonationCampaignController`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/donation/controller/DonationCampaignController.java) | [`BillingService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/billing/service/BillingService.java), [`SePayPollingService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/billing/service/SePayPollingService.java), [`EmailNotificationService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/billing/service/EmailNotificationService.java), [`DonationCampaignService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/donation/service/DonationCampaignService.java), [`PaymentCompletionService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/receipt/service/PaymentCompletionService.java), [`QrPaymentService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/receipt/service/QrPaymentService.java), [`ReceiptService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/receipt/service/ReceiptService.java) | `ReceiptRepository` | `NotificationType` (thêm `DONATION_CAMPAIGN`), `DonationQrResponse`, `DonationQrConfirmRequest`, `DonationCampaignEmail`, `InvoiceItemResponse` (thêm `vehiclesSnapshot`) |
| **Báo cáo, Hộ gia đình, Tài khoản** | [`ReportController`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/report/controller/ReportController.java), [`PasswordResetController`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/auth/controller/PasswordResetController.java), `ResidenceRequestController` | [`ReportService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/report/service/ReportService.java), [`HouseholdService`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/household/service/HouseholdService.java), `ResidenceEventService` | [`ReportRepository`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/modules/report/repository/ReportRepository.java), `HouseholdRepository`, `UserRepository` | `DashboardResponse`, `DonationReportResponse`, `ResidencyReportResponse`, `CreateHouseholdRequest` (thêm `registrationType`, `registrationEndDate`) |

### 2.2. Luồng nghiệp vụ & Công thức tính tiền mới

1. **Chuẩn hóa biển số & vòng đời phương tiện (`VehicleService`, `VehicleHouseholdLifecycle`):**
   - `LicensePlate.normalize(value)`: xóa khoảng trắng, dấu chấm `.`, dấu gạch `-`, chuyển chữ hoa (`^[A-Z0-9]{1,20}$`).
   - Biển số đang `ACTIVE` không thể trùng toàn chung cư (`uq_parking_active_plate` → trả HTTP `409 VEHICLE_PLATE_ACTIVE`). Khi ngừng gửi (`endDate >= startDate` và `<= today`), bản ghi chuyển sang `INACTIVE`, giữ nguyên lịch sử và cho phép đăng ký lại chính xe đó (cùng hộ, `household` bất biến) hoặc cho hộ khác dùng lại biển số sau này.
   - Khi hộ gia đình chuyển đi (`HouseholdService.moveOut` gọi `VehicleHouseholdLifecycle.endParking`), toàn bộ xe `ACTIVE` của hộ tự động kết thúc tại `moveOutDate`; nếu có xe có `startDate > moveOutDate` sẽ ném `409 MOVE_OUT_BEFORE_PARKING` và rollback cả giao dịch.

2. **Quy trình yêu cầu phương tiện của cư dân (`VehicleRequestWorkflow` tích hợp vào `ResidenceRequestController`):**
   - `RESIDENT` gửi yêu cầu `REGISTER_VEHICLE` hoặc `STOP_VEHICLE` ở trạng thái `PENDING` (chặn gửi trùng biển số/xe đang chờ duyệt).
   - Khi Ban quản trị duyệt (`APPROVED`), hệ thống khóa hộ (`FOR UPDATE`), kiểm tra lại điều kiện biển số / snapshot `Snapshot(registrationId, licensePlate, vehicleType, startDate, householdId)` (ngăn duyệt nhầm nếu đã ngừng gửi hoặc thay đăng ký mới ở giữa), thực hiện ghi chính thức qua `VehicleService` và ghi 1 bản ghi vào `request_result_notifications`. Nếu từ chối (`REJECTED`) thì giữ nguyên trạng thái gửi xe và vẫn gửi thông báo kèm lý do.

3. **Công thức tính tiền mới (`InvoiceCalculationService` — `billing_version = 2`):**
   - **Điều kiện thời điểm kỳ thu (`FeePeriodTimingService`):** Với kỳ `billingVersion >= 2` (`isHouseholdMonthlyBilling()`), `dueDate` bắt buộc sau ngày cuối tháng sử dụng dịch vụ (`YearMonth.of(year, month).atEndOfMonth()`), và chỉ được bấm bắt đầu thu khi tháng dịch vụ đã kết thúc (`LocalDate.now(Asia/Ho_Chi_Minh).isAfter(monthEnd)` → nếu chưa hết tháng báo `409 SERVICE_MONTH_NOT_ENDED`).
   - **Tách hóa đơn theo từng hộ cư trú trong tháng (`InvoiceResponsibilityService.monthly` + `PeriodPayerChoiceService`):**
     - Mọi hộ có khoảng `[moveInDate, moveOutDate]` giao với tháng dịch vụ đều có hóa đơn riêng (`uk_invoices_household_period(household_id, fee_period_id)`).
     - **Phí theo diện tích (`BY_AREA`, đơn vị `VND/M2/MONTH` — `SERVICE`, `MANAGEMENT`):** Nếu có từ 2 hộ trở lên cư trú trong căn hộ trong tháng, Ban quản trị chọn **1 hộ chịu phí chung (`commonPayer`)** qua `/api/fee-periods/{id}/payer-check` + `payerChoices` khi `start`; chỉ `commonPayer` chịu các dòng `BY_AREA` với `quantity = areaSnapshot` (`BigDecimal`, scale `2`).
     - **Phí gửi xe (`BY_VEHICLE`, đơn vị `VND/VEHICLE/MONTH` — `PARKING_MOTORBIKE`, `PARKING_CAR`):** **Luôn tính riêng cho từng hộ** dựa trên lịch sử `parking_registrations` giao với tháng dịch vụ (`start_date <= monthEnd AND (end_date IS NULL OR end_date >= monthStart)`), dù xe đó gửi 1 ngày hay cả tháng trong tháng đó đều tính 1 suất tháng; khi kết hợp `byVehicle` (theo `vehicleId`, giữ bản đăng ký mới nhất trong tháng) và `byPlate` (theo `licensePlate`), một xe sửa biển số hoặc đăng ký lại trong tháng **không bị tính trùng 2 lần**. Nếu hộ có số lượng xe loại đó bằng `0` thì bỏ qua dòng phí (không tạo `invoice_item` có `quantity = 0`).
   - **Công thức tính & Làm tròn (`InvoiceCalculationService` dòng 144–149):**
     $$\text{amount} = \text{ROUND}_{\text{HALF\_UP}}\big(\text{quantity} \times \text{unitPrice},\ 0\big)$$
     - `quantity`: diện tích căn hộ (scale `2`) đối với `BY_AREA`, hoặc số lượng xe hợp lệ dạng `BigDecimal.valueOf(count).setScale(2)` đối với `BY_VEHICLE`.
     - `unitPrice`: đơn giá cấu hình trên `period_fee_items` (scale `2`, kiểm tra `> 0`).
     - Làm tròn bằng `RoundingMode.HALF_UP` về `MONEY_SCALE = 0` (đồng Việt Nam nguyên); tổng tiền hóa đơn là tổng các `amount` và kiểm tra độ dài không vượt `18` chữ số.

4. **Lưu Snapshot vào Hóa đơn & Phiếu thu (`InvoiceIssuanceService`, `PaymentCompletionService`, `ReceiptService`):**
   - Trên **`invoice_items`**: ngoài `fee_name_snapshot`, `unit_snapshot`, `area_snapshot`, `unit_price_snapshot`, `amount`, lưu thêm `calculation_method_snapshot` (`BY_AREA` / `BY_VEHICLE`), `quantity_snapshot` (`DECIMAL(10,2)`), và **`vehicles_snapshot` (cột JSON)** chứa danh sách `VehicleChargeSnapshot(vehicleId, registrationId, licensePlate, vehicleType, startDate, endDate)`. Sau khi `id != null`, hàm `snapshotVehicles(...)` chặn sửa đổi (`IllegalStateException`).
   - Trên **`receipts` (`PaymentCompletionService.complete`)**: khi thanh toán hóa đơn (`CASH` hoặc `QR`), mỗi dòng `ReceiptItemSnapshot` lấy **`i.getQuantitySnapshot().toPlainString()`** làm số lượng snapshot (thay cho `areaSnapshot` trước đây) cùng `unitPriceSnapshot` và `amount`, bảo toàn chính xác số lượng xe hay diện tích trên phiếu thu.
   - **Mã thanh toán SePay (`BillingService.processIncomingTransfer`):** khớp mẫu `BM{feePeriodId}H{householdId}` thay cho theo căn hộ để định danh duy nhất hóa đơn của từng hộ trong kỳ.

5. **Các cập nhật nghiệp vụ khác sau `V32`:**
   - **Đóng góp tự nguyện bằng QR (`DonationCampaignService`, `SePayPollingService`, `ReceiptService`):** Cho phép tạo mã VietQR nội dung `UNG HO {campaignId} {apartmentCode}`, tự động xuất phiếu thu `DONATION` phương thức `QR` (`channel = "SEPAY_QR"`, chống trùng qua `sourceTransactionId`) khi SePay polling khớp giao dịch, hoặc mô phỏng ở dev qua `qr-mock-settle`. `ReceiptService.createDonationReceipt` đã mở rộng chấp nhận `PaymentMethod.QR` (với `confirmedBy` có thể `null`).
   - **Tiếp nhận hộ gia đình & Thống kê cư trú (`HouseholdService.create`, `ReportRepository.registrationsSummary`):** Thêm lựa chọn `registrationType` (`PERMANENT_RESIDENCE` hoặc `TEMPORARY_RESIDENCE` + `registrationEndDate`) khi tiếp nhận hộ; truy vấn thống kê cư trú tính nhân khẩu đang cư trú chưa đăng ký `TEMPORARY_RESIDENCE` vào nhóm `PERMANENT_RESIDENCE`.
   - **Admin đặt lại mật khẩu (`PasswordResetController`):** Bổ sung endpoint cho phép riêng `Role.ADMIN` đặt mật khẩu trực tiếp cho bất kỳ tài khoản nào.

---

## 3. REST API & Phân quyền

> Phân quyền nền trong [`SecurityConfig.java`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/security/SecurityConfig.java) (kiểm tra bổ sung ở tầng Service).

### 3.1. Nhóm Phương tiện & Yêu cầu phương tiện

| Method | Endpoint | Request / Tham số chính | Response chính | Quyền được phép |
| --- | --- | --- | --- | --- |
| `GET` | `/api/vehicles/statistics` | — | `VehicleStatisticsResponse` (`totalActive`, `motorbikeActive`, `carActive`, `parkingFeeTotal`, `parkingFeePaid`, `parkingFeeUnpaid`) | `ADMIN`, `STAFF` |
| `GET` | `/api/vehicles` | `q`, `type`, `status`, `householdId`, `page`, `size` | `PageResponse<VehicleResponse>` | `ADMIN`, `STAFF` |
| `GET` | `/api/vehicles/{id}` | Path `id` | `VehicleResponse` | `ADMIN`, `STAFF` |
| `GET` | `/api/vehicles/{id}/history` | Path `id` | `List<ParkingHistoryResponse>` | `ADMIN`, `STAFF` |
| `POST` | `/api/vehicles` | `VehicleRequest` (`householdId`, `licensePlate`, `vehicleType`, `startDate`) | `201 Created` + `VehicleResponse` | `ADMIN`, `STAFF` |
| `PUT` | `/api/vehicles/{id}` | `VehicleRequest` | `VehicleResponse` | `ADMIN`, `STAFF` |
| `POST` | `/api/vehicles/{id}/stop` | `StopRequest` (`endDate`) | `VehicleResponse` | `ADMIN`, `STAFF` |
| `POST` | `/api/vehicles/{id}/registrations` | `VehicleRequest` (đăng ký lại cùng hộ) | `VehicleResponse` | `ADMIN`, `STAFF` |
| `GET` | `/api/my-vehicles` | `q`, `type`, `status`, `page`, `size` | `PageResponse<VehicleResponse>` (của hộ mình) | `RESIDENT` |
| `GET` | `/api/my-vehicles/{id}` | Path `id` | `VehicleResponse` | `RESIDENT` |
| `GET` | `/api/my-vehicles/notifications` | — | `List<{requestId, message, createdAt, status, reviewNote}>` (tối đa 50 dòng) | `RESIDENT` |
| `POST` | `/api/residence-requests/register-vehicle` | `VehicleRequestWorkflow.Registration` (`licensePlate`, `vehicleType`, `startDate`, `reason`) | `201 Created` + `{"status":"PENDING"}` | `RESIDENT` |
| `POST` | `/api/residence-requests/stop-vehicle` | `VehicleRequestWorkflow.Stop` (`vehicleId`, `endDate`, `reason`) | `201 Created` + `{"status":"PENDING"}` | `RESIDENT` |
| `GET` | `/api/residence-requests`, `/statistics` | Hỗ trợ thêm query `scope=VEHICLE` | Danh sách / đếm theo `REGISTER_VEHICLE`, `STOP_VEHICLE` | `ADMIN`, `STAFF`, `RESIDENT` (theo phạm vi) |

### 3.2. Nhóm Đóng góp QR, Thống kê, Đợt thu & Quản trị tài khoản

| Method | Endpoint | Request / Tham số chính | Response chính | Quyền được phép |
| --- | --- | --- | --- | --- |
| `GET` | `/api/fee-periods/{id}/payer-check` | Path `id` | `CutoffCheck` (gồm danh sách căn có >=2 hộ cư trú trong tháng cần chọn hộ chịu phí chung) | `ADMIN`, `STAFF` |
| `POST` | `/api/fee-periods/{id}/start` | `StartFeePeriodRequest` (`payerChoices`, tùy chọn) | `StartFeePeriodResponse` (`invoiceCount`, `skippedApartmentCount`, `totalAmount`) | `ADMIN`, `STAFF` |
| `GET` | `/api/donation-campaigns/{id}/qr` | `householdId` (bắt buộc với quản lý, tự suy cho cư dân), `amount` | `DonationQrResponse` (`transferContent`, `qrUrl`, `mockPayload`, `mockEnabled`, thông tin ngân hàng) | `ADMIN`, `STAFF`, `RESIDENT` |
| `POST` | `/api/donation-campaigns/{id}/qr-mock-settle` | `DonationQrConfirmRequest` (`householdId`, `amount`, `note`) | `ReceiptResponse` (khi dev `mock` mode bật) | `ADMIN`, `STAFF`, `RESIDENT` |
| `POST` | `/api/donation-campaigns/{id}/notify` | Path `id` | `{"emailsQueued": int}` | `ADMIN`, `STAFF` |
| `GET` | `/api/invoice-statistics/cash-flow` | `fromDate`, `toDate` (ISO date) | `CashFlowReportResponse` | `ADMIN`, `STAFF` |
| `GET` | `/api/reports/donations` | `fromDate`, `toDate`, `status` | `DonationReportResponse` | `ADMIN`, `STAFF` |
| `GET` | `/api/reports/residency` | `asOfDate`, `fromDate`, `toDate` | `ResidencyReportResponse` | `ADMIN`, `STAFF` |
| `GET` | `/api/dashboard` | — | `DashboardResponse` (`management` hoặc `resident`) | Đã đăng nhập (`ADMIN`, `STAFF`, `RESIDENT`) |
| `POST` | `/api/users/{id}/admin-reset-password` | `AdminResetPasswordRequest` (`newPassword`, >= 6 ký tự) | `{"ok": true}` | Chỉ `ADMIN` (`403` với `STAFF`/`RESIDENT`) |
| `POST` | `/api/household-intake` | `CreateHouseholdRequest` (thêm `registrationType`, `registrationEndDate`) | `201 Created` + `HouseholdDetailResponse` | `ADMIN`, `STAFF` |

---

## 4. Frontend Screens & Routes

### 4.1. Routes & Điều hướng mới ([`App.tsx`](file:///d:/residential-management-system-main/frontend/src/app/App.tsx), [`Sidebar.tsx`](file:///d:/residential-management-system-main/frontend/src/layouts/Sidebar.tsx), [`pageTitle.ts`](file:///d:/residential-management-system-main/frontend/src/app/pageTitle.ts))

| Route | Vai trò | Component chính | Chức năng thao tác |
| --- | --- | --- | --- |
| `/vehicles` | `ADMIN`, `STAFF` | [`VehiclesPage`](file:///d:/residential-management-system-main/frontend/src/features/vehicles/VehiclesPage.tsx), `VehicleEditor`, `VehicleDetail` | Xem 4 thẻ thống kê (tổng xe đang gửi, xe máy, ô tô, liên kết yêu cầu chờ duyệt); tìm kiếm theo biển số/căn hộ/chủ hộ, lọc loại xe & trạng thái; đăng ký xe mới (có tìm chọn hộ cư trú), sửa thông tin, ngừng gửi kèm ngày kết thúc, đăng ký gửi lại, xem lịch sử đăng ký và **Xuất Excel**. |
| `/vehicle-requests` | `ADMIN`, `STAFF` | `ResidenceRequestsPage` (`vehicleOnly`) | Lọc riêng `REGISTER_VEHICLE` và `STOP_VEHICLE`, xem chi tiết payload/biển số, phê duyệt hoặc từ chối (bắt buộc nhập lý do) và **Xuất Excel**. |
| `/my-vehicles` | `RESIDENT` | [`MyVehiclesPage`](file:///d:/residential-management-system-main/frontend/src/features/vehicles/MyVehiclesPage.tsx) | Xem danh sách phương tiện của hộ, xem chi tiết, gửi yêu cầu đăng ký xe mới hoặc ngừng gửi xe đang hoạt động, theo dõi bảng yêu cầu phương tiện bên dưới (`MyRequestsPage vehicleOnly`). |
| `/statistics/residency` | `ADMIN`, `STAFF` | `ResidencyStatisticsPage` | Thống kê cư trú (thường trú mặc định, tạm trú, tạm vắng, căn hộ có người ở/trống), biến động cư trú theo khoảng ngày và **Xuất Excel** qua `ExportTableToolbar`. |

### 4.2. Trang & Modal hiện có được nâng cấp đáng kể

- **Chi tiết hộ gia đình — [`HouseholdDetailPage`](file:///d:/residential-management-system-main/frontend/src/features/households/pages/HouseholdDetailPage.tsx) & [`HouseholdVehicles`](file:///d:/residential-management-system-main/frontend/src/features/vehicles/HouseholdVehicles.tsx) & [`HouseholdInvoices`](file:///d:/residential-management-system-main/frontend/src/features/households/components/HouseholdInvoices.tsx):**
  - Tổ chức lại giao diện dạng tab điều hướng qua query `?tab=` (`members`, `vehicles`, `residency`, `invoices`, `contributions`, `history`), tách thành `HouseholdRecords`, `HouseholdRelatedRecords` và `HouseholdInvoices`.
  - Hỗ trợ điều hướng qua lại kèm `returnTo` (`householdNavigation.ts`) khi thêm thành viên, đăng ký xe hoặc xem hóa đơn/phiếu thu từ hồ sơ hộ.
- **Thông báo — [`NotificationsPage`](file:///d:/residential-management-system-main/frontend/src/features/billing/NotificationsPage.tsx), [`NotificationBell`](file:///d:/residential-management-system-main/frontend/src/features/billing/NotificationBell.tsx), `NotificationItem`, `useNotifications`:**
  - Thiết kế lại trung tâm thông báo với tìm kiếm không dấu tiếng Việt, lọc khoảng thời gian (`Tất cả`, `Hôm nay`, `7 ngày`, `30 ngày`), lọc theo tab (`Tất cả`, `Chưa đọc`, `Hóa đơn`, `Yêu cầu`, `Tin tức`, `Đóng góp`, `Hệ thống`), gom nhóm theo ngày, đánh dấu đã đọc từng mục hoặc tất cả. Với `RESIDENT`, nạp cả nguồn thông báo kết quả phương tiện từ `/my-vehicles/notifications`.
- **Tiếp nhận hộ gia đình — [`HouseholdCreateModal`](file:///d:/residential-management-system-main/frontend/src/features/households/components/HouseholdCreateModal.tsx):**
  - Bổ sung `DropdownSelect` chọn loại đăng ký cư trú của chủ hộ (`PERMANENT_RESIDENCE` / `TEMPORARY_RESIDENCE` + ô nhập `Tạm trú đến ngày`) gửi lên `/api/household-intake`.
- **Đóng góp tự nguyện — `DonationCampaignsPage`:**
  - Cư dân có nút mở modal tạo VietQR (`GET /api/donation-campaigns/{id}/qr`), sao chép nội dung `UNG HO {id} {canHo}` và nút mô phỏng thanh toán ở dev; Ban quản trị chọn được hình thức tiền mặt hoặc tạo QR theo hộ và thông báo email hàng loạt cho cư dân.
- **Đợt thu phí & Hóa đơn — `FeeTypesPage`, `FeeTypeEditor`, `FeePeriodsPage`, `FeePeriodDetailPage`, `BillingCutoffReview`, `UnifiedInvoicesPage`, `MyInvoicesPage`:**
  - `FeeTypeEditor` mở thêm 2 mã `PARKING_MOTORBIKE`, `PARKING_CAR` (`VND/VEHICLE/MONTH`).
  - `BillingCutoffReview` hiển thị hướng dẫn mới khi `MONTHLY_COMMON_PAYER_REQUIRED`: chọn 1 hộ chịu phí dịch vụ/quản lý cho căn có nhiều hộ ở trong tháng, còn phí gửi xe tự tách theo lịch sử từng hộ.
  - `UnifiedInvoicesPage` hiển thị cột `Biển số đối chiếu` lấy từ `vehiclesSnapshot`.
- **Dashboard Cư dân (`ResidentDashboard`) & Quản lý tài khoản (`UserEditor`):**
  - `ResidentDashboard` nạp số liệu thật từ `/dashboard`, hiển thị 4 thẻ tổng quan có link lọc trực tiếp (`/my-invoices?status=UNPAID`, `overdue=true`, `/my-requests?status=PENDING`), bảng hóa đơn cần thanh toán và đợt đóng góp đang mở.
  - `UserEditor` cho phép `ADMIN` nhập `Đặt lại mật khẩu mới (tùy chọn)` khi sửa tài khoản để gọi `/users/{id}/admin-reset-password`.
- **Xuất Excel `.xlsx` chuẩn hóa — `excelExport.ts`, `ExportExcelButton`, `ExportTableToolbar`:**
  - Áp dụng thống nhất ở `VehiclesPage`, `ResidenceRequestsPage` (`/vehicle-requests` & `/residence-requests`), `UnifiedInvoicesPage`, `PaymentReconciliationPage`, `DonationCampaignsPage`, `DonationsPage` (`/statistics/donations`), `DonationReceiptsView`, `ResidencyStatisticsPage`, `FeeTypesPage`, `FeePeriodsPage`, `ReceiptsPage`, `UsersPage`, `HouseholdsPage`, `ResidentsPage`, `ApartmentsPage`, `ResidenceRegistrationsPage`, `ResidenceEventsPage`.

---

## 5. Kiểm thử mới

### 5.1. Backend Tests (`backend/src/test/java/com/bluemoon/`)

| File test | Phạm vi & các ca biên đã kiểm thử |
| --- | --- |
| [`VehicleTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/VehicleTest.java) | Chuẩn hóa biển số (bỏ khoảng trắng, `.`, `-`, viết hoa), từ chối ký tự không hợp lệ/quá độ dài; giữ danh tính xe khi ngừng gửi và chặn sửa lịch sử đã `INACTIVE`. |
| [`VehicleRepositoryIntegrationTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/VehicleRepositoryIntegrationTest.java) | Ràng buộc DB trên `bluemoon_test`: chặn trùng biển số `ACTIVE` giữa các hộ qua cột sinh `active_license_plate`; cho phép tái sử dụng biển số sau khi `INACTIVE`; kiểm tra các `CHECK` (`vehicle_type`, `license_plate`, `dates`, `FK`). |
| [`VehicleManagementIntegrationTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/VehicleManagementIntegrationTest.java) | `ADMIN`/`STAFF` thêm, tìm kiếm, lọc loại/trạng thái, sửa, ngừng gửi và xem xe theo hộ; đăng ký gửi lại giữ lịch sử và chặn chuyển hộ; chặn trùng biển số/vòng đời sai; `RESIDENT` & ẩn danh bị chặn `403`/`401` và không có API xóa (`DELETE`); tài khoản bị thu hồi quyền không ghi được qua service. |
| [`VehicleRequestIntegrationTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/VehicleRequestIntegrationTest.java) | Cư dân gửi `REGISTER_VEHICLE` / `STOP_VEHICLE` ở trạng thái `PENDING` (chưa làm thay đổi bảng chính thức cho tới khi duyệt); gửi thông báo riêng `request_result_notifications`; từ chối hoặc hủy (`owner-only`, chỉ khi `PENDING`); kiểm tra lại trùng biển số khi duyệt; chặn duyệt `STOP_VEHICLE` lỗi thời khi đã có lượt đăng ký mới thay thế; chặn duyệt yêu cầu của hộ đã chuyển đi hoặc đã đổi chủ hộ; chặn truy cập chéo hộ. |
| [`VehicleHouseholdFeeIntegrationTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/VehicleHouseholdFeeIntegrationTest.java) | Kiểm tra đơn giá & đơn vị mặc định `PARKING_MOTORBIKE` (`70.000`), `PARKING_CAR` (`1.200.000`); xe gửi bất kỳ ngày nào trong tháng tính 1 suất; không có xe thì không tạo dòng phí xe; chốt snapshot số lượng khi phát hành độc lập với việc đổi ngày thu; hộ chuyển đi tự động kết thúc xe đang `ACTIVE` và giữ nợ cũ; nếu ngày chuyển đi lùi trước ngày bắt đầu gửi xe thì rollback toàn bộ tài khoản và trạng thái gửi xe; đổi chủ hộ giữ nguyên xe của hộ. |
| [`MonthlyVehicleInvoiceIntegrationTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/MonthlyVehicleInvoiceIntegrationTest.java) | Khử trùng lặp khi đăng ký lại / sửa biển số trong cùng tháng dịch vụ và không bị ảnh hưởng bởi trạng thái `INACTIVE` về sau; tách hóa đơn riêng giữa hộ cũ và hộ mới cùng căn hộ trong tháng (chỉ hộ chung được chọn chịu `SERVICE`/`MANAGEMENT`, mỗi hộ tự chịu phí gửi xe của mình); bắt buộc xác nhận `commonPayer` khi có >=2 hộ trong tháng; kỳ mới mặc định `billing_version = 2` và chặn `dueDate` nằm trong tháng sử dụng dịch vụ; bảo vệ quyền quản lý khi xem trước/tính thử. |
| [`AdminPasswordResetTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/AdminPasswordResetTest.java) | `ADMIN` đặt lại mật khẩu trực tiếp cho mọi vai trò; chặn `403` với `STAFF`/`RESIDENT` và chặn khi `actor` null. |
| [`ResidenceRequestExportSearchTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/ResidenceRequestExportSearchTest.java) | Kiểm tra SQL lọc/phân trang danh sách yêu cầu cư trú/phương tiện phục vụ xuất Excel giữ đúng SQL hợp lệ và quyền quản lý. |
| [`ResidenceEventSearchTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/ResidenceEventSearchTest.java) | Kiểm tra tìm kiếm từ khóa trên `residence_events` tách `WHERE` an toàn, bind đủ các trường và escape ký tự wildcard (`%`, `_`). |

### 5.2. Frontend Tests (`frontend/tests/`)

| File test | Phạm vi & trường hợp kiểm thử |
| --- | --- |
| [`excel-export.test.ts`](file:///d:/residential-management-system-main/frontend/tests/excel-export.test.ts) | Tạo file `.xlsx` OOXML ZIP hợp lệ hỗ trợ UTF-8 tiếng Việt và escape XML; cấu trúc chuẩn (metadata, 1 cột STT, freeze header, autofilter, định dạng ngày & tiền tệ thực, tránh công thức Excel injection, font Arial, thiết lập in A4); tải phân trang không giới hạn 50 trang và báo lỗi khi trang lỗi. |
| [`excel-export-ui.test.mjs`](file:///d:/residential-management-system-main/frontend/tests/excel-export-ui.test.mjs) | Kiểm tra tĩnh và render `ExportTableToolbar` / `ExportExcelButton` đảm bảo không hiển thị trùng số lượng bản ghi. |
| [`resident-overview.test.ts`](file:///d:/residential-management-system-main/frontend/tests/resident-overview.test.ts) | Kiểm tra logic tính trạng thái quá hạn `isResidentInvoiceOverdue` (không đánh dấu quá hạn hóa đơn `PAID`) và sắp xếp ưu tiên 3 hóa đơn chờ thanh toán cho `ResidentDashboard` mà không mutate mảng gốc. |

---

## 6. Bổ sung mới nhất: Mốc `V38` (Điện – Nước bậc thang), Tiến độ & Rà soát trùng lặp code

### 6.1. Chi tiết bổ sung ở Mốc `V38` (`B38__database.sql`)

1. **Cơ sở dữ liệu — [`V38__add_utility_billing.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V38__add_utility_billing.sql):**
   - **Bảng `utility_tariffs`**: Lưu biểu giá bậc thang động (`utility_type` `ELECTRICITY`/`WATER`, `tier_order`, `from_value`, `to_value` `NULL` ở bậc cuối, `unit_price`, `vat_rate`, `env_fee_rate`, `effective_from`, `effective_to`, `is_active`). Seed mặc định Điện 6 bậc (VAT `8%`, BVMT `0%`) và Nước 4 bậc (VAT `5%`, BVMT `10%`).
   - **Bảng `utility_meter_readings`**: Lưu chỉ số công tơ theo kỳ thu & căn hộ (`fee_period_id`, `apartment_id`, `household_id`, `utility_type`, `previous_reading`, `current_reading`, `consumption`, `is_meter_reset`, `note`, `recorded_by`, `recorded_at`; `UNIQUE (fee_period_id, apartment_id, utility_type)` và `CHECK ck_utility_readings_meter`). Seed thêm chỉ số mẫu kỳ `CLOSED` trước cho các căn hộ đang cư trú trên DB local.
   - **Mở rộng `fee_types`, `invoices`, `invoice_items`**: Mở rộng `calculation_method` thêm `BY_METER`; seed `ELECTRICITY` (`VND/kWh`) và `WATER` (`VND/m3`); thêm cột `tier_breakdown_json TEXT NULL` trên `invoice_items` và cập nhật `ck_invoices_total_v38` (`total_amount >= 0`) cùng các `CHECK` hỗ trợ `BY_METER`.

2. **Backend (`com.bluemoon.modules.utility`) & Tích hợp:**
   - **Engine bậc thang (`UtilityCalculationService`):** Tính từng bậc bằng `BigDecimal` (`RoundingMode.HALF_UP`), tính `subtotal`, `envFeeAmount`, `vatAmount`, `totalAmount`, xuất snapshot `UtilityTierBreakdown` JSON lưu vào `invoice_items.tier_breakdown_json`.
   - **Quản lý biểu giá (`UtilityTariffController` / `UtilityTariffService`):** `GET /api/utility-tariffs` (`ADMIN`, `STAFF`, `RESIDENT`), `PUT /api/utility-tariffs/{utilityType}` (chỉ `ADMIN`, kiểm tra bậc liên tục từ `0` đến vô hạn).
   - **Excel 2 bước (`UtilityReadingController` / `UtilityMeterReadingService` — `poi-ooxml:5.3.0`):**
     - `GET /api/fee-periods/{periodId}/utility-readings` & `/template` (`ADMIN`, `STAFF`): Xuất `.xlsx` 9 cột tự điền `Chỉ số cũ` từ kỳ liền trước (`0` nếu chưa có).
     - `POST /api/fee-periods/{periodId}/utility-readings/preview`: Đọc và kiểm tra toàn bộ trong bộ nhớ (báo lỗi chặn theo số dòng Excel nếu sai cột/căn không tồn tại/trùng mã căn/căn trống/hóa đơn đã `PAID`/chỉ số âm hoặc mới < cũ khi chưa bật thay đồng hồ; cảnh báo khi tăng >300% hoặc bằng `0`).
     - `POST /api/fee-periods/{periodId}/utility-readings/confirm`: Lưu trong `@Transactional`, upsert `utility_meter_readings` + 2 dòng `ELECTRICITY`/`WATER` vào `invoice_items` (tạo mới hóa đơn `UNPAID` hoặc cập nhật hóa đơn `UNPAID` hiện có), tính lại `invoices.total_amount`, chặn ghi đè nếu đã `PAID`. Hỗ trợ cả trường hợp nhập chỉ số trước khi bấm Bắt đầu thu phí (nhờ khóa dòng trong `InvoiceIssuanceService` giữ nguyên dòng `BY_METER` khi phát hành phí cố định).
   - **Cư dân & VietQR:** `InvoiceResponse` (`modules/invoice` và `modules/billing`) trả về `tierBreakdown`; QR thanh toán tự động lấy `total_amount` mới sau khi cộng điện, nước.

3. **Frontend & Kiểm thử mới:**
   - **Admin/Staff:** [`PeriodUtilityReadingsSection.tsx`](file:///d:/residential-management-system-main/frontend/src/features/utility/PeriodUtilityReadingsSection.tsx) nhúng trong [`FeePeriodDetailPage.tsx`](file:///d:/residential-management-system-main/frontend/src/features/fees/pages/FeePeriodDetailPage.tsx); trang [`UtilityTariffsPage.tsx`](file:///d:/residential-management-system-main/frontend/src/features/utility/UtilityTariffsPage.tsx) tại route `/utility-tariffs`; xem chi tiết bậc thang trên [`UnifiedInvoicesPage.tsx`](file:///d:/residential-management-system-main/frontend/src/features/billing/UnifiedInvoicesPage.tsx).
   - **Resident:** Bổ sung nút **Xem chi tiết bậc thang** ([`UtilityTierBreakdownModal.tsx`](file:///d:/residential-management-system-main/frontend/src/features/utility/UtilityTierBreakdownModal.tsx)) trong [`MyInvoicesPage.tsx`](file:///d:/residential-management-system-main/frontend/src/features/billing/MyInvoicesPage.tsx).
   - **Test & Dữ liệu mẫu:** [`UtilityBillingIntegrationTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/UtilityBillingIntegrationTest.java) (`4/4` pass) và file mẫu [`docs/mau_nhap_dien_nuoc_test.xlsx`](file:///d:/residential-management-system-main/docs/mau_nhap_dien_nuoc_test.xlsx).

### 6.2. Trạng thái tiến độ kiểm chứng hiện tại (sau `V38`)

| Hạng mục kiểm tra | Trạng thái | Ghi chú thực tế |
| --- | --- | --- |
| Backend V38 + nhóm thu phí/hóa đơn/thanh toán/phiếu thu/schema | **Pass 84/84** | 11 class test (`SchemaResourceTest`, `UtilityBillingIntegrationTest`, `InvoiceIssuanceIntegrationTest`, `FeeTypeIntegrationTest`, `FeeTypeConcurrencyTest`, `FeePeriodIntegrationTest`, `FeePeriodCollectionIntegrationTest`, `VehicleHouseholdFeeIntegrationTest`, `CashPaymentEssentialTest`, `PaymentCompletionEssentialTest`, `ReceiptIntegrationTest`) trên `bluemoon_test` sạch (`0` lỗi, `0` skipped) + đóng gói JAR thành công. |
| Frontend (`lint`, `build`, `test:format`, `test:periods`, `test:intake`, `excel-export`) | **Pass 100%** | `eslint --max-warnings 0`, `tsc -b && vite build` (`0` lỗi) + 24 unit test pass. (Đã sửa lỗi TS pre-existing tại `ResidentsPage.tsx`). |
| Một số test cũ của phân hệ cư dân ở nhánh trước (`AccountHouseholdPolicyIntegrationTest`, `HouseholdResidentIntegrationTest`, `HouseholdContactIntegrationTest`, `VehicleRequestIntegrationTest`, `EndToEndWorkflowIntegrationTest`) | **Cần nhóm kiểm tra lại** | Gặp lỗi cleanup `fk_reg_resident` từ commit `6971ed9`/`68d55b3` do `HouseholdService.create` tự tạo `residence_registrations` làm SQL `cleanup()` cũ không xóa được `residents`, không phải do V38. |

### 6.3. Rà soát lỗi trùng lặp `modules/billing` vs `modules/invoice` và hướng giải quyết

1. **Thực trạng trùng lặp đã kiểm chứng trong mã nguồn:**
   - **Backend (`modules/billing` vs `modules/invoice`):**
     - *Dead code & entity lệch schema:* `modules/billing/entity/Invoice.java` và `modules/billing/entity/InvoiceItem.java` đã bị bỏ `@Entity`, khai báo cột cũ không tồn tại trong DB (`payment_code`, `paid_amount`, `paid_at`, `fee_name`, `calculation_method`). Tương tự `Payment.java`, `PaymentStatus.java` và 2 repository `modules/billing/repository/InvoiceRepository.java`, `PaymentRepository.java` (gắn `@NoRepositoryBean`) hiện không còn hoạt động với JPA. Chỉ còn `VietQrService.buildQrResponse(Invoice)` và `EmailNotificationService.sendInvoiceIssuedEmail(Invoice, ...)` còn overload tham chiếu `billing.entity.Invoice`, cùng `ConfirmPaymentRequest` dùng `billing.entity.PaymentMethod`.
     - *Song song DTO & Controller:* `/api/invoices/**` (`InvoiceController` → `invoice.dto.InvoiceResponse`, dùng ID `String` & tiền `String`) chạy song song với `/api/billing/invoices/**` (`BillingController` → `BillingService` bọc `InvoiceQueryService` và map lại sang `billing.dto.InvoiceResponse` dùng ID `Long` & tiền `BigDecimal`). Mọi thay đổi ở dòng hóa đơn (như `vehiclesSnapshot` V37 hay `tierBreakdown` V38) phải sửa lặp ở cả 2 bộ DTO và bộ chuyển đổi.
     - *Khác biệt `InvoiceStatus`:* `modules/invoice/entity/InvoiceStatus` chỉ có `UNPAID`, `PAID` (đúng với ENUM DB, quá hạn là boolean `overdue`), còn `modules/billing/entity/InvoiceStatus` gộp thêm `OVERDUE`.
   - **Frontend (`features/billing` vs `features/invoices`):**
     - *Các file trang thừa (Dead code không còn route nào trỏ tới trong `App.tsx`):*
       - `features/billing/InvoicesPage.tsx` (đã thay bằng `UnifiedInvoicesPage.tsx`).
       - Toàn bộ 3 trang trong `features/invoices/pages/`: `InvoicesPage.tsx`, `MyInvoicesPage.tsx`, `InvoiceDetailPage.tsx` (và các component chỉ phục vụ 3 trang này: `CashPaymentControl.tsx`, `QrPaymentControl.tsx`, `ResidentInvoicePeriodFilter.tsx`, `InvoiceStatus.tsx`).
     - *Đang chạy thực tế nhưng chia đôi thư mục:* `App.tsx` đang dùng `UnifiedInvoicesPage`/`UnifiedInvoiceDetailPage` và `MyInvoicesPage` từ `features/billing/` (trong đó `features/billing/MyInvoicesPage.tsx` vẫn dùng HTML `<button>` / CSS inline + `lucide-react` `QrCode` thay vì chuẩn BlueMoon Modern UI), đồng thời vẫn mượn `InvoicePeriodFilter.tsx`, `invoices.css`, và `invoices/types.ts` (được `HouseholdInvoices.tsx` dùng) từ `features/invoices/`.

2. **Hướng giải quyết đề xuất (theo lộ trình an toàn, không đứt gãy API/UI):**
   - **Bước 1 — Dọn dẹp Dead Code ở Frontend (an toàn tuyệt đối, không ảnh hưởng runtime):**
     - Chuyển `InvoicePeriodFilter.tsx`, `invoices.css` và các kiểu dùng chung về một module thống nhất (giữ `features/invoices` làm module chuẩn hoặc gộp hẳn về `features/billing`).
     - Xóa 4 file trang chết (`billing/InvoicesPage.tsx`, `invoices/pages/InvoicesPage.tsx`, `invoices/pages/MyInvoicesPage.tsx`, `invoices/pages/InvoiceDetailPage.tsx`) cùng 4 component con không còn dùng (`CashPaymentControl`, `QrPaymentControl`, `ResidentInvoicePeriodFilter`, `InvoiceStatus`).
     - Chuẩn hóa lại `MyInvoicesPage.tsx` theo đúng chuẩn BlueMoon Modern UI (`ListPageLayout`, `PageHeader`, `DataTableCard`, `Badge`, `Button`, `AppIcon`) dùng chung component với `UnifiedInvoicesPage`.
   - **Bước 2 — Loại bỏ Entity/Repository ma ở Backend `modules/billing`:**
     - Gỡ `modules/billing/entity/Invoice.java`, `InvoiceItem.java`, `Payment.java`, `PaymentStatus.java` và `modules/billing/repository/InvoiceRepository.java`, `PaymentRepository.java`.
     - Chuyển 2 overload còn lại ở `VietQrService` và `EmailNotificationService` sang dùng thẳng `com.bluemoon.modules.invoice.entity.Invoice` (hoặc DTO `InvoiceResponse` chung) và dùng thống nhất `receipt/entity/PaymentMethod`.
   - **Bước 3 — Hợp nhất API Contract Hóa đơn (nếu muốn triệt để ở phase bảo trì sau):**
     - Bổ sung trường `paymentCode` (`"BM" + feePeriodId + "H" + householdId`), `paidAmount` và endpoint `/qr`, `/remind`, `/confirm-payment` về một nguồn chuẩn duy nhất (khuyến nghị giữ chuẩn ID/tiền `String` của `modules/invoice/dto/InvoiceResponse` để không mất độ chính xác VND trên JS), hoặc giữ `BillingController` chỉ làm lớp adapter mỏng cho tới khi cập nhật xong toàn bộ frontend & test tích hợp (`FeePeriodCollectionIntegrationTest` đang test `/api/billing/invoices/**`).

