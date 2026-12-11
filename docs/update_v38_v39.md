# Cập nhật kỹ thuật sau mốc `V37`: Điện – Nước bậc thang (`V38`) & Đợt thu linh hoạt (`V39`–`V40`)

> **Phạm vi đối chiếu mã nguồn:** Tài liệu đối chiếu trực tiếp mã nguồn trên nhánh làm việc hiện tại đến commit mới nhất (`53a52d3`). Lưu ý rằng bên cạnh hai mốc chính **`V38`** và **`V39`** theo yêu cầu rà soát, nhánh hiện tại đã có thêm migration **`V40__adhoc_period_fee_items.sql`** (`period_fee_items.custom_name` + seed `EXTRA_FEE` phục vụ đặt tên khoản thu đột xuất), nên toàn bộ phân tích bên dưới trình bày đầy đủ cả **`V38`**, **`V39`** và **`V40`** gắn với baseline **`B40__database.sql`**.

---

## 1. Cơ sở dữ liệu (`V38`, `V39` và `V40`)

### 1.1. Migration [`V38__add_utility_billing.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V38__add_utility_billing.sql) — Quản lý chỉ số & Thanh toán Điện – Nước bậc thang

#### a) Bảng mới `utility_tariffs` (Biểu giá bậc thang động)
| Cột | Kiểu dữ liệu | Ràng buộc / Ghi chú |
|---|---|---|
| `id` | `BIGINT NOT NULL AUTO_INCREMENT` | `PRIMARY KEY` |
| `utility_type` | `VARCHAR(20) NOT NULL` | `'ELECTRICITY'` hoặc `'WATER'` |
| `tier_order` | `INT NOT NULL` | Thứ tự bậc (`>= 1`) |
| `from_value` | `DECIMAL(12,2) NOT NULL` | Ngưỡng bắt đầu bậc (`>= 0`), lưu liên tục với `to_value` bậc trước |
| `to_value` | `DECIMAL(12,2) NULL` | Ngưỡng kết thúc (`NULL` cho bậc cao nhất không giới hạn) |
| `unit_price` | `DECIMAL(15,2) NOT NULL` | Đơn giá VNĐ/kWh hoặc VNĐ/m³ (`> 0`) |
| `vat_rate` | `DECIMAL(5,2) NOT NULL DEFAULT 8.00` | Thuế GTGT % (`>= 0`) |
| `env_fee_rate` | `DECIMAL(5,2) NOT NULL DEFAULT 0.00` | Phí bảo vệ môi trường % trên tiền chưa thuế (`>= 0`) |
| `effective_from` | `DATE NOT NULL` | Ngày bắt đầu hiệu lực |
| `effective_to` | `DATE NULL` | Ngày hết hiệu lực (`NULL` khi đang áp dụng) |
| `is_active` | `BOOLEAN NOT NULL DEFAULT TRUE` | Cờ biểu giá hiện hành |

- **Ràng buộc & Chỉ mục:**
  - `ck_utility_tariffs_type CHECK (utility_type IN ('ELECTRICITY', 'WATER'))`
  - `ck_utility_tariffs_tier CHECK (tier_order >= 1)`
  - `ck_utility_tariffs_from CHECK (from_value >= 0)`
  - `ck_utility_tariffs_range CHECK (to_value IS NULL OR to_value > from_value)`
  - `ck_utility_tariffs_price CHECK (unit_price > 0)`, `ck_utility_tariffs_vat CHECK (vat_rate >= 0)`, `ck_utility_tariffs_env CHECK (env_fee_rate >= 0)`
  - `ck_utility_tariffs_dates CHECK (effective_to IS NULL OR effective_to >= effective_from)`
  - `INDEX ix_utility_tariffs_lookup (utility_type, is_active, effective_from, tier_order)`

#### b) Bảng mới `utility_meter_readings` (Chỉ số công tơ theo kỳ & căn hộ)
| Cột | Kiểu dữ liệu | Ràng buộc / Ghi chú |
|---|---|---|
| `id` | `BIGINT NOT NULL AUTO_INCREMENT` | `PRIMARY KEY` |
| `fee_period_id` | `BIGINT NOT NULL` | `FK fk_utility_readings_period -> fee_periods(id)` |
| `apartment_id` | `BIGINT NOT NULL` | `FK fk_utility_readings_apartment -> apartments(id)` |
| `household_id` | `BIGINT NOT NULL` | `FK fk_utility_readings_household -> households(id)` |
| `utility_type` | `VARCHAR(20) NOT NULL` | `'ELECTRICITY'` hoặc `'WATER'` |
| `previous_reading` | `DECIMAL(12,2) NOT NULL` | Chỉ số cũ (`>= 0`) |
| `current_reading` | `DECIMAL(12,2) NOT NULL` | Chỉ số mới (`>= 0`) |
| `consumption` | `DECIMAL(12,2) NOT NULL` | Sản lượng tiêu thụ (`>= 0`) |
| `is_meter_reset` | `BOOLEAN NOT NULL DEFAULT FALSE` | Cờ thay công tơ mới |
| `note` | `VARCHAR(255) NULL` | Ghi chú |
| `recorded_by` | `BIGINT NULL` | `FK fk_utility_readings_user -> users(id)` |
| `recorded_at` | `TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` | Thời điểm ghi nhận |

- **Khóa, Ràng buộc & Chỉ mục:**
  - `CONSTRAINT uk_utility_reading_period_apt_type UNIQUE (fee_period_id, apartment_id, utility_type)` (mỗi căn hộ tối đa 1 chỉ số Điện và 1 chỉ số Nước trong cùng 1 kỳ thu).
  - `ck_utility_readings_type CHECK (utility_type IN ('ELECTRICITY', 'WATER'))`
  - `ck_utility_readings_prev`, `ck_utility_readings_curr`, `ck_utility_readings_cons` (`>= 0`)
  - `ck_utility_readings_meter`: `((is_meter_reset = TRUE AND consumption = current_reading) OR (is_meter_reset = FALSE AND current_reading >= previous_reading AND consumption = current_reading - previous_reading))`
  - `INDEX ix_utility_readings_household (household_id, fee_period_id)`, `INDEX ix_utility_readings_apt_type (apartment_id, utility_type, id)`.

#### c) Mở rộng bảng hiện có & Dữ liệu khởi tạo trong `V38`
1. **`fee_types`:** Mở rộng `calculation_method` thành `ENUM('BY_AREA', 'BY_VEHICLE', 'BY_METER')`, cập nhật `ck_fee_types_code_v38` / `ck_fee_types_method_v38` thêm `'ELECTRICITY'` và `'WATER'` (`BY_METER`), và seed 2 dòng `ELECTRICITY`, `WATER`.
2. **`invoices`:** Đổi `ck_invoices_total` (`> 0`) thành `ck_invoices_total_v38 CHECK (total_amount >= 0)`.
3. **`invoice_items`:** Thêm cột `tier_breakdown_json TEXT NULL`, cập nhật các `CHECK` (`ck_invoice_items_price_v38`, `ck_invoice_items_quantity_v38`, `ck_invoice_items_unit_v38`, `ck_invoice_items_amount_v38`) để cho phép `BY_METER` với `unit_snapshot IN ('VND/kWh', 'VND/m3')`, đơn giá hiệu dụng/sản lượng/thành tiền `>= 0`.
4. **Seed biểu giá & chỉ số mẫu:**
   - **Điện (`ELECTRICITY`, `VAT 8.00%`, `BVMT 0.00%`):** Bậc 1 (`0–50`: `1893`), Bậc 2 (`50–100`: `1956`), Bậc 3 (`100–200`: `2271`), Bậc 4 (`200–300`: `2860`), Bậc 5 (`300–400`: `3197`), Bậc 6 (`400–NULL`: `3302`).
   - **Nước (`WATER`, `VAT 5.00%`, `BVMT 10.00%`):** Bậc 1 (`0–10`: `8500`), Bậc 2 (`10–20`: `9900`), Bậc 3 (`20–30`: `16000`), Bậc 4 (`30–NULL`: `27000`).
   - Với database đang có sẵn dữ liệu, `V38` tự chèn chỉ số mẫu (`155 kWh` điện, `16 m³` nước) vào kỳ `CLOSED` gần nhất để khi tải Excel mẫu ở kỳ mới đã có sẵn `Chỉ số cũ`.

### 1.2. Migration [`V39__flexible_fee_periods.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V39__flexible_fee_periods.sql) — Tách đợt thu riêng & Phí theo hộ (`BY_HOUSEHOLD`)
1. **`fee_periods`:**
   - Thêm `period_type ENUM('MONTHLY_GENERAL', 'UTILITY', 'SPECIAL') NOT NULL DEFAULT 'MONTHLY_GENERAL'`.
   - Thêm cột sinh tự động `monthly_general_key VARCHAR(16) GENERATED ALWAYS AS (CASE WHEN period_type = 'MONTHLY_GENERAL' THEN CONCAT(year, '-', month) ELSE NULL END) STORED`.
   - Gỡ index `uk_fee_periods_year_month`, thay bằng `CONSTRAINT uk_fee_periods_monthly_general UNIQUE (monthly_general_key)` (giữ mỗi tháng tối đa 1 đợt thu tổng hợp, nhưng cho phép mở nhiều đợt `UTILITY` và `SPECIAL` trong cùng tháng/năm) và thêm `INDEX ix_fee_periods_type_month (period_type, year, month)`.
2. **`fee_types`:**
   - Mở rộng `calculation_method` thêm `'BY_HOUSEHOLD'`.
   - Cập nhật `ck_fee_types_code_v39` & `ck_fee_types_method_v39`: bổ sung `'INTERNET'`, `'MAINTENANCE'`, `'EXTRA_FEE'` với `calculation_method IN ('BY_HOUSEHOLD', 'BY_AREA')`.
   - Seed `INTERNET` (`Phí Internet / Wifi`, `BY_HOUSEHOLD`) và `MAINTENANCE` (`Phí bảo trì chung cư`, `BY_HOUSEHOLD`).
3. **`period_fee_items`:** Cập nhật `ck_period_fee_items_unit_v39 CHECK (unit IN ('VND/M2/MONTH', 'VND/VEHICLE/MONTH', 'VND/HOUSEHOLD'))`.
4. **`invoice_items`:** Mở rộng `calculation_method_snapshot` thêm `'BY_HOUSEHOLD'` và cập nhật bộ 4 ràng buộc `ck_invoice_items_*_v39` (cho phép `BY_HOUSEHOLD` có `unit_snapshot = 'VND/HOUSEHOLD'`, `quantity_snapshot = 1.00`, `amount = ROUND(COALESCE(quantity_snapshot, area_snapshot) * unit_price_snapshot, 0)`).

### 1.3. Migration [`V40__adhoc_period_fee_items.sql`](file:///d:/residential-management-system-main/backend/src/main/resources/db/migration/V40__adhoc_period_fee_items.sql) — Đặt tên khoản thu riêng cho đợt thu đột xuất
1. **`period_fee_items`:** Thêm cột `custom_name VARCHAR(120) NULL` để mỗi đợt `SPECIAL` ghi đè tên khoản thu hiển thị trên dòng hóa đơn (`PeriodFeeItem.getEffectiveFeeName()`).
2. **`fee_types`:** Seed mã `EXTRA_FEE` (`Khoản thu đột xuất`, `BY_HOUSEHOLD`).

---

## 2. Luồng nghiệp vụ & Công thức tính Điện – Nước (`modules/utility`)

### 2.1. Quản lý biểu giá & Engine tính bậc thang (`UtilityTariffService`, `UtilityCalculationService`)
- **Cấu hình & kiểm tra liên tục (`UtilityTariffService.update`):**
  - Chỉ `Role.ADMIN` được cập nhật (`403 FORBIDDEN` với `STAFF`/`RESIDENT`).
  - Kiểm tra `vatRate` và `envFeeRate` trong `[0, 100]`.
  - Bậc 1 bắt buộc `fromValue = 0`, mọi bậc `unitPrice > 0`, các bậc nối tiếp nhau không đứt quãng/chồng lấn (`tiers[i].fromValue == tiers[i-1].toValue`), `toValue > fromValue` ở các bậc trung gian và bậc cuối bắt buộc `toValue == null` (không giới hạn).
  - Khi lưu: vô hiệu hóa toàn bộ các bậc cũ đang hoạt động (`is_active = FALSE`, `effective_to = today`) và tạo bộ bậc mới (`is_active = TRUE`, `effective_from = today`).
- **Truy vấn bậc áp dụng (`UtilityCalculationService.activeTiers`):**
  - Tìm các bậc `is_active = TRUE` thỏa `effective_from <= effectiveDate AND (effective_to IS NULL OR effective_to >= effectiveDate)`; nếu chưa khớp khoảng ngày thì fallback sang `findByUtilityTypeAndActiveTrueOrderByTierOrderAscIdAsc`. Nếu vẫn rỗng ném `409 UTILITY_TARIFF_MISSING`.
- **Công thức tính & Làm tròn (`UtilityCalculationService.calculate`):**
  - Chuẩn hóa `previousReading` và `currentReading` về `scale = 2` (`RoundingMode.HALF_UP`).
  - Sản lượng tiêu thụ:
    $$Q = \begin{cases} \text{currentReading} & \text{nếu } \text{isMeterReset} = \text{true} \\ \text{currentReading} - \text{previousReading} & \text{nếu } \text{isMeterReset} = \text{false} \end{cases}$$
    Nếu $Q < 0$ → ném `422 UTILITY_NEGATIVE_CONSUMPTION`.
  - Phân bổ từng bậc $i$ theo thứ tự `tierOrder ASC`:
    - Nếu `toValue == null`: $q_i = Q_{\text{còn lại}}$; ngược lại $q_i = \min(Q_{\text{còn lại}},\ \text{toValue}_i - \text{fromValue}_i)$, làm tròn `scale = 2` (`HALF_UP`).
    - Thành tiền bậc $i$: $\text{amount}_i = \text{ROUND}_{\text{HALF\_UP}}(q_i \times \text{unitPrice}_i,\ 0)$.
  - Tổng hợp thuế, phí và tổng thanh toán (làm tròn `HALF_UP` về đồng nguyên `scale = 0`):
    - $\text{subtotal} = \sum \text{amount}_i$
    - $\text{envFeeAmount} = \text{ROUND}_{\text{HALF\_UP}}(\text{subtotal} \times \text{envFeeRate} / 100,\ 0)$
    - $\text{vatAmount} = \text{ROUND}_{\text{HALF\_UP}}(\text{subtotal} \times \text{vatRate} / 100,\ 0)$
    - $\text{totalAmount} = \text{subtotal} + \text{envFeeAmount} + \text{vatAmount}$
  - *Kiểm chứng bằng số liệu từ `UtilityBillingIntegrationTest`:* Điện $100 \to 255\text{ kWh}$ ($Q = 155$): $50 \times 1893 + 50 \times 1956 + 55 \times 2271 = 317.355$, VAT $8\% = 25.388$, tổng $= 342.743\text{ đ}$. Nước $10 \to 35\text{ m}^3$ ($Q = 25$): $10 \times 8500 + 10 \times 9900 + 5 \times 16000 = 264.000$, BVMT $10\% = 26.400$, VAT $5\% = 13.200$, tổng $= 303.600\text{ đ}$.
- **Lưu Snapshot vào Hóa đơn & Phiếu thu:**
  - `UtilityMeterReadingService.upsertUtilityInvoiceItem` tạo/cập nhật dòng `InvoiceItem` (`calculationMethodSnapshot = BY_METER`):
    - `unitSnapshot`: `'VND/kWh'` hoặc `'VND/m3'`.
    - `quantitySnapshot`: sản lượng $Q$ (`scale = 2`).
    - `unitPriceSnapshot`: đơn giá bình quân hiệu dụng $\text{ROUND}_{\text{HALF\_UP}}(\text{totalAmount} / Q,\ 2)$ (hoặc `0.00` nếu $Q = 0$).
    - `amount`: `totalAmount` (`scale = 0`).
    - `tierBreakdownJson`: chuỗi JSON đầy đủ của DTO `UtilityTierBreakdown` (`previousReading`, `currentReading`, `consumption`, `isMeterReset`, `tiers[]`, `subtotal`, `vatRate`, `vatAmount`, `envFeeRate`, `envFeeAmount`, `totalAmount`).
  - Khi thanh toán hóa đơn (`CASH` hoặc `QR` qua `PaymentCompletionService.complete`), `ReceiptItemSnapshot` lấy `quantitySnapshot`, `unitPriceSnapshot`, `amount` đưa vào `receipts.items_snapshot` và giữ nguyên thông số sau mọi thay đổi biểu giá về sau.

### 2.2. Quy trình nhập chỉ số (Excel 2 bước `preview` → `confirm` & API thủ công)
- **Giao diện Frontend vs API Backend:**
  - **Backend** mở API `POST /api/fee-periods/{periodId}/utility-readings/confirm` nhận payload JSON `ConfirmUtilityReadingsRequest` (cho phép gọi trực tiếp qua REST/test để nhập hoặc cập nhật hàng loạt chỉ số mà không cần qua file Excel).
  - **Frontend** (`PeriodUtilityReadingsSection.tsx`) chỉ triển khai **luồng nhập từ file Excel 9 cột** (không có form gõ trực tiếp chỉ số từng căn trên bảng UI), kết hợp file mẫu sẵn [`docs/mau_nhap_dien_nuoc_test.xlsx`](file:///d:/residential-management-system-main/docs/mau_nhap_dien_nuoc_test.xlsx):
    1. **Tải file mẫu (`GET /template`):** Xuất file `.xlsx` 9 cột (`Mã căn | Chủ hộ hiện tại | Chỉ số điện cũ | Chỉ số điện mới | Thay đồng hồ điện (0/1) | Chỉ số nước cũ | Chỉ số nước mới | Thay đồng hồ nước (0/1) | Ghi chú`), liệt kê các hộ đang cư trú (`move_out_date IS NULL`) sắp theo mã căn và tự điền `Chỉ số cũ` từ `current_reading` của kỳ gần nhất trước đó (`year * 12 + month < currentPeriod`, hoặc khác `periodId` trong cùng tháng nếu đã có).
    2. **Xem trước & Kiểm tra (`POST /preview`):** Đọc `.xlsx` hoàn toàn trong bộ nhớ trong transaction `readOnly = true` (không ghi DB). Validate header 9 cột (chuẩn hóa NFC, bỏ phân biệt hoa thường/khoảng trắng thừa), số không âm (tối đa 12 chữ số, làm tròn `HALF_UP` nếu `> 2` số lẻ khi đọc Excel), cờ `0/1`, trùng mã căn, căn không tồn tại, hóa đơn đã `PAID`. Trả về `errors[]`, `warnings[]` (cảnh báo sản lượng `= 0` hoặc tăng `> 300%` so với kỳ trước) và `previewRows[]`.
    3. **Xác nhận lưu hàng loạt (`POST /confirm`):** Khóa `FeePeriod` (`PESSIMISTIC_WRITE`), validate lại toàn bộ quy tắc đầu vào (không tin payload client), lấy biểu giá hiện hành ngày hiện tại (`Asia/Ho_Chi_Minh`), upsert `utility_meter_readings`, upsert 2 dòng `ELECTRICITY`/`WATER` vào `invoice_items`, tạo hóa đơn `UNPAID` mới nếu chưa có hoặc cập nhật `total_amount` trên hóa đơn `UNPAID` hiện có (giữ nguyên các khoản `BY_AREA`, `BY_VEHICLE`, `BY_HOUSEHOLD` đã có). Hỗ trợ nhập trước hoặc sau khi `start` đợt thu `MONTHLY_GENERAL` và `UTILITY` (chỉ chặn với `SPECIAL`).

### 2.3. Cách xử lý các ca biên trong mã nguồn thực tế
| Ca biên | Hành vi thực tế trong code |
|---|---|
| **`newIndex < oldIndex`** | - **Nếu `isMeterReset = false` (cột thay đồng hồ = `0`/trống):** `/preview` thêm lỗi chặn tại dòng Excel (`Chỉ số ... mới nhỏ hơn chỉ số cũ khi chưa bật thay đồng hồ (1)`) và khóa nút lưu; `/confirm` trả `400 VALIDATION_FAILED` (`QueryUtils.invalid`); `UtilityCalculationService` cũng chặn lớp thứ 2 bằng `422 UTILITY_NEGATIVE_CONSUMPTION`; DB chặn bằng `ck_utility_readings_meter`.<br>- **Nếu `isMeterReset = true` (cột thay đồng hồ = `1`):** Cho phép `currentReading < previousReading`, tính `consumption = currentReading` (bỏ qua chỉ số cũ). |
| **Căn hộ chưa nhập chỉ số khi bắt đầu đợt thu (`start`)** | - **Đợt `UTILITY`:** `FeePeriodPricingService.lockForIssuance` chỉ kiểm tra `readings.countByFeePeriodId(id) == 0` → trả `422 UTILITY_READINGS_EMPTY`. Nếu đã nhập được ít nhất 1 căn hộ thì hệ thống cho phép `start`; các căn hộ chưa nhập chỉ số sẽ **không** có hóa đơn điện nước tại lúc `start`, nhưng vẫn có thể import bổ sung vào `/confirm` trong khi đợt còn `OPEN`.<br>- **Đợt `MONTHLY_GENERAL`:** `InvoiceCalculationService` bỏ qua các `FeeType` có `calculationMethod = BY_METER`, nên phát hành bình thường các khoản `BY_AREA`/`BY_VEHICLE`; các dòng Điện – Nước có thể nhập trước hoặc sau `start` và được gộp chung vào hóa đơn `UNPAID` của hộ. |
| **Căn hộ trống (`vacant`)** | - `/template` chỉ liệt kê các hộ đang `move_out_date IS NULL` (không xuất căn trống).<br>- Khi upload `/preview` hoặc `/confirm` mà file có mã căn đang trống: `UtilityMeterReadingService.resolveHouseholdForPeriod` vẫn thử tìm hộ từng cư trú giao với tháng `(year, month)` của đợt thu (`!moveInDate.isAfter(end) && (moveOutDate == null || !moveOutDate.isBefore(start))`, ưu tiên hộ `moveInDate` lớn nhất). Nếu cả hiện tại lẫn trong tháng đều không có hộ → `/preview` báo lỗi dòng `"Căn hộ ... chưa có hộ cư trú để lập hóa đơn"`, `/confirm` trả `409 HOUSEHOLD_NOT_FOUND`. Nếu hộ tồn tại nhưng thiếu thông tin chủ hộ → trả `409 HOUSEHOLD_HEAD_MISSING`. |
| **Nhiều hộ cư trú trong cùng 1 tháng (`billing_version = 2` / `commonPayer`)** | - Bảng `utility_meter_readings` có `UNIQUE (fee_period_id, apartment_id, utility_type)` nên **mỗi căn hộ chỉ lưu 1 cặp chỉ số Điện/Nước và gắn vào 1 hộ duy nhất trong mỗi đợt thu** (không tách chỉ số giữa kỳ khi đổi hộ, không đọc `fee_period_payer_choices` / `commonPayer`).<br>- Khi `/confirm` tìm các `Invoice` hiện có của căn hộ trong kỳ (`SELECT inv FROM Invoice inv WHERE inv.apartment.id = :aid AND inv.feePeriod.id = :pid ORDER BY inv.id ASC`): nếu có hóa đơn `PAID` → chặn toàn bộ (`409 INVOICE_ALREADY_PAID`); nếu có hóa đơn `UNPAID` → gộp vào `aptInvoices.get(0)`; nếu chưa có hóa đơn → dùng `resolveHouseholdForPeriod` (ưu tiên hộ đang cư trú, sau đó tới hộ sau cùng trong tháng). |

---

## 3. Đợt thu linh hoạt (`V39`–`V40`, `FeePeriodType`)

1. **Phân loại đợt thu (`FeePeriodType`):**
   - `MONTHLY_GENERAL` (*Đợt thu cố định hàng tháng*): Mặc định gợi ý tháng trước (`previous month`); giữ quy tắc tối đa **1 đợt/tháng/năm** qua `uk_fee_periods_monthly_general`. Với `billing_version = 2`, `dueDate` bắt buộc **sau ngày cuối tháng sử dụng dịch vụ** (`YearMonth.atEndOfMonth()`), và `start` chỉ thực hiện được sau khi tháng sử dụng dịch vụ đã kết thúc (`SERVICE_MONTH_NOT_ENDED`). Khi `start`, bắt buộc có đủ `SERVICE` và `MANAGEMENT` (`FEE_PERIOD_PRICING_INCOMPLETE`).
   - `UTILITY` (*Đợt thu Điện – Nước bậc thang*): Cho phép tạo nhiều đợt trong cùng `(year, month)` miễn khác `name` (`FEE_PERIOD_NAME_EXISTS`); **không** ép `dueDate` phải sang tháng sau và **không** bị chặn `SERVICE_MONTH_NOT_ENDED` (cho phép thu ngay trong tháng). Chặn thêm khoản phí cố định vào `period_fee_items`, chỉ cần có ít nhất 1 dòng `utility_meter_readings` để `start`.
   - `SPECIAL` (*Đợt thu riêng / Đột xuất*): Mặc định gợi ý tháng hiện tại, không ép `dueDate` sang tháng sau hay hết tháng; hỗ trợ cấu hình 1 hoặc nhiều khoản phí `BY_HOUSEHOLD` / `BY_AREA` / `BY_VEHICLE` (tối thiểu 1 khoản phí để `start`), hoặc nhập trực tiếp `adhocAmount` khi tạo đợt thu để tự động gắn `EXTRA_FEE` (`VND/HOUSEHOLD`) với `customName` bằng tên đợt thu (`V40`). Chặn gọi API chỉ số điện nước (`UTILITY_NOT_SUPPORTED_IN_SPECIAL_PERIOD`).
2. **Phối hợp cùng tháng:** Cùng một tháng `MM/YYYY` có thể tồn tại song song: `1` đợt `MONTHLY_GENERAL` + `N` đợt `UTILITY` + `M` đợt `SPECIAL`. Mỗi đợt tạo hóa đơn riêng cho từng hộ (`uk_invoices_household_period(household_id, fee_period_id)`) và mã thanh toán SePay riêng `BM{feePeriodId}H{householdId}`.
3. **Cách tính khoản phí `BY_HOUSEHOLD`:** Chỉ tính `1.00 × unitPrice` trên hóa đơn của `commonPayer` (khi căn có nhiều hộ ở trong tháng), tránh thu trùng phí Internet/Bảo trì/Đột xuất lên cả hộ cũ lẫn hộ mới.

---

## 4. REST API & Phân quyền (`V38`–`V40`)

| Controller & Method / URL | Tham số / DTO | Response chính | Mã lỗi HTTP tiêu biểu | Vai trò được phép |
|---|---|---|---|---|
| **UtilityTariffController**<br>`GET /api/utility-tariffs` | — | `List<UtilityTariffResponse>` (Điện & Nước, VAT, BVMT, danh sách `tiers`) | `401` | `ADMIN`, `STAFF`, `RESIDENT` |
| **UtilityTariffController**<br>`PUT /api/utility-tariffs/{utilityType}` | Path `utilityType` (`ELECTRICITY`/`WATER`)<br>Body `UpdateUtilityTariffsRequest` (`vatRate`, `envFeeRate`, `tiers[]`) | `UtilityTariffResponse` | `400` (bậc đứt quãng/chồng/khác 0), `401`, `403` | Chỉ `ADMIN` |
| **UtilityReadingController**<br>`GET /api/fee-periods/{periodId}/utility-readings` | Path `periodId` | `List<UtilityReadingRowResponse>` (gồm `breakdown`, `invoiceStatus`, `totalAmount`) | `401`, `403`, `404` | `ADMIN`, `STAFF` |
| **UtilityReadingController**<br>`GET /api/fee-periods/{periodId}/utility-readings/template` | Path `periodId` | File nhị phân `.xlsx` (9 cột, điền sẵn chỉ số cũ) | `401`, `403`, `404` | `ADMIN`, `STAFF` |
| **UtilityReadingController**<br>`POST /api/fee-periods/{periodId}/utility-readings/preview` | `MultipartFile file` (`multipart/form-data`) | `UtilityPreviewResponse` (`valid`, `errors[]`, `warnings[]`, `previewRows[]`) | `400` (file rỗng), `401`, `403`, `404`, `409` (`FEE_PERIOD_CLOSED`, `UTILITY_NOT_SUPPORTED_IN_SPECIAL_PERIOD`, `UTILITY_TARIFF_MISSING`) | `ADMIN`, `STAFF` |
| **UtilityReadingController**<br>`POST /api/fee-periods/{periodId}/utility-readings/confirm` | Body `ConfirmUtilityReadingsRequest` (`rows[]` gồm chỉ số cũ/mới, cờ `MeterReset`, `note`) | `ConfirmUtilityReadingsResponse` (`savedApartments`, `createdInvoices`, `updatedInvoices`, `readings[]`) | `400` (`VALIDATION_FAILED`), `401`, `403`, `404`, `409` (`FEE_PERIOD_CLOSED`, `INVOICE_ALREADY_PAID`, `HOUSEHOLD_NOT_FOUND`, `HOUSEHOLD_HEAD_MISSING`, `UTILITY_NOT_SUPPORTED_IN_SPECIAL_PERIOD`), `422` (`UTILITY_NEGATIVE_CONSUMPTION`) | `ADMIN`, `STAFF` |
| **FeePeriodController (cập nhật)**<br>`GET /api/fee-periods` | Thêm query `periodType` (`MONTHLY_GENERAL`/`UTILITY`/`SPECIAL`) | `PageResponse<FeePeriodResponse>` (thêm `periodType`, `feeItemCount`, `utilityReadingCount`) | `400`, `401`, `403` | `ADMIN`, `STAFF` |
| **FeePeriodController (cập nhật)**<br>`POST /api/fee-periods` | `CreateFeePeriodRequest` (thêm `periodType`, `adhocAmount`) | `201 Created` + `FeePeriodResponse` | `400`, `409` (`FEE_PERIOD_EXISTS`, `FEE_PERIOD_NAME_EXISTS`) | `ADMIN`, `STAFF` |
| **FeePeriodController (cập nhật)**<br>`POST /api/fee-periods/{id}/items`<br>`PUT /api/fee-periods/{id}/items/{feeTypeId}` | `AddPeriodFeeItemRequest` / `UpdatePeriodFeeItemRequest` (thêm `customName`) | `PeriodFeeItemResponse` (thêm `feeName` đã resolve `customName`, `customName`) | `400` (gắn phí cố định vào `UTILITY` hoặc `BY_METER` hoặc `customName` ngoài `SPECIAL`), `409` (`FEE_PERIOD_STARTED`, `PERIOD_FEE_ITEM_EXISTS`) | `ADMIN`, `STAFF` |
| **FeePeriodController (cập nhật)**<br>`POST /api/fee-periods/{id}/start` | `StartFeePeriodRequest` | `StartFeePeriodResponse` | `409` (`SERVICE_MONTH_NOT_ENDED`, `FEE_PERIOD_PAUSED`, `MONTHLY_COMMON_PAYER_REQUIRED`), `422` (`UTILITY_READINGS_EMPTY`, `FEE_PERIOD_PRICING_EMPTY`, `FEE_PERIOD_PRICING_INCOMPLETE`) | `ADMIN`, `STAFF` |
| **FeeTypeController (cập nhật)**<br>`GET /api/fee-types`, `POST /api/fee-types` | `code` mở rộng thêm `INTERNET`, `MAINTENANCE`, `EXTRA_FEE` (lọc thêm `ELECTRICITY`, `WATER`) | `FeeTypeResponse` | `400`, `409` | `ADMIN`, `STAFF` |
| **InvoiceController / BillingController**<br>`GET /api/invoices/{id}`, `GET /api/billing/invoices/{id}`, `GET /qr` | Path `id` | `InvoiceResponse` có `items[].tierBreakdown`; `/qr` dùng đúng `totalAmount` mới | `401`, `403`, `404` | `ADMIN`, `STAFF`, `RESIDENT` (khóa theo hộ) |

---

## 5. Giao diện Frontend & Kiểm thử tự động

### 5.1. Giao diện Frontend mới & cập nhật
1. **Biểu giá Điện & Nước ([`UtilityTariffsPage.tsx`](file:///d:/residential-management-system-main/frontend/src/features/utility/UtilityTariffsPage.tsx) — route `/utility-tariffs`):**
   - Hiển thị 2 bảng bậc thang Điện & Nước kèm badge `AppIcon`, đơn vị, % VAT, % BVMT và ngày hiệu lực; riêng `ADMIN` mở được modal chỉnh sửa, thêm/xóa bậc tự giữ tính nối tiếp `toValue → fromValue` của bậc kế tiếp.
2. **Quản lý chỉ số trong Chi tiết đợt thu ([`PeriodUtilityReadingsSection.tsx`](file:///d:/residential-management-system-main/frontend/src/features/utility/PeriodUtilityReadingsSection.tsx) & [`FeePeriodDetailPage.tsx`](file:///d:/residential-management-system-main/frontend/src/features/fees/pages/FeePeriodDetailPage.tsx)):**
   - Hiển thị khi `periodType === 'UTILITY'` hoặc đợt `MONTHLY_GENERAL` đã có chỉ số.
   - Cung cấp thanh công cụ tìm kiếm căn hộ/chủ hộ, lọc loại công tơ (`ELECTRICITY`/`WATER`), nút **Tải file Excel mẫu**, nút **Nhập Excel** mở modal 2 bước (hiển thị danh sách lỗi đỏ từng dòng Excel, cảnh báo vàng, 4 thẻ KPI tổng hợp, bảng xem trước và nút xác nhận lưu), cùng nút **Xem bậc thang** trên từng dòng.
3. **Xem chi tiết bậc thang trên Hóa đơn ([`UtilityTierBreakdownModal.tsx`](file:///d:/residential-management-system-main/frontend/src/features/utility/UtilityTierBreakdownModal.tsx)):**
   - Tích hợp vào cả phía Quản lý ([`UnifiedInvoicesPage.tsx`](file:///d:/residential-management-system-main/frontend/src/features/billing/UnifiedInvoicesPage.tsx)) và Cư dân ([`MyInvoicesPage.tsx`](file:///d:/residential-management-system-main/frontend/src/features/billing/MyInvoicesPage.tsx)), trình bày chỉ số cũ/mới, sản lượng, huy hiệu `Thay công tơ`, bảng chia từng bậc, tiền trước thuế, phí BVMT, VAT và tổng cộng.
4. **Tạo & Cấu hình đợt thu linh hoạt ([`FeePeriodsPage.tsx`](file:///d:/residential-management-system-main/frontend/src/features/fees/pages/FeePeriodsPage.tsx), [`FeePeriodEditor.tsx`](file:///d:/residential-management-system-main/frontend/src/features/fees/components/FeePeriodEditor.tsx), [`PeriodPriceEditor.tsx`](file:///d:/residential-management-system-main/frontend/src/features/fees/components/PeriodPriceEditor.tsx), [`FeeTypeEditor.tsx`](file:///d:/residential-management-system-main/frontend/src/features/fees/components/FeeTypeEditor.tsx)):**
   - Chọn `periodType` (`MONTHLY_GENERAL` / `UTILITY` / `SPECIAL`); khi chọn `SPECIAL` cho phép nhập tên tùy ý và ô **Số tiền thu mỗi hộ (tùy chọn)** (`adhocAmount`), đồng thời `PeriodPriceEditor` cho phép nhập/sửa `Tên khoản thu trong đợt` (`customName`).

### 5.2. Kiểm thử tích hợp & Schema ([`UtilityBillingIntegrationTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/UtilityBillingIntegrationTest.java) & [`SchemaResourceTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/SchemaResourceTest.java))
`UtilityBillingIntegrationTest.java` gồm **6 test method** chạy trên MySQL thật (`bluemoon_test`), bao phủ các ca:
1. `tierCalculationIsExactWithVatAndEnvFee`: Kiểm chứng công thức bậc thang Điện `155 kWh` (`342.743 đ`), Nước `25 m³` (`303.600 đ`, có BVMT `10%` + VAT `5%`) và trường hợp `consumption = 0` (`totalAmount = 0`, `tiers = []`).
2. `tariffEndpointsEnforceRoleAuthorizationAndContinuousRanges`: Kiểm chứng anonymous `401`, `RESIDENT` xem được `200`, `STAFF` sửa bị `403`, payload bậc đứt quãng (`0–50`, `60–NULL`) bị `400`, `ADMIN` cập nhật thành công `200`.
3. `excelTemplatePreviewConfirmIntegratesWithInvoiceQrReceiptAndPaidLock`: Kiểm chứng trọn luồng tải Excel mẫu tự điền chỉ số kỳ trước (`110`, `15`) → `/preview` lỗi dòng (`new < old` không bật reset, căn trống, mã căn không tồn tại) → `/preview` cảnh báo tăng đột biến `> 300%` (`610 - 110 = 500 kWh`) → `/confirm` gộp vào hóa đơn `UNPAID` hiện có (`960.000 + 342.743 + 303.600 = 1.606.343`) → API `/my`, `/qr` và `/api/invoices/{id}` trả đúng `totalAmount` và `tierBreakdown` → thu qua SePay xong thì `/confirm` lại bị khóa `409 INVOICE_ALREADY_PAID`.
4. `meterResetAndEarlyImportBeforeStartMergeCleanly`: Kiểm chứng trường hợp thay công tơ (`9980 → 25`, `electricityMeterReset = true`, tính `25 kWh`) khi import trước khi bấm `start`, sau đó gọi `collection.start(...)` gộp đủ 4 dòng khoản phí (`SERVICE`, `MANAGEMENT`, `ELECTRICITY`, `WATER`) trên cùng 1 hóa đơn.
5. `previewRunsCleanlyInRealReadOnlyTransaction`: Chạy ngoài transaction test (`Propagation.NOT_SUPPORTED`) xác nhận `/preview` chạy sạch trong `@Transactional(readOnly = true)` thực tế (`404 FEE_PERIOD_NOT_FOUND` khi ID không tồn tại).
6. `separateUtilityAndSpecialPeriodsCoexistWithMonthlyPeriodAndSupportFixedHouseholdFees`: Kiểm chứng cùng 1 tháng tồn tại song song `MONTHLY_GENERAL` (chặn tạo `MONTHLY_GENERAL` thứ 2 `409 FEE_PERIOD_EXISTS`), `UTILITY` (thu ngay trong tháng, khởi động không cần `SERVICE`/`MANAGEMENT`), `SPECIAL` với `INTERNET` (`BY_HOUSEHOLD` `200.000 đ`) và `SPECIAL` truyền `adhocAmount = 350.000` tự gắn `EXTRA_FEE` kèm `fee_name_snapshot` đúng tên đợt thu.
- Ngoài ra, [`SchemaResourceTest.java`](file:///d:/residential-management-system-main/backend/src/test/java/com/bluemoon/SchemaResourceTest.java) đối chiếu byte-to-byte [`database/database.sql`](file:///d:/residential-management-system-main/database/database.sql) với resource đóng gói `/db/migration/B40__database.sql`.

---

## 6. Kiểm tra chéo & Các điểm lệch / Ca biên cần lưu ý

Trong quá trình đối chiếu trực tiếp mã nguồn, migration `V38–V40`, [`database/database.sql`](file:///d:/residential-management-system-main/database/database.sql) và [`docs/API.md`](file:///d:/residential-management-system-main/docs/API.md), các điểm lệch và ca biên sau đã được ghi nhận rõ để xử lý khi hoàn thiện tài liệu hoặc vá sâu thêm:

1. **`docs/API.md` (và tài liệu cũ) chưa cập nhật `V38`–`V40`:**
   - Mã nguồn hiện tại đã ở **`V40` / `B40`** (vượt mốc `V39` 1 phiên bản để hỗ trợ `custom_name` và `EXTRA_FEE`), nhưng [`docs/API.md`](file:///d:/residential-management-system-main/docs/API.md) hiện vẫn dừng ở mốc `V36/V37` — chưa bổ sung tài liệu cho `/api/utility-tariffs`, `/api/fee-periods/{periodId}/utility-readings/*`, tham số `periodType`/`adhocAmount`/`customName`, nhóm `/api/reports/*`, `/api/dashboard`, `/api/invoice-statistics/cash-flow` và `/api/users/{id}/admin-reset-password`.
2. **Ca biên hóa đơn Điện – Nước `0 đ` bị kẹt ở trạng thái `UNPAID`:**
   - Nếu cả điện và nước của một hộ đều có sản lượng tiêu thụ bằng `0` (`previousReading == currentReading`), `UtilityCalculationService` tính `totalAmount = 0`. Ràng buộc `V38`/`V39` (`ck_invoices_total_v38` và `ck_invoice_items_amount_v39`) cho phép lưu hóa đơn `UNPAID` có `total_amount = 0`. Tuy nhiên, `PaymentCompletionService.validate` bắt buộc `amount > 0` (`409 PAYMENT_INVALID`) và bảng `receipts` có `chk_receipts_amount CHECK (amount > 0)`, dẫn tới hóa đơn `0 đ` **không thể thanh toán tiền mặt hay QR** để chuyển thành `PAID`. Cần cân nhắc tự đánh dấu `PAID` (không tạo phiếu thu) hoặc chặn lập hóa đơn `0 đ` khi cả điện và nước bằng `0`.
3. **Trường hợp `MONTHLY_GENERAL` có >= 2 hộ trong tháng và import Điện – Nước sau khi `start`:**
   - Khi một đợt `MONTHLY_GENERAL` (`billing_version = 2`) đã bấm `start` và sinh sẵn 2 hóa đơn cho cùng 1 căn hộ (ví dụ hóa đơn #1 của hộ cũ chịu phí gửi xe, hóa đơn #2 của hộ mới được chọn làm `commonPayer`), hàm `UtilityMeterReadingService.confirm` (dòng 532–546) truy vấn `ORDER BY inv.id ASC` và chọn `aptInvoices.get(0)` thay vì đối chiếu `PeriodPayerChoiceService.commonPayer`. Điều này có thể gán tiền điện nước vào hóa đơn #1 (hộ cũ) nếu import sau khi `start`. (Hiện tại dùng đợt `UTILITY` tách riêng hoặc import trước khi `start` sẽ không gặp lỗi này).
4. **Đợt `UTILITY` cho phép `start` khi mới nhập một phần căn hộ & thiếu thông báo bù cho căn nhập sau:**
   - `FeePeriodPricingService.lockForIssuance` chỉ kiểm tra `readings.countByFeePeriodId(id) == 0` mà chưa kiểm tra đủ số căn hộ đang cư trú. Nếu quản trị viên mới nhập 1 vài căn đã bấm `Bắt đầu thu phí`, các căn nhập bổ sung sau đó qua `/confirm` vẫn tạo được hóa đơn `UNPAID`, nhưng vì `fee_period_start_results` đã chốt nên hệ thống không tự ghi thêm `payment_notifications` hay gửi email thông báo phát hành cho các hóa đơn nhập muộn này.
5. **Khác biệt giữa UI / API `/confirm` và hành vi `updateItem`:**
   - `PeriodUtilityReadingsSection.tsx` hiện chỉ cho nhập chỉ số qua Excel (chưa có form nhập/sửa tay từng căn trực tiếp trên giao diện), trong khi API `POST /confirm` cho phép truyền JSON trực tiếp và tự làm tròn `HALF_UP(2)` các số nhiều chữ số thập phân ở `UtilityCalculationService` (thay vì từ chối `> 2` số lẻ như `parseReading` ở `/preview`).
   - Tại `FeePeriodService.updateItem` (`PUT /api/fee-periods/{id}/items/{feeTypeId}`), nếu client gọi API chỉ truyền `unitPrice` mà bỏ trống `customName = null`, hàm `item.updateDetails(price, null)` sẽ xóa `customName` trước đó (giao diện `PeriodPriceEditor` luôn gửi kèm `customName` nên không bị ảnh hưởng).
6. **Mã trùng lặp legacy giữa `modules/billing` vs `modules/invoice` và dead code Frontend `features/invoices/pages/`:**
   - Vẫn còn tồn tại song song DTO/Controller `/api/invoices` với `/api/billing/invoices` và các file trang không còn dùng ở `frontend/src/features/invoices/pages/` (chi tiết lộ trình dọn dẹp đã tổng hợp tại [`update_for_report.md`](file:///d:/residential-management-system-main/update_for_report.md)).
