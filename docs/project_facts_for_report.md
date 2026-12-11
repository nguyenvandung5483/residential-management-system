# Tài liệu Phân tích Kỹ thuật Hệ thống BlueMoon (Fact Sheet)

> Tài liệu này được đối chiếu trực tiếp từ mã nguồn thực tế trong `backend/`, `frontend/` và `database/` tại mốc commit mới nhất trên nhánh làm việc (**Flyway `V1`–`V40` / Baseline `B40__database.sql`**), phục vụ viết báo cáo đồ án và kiểm tra kiến trúc hệ thống.

---

## 1. Công nghệ & Kiến trúc thực tế

### 1.1. Backend (`backend/pom.xml`)
- **Ngôn ngữ & Runtime:** Java `17` (`<java.version>17</java.version>`), build bằng Maven Wrapper (`mvnw.cmd`).
- **Framework nền tảng:** Spring Boot `3.5.16` (`spring-boot-starter-parent`), cấu hình giới hạn heap chạy/test trong Maven `-Xms32m -Xmx256m`.
- **Các thư viện/starter chính trong [`backend/pom.xml`](file:///d:/residential-management-system-main/backend/pom.xml):**
  - `spring-boot-starter-web`: REST API (Spring MVC, Jackson, Tomcat nhúng).
  - `spring-boot-starter-validation`: Jakarta Bean Validation (`@Valid`, `@NotNull`, `@DecimalMin`, `@Digits`, `@Pattern`, `@Size`...).
  - `spring-boot-starter-security`: Xác thực & phân quyền HTTP session (`HttpSessionSecurityContextRepository`, `BCryptPasswordEncoder`, bảo vệ CSRF bằng `HttpSessionCsrfTokenRepository`).
  - `spring-boot-starter-data-jpa`: Hibernate / Spring Data JPA làm việc với MySQL (`LockModeType.PESSIMISTIC_WRITE`).
  - `spring-boot-starter-mail`: Gửi email nhắc đóng phí, xác nhận thanh toán, đặt lại mật khẩu và thông báo đợt quyên góp (`smtp.gmail.com:587`).
  - `flyway-core` & `flyway-mysql`: Quản lý phiên bản schema tự động theo chuỗi **`V1` → `V40`** (40 file migration nâng cấp, 21 file snapshot `B10`–`B36`, kèm `B40__database.sql` đóng gói khi build).
  - `org.apache.poi:poi-ooxml:5.3.0`: Xuất file Excel mẫu `.xlsx` và đọc/kiểm tra dữ liệu nhập chỉ số Điện – Nước hàng loạt (`WorkbookFactory`, `XSSFWorkbook`).
  - `mysql-connector-j` (runtime): Driver kết nối MySQL `8.4`.
  - `spring-boot-starter-test`, `spring-security-test` (test): JUnit 5, Spring Boot Test, MockMvc, Mockito (hiện có **70 file test Java** trong `backend/src/test/java/com/bluemoon/`).
  - `maven-antrun-plugin` (`3.1.0`): Tự động sao chép [`database/database.sql`](file:///d:/residential-management-system-main/database/database.sql) thành `target/classes/db/migration/B40__database.sql` ở phase `process-resources`.

### 1.2. Frontend (`frontend/package.json`)
- **Thư viện cốt lõi:** React `19.3.1`, `react-dom` `19.3.1`, `react-router` `7.18.5`.
- **Ngôn ngữ & Bundler:** TypeScript `5.9.3` (strict mode), Vite `8.3.8`, `@vitejs/plugin-react` `6.3.0`.
- **Thư viện UI & Tiện ích:**
  - `lucide-react` `1.86.0`: Bộ icon chuẩn hóa duy nhất qua component [`AppIcon.tsx`](file:///d:/residential-management-system-main/frontend/src/components/ui/AppIcon.tsx).
  - `qrcode.react` `^4.2.0`: Render mã QR SVG phía client (`QRCodeSVG`) cho luồng QR mô phỏng / fallback.
  - Xuất Excel `.xlsx` thuần TypeScript không phụ thuộc thư viện ngoài ([`excelExport.ts`](file:///d:/residential-management-system-main/frontend/src/lib/excelExport.ts) — tạo OOXML ZIP STORE + UTF-8 cho các trang danh sách quản trị).
- **Công cụ kiểm tra chất lượng:** ESLint `10.16.0` (`eslint src --max-warnings 0`), `typescript-eslint` `8.74.0`, `@types/node` `22.20.0`; **21 file kiểm thử** trong `frontend/tests/` chạy qua Node.js (`node --experimental-strip-types --test`), yêu cầu Node `^20.19.0 || >=22.12.0`.

### 1.3. Cấu trúc thư mục & Quy mô mã nguồn thực tế
- **Backend (`backend/src/main/java/com/bluemoon/`):**
  - Tổng cộng **13 module nghiệp vụ** trong `modules/`: `apartment`, `auth`, `billing`, `donation`, `fee`, `household`, `invoice`, `receipt`, `report`, `resident`, `user`, `utility`, `vehicle`.
  - **31 lớp `@RestController`** (3 lớp hệ thống/cấu hình + 28 controller nghiệp vụ), **40 lớp Service**, **41 lớp Entity/Domain**, **22 lớp Repository**.
  - Các tầng dùng chung:
    - `common/`: `PageResponse`, `ApiErrorResponse`, `BusinessException`, `ApiExceptionHandler`, `QueryUtils`, `HealthController`.
    - `config/`: `IntegrationSettings`, `IntegrationSettingsController` (lưu cấu hình SePay/VietQR/Gmail mã hóa AES-GCM tại `.local/integrations/settings.enc`), `DevDataInitializer`, `DevOverviewController`, `ProductionConfigurationGuard`.
    - `security/`: `SecurityConfig`, `AccountSessionFilter`, `AdminWriteGuard`, `SessionUser`, `SessionTerminator`.
- **Frontend (`frontend/src/`):**
  - `app/`: [`App.tsx`](file:///d:/residential-management-system-main/frontend/src/app/App.tsx), [`ProtectedRoute.tsx`](file:///d:/residential-management-system-main/frontend/src/app/ProtectedRoute.tsx), [`IntroductionPage.tsx`](file:///d:/residential-management-system-main/frontend/src/app/IntroductionPage.tsx), `ErrorBoundary.tsx`, `pageTitle.ts`, `StatusPage.tsx`.
  - `layouts/`: `AppLayout.tsx`, `Header.tsx`, [`Sidebar.tsx`](file:///d:/residential-management-system-main/frontend/src/layouts/Sidebar.tsx).
  - `components/ui/`: Bộ UI chuẩn BlueMoon Modern (`ListPageLayout`, `PageHeader`, `StatCard`, `DataTableCard`, `FilterBar`, `SearchInput`, `Table`, `Pagination`, `Select`, `SelectControl`, `DropdownSelect`, `Input`, `Button`, `ActionButton`, `IconButton`, `ExportExcelButton`, `ExportTableToolbar`, `Badge`, `PageState`, `Modal`, `ConfirmDialog`, `WorkspacePage`, `Toast`, `Tooltip`, `AppIcon`).
  - `lib/`: `api.ts` (fetch wrapper + session + CSRF), `format.ts` (định dạng tiền tệ VND nguyên đồng, diện tích, ngày `dd/MM/yyyy`, giờ `Asia/Ho_Chi_Minh`, che CCCD `maskIdentityNumber`), `excelExport.ts`.
  - `styles/`: `global.css`, `foundation.css`, `sidebar.css`, `header.css`, `list-page.css`.
  - `features/`: `auth`, `users`, `profile`, `apartments`, `households`, `residents`, `vehicles`, `fees`, `utility`, `invoices`, `billing`, `invoice-statistics`, `receipts`, `donations`, `reports`, `dashboard`, `settings`, `dev`.
- **Luồng xử lý Backend tiêu chuẩn (`Controller -> Service -> Repository/JDBC`):**
  1. **Security & Session Layer:** Request đi qua `SecurityFilterChain` → đọc HTTP Session → `AccountSessionFilter` đối chiếu DB xem tài khoản còn `active = true` và `auth_version` khớp với `SessionUser` (sai lệch thu hồi session trả `401`). Các request ghi (`POST/PUT/PATCH/DELETE`) bắt buộc có token CSRF (trừ webhook/callback/quên mật khẩu).
  2. **Controller Layer (`@RestController`):** Nhận `@AuthenticationPrincipal SessionUser`, `@Valid @RequestBody`, `@RequestParam` / `@RequestPart("file")` và ủy quyền xuống Service.
  3. **Service Layer (`@Service`, `@Transactional`):** Kiểm tra quyền ghi/đọc qua `AdminWriteGuard` hoặc role/ownership, áp dụng khóa bi quan `PESSIMISTIC_WRITE` (`SELECT ... FOR UPDATE`), kiểm tra nghiệp vụ và gọi các service dùng chung (`ReceiptService`, `PaymentCompletionService`, `UtilityCalculationService`...) trong cùng transaction.
  4. **Data Access Layer (`JpaRepository` / `JdbcTemplate` / `EntityManager`):** CRUD & tìm kiếm phân trang dùng Spring Data JPA; báo cáo tổng hợp, đối soát, chốt batch và truy vấn khóa hàng kết hợp `JdbcTemplate` cùng `EntityManager` (`em.refresh(..., LockModeType.PESSIMISTIC_WRITE)`) trên MySQL 8.4 (`connectionTimeZone=UTC`).

---

## 2. Danh sách bảng CSDL (Đầy đủ 32 bảng tới `V40` / `B40`)

> **Phiên bản schema thực tế:** Chuỗi migration trong `backend/src/main/resources/db/migration/` gồm **40 file** từ `V1__create_users.sql` đến `V40__adhoc_period_fee_items.sql`. File [`database/database.sql`](file:///d:/residential-management-system-main/database/database.sql) phản ánh trọn vẹn **32 bảng** ở trạng thái **`V1–V40`** và được đóng gói thành **`B40__database.sql`**.

### 2.1. Phân hệ Tài khoản & Bảo mật (`V1`–`V3`, `V8`, `V11`)
| Bảng | Cột chính | Khóa chính & Khóa ngoại | Ràng buộc `UNIQUE` / `CHECK` / Sinh tự động |
|---|---|---|---|
| `users` | `id`, `username`, `password_hash`, `full_name`, `role`, `active`, `auth_version`, `email`, `phone`, `created_at`, `updated_at` | PK: `id` | `UNIQUE(username)`; `CHECK (role IN ('ADMIN','STAFF') OR phone IS NULL)` (`ck_resident_account_phone`) |
| `account_management_lock` | `id` (`TINYINT`, seed `1`) | PK: `id` | `CHECK (id = 1)` (`ck_account_management_singleton`) — tuần tự hóa đổi role/status |
| `legacy_contact_archive` | `id`, `source_type`, `source_id`, `email`, `phone`, `archived_at` | PK: `id` | Lưu trữ liên hệ cũ |

### 2.2. Phân hệ Căn hộ, Hộ gia đình, Nhân khẩu, Cư trú & Phương tiện (`V4`–`V16`, `V23`, `V31`, `V33`–`V35`)
| Bảng | Cột chính | Khóa chính & Khóa ngoại | Ràng buộc `UNIQUE` / `CHECK` / Sinh tự động |
|---|---|---|---|
| `apartments` | `id`, `code`, `floor`, `area` (`DECIMAL(10,2)`), `created_at`, `updated_at` | PK: `id` | `UNIQUE(code)`; `CHECK (area > 0)`; `CHECK (floor BETWEEN 1 AND 30)` |
| `households` | `id`, `apartment_id`, `user_id`, `move_in_date`, `move_out_date`, `current_apartment_id` (`STORED`), `note`, `created_at`, `updated_at` | PK: `id`; FK `apartment_id -> apartments(id)`, `user_id -> users(id)` | `current_apartment_id = CASE WHEN move_out_date IS NULL THEN apartment_id ELSE NULL END`; `UNIQUE(user_id)`; `UNIQUE(current_apartment_id)`; `UNIQUE(id, apartment_id)`; `CHECK (move_out_date IS NULL OR move_out_date >= move_in_date)` |
| `residents` | `id`, `household_id`, `full_name`, `birth_date`, `gender` (`MALE`/`FEMALE`/`OTHER`), `relationship`, `phone`, `identity_number` (`VARCHAR(12)`), `active`, `note`, `active_head_household_id` (`STORED`) | PK: `id`; FK `household_id -> households(id)` | `active_head_household_id = CASE WHEN active = true AND relationship = 'HEAD' THEN household_id ELSE NULL END`; `UNIQUE(active_head_household_id)`; `UNIQUE(identity_number)`; `CHECK (REGEXP_LIKE(identity_number, '^[0-9]{12}$', 'c'))` |
| `residence_requests` | `id`, `household_id`, `resident_id`, `request_type` (**10 loại ENUM**, `V35` thêm `REGISTER_VEHICLE`, `STOP_VEHICLE`), `vehicle_id`, `parking_registration_id`, `request_data` (`JSON`), `before_snapshot` (`JSON`), `reason`, `status` (`PENDING`/`APPROVED`/`REJECTED`/`CANCELLED`), `requested_by`, `reviewed_by`, `review_note`, `created_at`, `reviewed_at` | PK: `id`; FK `household_id -> households(id)`, `resident_id -> residents(id)`, `vehicle_id -> vehicles(id)`, `parking_registration_id -> parking_registrations(id)`, `requested_by -> users(id)`, `reviewed_by -> users(id)` | Index `(household_id, status, created_at)` và `(request_type, status, id)` |
| `residence_events` | `id`, `resident_id`, `household_id`, `apartment_id`, `event_type` (ENUM), `effective_date`, `effective_at`, `reason`, `before_snapshot` (`JSON`), `after_snapshot` (`JSON`), `recorded_by`, `recorded_at` | PK: `id`; FK `resident_id -> residents(id)`, `household_id -> households(id)`, `apartment_id -> apartments(id)`, `recorded_by -> users(id)` | `CHECK (resident_id IS NOT NULL OR household_id IS NOT NULL OR apartment_id IS NOT NULL)` |
| `residence_registrations` | `id`, `resident_id`, `household_id`, `registration_type` (`PERMANENT_RESIDENCE`/`TEMPORARY_RESIDENCE`/`TEMPORARY_ABSENCE`), `status` (`ACTIVE`/`ENDED`/`CANCELLED`), `start_date`, `end_date`, `address_or_destination`, `reason`, `registered_by`, `ended_by`, `created_at`, `updated_at` | PK: `id`; FK `resident_id -> residents(id)`, `household_id -> households(id)`, `registered_by -> users(id)`, `ended_by -> users(id)` | `CHECK (end_date IS NULL OR end_date >= start_date)`; `CHECK (registration_type = 'PERMANENT_RESIDENCE' OR end_date IS NOT NULL)` |
| `residence_effective_time_confirmations` *(V31)* | `id`, `residence_event_id`, `effective_at`, `reason`, `confirmed_by`, `confirmed_at` | PK: `id`; FK `residence_event_id -> residence_events(id)`, `confirmed_by -> users(id)` | `UNIQUE(residence_event_id)` |
| `vehicles` *(V33)* | `id`, `household_id`, `license_plate` (`VARCHAR(20)` `ascii_bin`), `vehicle_type` (`MOTORBIKE`/`CAR`), `created_at` | PK: `id`; FK `household_id -> households(id)` | `UNIQUE(id, license_plate)`; `CHECK (license_plate REGEXP '^[A-Z0-9]+$')`; `CHECK (vehicle_type IN ('MOTORBIKE','CAR'))` |
| `parking_registrations` *(V33–V34, V36)* | `id`, `vehicle_id`, `household_id`, `license_plate`, `vehicle_type`, `start_date`, `end_date`, `status` (`ACTIVE`/`INACTIVE`), `active_license_plate` (`STORED`), `created_at`, `updated_at` | PK: `id`; FK `vehicle_id -> vehicles(id)`, `household_id -> households(id)` | `active_license_plate = CASE WHEN status='ACTIVE' THEN license_plate ELSE NULL END`; `UNIQUE(active_license_plate)`; `CHECK (status IN ('ACTIVE','INACTIVE'))`; `CHECK (end_date IS NULL OR end_date >= start_date)`; `CHECK ((status='ACTIVE' AND end_date IS NULL) OR (status='INACTIVE' AND end_date IS NOT NULL))`; `CHECK (vehicle_type IN ('MOTORBIKE','CAR'))`; `CHECK (license_plate REGEXP '^[A-Z0-9]+$')` |
| `request_result_notifications` *(V35)* | `request_id`, `recipient_user_id`, `message`, `created_at` | PK: `request_id`; FK `request_id -> residence_requests(id)`, `recipient_user_id -> users(id)` | Index `(recipient_user_id, created_at, request_id)` |

### 2.3. Phân hệ Thiết lập Thu phí & Biểu giá Điện – Nước (`V17`–`V22`, `V25`, `V27`, `V32`, `V36`–`V40`)
| Bảng | Cột chính | Khóa chính & Khóa ngoại | Ràng buộc `UNIQUE` / `CHECK` / Sinh tự động |
|---|---|---|---|
| `fee_types` | `id`, `code`, `name`, `description`, `calculation_method` (`BY_AREA`/`BY_VEHICLE`/`BY_METER`/`BY_HOUSEHOLD`), `default_unit_price` (`DECIMAL(15,2)`), `active`, `created_at`, `updated_at` | PK: `id` | `UNIQUE(code)`, `UNIQUE(name)`; `ck_fee_types_code_v39` (`SERVICE`, `MANAGEMENT`, `PARKING_MOTORBIKE`, `PARKING_CAR`, `ELECTRICITY`, `WATER`, `INTERNET`, `MAINTENANCE`, `EXTRA_FEE`); `ck_fee_types_method_v39`; `ck_fee_types_default_price` (`NULL` hoặc `> 0`) |
| `fee_periods` | `id`, `year`, `month`, `period_type` (`MONTHLY_GENERAL`/`UTILITY`/`SPECIAL`), `monthly_general_key` (`STORED`), `name`, `description`, `status` (`OPEN`/`CLOSED`), `pricing_locked_at`, `collection_started_at`, `due_date`, `expected_end_date`, `closed_at`, `collection_paused`, `billing_version` (`1`/`2`), `timing_revision`, `created_by`, `created_at` | PK: `id`; FK `created_by -> users(id)` | `monthly_general_key = CASE WHEN period_type='MONTHLY_GENERAL' THEN CONCAT(year,'-',month) ELSE NULL END`; `UNIQUE(monthly_general_key)` (`uk_fee_periods_monthly_general`, thay thế `uk_fee_periods_year_month` ở `V39`); `CHECK (billing_version IN (1,2))`; `CHECK (year BETWEEN 1 AND 9999)`; `CHECK (month BETWEEN 1 AND 12)`; `CHECK ((status='OPEN' AND closed_at IS NULL) OR (status='CLOSED' AND closed_at IS NOT NULL))` |
| `period_fee_items` | `id`, `fee_period_id`, `fee_type_id`, `unit`, `unit_price` (`DECIMAL(15,2)`), `custom_name` (`VARCHAR(120) NULL`, `V40`), `applicable`, `created_at` | PK: `id`; FK `fee_period_id -> fee_periods(id)`, `fee_type_id -> fee_types(id)` | `UNIQUE(fee_period_id, fee_type_id)`; `CHECK (unit_price > 0)`; `ck_period_fee_items_unit_v39` (`unit IN ('VND/M2/MONTH','VND/VEHICLE/MONTH','VND/HOUSEHOLD')`) |
| `fee_period_timing_changes` | `id`, `fee_period_id`, `revision`, `previous_end_date`, `new_end_date`, `previous_due_date`, `new_due_date`, `reason`, `changed_by`, `changed_at` | PK: `id`; FK `fee_period_id -> fee_periods(id)`, `changed_by -> users(id)` | `UNIQUE(fee_period_id, revision)`; `CHECK (revision > 0)` |
| `fee_period_start_results` | `fee_period_id`, `collection_started_at`, `invoice_count`, `skipped_apartment_count`, `total_amount` | PK: `fee_period_id`; FK `fee_period_id -> fee_periods(id)` | `CHECK (invoice_count >= 0 AND skipped_apartment_count >= 0)`; `CHECK (total_amount >= 0)` |
| `fee_period_payer_choices` *(V32)* | `fee_period_id`, `apartment_id`, `option_key`, `household_id`, `responsible_user_id`, `representative_resident_id`, `cutoff_date`, `confirmed_by`, `confirmed_at` | PK: `(fee_period_id, apartment_id)`; FK tới `fee_periods`, `apartments`, `households`, `users`, `residents` | Lưu hộ chịu phí chung (`commonPayer`) khi có nhiều hộ trong tháng hoặc giao dịch cùng ngày |
| `utility_tariffs` *(V38)* | `id`, `utility_type` (`ELECTRICITY`/`WATER`), `tier_order`, `from_value` (`DECIMAL(12,2)`), `to_value` (`DECIMAL(12,2) NULL`), `unit_price` (`DECIMAL(15,2)`), `vat_rate` (`DECIMAL(5,2)`), `env_fee_rate` (`DECIMAL(5,2)`), `effective_from`, `effective_to`, `is_active` | PK: `id` | `CHECK (utility_type IN ('ELECTRICITY','WATER'))`; `CHECK (tier_order >= 1)`; `CHECK (from_value >= 0)`; `CHECK (to_value IS NULL OR to_value > from_value)`; `CHECK (unit_price > 0)`; `CHECK (vat_rate >= 0 AND env_fee_rate >= 0)`; `CHECK (effective_to IS NULL OR effective_to >= effective_from)` |
| `utility_meter_readings` *(V38)* | `id`, `fee_period_id`, `apartment_id`, `household_id`, `utility_type`, `previous_reading`, `current_reading`, `consumption`, `is_meter_reset`, `note`, `recorded_by`, `recorded_at` | PK: `id`; FK tới `fee_periods`, `apartments`, `households`, `users` | `UNIQUE(fee_period_id, apartment_id, utility_type)`; `CHECK (previous_reading >= 0 AND current_reading >= 0 AND consumption >= 0)`; `ck_utility_readings_meter` (`is_meter_reset=TRUE AND consumption=current_reading` hoặc `is_meter_reset=FALSE AND current_reading>=previous_reading AND consumption=current_reading-previous_reading`) |
| `billing_schedule_versions`, `billing_schedule_state`, `fee_period_schedules` *(legacy archive)* | Lưu cấu hình lịch thu cũ (V19) | PK `id` / `fee_period_id` | Chỉ còn giữ tương thích lịch sử migration |

### 2.4. Phân hệ Hóa đơn, Thanh toán QR, Đối soát, Phiếu thu, Đóng góp & Thông báo (`V24`–`V30`, `V36`–`V39`)
| Bảng | Cột chính | Khóa chính & Khóa ngoại | Ràng buộc `UNIQUE` / `CHECK` |
|---|---|---|---|
| `invoices` | `id`, `invoice_no`, `apartment_id`, `household_id`, `fee_period_id`, `responsible_user_id`, `apartment_code_snapshot`, `apartment_area_snapshot`, `payer_name_snapshot`, `total_amount` (`DECIMAL(18,0)`), `status` (`UNPAID`/`PAID`), `issued_by`, `issued_at` | PK: `id`; FK `apartment_id -> apartments(id)`, `(household_id, apartment_id) -> households(id, apartment_id)`, `fee_period_id -> fee_periods(id)`, `responsible_user_id -> users(id)`, `issued_by -> users(id)` | `UNIQUE(invoice_no)`; `UNIQUE(household_id, fee_period_id)` (`uk_invoices_household_period`, thay `uk_invoices_apartment_period` ở `V37`); `UNIQUE(id, total_amount)`; `ck_invoices_total_v38` (`total_amount >= 0`); `CHECK (status IN ('UNPAID','PAID'))` |
| `invoice_items` | `id`, `invoice_id`, `fee_type_id`, `fee_name_snapshot`, `unit_snapshot`, `area_snapshot`, `unit_price_snapshot`, `calculation_method_snapshot` (`BY_AREA`/`BY_VEHICLE`/`BY_METER`/`BY_HOUSEHOLD`), `quantity_snapshot` (`DECIMAL(10,2)`), `vehicles_snapshot` (`JSON NULL`, `V37`), `tier_breakdown_json` (`TEXT NULL`, `V38`), `amount` (`DECIMAL(18,0)`) | PK: `id`; FK `invoice_id -> invoices(id)`, `fee_type_id -> fee_types(id)` | `UNIQUE(invoice_id, fee_type_id)`; `ck_invoice_items_price_v39`, `ck_invoice_items_quantity_v39`, `ck_invoice_items_unit_v39` (`VND/M2/MONTH`, `VND/VEHICLE/MONTH`, `VND/HOUSEHOLD`, `VND/kWh`, `VND/m3`), `ck_invoice_items_amount_v39` (`BY_METER` `>= 0`; các phương thức khác `= ROUND(COALESCE(quantity_snapshot, area_snapshot) * unit_price_snapshot, 0)`) |
| `payment_notifications` | `id`, `invoice_id`, `recipient_user_id`, `channel` (`IN_APP`), `period_name`, `invoice_no`, `amount`, `due_date`, `message`, `created_at` | PK: `id`; FK `invoice_id -> invoices(id)`, `recipient_user_id -> users(id)` | `UNIQUE(invoice_id)`; `CHECK (channel = 'IN_APP')`; `CHECK (amount > 0)` |
| `receipts` | `id`, `receipt_code`, `receipt_type` (`INVOICE`/`DONATION`), `payment_method` (`CASH`/`QR`), `invoice_id`, `donation_campaign_id`, `household_id`, `apartment_id`, `payer_user_id`, `payer_name_snapshot`, `apartment_code_snapshot`, `title_snapshot`, `items_snapshot` (`JSON`), `amount` (`DECIMAL(18,0)`), `confirmed_by`, `confirmed_by_name_snapshot`, `payment_channel`, `request_id`, `source_transaction_id`, `paid_at`, `note`, `created_at` | PK: `id`; FK `(invoice_id, amount) -> invoices(id, total_amount)`, `(household_id, apartment_id) -> households(id, apartment_id)`, `payer_user_id -> users(id)`, `confirmed_by -> users(id)`, `donation_campaign_id -> donation_campaigns(id)` | `UNIQUE(receipt_code)`; `UNIQUE(invoice_id)`; `UNIQUE(request_id)`; `UNIQUE(payment_channel, source_transaction_id)`; `CHECK (amount > 0)` (`chk_receipts_amount`); `chk_receipts_snapshots`; `chk_receipts_type`; `chk_receipts_confirmation` |
| `payment_transactions` | `id`, `invoice_id`, `payment_channel`, `request_id`, `provider_reference`, `expected_amount`, `received_amount`, `currency` (`VND`), `status` (`PENDING`/`SUCCESS`/`EXPIRED`/`MISMATCH`/`FAILED`/`DUPLICATE`/`REVIEW`), `expires_at`, `created_at`, `updated_at` | PK: `id`; FK `invoice_id -> invoices(id)` | `UNIQUE(payment_channel, request_id)`; `UNIQUE(payment_channel, provider_reference)`; `CHECK (expected_amount > 0 AND (received_amount IS NULL OR received_amount >= 0))` |
| `payment_events` | `id`, `payment_transaction_id`, `payment_channel`, `provider_reference`, `source_transaction_id`, `event_id`, `amount`, `currency`, `provider_status`, `signature_valid`, `disposition` (`PENDING`/`SETTLED`/`EXPIRED`/`FAILED`/`MISMATCH`/`DUPLICATE`/`UNMATCHED`/`INVALID_SIGNATURE`/`REVIEW`), `payload` (`JSON`), `received_at` | PK: `id`; FK `payment_transaction_id -> payment_transactions(id)` | `UNIQUE(payment_channel, event_id)`; `CHECK (amount IS NULL OR amount >= 0)` |
| `donation_campaigns` | `id`, `code`, `name`, `purpose`, `starts_on`, `ends_on`, `status` (`OPEN`/`CLOSED`), `revision`, `created_by`, `created_at`, `updated_at` | PK: `id`; FK `created_by -> users(id)` | `UNIQUE(code)`; `CHECK (ends_on >= starts_on)`; `CHECK (revision >= 0)` |
| `notification_logs` *(V30)* | `id`, `invoice_id`, `recipient_email`, `notification_type`, `subject`, `status`, `error_message`, `sent_at` | PK: `id`; FK `invoice_id -> invoices(id)` | Index `(sent_at)`, `(invoice_id)` |

---

## 3. Danh sách REST API & Phân quyền

> Quyền tầng URL cấu hình tại [`SecurityConfig.java`](file:///d:/residential-management-system-main/backend/src/main/java/com/bluemoon/security/SecurityConfig.java), đồng thời tầng Service kiểm tra bổ sung qua `AdminWriteGuard` và scope theo tài khoản/hộ gia đình. Các endpoint mặc định còn lại yêu cầu `ADMIN` hoặc `STAFF`.

### 3.1. Hệ thống, Cấu hình tích hợp & Xác thực
| Nhóm | Method & Endpoint | Quyền truy cập thực tế |
|---|---|---|
| Hệ thống | `GET /api/health` | Công khai (`permitAll`) |
| Hệ thống (Dev) | `GET /api/dev/overview` | Công khai (`permitAll`, chỉ bật khi active profile `dev`) |
| Cấu hình tích hợp | `GET /api/admin/integration-settings`, `PUT /api/admin/integration-settings` | Chỉ `ADMIN` |
| Xác thực | `GET /api/auth/csrf`, `POST /api/auth/login` | Công khai (`permitAll`) |
| Xác thực | `GET /api/auth/me`, `POST /api/auth/logout`, `POST /api/auth/change-password` | Mọi tài khoản đã đăng nhập (`ADMIN`, `STAFF`, `RESIDENT`) |
| Quên / Đặt lại mật khẩu | `POST /api/auth/forgot-password`, `POST /api/auth/reset-password` | Công khai (`permitAll`, bỏ qua CSRF) |
| Đặt lại mật khẩu trực tiếp | `POST /api/users/{id}/admin-reset-password` | Chỉ `ADMIN` (`PasswordResetController` trả `403 FORBIDDEN` với `STAFF`/`RESIDENT`) |

### 3.2. Tài khoản & Hồ sơ cá nhân
| Nhóm | Method & Endpoint | Quyền truy cập thực tế |
|---|---|---|
| Hồ sơ cá nhân | `GET /api/users/me`, `PUT /api/users/me` | Mọi tài khoản đã đăng nhập (`RESIDENT` không được đặt `phone`) |
| Quản lý tài khoản | `GET /api/users`, `PUT /api/users/{id}`, `PATCH /api/users/{id}/status` | `ADMIN` (toàn bộ); `STAFF` (bị khóa scope chỉ trên tài khoản `RESIDENT` trong `UserManagementService`) |
| Tạo tài khoản / Đổi vai trò | `POST /api/users`, `PATCH /api/users/{id}/role` | Chỉ `ADMIN` |

### 3.3. Căn hộ, Hộ gia đình, Nhân khẩu, Cư trú & Phương tiện
| Nhóm | Method & Endpoint | Quyền truy cập thực tế |
|---|---|---|
| Căn hộ | `GET /api/apartments`, `GET /{id}`, `GET /statistics`, `GET /{id}/residence-history`, `GET /{id}/events` | `ADMIN`, `STAFF`, `RESIDENT` (`RESIDENT` chỉ xem căn hộ của hộ mình; statistics/events chỉ `ADMIN`/`STAFF`) |
| Căn hộ (Ghi) | `POST /api/apartments`, `PUT /api/apartments/{id}` | `ADMIN`, `STAFF` |
| Hộ gia đình | `GET /api/households/me` | Chỉ `RESIDENT` |
| Hộ gia đình (Quản lý) | `GET /api/households`, `GET /{id}`, `GET /{id}/events`, `GET /apartment-candidates`, `POST`, `PUT /{id}`, `PUT /{id}/representative`, `POST /{id}/move-out` | `ADMIN`, `STAFF` |
| Tiếp nhận hộ (Wizard) | `GET /api/household-intake/apartment-candidates`, `POST /api/household-intake`, `POST /api/household-intake/validate` | `ADMIN`, `STAFF` |
| Cập nhật SĐT (Cư dân) | `GET /api/household-contacts`, `GET /api/household-contacts/household`, `PUT /api/household-contacts/members/{id}/phone` | Chỉ `RESIDENT` |
| Nhân khẩu | `GET /api/residents`, `GET /{id}`, `GET /{id}/events`, `POST`, `PUT /{id}`, `POST /{id}/move-out` | `ADMIN`, `STAFF` |
| Đăng ký cư trú | `GET /api/residence-registrations`, `GET /{id}` | `ADMIN`, `STAFF`, `RESIDENT` (`RESIDENT` theo hộ mình) |
| Đăng ký cư trú (Ghi) | `POST /api/residence-registrations`, `POST /api/residence-registrations/{id}/end` | `ADMIN`, `STAFF` |
| Lịch sử cư trú & Chốt phí | `GET /api/residence-events`, `GET /billing-cutoff-check`, `POST /{id}/confirm-effective-time` | `ADMIN`, `STAFF` |
| Phương tiện (Quản lý) | `GET /api/vehicles`, `GET /statistics`, `GET /{id}`, `GET /{id}/history`, `POST`, `PUT /{id}`, `POST /{id}/stop`, `POST /{id}/registrations` | `ADMIN`, `STAFF` |
| Phương tiện của tôi | `GET /api/my-vehicles`, `GET /api/my-vehicles/{id}`, `GET /api/my-vehicles/notifications` | Chỉ `RESIDENT` |
| Yêu cầu cư trú & Phương tiện (Cư dân) | `POST /api/residence-requests`, `/add-member`, `/remove-member`, `/change-representative`, `/move-out-household`, `/registrations`, `/register-vehicle`, `/stop-vehicle`, `GET /members/{id}`, `GET /mine`, `PUT /{id}/cancel` | `RESIDENT` (và `ADMIN`/`STAFF` theo route chung; Service khóa tạo/hủy theo hộ của cư dân) |
| Yêu cầu cư trú & Phương tiện (Duyệt) | `GET /api/residence-requests` *(hỗ trợ `scope=VEHICLE`)*, `GET /statistics`, `PUT /{id}/review` | `ADMIN`, `STAFF` |

### 3.4. Khoản phí, Đợt thu linh hoạt, Biểu giá & Chỉ số Điện – Nước, Hóa đơn, Thanh toán, Phiếu thu
| Nhóm | Method & Endpoint | Quyền truy cập thực tế |
|---|---|---|
| Danh mục khoản phí | `GET /api/fee-types`, `GET /{id}`, `POST`, `PUT /{id}`, `PATCH /{id}/status` | `ADMIN`, `STAFF` (mở rộng `PARKING_*`, `ELECTRICITY`, `WATER`, `INTERNET`, `MAINTENANCE`, `EXTRA_FEE`) |
| Đợt thu phí (`V39`–`V40`) | `GET /api/fee-periods` *(lọc thêm `periodType`)*, `GET /statistics`, `GET /{id}`, `POST` *(nhận `periodType`, `adhocAmount`)*, `PUT /{id}`, `POST /{id}/items` *(nhận `customName`)*, `GET /{id}/items/{feeTypeId}`, `PUT /{id}/items/{feeTypeId}`, `DELETE /{id}/items/{feeTypeId}`, `GET /{id}/payer-check`, `POST /{id}/start`, `POST /{id}/pause`, `POST /{id}/resume`, `POST /{id}/close`, `GET/PUT /{id}/timing`, `GET /history` | `ADMIN`, `STAFF` |
| Biểu giá Điện – Nước (`V38`) | `GET /api/utility-tariffs` | `ADMIN`, `STAFF`, `RESIDENT` |
| Cập nhật Biểu giá (`V38`) | `PUT /api/utility-tariffs/{utilityType}` | Chỉ `ADMIN` (`403` với `STAFF`/`RESIDENT`) |
| Chỉ số Điện – Nước theo kỳ (`V38`) | `GET /api/fee-periods/{periodId}/utility-readings`, `GET /template`, `POST /preview` *(multipart `.xlsx`)*, `POST /confirm` *(JSON)* | `ADMIN`, `STAFF` |
| Hóa đơn chuẩn | `GET /api/invoices`, `GET /api/invoices/{id}`, `GET /api/invoices/{id}/items` *(trả kèm `vehiclesSnapshot` & `tierBreakdown`)* | `ADMIN`, `STAFF`, `RESIDENT` (`RESIDENT` chỉ xem hóa đơn có `responsible_user_id = currentUser.id`) |
| Hóa đơn Billing / SePay | `POST /api/fee-periods/{periodId}/issue-invoices`, `GET /api/billing/invoices`, `POST /api/billing/invoices/{id}/confirm-payment`, `POST /api/billing/invoices/{id}/remind`, `GET /api/notifications` | `ADMIN`, `STAFF` |
| Hóa đơn Billing (Cư dân & Quản lý) | `GET /api/billing/invoices/my`, `GET /api/billing/invoices/{id}`, `GET /api/billing/invoices/{id}/qr` | `ADMIN`, `STAFF`, `RESIDENT` (Service khóa theo `responsible_user_id` cho `RESIDENT`) |
| Thu tiền mặt hóa đơn | `POST /api/invoices/{id}/cash-payment` | `ADMIN`, `STAFF` |
| Thanh toán QR mô phỏng / Callback | `POST /api/invoices/{id}/qr-payment`, `GET /api/payment-transactions/{id}`, `POST /api/payment-transactions/{id}/simulate-success` | `ADMIN`, `STAFF`, `RESIDENT` (kiểm tra quyền xem hóa đơn) |
| Callback / Webhook ngân hàng | `POST /api/payments/webhook` *(`X-Webhook-Secret`)*, `POST /api/payments/qr/callback` *(`X-Payment-Signature`)* | Công khai (`permitAll`, bỏ qua CSRF) |
| Đối soát thanh toán | `GET /api/payment-reconciliation` | `ADMIN`, `STAFF` |
| Phiếu thu bất biến | `GET /api/receipts`, `GET /api/receipts/me`, `GET /api/receipts/{id}` | `ADMIN`, `STAFF`, `RESIDENT` (`RESIDENT` khóa theo `payer_user_id = currentUser.id`, sai hộ trả `403`) |

### 3.5. Đóng góp tự nguyện, Thống kê & Dashboard
| Nhóm | Method & Endpoint | Quyền truy cập thực tế |
|---|---|---|
| Giao dịch ủng hộ SePay | `GET /api/donations` | `ADMIN`, `STAFF`, `RESIDENT` |
| Đợt đóng góp | `GET /api/donation-campaigns`, `GET /{id}/donations`, `GET /{id}/qr` | `ADMIN`, `STAFF`, `RESIDENT` (`RESIDENT` chỉ thấy đợt `OPEN`, chứng từ hộ mình và QR của hộ mình) |
| Mô phỏng QR đóng góp | `POST /api/donation-campaigns/{id}/qr-mock-settle` | `ADMIN`, `STAFF`, `RESIDENT` (khi profile `dev` & mode `mock`) |
| Quản lý đợt đóng góp | `POST /api/donation-campaigns`, `PUT /{id}`, `POST /{id}/close`, `POST /{id}/donations`, `POST /{id}/notify`, `GET /{id}/statistics` | `ADMIN`, `STAFF` |
| Thống kê & Báo cáo | `GET /api/invoice-statistics`, `GET /api/invoice-statistics/cash-flow`, `GET /api/reports/donations`, `GET /api/reports/residency` | `ADMIN`, `STAFF` |
| Dashboard tổng hợp | `GET /api/dashboard` | Mọi tài khoản đã đăng nhập (`MANAGEMENT` cho `ADMIN`/`STAFF`; `RESIDENT` cho cư dân) |

---

## 4. Chi tiết logic các luồng cốt lõi

### 4.1. Đợt thu linh hoạt (`V39`–`V40`), Tách hóa đơn theo hộ (`V37`) & Công thức tính tiền
- **3 loại đợt thu (`FeePeriodType`):**
  1. `MONTHLY_GENERAL` (Đợt thu phí cố định hàng tháng): Tối đa 1 đợt/tháng (`uk_fee_periods_monthly_general`). Với `billing_version = 2`, `dueDate` phải sau ngày cuối tháng sử dụng dịch vụ và chỉ `start` khi `LocalDate.now(Asia/Ho_Chi_Minh).isAfter(monthEnd)` (`409 SERVICE_MONTH_NOT_ENDED`); bắt buộc cấu hình đủ `SERVICE` và `MANAGEMENT`.
  2. `UTILITY` (Đợt thu Điện – Nước bậc thang): Cho phép nhiều đợt cùng tháng (không trùng tên), không ép `dueDate` sang tháng sau; không cấu hình `period_fee_items`, thay vào đó bắt buộc có ít nhất 1 bản ghi trong `utility_meter_readings` trước khi `start` (`422 UTILITY_READINGS_EMPTY`).
  3. `SPECIAL` (Đợt thu riêng / Đột xuất): Cho phép nhiều đợt cùng tháng cho Internet/Wifi, Bảo trì, hoặc thu đột xuất; hỗ trợ truyền `adhocAmount` khi tạo để tự gắn `EXTRA_FEE` (`VND/HOUSEHOLD`) với `customName` theo tên đợt thu (`V40`), chỉ cần tối thiểu 1 khoản phí trước khi `start`. Chặn dùng endpoint điện – nước (`409 UTILITY_NOT_SUPPORTED_IN_SPECIAL_PERIOD`).
- **Tách hóa đơn theo hộ cư trú trong tháng & Công thức tính (`InvoiceCalculationService`, `billing_version = 2`):**
  - Mọi hộ có `[moveInDate, moveOutDate]` giao với tháng dịch vụ đều lập hóa đơn riêng (`uk_invoices_household_period(household_id, fee_period_id)`). Khi có `>= 2` hộ trong tháng tại một căn hộ, quản trị viên chọn 1 hộ chịu phí chung (`commonPayer`) trong `fee_period_payer_choices`.
  - **Phí theo diện tích (`BY_AREA`, `VND/M2/MONTH`) & Cố định theo hộ (`BY_HOUSEHOLD`, `VND/HOUSEHOLD`):** Chỉ áp dụng cho `commonPayer` (`quantity = area` với `BY_AREA`; `quantity = 1.00` với `BY_HOUSEHOLD`).
  - **Phí gửi xe (`BY_VEHICLE`, `VND/VEHICLE/MONTH`):** Luôn tính riêng theo lịch sử `parking_registrations` giao tháng dịch vụ của **từng hộ** (gửi `>= 1` ngày tính đủ 1 suất; khử trùng theo `vehicleId` rồi `licensePlate`; `count = 0` thì bỏ qua dòng).
  - Công thức chung cho 3 phương thức trên: $\text{amount} = \text{ROUND}_{\text{HALF\_UP}}(\text{quantity} \times \text{unitPrice},\ 0)$.
- **Tính tiền Điện – Nước bậc thang (`UtilityCalculationService` — `BY_METER`):**
  - Lấy biểu giá hiệu lực tại ngày tính từ `utility_tariffs` (lùi về `is_active = TRUE` nếu không khớp khoảng ngày).
  - Với sản lượng $Q$ ($Q = \text{curr}$ nếu `isMeterReset = true`, ngược lại $Q = \text{curr} - \text{prev}$), phân bổ tuần tự vào từng bậc có độ rộng $W_i = \text{to}_i - \text{from}_i$ (bậc cuối `to_value IS NULL` nhận toàn bộ phần dư):
    - `tierAmount_i` = `ROUND_HALF_UP(tierQty_i * unitPrice_i, 0)`
    - `subtotal` = $\sum \text{tierAmount}_i$
    - `envFeeAmount` = `ROUND_HALF_UP(subtotal * envFeeRate / 100, 0)` (Nước `10%`, Điện `0%`)
    - `vatAmount` = `ROUND_HALF_UP(subtotal * vatRate / 100, 0)` (Điện `8%`, Nước `5%`)
    - `totalAmount` = `subtotal + envFeeAmount + vatAmount`
  - Dùng `Poi 5.3.0` xuất mẫu 9 cột, `POST /preview` kiểm tra toàn bộ trong bộ nhớ (`readOnly = true`), `POST /confirm` ghi nguyên tử vào `utility_meter_readings` + `invoice_items` (`tier_breakdown_json`) + cập nhật `invoices.total_amount` (gộp được cả trước hoặc sau `start` cho `MONTHLY_GENERAL` và `UTILITY`).

### 4.2. Cơ chế Snapshot dữ liệu
- **Hóa đơn (`invoices` & `invoice_items`):** Đóng băng `apartment_code_snapshot`, `apartment_area_snapshot`, `payer_name_snapshot`, `responsible_user_id`; trên từng dòng đóng băng `fee_name_snapshot` (ưu tiên `PeriodFeeItem.customName`), `unit_snapshot`, `calculation_method_snapshot`, `quantity_snapshot`, `unit_price_snapshot`, `amount`, **`vehicles_snapshot` (JSON)** cho phí xe, và **`tier_breakdown_json` (TEXT JSON)** cho điện – nước.
- **Phiếu thu (`receipts`):** Lưu `payer_user_id`, `payer_name_snapshot`, `apartment_code_snapshot`, `title_snapshot`, `items_snapshot` (lấy `i.getQuantitySnapshot().toPlainString()`), `confirmed_by_name_snapshot`, `payment_channel`, `paid_at`.

### 4.3. Cơ chế khóa `FOR UPDATE` & Chống trùng thanh toán / Phát hành
- **Thứ tự khóa bi quan chuẩn:** `actor (users FOR UPDATE)` → `fee_periods (PESSIMISTIC_WRITE + em.refresh)` → (`payment_transactions FOR UPDATE` nếu QR) → `invoices (findLockedForSettlement + em.refresh)` → `receipts (findLockedByInvoiceId)`.
- **Chống phát hành trùng:** Khóa `fee_period_start_results ... FOR UPDATE` để `start` retry trả lại đúng batch ban đầu; `InvoiceIssuanceService.issuePeriod` với `UTILITY` chỉ snapshot các hóa đơn đã import và với `MONTHLY_GENERAL`/`SPECIAL` giữ nguyên dòng `BY_METER` đã import trước đó nếu gộp vào hóa đơn `UNPAID` của hộ.
- **Chống ghi đè & trùng thanh toán:**
  - `UtilityMeterReadingService.confirm` khóa `FeePeriod` và danh sách `Invoice` của căn hộ trong kỳ; chặn `409 INVOICE_ALREADY_PAID` nếu hóa đơn đã `PAID`.
  - `PaymentCompletionService.complete` bắt buộc khớp `100%` `totalAmount`, không tạm dừng thu (`FEE_PERIOD_PAUSED`), phát lại (replay) idempotent chỉ khi trùng tuyệt đối khóa giao dịch và metadata, và khóa kép bằng `UNIQUE(invoice_id)`, `UNIQUE(request_id)`, `UNIQUE(payment_channel, source_transaction_id)`, `FK (invoice_id, amount)`.

### 4.4. Luồng thanh toán & đối soát SePay / VietQR + Bảng ngoại lệ
- **Sinh VietQR (`VietQrService`):** Dùng cấu hình AES-GCM (`IntegrationSettings`): nội dung hóa đơn **`BM{feePeriodId}H{householdId}`** (định danh từng hộ từ `V37`, tự dùng `total_amount` mới sau khi cộng điện nước); nội dung đóng góp **`UNG HO {campaignId} {apartmentCode}`**.
- **Nhận & Đối soát (`BillingService`, `SePayPollingService`, `QrPaymentService`, `QrSettlementService`):**
  - Webhook Push (`/api/payments/webhook`) và Polling mỗi `10s` (`SePayPollingService`) tự động khớp nội dung chuyển khoản để hoàn tất hóa đơn (`PaymentCompletionService`) hoặc lập phiếu thu đóng góp `SEPAY_QR` (`ReceiptService.createDonationReceipt`).
  - Phiên QR nội bộ (`/qr-payment`, `/qr/callback`) ghi mọi callback vào `payment_events` (`UNMATCHED`, `INVALID_SIGNATURE`, `MISMATCH`, `PENDING`, `FAILED`, `EXPIRED`, `DUPLICATE`, `REVIEW`, `SETTLED`). Các ngoại lệ trong `/api/payment-reconciliation` tuyệt đối không sinh phiếu thu và không tính vào doanh thu thực thu.

### 4.5. `ReceiptService` hợp nhất & tính bất biến
- Hỗ trợ tạo phiếu thu `INVOICE` (chặn trùng `invoiceId` → `409 RECEIPT_ALREADY_EXISTS`) và `DONATION` (cho phép đóng góp nhiều lần cùng hộ/đợt bằng cả `CASH` lẫn `QR`).
- Không có endpoint `POST/PUT/PATCH/DELETE` trên `/api/receipts`. `RESIDENT` bị khóa scope nghiêm ngặt theo `payer_user_id = currentUser.id` (`403` nếu truy cập phiếu thu hộ khác hoặc chủ hộ cũ).

---

## 5. Danh sách màn hình Frontend ([`frontend/src/app/App.tsx`](file:///d:/residential-management-system-main/frontend/src/app/App.tsx))

### 5.1. Trang Công khai & Khách (`GuestRoute`)
| Route | Component | Quyền | Chức năng chính |
|---|---|---|---|
| `/` | `IntroductionPage` | Công khai | Trang giới thiệu tổng quan hệ thống BlueMoon và điều hướng đăng nhập. |
| `/login` | `LoginPage` | Khách | Đăng nhập username/password, hỗ trợ yêu cầu quên mật khẩu (`/api/auth/forgot-password`). |
| `/reset-password` | `ResetPasswordPage` | Khách | Đặt lại mật khẩu qua token email. |
| `/403` | `StatusRoute` | Công khai | Hiển thị trang lỗi phân quyền `403`. |

### 5.2. Trang Dùng chung (Mọi tài khoản đã đăng nhập: `ADMIN`, `STAFF`, `RESIDENT`)
| Route | Component | Quyền | Chức năng chính |
|---|---|---|---|
| `/dashboard` | `DashboardPage` | Tất cả role | Tổng quan phân tách role từ `/api/dashboard`: `ADMIN`/`STAFF` xem KPI toàn khu + ngoại lệ đối soát; `RESIDENT` xem hộ mình, hóa đơn cần thanh toán và đợt quyên góp đang mở. |
| `/news` | `NewsPage` | Tất cả role | Xem bảng tin tức, sự kiện; `ADMIN`/`STAFF` có nút Đăng bài (`ArticleComposer`) và xóa bài viết. |
| `/news/:id` | `NewsDetailPage` | Tất cả role | Chi tiết bài viết tin tức; bài chuyên mục Quyên góp kèm VietQR và giao dịch SePay. |
| `/notifications` | `NotificationsPage` | Tất cả role | Trung tâm thông báo (tìm kiếm không dấu, lọc theo thời gian/loại, đánh dấu đã đọc, thông báo kết quả yêu cầu xe). |
| `/profile` | `ProfilePage` | Tất cả role | Xem & cập nhật hồ sơ cá nhân (`RESIDENT` không sửa phone) và đổi mật khẩu. |
| `/apartments` | `ApartmentsPage` | `ADMIN`, `STAFF`, `RESIDENT` | `ADMIN`/`STAFF`: thống kê, tìm kiếm, thêm/sửa căn hộ, xuất Excel; `RESIDENT`: xem căn hộ hiện tại. |
| `/apartments/:id` | `ApartmentDetailPage` | `ADMIN`, `STAFF`, `RESIDENT` | Chi tiết căn hộ, hộ đang cư trú và lịch sử hộ cũ. |
| `/receipts` | `ReceiptsPage` | `ADMIN`, `STAFF`, `RESIDENT` | `ADMIN`/`STAFF`: tra cứu/lọc toàn khu, in chứng từ A4/A5, xuất Excel + `DonationReceiptsView`; `RESIDENT`: tra cứu/in phiếu thu của chính mình. |
| `/donation-campaigns` | `DonationCampaignsPage` | `ADMIN`, `STAFF`, `RESIDENT` | `ADMIN`/`STAFF`: tạo/sửa/đóng đợt, gửi email thông báo, thu tiền mặt/tạo QR theo hộ, xuất Excel; `RESIDENT`: xem đợt `OPEN`, tạo VietQR ủng hộ và xem chứng từ của hộ. |

### 5.3. Trang Dành riêng cho Cư dân (`RESIDENT`)
| Route | Component | Quyền | Chức năng chính |
|---|---|---|---|
| `/my-household` | `OwnHouseholdPage` | `RESIDENT` | Xem hộ gia đình đang cư trú, thành viên, sửa SĐT thành viên và gửi yêu cầu thay đổi nhân khẩu. |
| `/my-vehicles` | `MyVehiclesPage` | `RESIDENT` | Xem danh sách xe của hộ, chi tiết, gửi yêu cầu đăng ký xe (`REGISTER_VEHICLE`) / ngừng gửi (`STOP_VEHICLE`) và theo dõi trạng thái duyệt. |
| `/my-requests` | `MyRequestsPage` | `RESIDENT` | Xem thống kê & lịch sử yêu cầu cư trú đã gửi, tạo mới hoặc hủy yêu cầu `PENDING`. |
| `/my-invoices` | `MyInvoicesPage` *(billing)* | `RESIDENT` | Tra cứu hóa đơn cá nhân, thanh toán VietQR/SePay, xem danh sách khoản thu và mở modal **Xem chi tiết bậc thang** (`UtilityTierBreakdownModal`) cho Điện/Nước. |
| `/my-sepay-invoices`, `/my-invoices/:id` | Redirect | `RESIDENT` | Điều hướng thống nhất về `/my-invoices`. |

### 5.4. Trang Quản trị & Vận hành (`ADMIN`, `STAFF`)
| Route | Component | Quyền | Chức năng chính |
|---|---|---|---|
| `/households` | `HouseholdsPage` | `ADMIN`, `STAFF` | Thống kê, tìm kiếm/lọc hộ gia đình, wizard tiếp nhận hộ mới (`HouseholdCreateModal` hỗ trợ chọn Thường trú/Tạm trú), xuất Excel. |
| `/households/:id` | `HouseholdDetailPage` | `ADMIN`, `STAFF` | Chi tiết hộ dạng tab (`?tab=members|vehicles|residency|invoices|contributions|history`), thêm/sửa/chuyển đi thành viên, đổi chủ hộ, quản lý xe của hộ, xuất Excel. |
| `/vehicles` | `VehiclesPage` | `ADMIN`, `STAFF` | Thống kê gửi xe toàn khu, tìm kiếm/lọc biển số/loại xe/trạng thái, đăng ký xe, sửa, ngừng gửi, đăng ký lại, xem lịch sử và xuất Excel. |
| `/vehicle-requests` | `ResidenceRequestsPage` *(`vehicleOnly`)* | `ADMIN`, `STAFF` | Lọc & duyệt riêng các yêu cầu đăng ký/ngừng gửi xe (`REGISTER_VEHICLE`, `STOP_VEHICLE`) kèm xuất Excel. |
| `/residents` | `ResidentsPage` | `ADMIN`, `STAFF` | Thống kê, lọc/tìm kiếm nhân khẩu toàn khu (CCCD che trừ 4 số cuối trên bảng/Excel), thêm/sửa, xuất Excel. |
| `/residents/:id` | `ResidentDetailPage` | `ADMIN`, `STAFF` | Chi tiết nhân khẩu (CCCD đầy đủ theo quyền quản lý), sửa thông tin, ghi nhận chuyển đi, lịch sử biến động. |
| `/residence-requests` | `ResidenceRequestsPage` | `ADMIN`, `STAFF` | Thống kê, lọc và phê duyệt/từ chối toàn bộ các loại yêu cầu cư trú (`RESIDENT` truy cập sẽ chuyển hướng về `/my-requests` hoặc `/my-household`). |
| `/residence-registrations` | `ResidenceRegistrationsPage` | `ADMIN`, `STAFF` | Quản lý hồ sơ Thường trú / Tạm trú / Tạm vắng (`asOfDate`), tạo mới, kết thúc đăng ký, xuất Excel. |
| `/residence-events` | `ResidenceEventsPage` | `ADMIN`, `STAFF` | Nhật ký biến động cư trú, xác nhận giờ hiệu lực cho chốt phí và xuất Excel. |
| `/fee-types` | `FeeTypesPage` | `ADMIN`, `STAFF` | Quản lý danh mục khoản phí (`SERVICE`, `MANAGEMENT`, `PARKING_*`, `INTERNET`, `MAINTENANCE`, `EXTRA_FEE`), sửa mô tả, bật/tắt trạng thái và xuất Excel. |
| `/fee-periods` | `FeePeriodsPage` | `ADMIN`, `STAFF` | Thống kê, lọc theo loại đợt (`MONTHLY_GENERAL`, `UTILITY`, `SPECIAL`), tạo đợt thu (kèm nhập nhanh số tiền thu cho đợt đột xuất), bắt đầu thu, tạm dừng/tiếp tục, xuất Excel. |
| `/fee-periods/:id` | `FeePeriodDetailPage` | `ADMIN`, `STAFF` | Chi tiết đợt thu: cấu hình khoản phí/đơn giá (kèm `customName` cho `SPECIAL`), khối **`PeriodUtilityReadingsSection`** tải Excel mẫu / nhập Excel 2 bước (`preview` → `confirm`) / xem chi tiết bậc thang cho `UTILITY` & `MONTHLY_GENERAL`, chốt thời gian, bắt đầu/đóng đợt. |
| `/utility-tariffs` | `UtilityTariffsPage` | `ADMIN`, `STAFF` | Xem biểu giá bậc thang Điện & Nước hiện hành (VAT, phí BVMT, các bậc); riêng `ADMIN` có nút **Chỉnh sửa biểu giá** liên tục từ `0` đến không giới hạn. |
| `/invoices` | `UnifiedInvoicesPage` | `ADMIN`, `STAFF` | Tra cứu toàn bộ hóa đơn, cột `Biển số đối chiếu`, nút xem bậc thang Điện/Nước (`UtilityTierBreakdownModal`), mở QR và xuất Excel. |
| `/invoices/:id` | `UnifiedInvoiceDetailPage` | `ADMIN`, `STAFF` | Chi tiết hóa đơn, thu tiền mặt, mở QR, gửi email nhắc nợ và nhật ký gửi email. |
| `/payment-reconciliation` | `PaymentReconciliationPage` | `ADMIN`, `STAFF` | Giám sát ngoại lệ đối soát QR (`MISMATCH`, `DUPLICATE`, `UNMATCHED`, `INVALID_SIGNATURE`, `REVIEW`, `EXPIRED`) và xuất Excel. |
| `/statistics` → `/statistics/donations` | `DonationsPage` *(trong `StatisticsLayout`)* | `ADMIN`, `STAFF` | Thống kê quyên góp tự nguyện (tổng thực thu, số hộ không trùng lặp, số lượt) và xuất Excel. |
| `/statistics/fees` | `InvoiceStatisticsPage` | `ADMIN`, `STAFF` | Thống kê phải thu/đã thu/chưa thu/quá hạn theo kỳ và dòng tiền thực thu theo ngày (`/cash-flow`). |
| `/statistics/residency` | `ResidencyStatisticsPage` | `ADMIN`, `STAFF` | Thống kê lấp đầy, nhân khẩu đang ở, Thường trú/Tạm trú/Tạm vắng hiệu lực tại `asOfDate`, biến động cư trú và xuất Excel. |
| `/invoice-statistics`, `/donations`, `/sepay-invoices` | Redirect | `ADMIN`, `STAFF` | Điều hướng thống nhất về `/statistics/fees`, `/statistics/donations`, `/invoices`. |
| `/users` | `UsersPage` | `ADMIN`, `STAFF` | Quản lý tài khoản, xuất Excel (`ADMIN` tạo tài khoản, đổi vai trò, đặt lại mật khẩu trực tiếp qua `/admin-reset-password`). |
| `/settings/integrations` | `IntegrationSettingsPage` | Chỉ `ADMIN` | Cấu hình VietQR, SePay API token, Webhook secret và Gmail SMTP. |
| `/dev/ui` *(chỉ DEV)* | `UiPreviewPage` | Chỉ `ADMIN` (dev) | Xem trước bộ component UI BlueMoon Modern. |
