# Tài liệu Phân tích Kỹ thuật Hệ thống BlueMoon (Fact Sheet)

> Tài liệu này được tổng hợp trực tiếp từ mã nguồn thực tế trong `backend/`, `frontend/` và `database/` của dự án, phục vụ viết báo cáo kỹ thuật và kiểm tra kiến trúc.

---

## 1. Công nghệ & Kiến trúc thực tế

### 1.1. Backend (`backend/pom.xml`)
- **Ngôn ngữ & Runtime:** Java `17` (`<java.version>17</java.version>`), build bằng Maven Wrapper (`mvnw.cmd`).
- **Framework nền tảng:** Spring Boot `3.5.16` (`spring-boot-starter-parent`).
- **Các thư viện/starter chính trong `backend/pom.xml`:**
  - `spring-boot-starter-web`: REST API (Spring MVC, Jackson, Tomcat nhúng).
  - `spring-boot-starter-validation`: Jakarta Bean Validation (`@Valid`, `@NotNull`, `@Positive`, `@Size`...).
  - `spring-boot-starter-security`: Xác thực & phân quyền HTTP session (`HttpSessionSecurityContextRepository`, `BCryptPasswordEncoder`, bảo vệ CSRF bằng `HttpSessionCsrfTokenRepository`).
  - `spring-boot-starter-data-jpa`: Hibernate / Spring Data JPA làm việc với MySQL (`LockModeType.PESSIMISTIC_WRITE`).
  - `spring-boot-starter-mail`: Gửi email nhắc đóng phí, xác nhận thanh toán, đặt lại mật khẩu và thông báo đợt quyên góp (`smtp.gmail.com:587`).
  - `flyway-core` & `flyway-mysql`: Quản lý phiên bản schema tự động theo migration `V1` → `V32`.
  - `mysql-connector-j` (runtime): Driver kết nối MySQL `8.4`.
  - `spring-boot-starter-test`, `spring-security-test` (test): JUnit 5, Spring Boot Test, MockMvc, Mockito.
  - `maven-antrun-plugin`: Tự động đóng gói `../database/database.sql` thành `target/classes/db/migration/B32__database.sql` khi build (`process-resources`).

### 1.2. Frontend (`frontend/package.json`)
- **Thư viện cốt lõi:** React `19.3.1`, `react-dom` `19.3.1`, `react-router` `7.18.5`.
- **Ngôn ngữ & Bundler:** TypeScript `5.9.3` (chế độ strict), Vite `8.3.8`, `@vitejs/plugin-react` `6.3.0`.
- **Thư viện UI & Tiện ích:**
  - `lucide-react` `1.86.0`: Bộ icon chuẩn hóa qua component `AppIcon` (`frontend/src/components/ui/AppIcon.tsx`).
  - `qrcode.react` `^4.2.0`: Render mã QR SVG phía client (`QRCodeSVG`) cho luồng QR mô phỏng / fallback.
  - Xuất Excel `.xlsx` thuần TypeScript không phụ thuộc thư viện ngoài (`frontend/src/lib/excelExport.ts` — tạo chuẩn OOXML ZIP STORE + UTF-8).
- **Công cụ kiểm tra chất lượng:** ESLint `10.16.0` (`eslint src --max-warnings 0`), `typescript-eslint` `8.74.0`, `@types/node` `22.20.0`, test bằng Node.js native test runner (`node --experimental-strip-types --test`), yêu cầu Node `^20.19.0 || >=22.12.0`.

### 1.3. Cấu trúc thư mục & Luồng xử lý Backend (`Controller -> Service -> Repository/JDBC`)
- **Cấu trúc Backend (`backend/src/main/java/com/bluemoon/`):**
  - `common/`: DTO dùng chung (`PageResponse`, `ApiErrorResponse`), tiện ích truy vấn (`QueryUtils`), ngoại lệ (`BusinessException`), `/api/health`.
  - `config/`: Cấu hình tích hợp mã hóa trên đĩa (`IntegrationSettings`, `IntegrationSettingsController`), khởi tạo môi trường dev (`DevDataInitializer`, `DevOverviewController`), kiểm tra cấu hình production (`ProductionConfigurationGuard`).
  - `security/`: `SecurityConfig` (filter chain, CSRF, entry points), `AccountSessionFilter` (đồng bộ session theo `active` và `authVersion` trong DB), `AdminWriteGuard`, `SessionUser`, `SessionTerminator`.
  - `modules/`: Tách theo domain nghiệp vụ: `auth`, `user`, `apartment`, `household`, `resident`, `fee`, `invoice`, `billing`, `receipt`, `donation`, `report`.
- **Cấu trúc Frontend (`frontend/src/`):**
  - `app/`: Khai báo route (`App.tsx`), bảo vệ route theo đăng nhập/role (`ProtectedRoute.tsx`), trang giới thiệu (`IntroductionPage.tsx`), `ErrorBoundary.tsx`, `pageTitle.ts`, `StatusPage.tsx`.
  - `layouts/`: Khung ứng dụng chính (`AppLayout.tsx`, `Header.tsx`, `Sidebar.tsx`).
  - `components/ui/`: Bộ UI chuẩn BlueMoon Modern (`ListPageLayout`, `PageHeader`, `StatCard`, `DataTableCard`, `FilterBar`, `SearchInput`, `Table`, `Pagination`, `Select`, `SelectControl`, `DropdownSelect`, `Input`, `Button`, `ActionButton`, `IconButton`, `ExportExcelButton`, `Badge`, `PageState`, `Modal`, `ConfirmDialog`, `WorkspacePage`, `Toast`, `Tooltip`, `AppIcon`).
  - `lib/`: `api.ts` (fetch wrapper + session + CSRF), `format.ts` (định dạng tiền tệ VND nguyên đồng, diện tích, ngày `dd/MM/yyyy`, giờ `Asia/Ho_Chi_Minh`, che CCCD `maskIdentityNumber`), `excelExport.ts` (xuất `.xlsx`).
  - `styles/`: `global.css`, `foundation.css` (design tokens), `sidebar.css`, `header.css`, `list-page.css`.
  - `features/`: `auth`, `users`, `profile`, `apartments`, `households`, `residents`, `fees`, `invoices`, `billing`, `invoice-statistics`, `receipts`, `donations`, `reports`, `dashboard`, `settings`, `dev`.
- **Luồng xử lý Backend tiêu chuẩn:**
  1. **Security & Session Layer:** Mọi request đi qua `SecurityFilterChain` → xác thực HTTP Session → `AccountSessionFilter` kiểm tra lại DB xem tài khoản còn `active = true` và `auth_version` khớp với `SessionUser` hay không (nếu không khớp thì thu hồi session và trả `401`). Các request ghi (`POST/PUT/PATCH/DELETE`) kiểm tra token CSRF (trừ webhook/callback/quên mật khẩu).
  2. **Controller Layer (`@RestController`):** Nhận `@AuthenticationPrincipal SessionUser`, `@Valid @RequestBody`, `@RequestParam` và chuyển thẳng xuống Service (không chứa logic nghiệp vụ hay truy vấn SQL trực tiếp).
  3. **Service Layer (`@Service`, `@Transactional`):** Kiểm tra phân quyền chi tiết qua `AdminWriteGuard` hoặc kiểm tra role/ownership, áp dụng khóa bi quan (`PESSIMISTIC_WRITE` / `SELECT ... FOR UPDATE`) theo thứ tự cố định, thực thi validate nghiệp vụ, ghi lịch sử biến động / nhật ký sự kiện / snapshot và gọi service dùng chung trong cùng transaction.
  4. **Data Access Layer (`JpaRepository` / `JdbcTemplate` / `EntityManager`):** Các thao tác CRUD/tìm kiếm phân trang dùng Spring Data JPA `JpaRepository`; các truy vấn thống kê tổng hợp, chốt giao dịch, đối chiếu và cập nhật khóa hàng mức thấp kết hợp `JdbcTemplate` và `EntityManager` (`em.refresh(..., LockModeType.PESSIMISTIC_WRITE)`) làm việc trực tiếp với MySQL 8.4 (`connectionTimeZone=UTC`).

---

## 2. Danh sách bảng CSDL (Migrations V1–V30 / Baseline B30 và bổ sung tới V32/B32)

> **Lưu ý về phiên bản schema:** Chuỗi migration thực tế trong `backend/src/main/resources/db/migration/` hiện tại gồm `V1` đến `V32`, và `database/database.sql` phản ánh schema hợp nhất `V1–V32` (được `backend/pom.xml` đóng gói thành `B32__database.sql`). Trong đó các bảng `V1–V30` tương ứng mốc đến `V30/B30`, còn `V31` (`residence_effective_time_confirmations`) và `V32` (`fee_period_payer_choices`) là phần mở rộng mốc thời gian hiệu lực và lựa chọn hộ chịu phí theo kỳ.

### 2.1. Phân hệ Tài khoản & Bảo mật (`V1`, `V2`, `V3`, `V8`, `V11`)
| Bảng | Cột chính | Khóa chính & Khóa ngoại | Ràng buộc `UNIQUE` / `CHECK` / Sinh tự động |
|---|---|---|---|
| `users` | `id`, `username`, `password_hash`, `full_name`, `role`, `active`, `auth_version`, `email`, `phone`, `created_at`, `updated_at` | PK: `id` | `UNIQUE(username)`; `CHECK (role IN ('ADMIN','STAFF') OR phone IS NULL)` (`ck_resident_account_phone`) |
| `account_management_lock` | `id` (TINYINT, seed giá trị `1`) | PK: `id` | `CHECK (id = 1)` (`ck_account_management_singleton`) — hàng khóa singleton tuần tự hóa thao tác đổi role/status admin |
| `legacy_contact_archive` | `id`, `source_type`, `source_id`, `email`, `phone`, `archived_at` | PK: `id` | Lưu trữ thông tin liên hệ cũ khi chuyển đổi cấu trúc |

### 2.2. Phân hệ Căn hộ, Hộ gia đình & Nhân khẩu (`V4`–`V16`, `V23`, `V31`)
| Bảng | Cột chính | Khóa chính & Khóa ngoại | Ràng buộc `UNIQUE` / `CHECK` / Sinh tự động |
|---|---|---|---|
| `apartments` | `id`, `code`, `floor`, `area` (`DECIMAL(10,2)`), `created_at`, `updated_at` | PK: `id` | `UNIQUE(code)`; `CHECK (area > 0)`; `CHECK (floor BETWEEN 1 AND 30)` |
| `households` | `id`, `apartment_id`, `user_id`, `move_in_date`, `move_out_date`, `current_apartment_id` (STORED), `note`, `created_at`, `updated_at` | PK: `id`; FK `apartment_id -> apartments(id)`, `user_id -> users(id)` | `current_apartment_id = CASE WHEN move_out_date IS NULL THEN apartment_id ELSE NULL END`; `UNIQUE(user_id)`; `UNIQUE(current_apartment_id)` (tối đa 1 hộ đang ở/căn); `UNIQUE(id, apartment_id)`; `CHECK (move_out_date IS NULL OR move_out_date >= move_in_date)` |
| `residents` | `id`, `household_id`, `full_name`, `birth_date`, `gender` (`MALE`/`FEMALE`/`OTHER`), `relationship`, `phone`, `identity_number` (`VARCHAR(12)`), `active`, `note`, `active_head_household_id` (STORED) | PK: `id`; FK `household_id -> households(id)` | `active_head_household_id = CASE WHEN active = true AND relationship = 'HEAD' THEN household_id ELSE NULL END`; `UNIQUE(active_head_household_id)` (tối đa 1 chủ hộ đang hoạt động/hộ); `UNIQUE(identity_number)`; `CHECK (REGEXP_LIKE(identity_number, '^[0-9]{12}$', 'c'))` |
| `residence_requests` | `id`, `household_id`, `resident_id`, `request_type` (8 loại ENUM), `request_data` (`JSON`), `before_snapshot` (`JSON`), `reason`, `status` (`PENDING`/`APPROVED`/`REJECTED`/`CANCELLED`), `requested_by`, `reviewed_by`, `review_note`, `created_at`, `reviewed_at` | PK: `id`; FK `household_id -> households(id)`, `resident_id -> residents(id)`, `requested_by -> users(id)`, `reviewed_by -> users(id)` | Chỉ mục `(household_id, status, created_at)` |
| `residence_events` | `id`, `resident_id`, `household_id`, `apartment_id`, `event_type` (8 loại ENUM), `effective_date`, `effective_at`, `reason`, `before_snapshot` (`JSON`), `after_snapshot` (`JSON`), `recorded_by`, `recorded_at` | PK: `id`; FK `resident_id -> residents(id)`, `household_id -> households(id)`, `apartment_id -> apartments(id)`, `recorded_by -> users(id)` | `CHECK (resident_id IS NOT NULL OR household_id IS NOT NULL OR apartment_id IS NOT NULL)` |
| `residence_registrations` | `id`, `resident_id`, `household_id`, `registration_type` (`PERMANENT_RESIDENCE`/`TEMPORARY_RESIDENCE`/`TEMPORARY_ABSENCE`), `status` (`ACTIVE`/`ENDED`/`CANCELLED`), `start_date`, `end_date`, `address_or_destination`, `reason`, `registered_by`, `ended_by`, `created_at`, `updated_at` | PK: `id`; FK `resident_id -> residents(id)`, `household_id -> households(id)`, `registered_by -> users(id)`, `ended_by -> users(id)` | `CHECK (end_date IS NULL OR end_date >= start_date)`; `CHECK (registration_type = 'PERMANENT_RESIDENCE' OR end_date IS NOT NULL)` |
| `residence_effective_time_confirmations` *(V31)* | `id`, `residence_event_id`, `effective_at`, `reason`, `confirmed_by`, `confirmed_at` | PK: `id`; FK `residence_event_id -> residence_events(id)`, `confirmed_by -> users(id)` | `UNIQUE(residence_event_id)` |

### 2.3. Phân hệ Thiết lập Thu phí (`V17`–`V22`, `V25`, `V27`, `V32`)
| Bảng | Cột chính | Khóa chính & Khóa ngoại | Ràng buộc `UNIQUE` / `CHECK` |
|---|---|---|---|
| `fee_types` | `id`, `code` (`SERVICE`/`MANAGEMENT`), `name`, `description`, `calculation_method` (`BY_AREA`), `active`, `created_at`, `updated_at` | PK: `id` | `UNIQUE(code)`, `UNIQUE(name)`; `CHECK (code IN ('SERVICE','MANAGEMENT'))`; `CHECK (CHAR_LENGTH(TRIM(name)) > 0)`; `CHECK (calculation_method = 'BY_AREA')`; `CHECK (active IN (0,1))` |
| `fee_periods` | `id`, `year`, `month`, `name`, `description`, `status` (`OPEN`/`CLOSED`), `pricing_locked_at`, `collection_started_at`, `due_date`, `expected_end_date`, `closed_at`, `collection_paused`, `timing_revision`, `created_by`, `created_at` | PK: `id`; FK `created_by -> users(id)` | `UNIQUE(year, month)`; `CHECK (year BETWEEN 1 AND 9999)`; `CHECK (month BETWEEN 1 AND 12)`; `CHECK ((status='OPEN' AND closed_at IS NULL) OR (status='CLOSED' AND closed_at IS NOT NULL))`; `CHECK (timing_revision >= 0)`; `CHECK (collection_started_at IS NULL OR closed_at IS NULL OR closed_at >= collection_started_at)`; `CHECK (collection_started_at IS NULL OR pricing_locked_at IS NOT NULL)`; `CHECK (CHAR_LENGTH(TRIM(name)) > 0)` |
| `period_fee_items` | `id`, `fee_period_id`, `fee_type_id`, `unit` (`VND/M2/MONTH`), `unit_price` (`DECIMAL(15,2)`), `applicable`, `created_at` | PK: `id`; FK `fee_period_id -> fee_periods(id)`, `fee_type_id -> fee_types(id)` | `UNIQUE(fee_period_id, fee_type_id)`; `CHECK (unit_price > 0)`; `CHECK (unit = 'VND/M2/MONTH')`; `CHECK (applicable IN (0,1))` |
| `fee_period_timing_changes` | `id`, `fee_period_id`, `revision`, `previous_end_date`, `new_end_date`, `previous_due_date`, `new_due_date`, `reason`, `changed_by`, `changed_at` | PK: `id`; FK `fee_period_id -> fee_periods(id)`, `changed_by -> users(id)` | `UNIQUE(fee_period_id, revision)`; `CHECK (revision > 0)` |
| `fee_period_start_results` | `fee_period_id`, `collection_started_at`, `invoice_count`, `skipped_apartment_count`, `total_amount` | PK: `fee_period_id`; FK `fee_period_id -> fee_periods(id)` | `CHECK (invoice_count >= 0 AND skipped_apartment_count >= 0)`; `CHECK (total_amount >= 0)` |
| `billing_schedule_versions` *(legacy archive)* | `id`, `effective_year`, `effective_month`, `issue_day`, `due_day`, `collection_wait_days`, `notification_channel`, `created_by`, `created_at` | PK: `id`; FK `created_by -> users(id)` | `CHECK (due_day BETWEEN issue_day AND 31)`, `CHECK (BINARY notification_channel = BINARY 'IN_APP')` |
| `billing_schedule_state` *(legacy archive)* | `id` (TINYINT, seed `1`), `latest_version_id` | PK: `id`; FK `latest_version_id -> billing_schedule_versions(id)` | `CHECK (id = 1)` |
| `fee_period_schedules` *(legacy archive)* | `fee_period_id`, `schedule_version_id`, `issue_date`, `due_date`, `reminder_from_date`, `collection_from_date`, `finalized_by`, `finalized_at` | PK: `fee_period_id`; FK tới `fee_periods`, `billing_schedule_versions`, `users` | `CHECK (due_date >= issue_date AND reminder_from_date > due_date AND collection_from_date >= reminder_from_date)` |
| `fee_period_payer_choices` *(V32)* | `fee_period_id`, `apartment_id`, `option_key`, `household_id`, `responsible_user_id`, `representative_resident_id`, `cutoff_date`, `confirmed_by`, `confirmed_at` | PK: `(fee_period_id, apartment_id)`; FK tới `fee_periods`, `apartments`, `households`, `users`, `residents` | Lưu lựa chọn hộ chịu phí khi có chuyển hộ đúng ngày chốt |

### 2.4. Phân hệ Hóa đơn, Thanh toán QR, Đối soát, Phiếu thu, Đóng góp & Thông báo (`V24`–`V30`)
| Bảng | Cột chính | Khóa chính & Khóa ngoại | Ràng buộc `UNIQUE` / `CHECK` |
|---|---|---|---|
| `invoices` | `id`, `invoice_no`, `apartment_id`, `household_id`, `fee_period_id`, `responsible_user_id`, `apartment_code_snapshot`, `apartment_area_snapshot`, `payer_name_snapshot`, `total_amount` (`DECIMAL(18,0)`), `status` (`UNPAID`/`PAID`), `issued_by`, `issued_at` | PK: `id`; FK `apartment_id -> apartments(id)`, `(household_id, apartment_id) -> households(id, apartment_id)`, `fee_period_id -> fee_periods(id)`, `responsible_user_id -> users(id)`, `issued_by -> users(id)` | `UNIQUE(invoice_no)`; `UNIQUE(apartment_id, fee_period_id)`; `UNIQUE(id, total_amount)`; `CHECK (apartment_area_snapshot > 0)`; `CHECK (total_amount > 0)`; `CHECK (status IN ('UNPAID','PAID'))`; các CHECK không rỗng trên `invoice_no`, `apartment_code_snapshot`, `payer_name_snapshot` |
| `invoice_items` | `id`, `invoice_id`, `fee_type_id`, `fee_name_snapshot`, `unit_snapshot`, `area_snapshot`, `unit_price_snapshot`, `amount` (`DECIMAL(18,0)`) | PK: `id`; FK `invoice_id -> invoices(id)`, `fee_type_id -> fee_types(id)` | `UNIQUE(invoice_id, fee_type_id)`; `CHECK (unit_snapshot = 'VND/M2/MONTH')`; `CHECK (area_snapshot > 0 AND unit_price_snapshot > 0 AND amount > 0)`; `CHECK (amount = ROUND(area_snapshot * unit_price_snapshot, 0))` |
| `payment_notifications` | `id`, `invoice_id`, `recipient_user_id`, `channel` (`IN_APP`), `period_name`, `invoice_no`, `amount`, `due_date`, `message`, `created_at` | PK: `id`; FK `invoice_id -> invoices(id)`, `recipient_user_id -> users(id)` | `UNIQUE(invoice_id)`; `CHECK (channel = 'IN_APP')`; `CHECK (amount > 0)` |
| `receipts` | `id`, `receipt_code`, `receipt_type` (`INVOICE`/`DONATION`), `payment_method` (`CASH`/`QR`), `invoice_id`, `donation_campaign_id`, `household_id`, `apartment_id`, `payer_user_id`, `payer_name_snapshot`, `apartment_code_snapshot`, `title_snapshot`, `items_snapshot` (`JSON`), `amount` (`DECIMAL(18,0)`), `confirmed_by`, `confirmed_by_name_snapshot`, `payment_channel`, `request_id`, `source_transaction_id`, `paid_at`, `note`, `created_at` | PK: `id`; FK `(invoice_id, amount) -> invoices(id, total_amount)`, `(household_id, apartment_id) -> households(id, apartment_id)`, `payer_user_id -> users(id)`, `confirmed_by -> users(id)`, `donation_campaign_id -> donation_campaigns(id)` | `UNIQUE(receipt_code)`; `UNIQUE(invoice_id)`; `UNIQUE(request_id)`; `UNIQUE(payment_channel, source_transaction_id)`; `CHECK (amount > 0)`; `chk_receipts_snapshots` (`JSON_TYPE='ARRAY'`, `JSON_LENGTH>0`); `chk_receipts_type` (`INVOICE` cần `invoice_id` & `payer_user_id`, `DONATION` cần `donation_campaign_id`); `chk_receipts_confirmation` (`CASH` bắt buộc có `confirmed_by` & `source_transaction_id IS NULL`; `QR` bắt buộc có `source_transaction_id`) |
| `payment_transactions` | `id`, `invoice_id`, `payment_channel`, `request_id`, `provider_reference`, `expected_amount`, `received_amount`, `currency` (`VND`), `status` (`PENDING`/`SUCCESS`/`EXPIRED`/`MISMATCH`/`FAILED`/`DUPLICATE`/`REVIEW`), `expires_at`, `created_at`, `updated_at` | PK: `id`; FK `invoice_id -> invoices(id)` | `UNIQUE(payment_channel, request_id)`; `UNIQUE(payment_channel, provider_reference)`; `CHECK (expected_amount > 0 AND (received_amount IS NULL OR received_amount >= 0))` |
| `payment_events` | `id`, `payment_transaction_id`, `payment_channel`, `provider_reference`, `source_transaction_id`, `event_id`, `amount`, `currency`, `provider_status`, `signature_valid`, `disposition` (`PENDING`/`SETTLED`/`EXPIRED`/`FAILED`/`MISMATCH`/`DUPLICATE`/`UNMATCHED`/`INVALID_SIGNATURE`/`REVIEW`), `payload` (`JSON`), `received_at` | PK: `id`; FK `payment_transaction_id -> payment_transactions(id)` | `UNIQUE(payment_channel, event_id)`; `CHECK (amount IS NULL OR amount >= 0)` |
| `donation_campaigns` | `id`, `code`, `name`, `purpose`, `starts_on`, `ends_on`, `status` (`OPEN`/`CLOSED`), `revision`, `created_by`, `created_at`, `updated_at` | PK: `id`; FK `created_by -> users(id)` | `UNIQUE(code)`; `CHECK (ends_on >= starts_on)`; `CHECK (revision >= 0)`; các CHECK không rỗng cho `code`, `name`, `purpose` |
| `notification_logs` *(V30)* | `id`, `invoice_id`, `recipient_email`, `notification_type`, `subject`, `status`, `error_message`, `sent_at` | PK: `id`; FK `invoice_id -> invoices(id)` | Chỉ mục `(sent_at)`, `(invoice_id)` |

---

## 3. Danh sách REST API & Phân quyền

> Quyền ở tầng URL do `SecurityConfig` quy định; nhiều nghiệp vụ còn kiểm tra bổ sung ở tầng Service (`AdminWriteGuard`, phạm vi tài khoản/hộ gia đình). Các đường dẫn mặc định còn lại nếu chưa liệt kê đều yêu cầu `ADMIN` hoặc `STAFF`.

### 3.1. Hệ thống, Cấu hình tích hợp & Xác thực
| Nhóm | Method & Endpoint | Quyền truy cập thực tế |
|---|---|---|
| Hệ thống | `GET /api/health` | Công khai (`permitAll`) |
| Hệ thống (Dev) | `GET /api/dev/overview` | Công khai (`permitAll`, chỉ bật khi active profile `dev`) |
| Cấu hình tích hợp | `GET /api/admin/integration-settings`, `PUT /api/admin/integration-settings` | Chỉ `ADMIN` |
| Xác thực | `GET /api/auth/csrf`, `POST /api/auth/login` | Công khai (`permitAll`) |
| Xác thực | `GET /api/auth/me`, `POST /api/auth/logout`, `POST /api/auth/change-password` | Mọi tài khoản đã đăng nhập (`ADMIN`, `STAFF`, `RESIDENT`) |
| Quên / Đặt lại mật khẩu | `POST /api/auth/forgot-password`, `POST /api/auth/reset-password` | Công khai (`permitAll`) |
| Đặt lại mật khẩu hộ | `POST /api/users/{id}/admin-reset-password` | `ADMIN`, `STAFF` |

### 3.2. Tài khoản & Hồ sơ cá nhân
| Nhóm | Method & Endpoint | Quyền truy cập thực tế |
|---|---|---|
| Hồ sơ cá nhân | `GET /api/users/me`, `PUT /api/users/me` | Mọi tài khoản đã đăng nhập (`RESIDENT` không được đặt `phone`) |
| Quản lý tài khoản | `GET /api/users`, `PUT /api/users/{id}`, `PATCH /api/users/{id}/status` | `ADMIN` (toàn bộ); `STAFF` (bị giới hạn phạm vi chỉ trên tài khoản `RESIDENT` trong `UserManagementService`) |
| Tạo tài khoản / Đổi vai trò | `POST /api/users`, `PATCH /api/users/{id}/role` | `POST /api/users` chỉ `ADMIN`; `PATCH /{id}/role` chỉ `ADMIN` (kiểm tra trong `UserManagementService` & không hạ cấp `ADMIN` cuối cùng) |

### 3.3. Căn hộ, Hộ gia đình, Nhân khẩu & Cư trú
| Nhóm | Method & Endpoint | Quyền truy cập thực tế |
|---|---|---|
| Căn hộ | `GET /api/apartments`, `GET /api/apartments/{id}`, `GET /api/apartments/statistics`, `GET /api/apartments/{id}/residence-history`, `GET /api/apartments/{id}/events` | `ADMIN`, `STAFF`, `RESIDENT` (tầng Service giới hạn `RESIDENT` chỉ xem căn hộ của hộ mình; statistics/events chỉ `ADMIN`/`STAFF`) |
| Căn hộ (Ghi) | `POST /api/apartments`, `PUT /api/apartments/{id}` | `ADMIN`, `STAFF` |
| Hộ gia đình | `GET /api/households/me` | Chỉ `RESIDENT` |
| Hộ gia đình (Quản lý) | `GET /api/households`, `GET /api/households/{id}`, `GET /api/households/{id}/events`, `GET /api/households/apartment-candidates`, `POST /api/households`, `PUT /api/households/{id}`, `PUT /api/households/{id}/representative`, `POST /api/households/{id}/move-out` | `ADMIN`, `STAFF` |
| Tiếp nhận hộ (Wizard) | `GET /api/household-intake/apartment-candidates`, `POST /api/household-intake`, `POST /api/household-intake/validate` | `ADMIN`, `STAFF` |
| Cập nhật SĐT (Cư dân) | `GET /api/household-contacts`, `GET /api/household-contacts/household`, `PUT /api/household-contacts/members/{id}/phone` | Chỉ `RESIDENT` |
| Nhân khẩu | `GET /api/residents`, `GET /api/residents/{id}`, `GET /api/residents/{id}/events`, `POST /api/residents`, `PUT /api/residents/{id}`, `POST /api/residents/{id}/move-out` | `ADMIN`, `STAFF` |
| Đăng ký cư trú | `GET /api/residence-registrations`, `GET /api/residence-registrations/{id}` | `ADMIN`, `STAFF`, `RESIDENT` (`RESIDENT` bị khóa scope theo hộ gia đình đang cư trú) |
| Đăng ký cư trú (Ghi) | `POST /api/residence-registrations`, `POST /api/residence-registrations/{id}/end` | `ADMIN`, `STAFF` |
| Lịch sử cư trú & Chốt phí | `GET /api/residence-events`, `GET /api/residence-events/billing-cutoff-check`, `POST /api/residence-events/{id}/confirm-effective-time` | `ADMIN`, `STAFF` |
| Yêu cầu cư dân (Tạo/Hủy/Xem riêng) | `POST /api/residence-requests`, `/add-member`, `/remove-member`, `/change-representative`, `/move-out-household`, `/registrations`, `GET /members/{id}`, `GET /mine`, `PUT /{id}/cancel` | `RESIDENT` (và `ADMIN`/`STAFF` theo endpoint chung trong controller, Service khóa quyền tạo/hủy cho `RESIDENT` của hộ đó) |
| Yêu cầu cư dân (Quản lý & Duyệt) | `GET /api/residence-requests`, `GET /api/residence-requests/statistics`, `PUT /api/residence-requests/{id}/review` | `ADMIN`, `STAFF` (kiểm tra trong Service) |

### 3.4. Khoản phí, Đợt thu, Hóa đơn, Thanh toán, Đối soát & Phiếu thu
| Nhóm | Method & Endpoint | Quyền truy cập thực tế |
|---|---|---|
| Danh mục khoản phí | `GET /api/fee-types`, `GET /{id}`, `POST`, `PUT /{id}`, `PATCH /{id}/status` | `ADMIN`, `STAFF` |
| Đợt thu phí | `GET /api/fee-periods`, `GET /statistics`, `GET /{id}`, `POST`, `PUT /{id}`, `POST /{id}/items`, `GET /{id}/items/{feeTypeId}`, `PUT /{id}/items/{feeTypeId}`, `DELETE /{id}/items/{feeTypeId}`, `POST /{id}/start`, `POST /{id}/pause`, `POST /{id}/resume`, `POST /{id}/close`, `GET/PUT /api/fee-periods/{id}/timing`, `GET /history` | `ADMIN`, `STAFF` |
| Hóa đơn chuẩn | `GET /api/invoices`, `GET /api/invoices/{id}`, `GET /api/invoices/{id}/items` | `ADMIN`, `STAFF`, `RESIDENT` (`RESIDENT` chỉ xem hóa đơn có `responsible_user_id = currentUser.id`) |
| Hóa đơn Billing / SePay | `POST /api/fee-periods/{periodId}/issue-invoices`, `GET /api/billing/invoices`, `POST /api/billing/invoices/{id}/confirm-payment`, `POST /api/billing/invoices/{id}/remind`, `GET /api/notifications` | `ADMIN`, `STAFF` |
| Hóa đơn Billing (Cư dân & Quản lý) | `GET /api/billing/invoices/my` *(Service lọc `responsible_user_id = currentUser.id`)*, `GET /api/billing/invoices/{id}`, `GET /api/billing/invoices/{id}/qr` | `ADMIN`, `STAFF`, `RESIDENT` (Service kiểm tra sở hữu cho `RESIDENT`) |
| Thu tiền mặt hóa đơn | `POST /api/invoices/{id}/cash-payment` | `ADMIN`, `STAFF` |
| Thanh toán QR mô phỏng / Callback | `POST /api/invoices/{id}/qr-payment`, `GET /api/payment-transactions/{id}`, `POST /api/payment-transactions/{id}/simulate-success` | `ADMIN`, `STAFF`, `RESIDENT` (Service kiểm tra quyền xem/thao tác hóa đơn qua `InvoiceQueryService.detail`) |
| Callback / Webhook ngân hàng | `POST /api/payments/webhook` *(header `X-Webhook-Secret`)*, `POST /api/payments/qr/callback` *(header `X-Payment-Signature`)* | Công khai (`permitAll`, bỏ qua CSRF, xác thực bằng secret/HMAC chữ ký) |
| Đối soát thanh toán | `GET /api/payment-reconciliation` | `ADMIN`, `STAFF` |
| Phiếu thu bất biến | `GET /api/receipts`, `GET /api/receipts/me`, `GET /api/receipts/{id}` | `ADMIN`, `STAFF`, `RESIDENT` (`RESIDENT` chỉ truy vấn được phiếu thu có `payer_user_id = currentUser.id`, chặn `403` với hộ khác/chủ cũ) |

### 3.5. Đóng góp tự nguyện, Thống kê & Dashboard
| Nhóm | Method & Endpoint | Quyền truy cập thực tế |
|---|---|---|
| Giao dịch ủng hộ SePay | `GET /api/donations` | `ADMIN`, `STAFF`, `RESIDENT` |
| Đợt đóng góp | `GET /api/donation-campaigns`, `GET /api/donation-campaigns/{id}/donations`, `GET /api/donation-campaigns/{id}/qr` | `ADMIN`, `STAFF`, `RESIDENT` (`RESIDENT` chỉ thấy đợt `OPEN`, chứng từ của hộ mình và chỉ tạo QR cho hộ mình) |
| Mô phỏng QR đóng góp | `POST /api/donation-campaigns/{id}/qr-mock-settle` | `ADMIN`, `STAFF`, `RESIDENT` (chỉ bật khi profile `dev` & mode `mock`) |
| Quản lý đợt đóng góp | `POST /api/donation-campaigns`, `PUT /{id}`, `POST /{id}/close`, `POST /{id}/donations`, `POST /{id}/notify`, `GET /{id}/statistics` | `ADMIN`, `STAFF` |
| Thống kê & Báo cáo | `GET /api/invoice-statistics`, `GET /api/invoice-statistics/cash-flow`, `GET /api/reports/donations`, `GET /api/reports/residency` | `ADMIN`, `STAFF` |
| Dashboard tổng hợp | `GET /api/dashboard` | Mọi tài khoản đã đăng nhập (`ADMIN`/`STAFF` nhận `scope = MANAGEMENT`, `RESIDENT` nhận `scope = RESIDENT`) |

---

## 4. Chi tiết logic các luồng cốt lõi

### 4.1. Cách tính tiền hóa đơn & Xác định hộ chịu phí tại thời điểm chốt
- **Điều kiện trước khi phát hành (`FeePeriodPricingService.lockForIssuance` & `FeePeriodTimingService.startForIssuance`):**
  - Đợt thu phải ở trạng thái `OPEN`, không bị tạm dừng (`collection_paused = false`), đã có `due_date` và `expected_end_date` hợp lệ.
  - Phải cấu hình đủ cả 2 loại phí `SERVICE` (Phí dịch vụ) và `MANAGEMENT` (Phí quản lý) đang `active = true`, `applicable = true`, `unit = 'VND/M2/MONTH'` và `calculation_method = BY_AREA`.
  - Khi bắt đầu thu (`FeePeriodCollectionService.start`), hệ thống khóa đơn giá (`pricing_locked_at = now`) và chốt thời điểm bắt đầu thu (`collection_started_at = now`).
- **Xác định hộ chịu trách nhiệm (`InvoiceResponsibilityService` & `PeriodPayerChoiceService`):**
  - Hệ thống dùng mốc `cutoff = collection_started_at` để xác định căn hộ có đang có hộ cư trú tại thời điểm chốt hay bỏ trống (`vacant` → bỏ qua, không sinh hóa đơn).
  - Nếu trong ngày chốt xảy ra biến động chuyển đi/chuyển đến cùng ngày làm mờ thứ tự giờ (`INVOICE_CUTOFF_TIME_AMBIGUOUS`), quản trị viên xác nhận lựa chọn hộ chịu phí (hoặc bỏ trống) và lưu vào `fee_period_payer_choices` (hoặc xác nhận giờ hiệu lực tại `residence_effective_time_confirmations`). `PeriodPayerChoiceService.resolve` ưu tiên đọc lựa chọn đã lưu trước khi fallback về `InvoiceResponsibilityService.resolve`.
- **Công thức tính tiền (`InvoiceCalculationService.calculateDraft`):**
  - Với từng `PeriodFeeItem` hợp lệ: `amount = area.multiply(unitPrice).setScale(0, RoundingMode.HALF_UP)` (làm tròn nguyên đồng VND, kiểm tra `> 0` và tối đa 18 chữ số — đồng thời CSDL ràng buộc cứng `CHECK (amount = ROUND(area_snapshot * unit_price_snapshot, 0))`).
  - `totalAmount = SUM(line.amount)`.

### 4.2. Cơ chế Snapshot dữ liệu
- **Hóa đơn (`invoices` & `invoice_items`):**
  - Lưu cứng tại thời điểm phát hành: `apartment_code_snapshot`, `apartment_area_snapshot`, `payer_name_snapshot` (tên chủ hộ tại thời điểm chốt), `responsible_user_id` (tài khoản `RESIDENT` chịu trách nhiệm lúc chốt), kèm từng dòng `invoice_items` (`fee_name_snapshot`, `unit_snapshot`, `area_snapshot`, `unit_price_snapshot`, `amount`).
  - Ràng buộc `FOREIGN KEY (household_id, apartment_id) REFERENCES households(id, apartment_id)` bảo toàn liên kết hộ–căn hộ lịch sử ngay cả khi chủ hộ cũ chuyển đi và hộ mới chuyển vào cùng căn hộ đó.
- **Phiếu thu (`receipts`):**
  - Lưu cứng `payer_user_id`, `payer_name_snapshot`, `apartment_code_snapshot`, `title_snapshot`, `items_snapshot` (mảng JSON các dòng khoản thu không rỗng), `confirmed_by`, `confirmed_by_name_snapshot`, `payment_channel`, `paid_at`.
  - Việc chỉnh sửa tên cư dân, đổi chủ hộ, chuyển hộ hay thay đổi đơn giá đợt sau không làm sai lệch chứng từ đã phát hành.

### 4.3. Cơ chế khóa `FOR UPDATE` & Chống trùng thanh toán / Phát hành
- **Thứ tự khóa bi quan (Pessimistic Locking) nhất quán toàn hệ thống để chống deadlock và race condition:**
  `actor (users FOR UPDATE)` → `fee_periods (LockModeType.PESSIMISTIC_WRITE + em.refresh)` → (`payment_transactions ... FOR UPDATE` nếu qua QR) → `invoices (findLockedForSettlement + em.refresh)` → `receipts (findLockedByInvoiceId)`.
  > `em.refresh(..., LockModeType.PESSIMISTIC_WRITE)` được gọi tường minh để vượt qua ảnh chụp nhất quán (`REPEATABLE READ` snapshot) cũ của MySQL khi đọc dữ liệu mới nhất.
- **Chống phát hành trùng hóa đơn (`FeePeriodCollectionService` & `InvoiceIssuanceService`):**
  - Đọc và khóa bảng `fee_period_start_results ... FOR UPDATE`: nếu đợt thu đã chạy xong trước đó, trả lại đúng kết quả batch ban đầu (idempotent retry).
  - Trước khi insert từng hóa đơn, kiểm tra `invoices.findExistingForIssuance(apartmentId, periodId)`, đồng thời khóa tầng CSDL bằng `UNIQUE(apartment_id, fee_period_id)` và `UNIQUE(invoice_id)` trên `payment_notifications`.
- **Chống trùng thanh toán (`PaymentCompletionService.complete`):**
  - Bắt buộc số tiền thanh toán khớp `100%` `invoice.getTotalAmount()` (`PAYMENT_AMOUNT_MISMATCH` nếu lệch).
  - Kiểm tra đợt thu không tạm dừng (`collection_paused = false`, nếu đang dừng trả `409 FEE_PERIOD_PAUSED`).
  - Nếu hóa đơn đã có `Receipt`: chỉ cho phép trả về kết quả replay khi **trùng hoàn toàn** danh tính giao dịch (`CASH` phải trùng `requestId`; `QR` phải trùng `paymentChannel + sourceTransactionId`) và trùng toàn bộ metadata xác nhận (`payerName`, `paidAt`, `note`, `confirmedBy`); nếu khác bất kỳ thông tin nào hoặc trùng khóa `requestId`/`(paymentChannel, sourceTransactionId)` sang giao dịch khác → ném `INVOICE_ALREADY_PAID`, `PAYMENT_RETRY_CONFLICT`, hoặc `PAYMENT_IDENTITY_CONFLICT`.
  - Ràng buộc tầng CSDL khóa kép chống ghi nhận trùng dù có truy cập song song: `UNIQUE(invoice_id)` (`uk_receipts_invoice`), `UNIQUE(request_id)` (`uk_receipts_request`), `UNIQUE(payment_channel, source_transaction_id)` (`uk_receipts_source_transaction`), và `FOREIGN KEY (invoice_id, amount) REFERENCES invoices(id, total_amount)`.

### 4.4. Luồng thanh toán & đối soát SePay / VietQR + Bảng ngoại lệ
Hệ thống hỗ trợ 2 kênh QR dùng chung hạ tầng chốt hóa đơn nguyên tử (`PaymentCompletionService`) và bảng chứng từ `receipts`:
1. **Luồng SePay / VietQR thực tế (`VietQrService`, `BillingService`, `SePayPollingService`):**
   - **Sinh QR hóa đơn & Đóng góp:** `VietQrService` đọc thông tin ngân hàng từ `IntegrationSettings` (lưu mã hóa AES-GCM tại `.local/integrations/settings.enc`: `bankId`, `accountNo`, `accountName`, `template`) tạo ảnh VietQR (`https://img.vietqr.io/image/...`). Nội dung chuyển khoản chuẩn cho hóa đơn là `BM{feePeriodId}H{householdId}`, cho đóng góp là `UNG HO {campaignId} {apartmentCode}`.
   - **Nhận & đối soát tự động:**
     - Kênh Push: `POST /api/payments/webhook` kiểm tra header `X-Webhook-Secret`, gọi `BillingService.processIncomingTransfer(reference, content, amount)`.
     - Kênh Pull: `SePayPollingService.pollRecentTransactions()` chạy định kỳ mỗi 10 giây (`@Scheduled(fixedDelay = 10000)`), gọi `https://my.sepay.vn/userapi/transactions/list` bằng `sepayApiToken`. Nếu nội dung chứa `UNG HO <campaignId> <apartmentCode>` → tự động tạo phiếu thu `DONATION` kênh `SEPAY_QR` (kiểm tra trùng `existsByPaymentChannelAndSourceTransactionId`) và gửi email cảm ơn; nếu chứa `BM<periodId>H<householdId>` → gọi `BillingService.processIncomingTransfer(...)` để chốt hóa đơn qua `PaymentCompletionService` (`paymentChannel = "SEPAY"`, `PaymentMethod.QR`).
2. **Luồng Phiên QR, Callback xác thực chữ ký & Bảng ngoại lệ (`QrPaymentService`, `QrSettlementService`, `PaymentEventAuditService`):**
   - Khởi tạo phiên QR (`POST /api/invoices/{id}/qr-payment`): tạo bản ghi `PENDING` trong `payment_transactions` (hết hạn sau 15 phút, idempotent theo `(payment_channel, request_id)`).
   - Tiếp nhận callback (`POST /api/payments/qr/callback`):
     1. Kiểm tra chữ ký HMAC-SHA256 header `X-Payment-Signature` (`PaymentSignature.verify`).
     2. Chống xử lý trùng event theo `(payment_channel, event_id)` (`uk_payment_event_provider_event`).
     3. Khớp `provider_reference` với `payment_transactions`: không thấy → ghi `payment_events` trạng thái **`UNMATCHED`**; sai chữ ký → **`INVALID_SIGNATURE`**; sai tiền tệ (`!= VND`) hoặc `amount != expected_amount` → **`MISMATCH`**; `PENDING` → **`PENDING`**; `FAILED` → **`FAILED`**; quá hạn `expires_at` hoặc `EXPIRED` → **`EXPIRED`**.
     4. Nếu hợp lệ và chưa hết hạn → gọi `QrSettlementService.settle(...)` (giữ thứ tự khóa `period -> transaction -> invoice -> receipt`) để gọi `PaymentCompletionService.complete(...)` chuyển hóa đơn thành `PAID` + tạo `receipt`, cập nhật `payment_transactions.status = 'SUCCESS'` và ghi event **`SETTLED`**. Nếu hóa đơn đã được thu trước đó (`INVOICE_ALREADY_PAID`) → ghi **`DUPLICATE`**; lỗi nghiệp vụ/hệ thống khác → **`REVIEW`**.
   - **Tra cứu ngoại lệ đối soát:** `GET /api/payment-reconciliation` lọc `payment_events` có `disposition IN ('MISMATCH','DUPLICATE','UNMATCHED','INVALID_SIGNATURE','REVIEW','EXPIRED')`. Các bản ghi ngoại lệ tuyệt đối **không** sinh phiếu thu và **không** được cộng vào doanh thu thực thu trong thống kê (`ReportRepository`, `InvoiceStatisticsRepository`).

### 4.5. `ReceiptService` hợp nhất & tính bất biến
- **Dùng chung 2 luồng (`INVOICE` & `DONATION`):**
  - `createInvoiceReceipt(CreateInvoiceReceiptCommand)`: Khóa chống trùng `receipts.findLockedByInvoiceId(invoiceId)` (nếu có trả `409 RECEIPT_ALREADY_EXISTS`), kiểm tra `payerUserId` là `RESIDENT`, tạo mã `PT-yyyyMM-XXXXXX` duy nhất và snapshot đầy đủ (`payer_name_snapshot`, `apartment_code_snapshot`, `items_snapshot`). Trong luồng thu phí thực tế (tiền mặt & QR), `PaymentCompletionService` cũng tạo bản ghi trực tiếp vào cùng bảng `receipts` với các ràng buộc khóa & snapshot tương ứng.
  - `createDonationReceipt(CreateDonationReceiptCommand, String sourceTransactionId)`: Cho phép **nhiều lần đóng góp** cho cùng `(householdId, donationCampaignId)` với cả `CASH` (bắt buộc `confirmedByUserId`, `sourceTransactionId = null`) và `QR` (tự gán `sourceTransactionId` nếu chưa truyền từ cổng thanh toán để thỏa constraint `chk_receipts_confirmation`). Tự động gắn `payerUserId` bằng tài khoản chủ hộ nếu hộ đang cư trú (`household.isResiding()`), hoặc `null` nếu hộ đã chuyển đi.
- **Tính bất biến & Cách ly dữ liệu (`ReceiptController` & `ReceiptService`):**
  - Không có bất kỳ endpoint `POST`, `PUT`, `PATCH`, `DELETE` nào trên `/api/receipts`.
  - Mọi truy vấn `GET /api/receipts`, `/api/receipts/me`, `/api/receipts/{id}` của `RESIDENT` đều bị ép điều kiện `payer_user_id = currentUser.id` (trả `403 FORBIDDEN` nếu cố truy vấn hộ khác hoặc phiếu thu của chủ hộ cũ cùng căn hộ).

---

## 5. Danh sách màn hình Frontend (`frontend/src/app/App.tsx`)

### 5.1. Trang Công khai & Khách (Chưa đăng nhập)
| Route | Component | Quyền | Chức năng chính |
|---|---|---|---|
| `/` | `IntroductionPage` | Công khai | Trang giới thiệu tổng quan hệ thống BlueMoon và điều hướng tới màn hình đăng nhập. |
| `/login` | `LoginPage` | Khách (`GuestRoute`) | Đăng nhập bằng username/password, hỗ trợ luồng yêu cầu quên mật khẩu (`/api/auth/forgot-password`). |
| `/reset-password` | `ResetPasswordPage` | Khách (`GuestRoute`) | Đặt lại mật khẩu từ token nhận qua email. |
| `/403` | `StatusRoute` | Công khai | Hiển thị thông báo không có quyền truy cập. |

### 5.2. Trang Dùng chung (Mọi tài khoản đã đăng nhập: `ADMIN`, `STAFF`, `RESIDENT`)
| Route | Component | Quyền | Chức năng chính |
|---|---|---|---|
| `/dashboard` | `DashboardPage` | Tất cả role | Tổng quan phân tách theo role: `ADMIN`/`STAFF` xem số liệu toàn khu (căn hộ, hộ, nhân khẩu, yêu cầu chờ duyệt, công nợ tháng, dòng tiền thực thu, quyên góp, ngoại lệ đối soát); `RESIDENT` xem hộ mình, hóa đơn chưa thu và phiếu thu gần đây. |
| `/news` | `NewsPage` | Tất cả role | Xem bảng tin tức, sự kiện, lịch bảo trì; `ADMIN`/`STAFF` có trình soạn thảo bài viết (`ArticleComposer`) và nút xóa bài viết. |
| `/news/:id` | `NewsDetailPage` | Tất cả role | Xem chi tiết bài viết tin tức; với bài thuộc chuyên mục Quyên góp hỗ trợ hiển thị VietQR và lịch sử giao dịch SePay. |
| `/notifications` | `NotificationsPage` | Tất cả role | Xem nhật ký thông báo hệ thống (`ADMIN`/`STAFF` xem thông báo email/nhắc thu phí). |
| `/profile` | `ProfilePage` | Tất cả role | Xem & cập nhật thông tin hồ sơ cá nhân (`RESIDENT` chỉ sửa email, không nhập phone) và đổi mật khẩu. |
| `/apartments` | `ApartmentsPage` | `ADMIN`, `STAFF`, `RESIDENT` | `ADMIN`/`STAFF`: thống kê căn hộ (tổng/đang ở/trống), lọc/tìm kiếm, thêm/sửa căn hộ, xuất Excel; `RESIDENT`: xem căn hộ hiện tại của hộ mình. |
| `/apartments/:id` | `ApartmentDetailPage` | `ADMIN`, `STAFF`, `RESIDENT` | Chi tiết căn hộ, hộ gia đình đang cư trú và lịch sử hộ đã từng ở tại căn hộ. |
| `/receipts` | `ReceiptsPage` | `ADMIN`, `STAFF`, `RESIDENT` | `ADMIN`/`STAFF`: tra cứu/lọc toàn khu, xem chi tiết/in chứng từ A4/A5, xuất Excel (kèm chế độ xem lượt ủng hộ theo đợt `DonationReceiptsView`); `RESIDENT`: tra cứu/in phiếu thu của chính mình. |
| `/donation-campaigns` | `DonationCampaignsPage` | `ADMIN`, `STAFF`, `RESIDENT` | `ADMIN`/`STAFF`: tạo/sửa/đóng đợt, gửi email thông báo cư dân, ghi nhận đóng góp Tiền mặt/Chuyển khoản QR kèm xem QR, xuất Excel; `RESIDENT`: xem các đợt `OPEN`, tạo QR đóng góp (kèm mô phỏng chuyển khoản ở dev) và xem lịch sử chứng từ đóng góp của hộ. |

### 5.3. Trang Dành riêng cho Cư dân (`RESIDENT`)
| Route | Component | Quyền | Chức năng chính |
|---|---|---|---|
| `/my-household` | `OwnHouseholdPage` | `RESIDENT` | Xem thông tin hộ gia đình đang cư trú, danh sách thành viên, cập nhật SĐT thành viên và gửi yêu cầu thay đổi nhân khẩu trực tiếp. |
| `/my-requests` | `MyRequestsPage` | `RESIDENT` | Xem danh sách yêu cầu cư trú đã gửi, thống kê trạng thái (`PENDING`/`APPROVED`/`REJECTED`/`CANCELLED`), gửi mới hoặc hủy yêu cầu đang chờ duyệt. |
| `/my-invoices` | `MyInvoicesPage` (billing) | `RESIDENT` | Tra cứu danh sách hóa đơn của chính tài khoản, thanh toán qua VietQR / SePay và xem chi tiết hóa đơn. |
| `/my-sepay-invoices`, `/my-invoices/:id` | Redirect | `RESIDENT` | Chuyển hướng thống nhất về `/my-invoices`. |

### 5.4. Trang Quản trị & Vận hành (`ADMIN`, `STAFF`)
| Route | Component | Quyền | Chức năng chính |
|---|---|---|---|
| `/households` | `HouseholdsPage` | `ADMIN`, `STAFF` | Thống kê, tìm kiếm/lọc danh sách hộ gia đình (đang ở/đã chuyển đi), wizard tiếp nhận hộ mới (`HouseholdCreateModal`), xuất Excel. |
| `/households/:id` | `HouseholdDetailPage` | `ADMIN`, `STAFF` | Chi tiết hộ gia đình, thêm/sửa/chuyển đi thành viên, đổi chủ hộ (`ChangeRepresentativeModal`), xác nhận cả hộ chuyển đi, xem lịch sử biến động & đăng ký cư trú. |
| `/residents` | `ResidentsPage` | `ADMIN`, `STAFF` | Thống kê, lọc/tìm kiếm nhân khẩu toàn khu (CCCD che trừ 4 số cuối trên bảng/Excel), thêm/sửa nhân khẩu, xuất Excel. |
| `/residents/:id` | `ResidentDetailPage` | `ADMIN`, `STAFF` | Hồ sơ chi tiết nhân khẩu (hiển thị đầy đủ CCCD theo quyền quản lý), chỉnh sửa, ghi nhận rời hộ và lịch sử biến động. |
| `/residence-requests` | `ResidenceRequestsPage` | `ADMIN`, `STAFF` | Thống kê, tìm kiếm/lọc toàn bộ 8 loại yêu cầu cư dân, xem đối chiếu trước/sau và Phê duyệt/Từ chối kèm ghi chú hoặc cấp tài khoản chủ hộ mới. |
| `/residence-registrations` | `ResidenceRegistrationsPage` | `ADMIN`, `STAFF` | Quản lý hồ sơ Thường trú / Tạm trú / Tạm vắng (lọc hiệu lực theo ngày `asOfDate`), tạo mới (hỗ trợ tiếp nhận khách tạm trú mới), kết thúc đăng ký, xuất Excel. |
| `/residence-events` | `ResidenceEventsPage` | `ADMIN`, `STAFF` | Tra cứu nhật ký toàn bộ biến động cư trú theo khoảng ngày/loại biến động, xác nhận giờ hiệu lực cho mốc chốt phí và xuất Excel. |
| `/fee-types` | `FeeTypesPage` | `ADMIN`, `STAFF` | Quản lý danh mục khoản phí (`SERVICE`, `MANAGEMENT`), sửa mô tả/tên, bật/tắt trạng thái sử dụng và xuất Excel. |
| `/fee-periods` | `FeePeriodsPage` | `ADMIN`, `STAFF` | Thống kê, tìm kiếm/lọc các đợt thu phí, tạo đợt thu mới, chỉnh sửa thời gian, bắt đầu phát hành hóa đơn (`PeriodStartDialog`), tạm dừng/tiếp tục thu (`PeriodPauseControl`), xuất Excel. |
| `/fee-periods/:id` | `FeePeriodDetailPage` | `ADMIN`, `STAFF` | Thiết lập/sửa/xóa đơn giá khoản phí trong kỳ, đối chiếu hộ chịu phí trước khi bắt đầu thu, chốt thời điểm, đóng đợt thu. |
| `/invoices` | `UnifiedInvoicesPage` | `ADMIN`, `STAFF` | Tra cứu toàn bộ hóa đơn theo đợt thu/trạng thái (`UNPAID`/`PAID`/`OVERDUE`), mở mã QR thanh toán và xuất Excel. |
| `/invoices/:id` | `UnifiedInvoiceDetailPage` | `ADMIN`, `STAFF` | Chi tiết hóa đơn, các khoản phí cấu thành, xác nhận thu tiền mặt, mở QR, gửi email nhắc nợ và xem lịch sử gửi mail của hóa đơn. |
| `/payment-reconciliation` | `PaymentReconciliationPage` | `ADMIN`, `STAFF` | Giám sát và lọc các sự kiện giao dịch QR bất thường/ngoại lệ đối soát (`MISMATCH`, `DUPLICATE`, `UNMATCHED`, `INVALID_SIGNATURE`, `REVIEW`, `EXPIRED`) và xuất Excel. |
| `/statistics` → `/statistics/donations` | `DonationsPage` (trong `StatisticsLayout`) | `ADMIN`, `STAFF` | Báo cáo thống kê quyên góp tự nguyện theo năm/đợt/trạng thái, biểu đồ cột thực thu, bảng chi tiết lượt/số hộ và xuất Excel. |
| `/statistics/fees` | `InvoiceStatisticsPage` | `ADMIN`, `STAFF` | Báo cáo công nợ hóa đơn theo kỳ (`tổng phải thu`, `đã thu`, `chưa thu`, `quá hạn`, biểu đồ so sánh các tháng) tách biệt với dòng tiền thực thu theo ngày. |
| `/statistics/residency` | `ResidencyStatisticsPage` | `ADMIN`, `STAFF` | Thống kê tỷ lệ lấp đầy căn hộ, nhân khẩu đang ở, Thường trú / Tạm trú / Tạm vắng hiệu lực tại ngày truy vấn, danh sách biến động cư trú và xuất Excel. |
| `/invoice-statistics`, `/donations`, `/sepay-invoices` | Redirect | `ADMIN`, `STAFF` | Chuyển hướng về các đường dẫn chuẩn (`/statistics/fees`, `/statistics/donations`, `/invoices`). |
| `/users` | `UsersPage` | `ADMIN`, `STAFF` | Quản lý tài khoản nội bộ & cư dân (`ADMIN` cấp tài khoản mới, đổi vai trò `ADMIN`/`STAFF`; `STAFF` chỉ xem/sửa/khóa mở tài khoản `RESIDENT` khi hộ đã chuyển đi), xuất Excel. |
| `/settings/integrations` | `IntegrationSettingsPage` | Chỉ `ADMIN` | Cấu hình tài khoản ngân hàng VietQR, SePay API token, Webhook secret và Gmail SMTP (mã hóa AES-GCM tại backend). |
| `/dev/ui` *(chỉ DEV)* | `UiPreviewPage` | Chỉ `ADMIN` (môi trường dev) | Trang xem trước bộ component UI chuẩn BlueMoon Modern. |
