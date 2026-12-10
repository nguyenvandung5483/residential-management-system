# Database BlueMoon

## Chọn hộ chịu phí theo đợt — V32/B32

Khi lịch sử cùng ngày chưa xác định được người chịu phí, hộp thoại bắt đầu thu chỉ hỏi **Tính tiền cho hộ nào?** Quản lý chọn hộ trong danh sách liên quan đến căn hộ; có thể chọn không tính tiền khi căn hộ có biến động chuyển vào/chuyển đi trong ngày. Không yêu cầu nhập giờ hoặc căn cứ.

Lựa chọn được kiểm tra lại và lưu trong `fee_period_payer_choices` cùng người xác nhận, trong cùng giao dịch bắt đầu thu và phát hành hóa đơn. Chỉ áp dụng cho đợt thu được chọn, không sửa lịch sử cư trú. Hủy hoặc bắt đầu thất bại không lưu lựa chọn. Bắt đầu lại trả kết quả cũ. V32 thêm bảng này; Maven đóng gói schema mới thành B32.

## Giờ hiệu lực cư trú — V31/B31

V31 bổ sung `residence_events.effective_at` (UTC, độ chính xác microsecond) và bảng `residence_effective_time_confirmations` lưu giờ đã xác nhận, căn cứ, người xác nhận và thời điểm xác nhận. Dữ liệu cũ giữ `NULL`; migration không suy đoán giờ và không thay đổi hóa đơn. Maven đóng gói schema hiện tại thành B31 cho database mới; database hiện hữu nâng bằng V31 khi backend khởi động.

Biến động nhập cho ngày hiện tại có hiệu lực tại thời điểm ghi nhận. Biến động nhập lùi ngày giữ giờ chưa xác định. Hệ thống chọn hộ tại khoảng `[chuyển vào, chuyển đi)` và chọn chủ hộ mới từ đúng giờ đổi chủ hộ khi có đủ dữ liệu. Từ V32, trường hợp chưa rõ được xử lý bằng chọn hộ theo đợt ở trên. Giờ đã xác nhận không được ghi đè; hóa đơn đã phát hành giữ nguyên người chịu phí. Dữ liệu sai snapshot hoặc thiếu lịch sử vẫn phải được đối chiếu riêng.

## Bản tích hợp bốn nhánh — V30/B30

Nguồn hóa đơn duy nhất là module `invoice`: bắt đầu đợt thu tạo hóa đơn có snapshot người chịu trách nhiệm. API SePay `/api/billing/invoices/**` đọc cùng các hóa đơn này; xác nhận giao dịch đi qua `PaymentCompletionService` để tạo phiếu thu và chống ghi nhận trùng. Không dùng bộ bảng hóa đơn/thanh toán riêng từ nhánh SePay cũ.

V29 bổ sung chiến dịch đóng góp tự nguyện và liên kết phiếu thu; V30 bổ sung lịch sử email. Tại thời điểm tích hợp, Maven đóng gói schema thành B30 cho database mới. Database đang ở V28 nâng bằng V29 rồi V30; các migration đã áp dụng V1–V28 được giữ nguyên. Các baseline và phần mô tả bên dưới là lịch sử. Sao lưu trước khi nâng database có dữ liệu.

## Task 05 — V25/B25

Schema hiện tại bổ sung `fee_period_start_results` (kết quả lần bắt đầu đầu tiên, PK đợt, cutoff/count/tổng tiền bất biến) và `payment_notifications` (thông báo IN_APP, UNIQUE invoice_id, FK hóa đơn/tài khoản nhận, snapshot tên đợt/mã hóa đơn/tiền/hạn/nội dung). V25 chỉ thêm hai bảng rỗng, không tự bắt đầu, phát hành, gửi thông báo hoặc backfill đợt cũ.

Maven đóng gói database.sql thành **B25**; giữ nguyên snapshot **B24** cho DB V24 và kiểm thử nâng cấp. DB V24 chuẩn nâng bằng V25; DB mới dùng B25. Các phần V24 trở xuống là lịch sử. Task 05 chỉ chạy migration trên schema MySQL kiểm thử riêng; không chạy hoặc repair DB ứng dụng, không sửa migration cũ.

## Sửa DB local khi chạy ứng dụng — 04/12/2026

Theo yêu cầu giữ dữ liệu, DB `bluemoon` đã được sao lưu vào `database/backups/bluemoon-before-v17-repair-20261204173017.sql` trước khi sửa. Nguyên nhân V17 thất bại: sáu bảng tài chính từ schema cũ đã tồn tại, không khớp schema migration. Đã xác nhận tất cả đều rỗng, giữ nguyên chúng bằng cách đổi tên sang `phase11_legacy_*`, repair bản ghi V17 thất bại và chạy nguyên bản V17–V24. Không thay checksum hoặc nội dung migration nguồn, không reset DB.

Quy trình đã chạy thử trên bản sao trước khi áp dụng DB chính; hash dữ liệu của toàn bộ 20 bảng gốc được đối chiếu trước/sau (các bảng tài chính đối chiếu ở tên lưu trữ). DB chính giữ 6 tài khoản, 1 hộ, 2 cư dân, 2 yêu cầu cư trú; Flyway V24, không còn migration thất bại. Backend khởi động và kiểm tra đăng nhập/đăng xuất ADMIN/STAFF qua frontend đều qua.

Bằng chứng cục bộ: `.local/application-migration-repair.json`, `.local/application-migration-rehearsal.log`, `.local/application-migration-repair.log`, `.local/RepairApplicationMigration.java`. Đây là sửa một lần cho DB local đã kiểm tra; launcher không tự repair hoặc đổi tên bảng khi khởi động.

## Một schema hiện tại

### Phase 12 — Giao dịch QR và đối soát — V28/B28

V28 thêm `payment_transactions` để theo dõi phiên/ý định, số tiền yêu cầu và trạng thái; `payment_events` append-only ghi callback cả hợp lệ lẫn ngoại lệ, kể cả callback không khớp phiên. Baseline B28 được sinh từ `database.sql`. Adapter hiện chỉ mô phỏng trong profile dev; chưa áp migration vào database ứng dụng.

### Hóa đơn — P11.01, V24/B24

Schema mới nhất là **V24**, đóng gói nguyên bytes từ database.sql thành **B24**; B23 được giữ làm snapshot. V24 chỉ thêm invoices/invoice_items rỗng và UNIQUE households(id,apartment_id) phục vụ FK ghép, không thay dữ liệu cũ hoặc sửa migration đã áp dụng. Các mô tả V23 trở xuống bên dưới là lịch sử từng bước.

- invoices: số hóa đơn duy nhất, căn hộ/hộ lịch sử/đợt thu/tài khoản chịu trách nhiệm/người phát hành; snapshot mã/diện tích căn hộ và tên chủ hộ; total_amount DECIMAL(18,0), UNPAID mặc định hoặc PAID, issued_at bắt buộc. UNIQUE căn hộ/đợt chống trùng cả khi hai hộ lần lượt cư trú; UNIQUE(id,total_amount) chuẩn bị FK phiếu thu sau này.
- invoice_items: FK hóa đơn/loại phí, UNIQUE(invoice_id,fee_type_id); snapshot tên phí/đơn vị/diện tích/đơn giá và thành tiền. Diện tích DECIMAL(10,2), giá DECIMAL(15,2), tiền DECIMAL(18,0); CHECK dương và amount=ROUND(area_snapshot*unit_price_snapshot,0), đơn vị VND/M2/MONTH. Không tính tiền tự động trong entity.
- FK đều RESTRICT, không cascade xóa tài chính; FK ghép hộ/căn hộ không cho gắn hộ thuộc căn khác. responsible_user_id là tham chiếu lịch sử độc lập với chủ hộ hiện tại. Index kỳ/trạng thái, hộ/kỳ, tài khoản/hộ/thời điểm, issuer và loại phí; các UNIQUE cũng phục vụ truy vấn.
- Entity/repository chỉ phục vụ lưu trữ, chưa có endpoint/service phát hành/thu tiền. Tối thiểu một dòng, tổng bằng tổng dòng, trạng thái đợt, hai khoản bắt buộc và lựa chọn hộ/người chịu phí cần service task sau; không có trigger hoặc ràng buộc liên bảng giả. Không tự chạy migrate trên DB ứng dụng, không repair lịch sử Phase 8 V17 cũ.

**Rà soát trước commit P11.01:** metadata DB ứng dụng `bluemoon` cho thấy V1–V16 thành công, V17 `fee_types` có success=0; checksum V1–V17 khớp mã nguồn. DB đã có invoices/invoice_items nhưng không có history V24; invoices thiếu responsible_user_id, household_id nullable và còn snapshot điện thoại/địa chỉ/tên hộ cũ. Vì vậy **chưa an toàn để nâng DB này bằng bộ migration hiện tại**, dù V23 chuẩn → V24 và database mới đã được kiểm chứng. Cần sao lưu/đối chiếu nguồn gốc và dữ liệu các bảng trước khi lập migration chuyển đổi riêng; không repair, DROP, baseline cưỡng bức hoặc dùng IF NOT EXISTS để che sai khác. Lần rà soát chỉ SELECT metadata/history, không nâng hoặc sửa DB ứng dụng.

### Hợp nhất Phase 8 và billing — V23/B23

Schema hiện hành sau hợp nhất là **V23**, Maven đóng gói thành **B23**. Giữ nguyên billing V17–V22 và snapshot B22; migration đăng ký cư trú trùng số V17 được chuyển nguyên nội dung sang `V23__residence_registrations_and_requests.sql`. Baseline mới gồm cả cư trú và thu phí. Các mô tả V22 trở xuống bên dưới là lịch sử từng bước.

**Không chạy nâng cấp tự động trên database đã áp V17 cư trú hoặc baseline B17 cư trú của nhánh Phase 8 cũ.** Hai nhánh có lịch sử V17 khác nhau; phải sao lưu, đối chiếu schema/Flyway history và lập phương án chuyển đổi riêng trước khi chạy bản hợp nhất. Không repair checksum, xóa history hoặc reset dữ liệu để bỏ qua xung đột. Database billing V22 có thể nâng bằng V23; database mới dùng B23. Việc merge mã không chuyển đổi database đang dùng.

[**database.sql**](database.sql) là schema hiện tại sau **V24**, gồm cấu trúc hóa đơn, đăng ký cư trú, danh mục/đợt thu, thời gian riêng và lịch sử điều chỉnh cùng các module trước đó. Không chứa dữ liệu cá nhân/mẫu. Các bảng lịch/Settings cũ chỉ giữ lưu trữ để bảo toàn lịch sử, không còn entity/API nghiệp vụ đọc ghi. Thiết kế v1.0 theo [spec](../BlueMoon_v1.0_Codex_Spec.md).

Maven sinh `B24__database.sql` nguyên bytes từ database.sql. Database mới dùng B24; database hợp nhất V23 nâng bằng V24, giữ snapshot B23 và toàn bộ migration cũ. Database Phase 8 cũ cần đối chiếu như cảnh báo trên. Không import schema tạo mới lên dữ liệu đang dùng.

### Thời gian độc lập (V22)

- Thêm `fee_periods.due_date DATE NULL`, copy từ `fee_period_schedules.due_date` nếu có snapshot thật. Không suy diễn hạn từ tháng/năm, Settings hoặc ngày kết thúc. Chưa biết hạn giữ NULL; không thay đổi mốc bắt đầu/kết thúc, giá hoặc dữ liệu cư trú.
- Tận dụng collection_started_at, expected_end_date, closed_at đã có; không thêm mốc dự kiến/nhắc/đến thu/chờ. Audit bổ sung previous_due_date/new_due_date; các cột mới của lịch sử cũ giữ NULL vì không biết thông tin tại thời điểm đó.
- Hai ngày bắt buộc khi tạo qua API; end >= due và >= ngày bắt đầu thực tế khi sửa. Chỉ pending được đổi due, active chỉ đổi end, CLOSED không sửa. Validation ở backend; cột DB nullable và không thêm CHECK chéo ngày để giữ các legacy thiếu hạn/ngày cũ không nhất quán. Không tự sửa dữ liệu lịch sử để ép constraint.
- Không DROP các bảng archive hoặc sửa migration V1–V21. Đã gỡ controller/service/entity/repository/DTO Settings/chốt lịch đang vận hành; chỉ migration SQL cũ và dữ liệu lưu trữ còn tồn tại. Runtime list/detail đọc thời gian trực tiếp từ fee_periods, không phụ thuộc archive.

### Tên/mô tả đợt thu và khoản phí áp dụng (V21)

- `fee_periods.name VARCHAR(150) NOT NULL`, CHECK không trắng; `description VARCHAR(500) NULL`. Backfill duy nhất tên từ tháng/năm theo “Thu phí chung cư tháng MM/YYYY”; giữ nguyên mọi ID, giá, lịch, created_at, pricing_locked_at, collection_started_at, closed_at và expected_end_date. Không tạo mốc hoặc phát hành giả.
- `period_fee_items.applicable BOOLEAN NOT NULL DEFAULT TRUE`, CHECK 0/1 và index(fee_period_id,applicable). Row thiếu là chưa thiết lập; row false là đã loại khỏi bản cấu hình, không phải giá 0. Thêm lại dùng cùng row với giá mới. Unique cũ (period,type) và FK/giá dương giữ nguyên; không xóa loại phí trong danh mục.
- Phải có cả SERVICE/MANAGEMENT đang áp dụng trước boundary bắt đầu. Các câu truy vấn giá phục vụ phát hành phải lọc applicable=true. Cấu hình bản nháp có thể chưa đủ; không tự sửa dữ liệu đã khóa hoặc ép thêm phí cho legacy.
- V21 được kiểm tra trên V20 có dữ liệu giá/lịch và baseline B21 mới, gồm legacy CLOSED chưa bắt đầu. Đối chiếu hash V1–V20 không thay đổi; 16 refs local/tracking chưa có V21. Database ứng dụng hiện lỗi V17/bảng ngoài Flyway chưa được nâng, không repair/reset để vượt lỗi.

### Thời gian đợt thu và lịch sử điều chỉnh (V20)

- Bổ sung `fee_periods.expected_end_date DATE NULL` (mốc quản lý riêng), `collection_started_at DATETIME(6) NULL` (bắt đầu thực tế) và `timing_revision BIGINT NOT NULL DEFAULT 0` (chống ghi đè). Index expected_end_date; CHECK revision không âm, started yêu cầu pricing_locked_at, closed_at không trước started_at. Không suy ra dữ liệu cũ từ pricing_locked_at/created_at, không seed ngày kết thúc bằng hạn thanh toán.
- Bắt đầu dự kiến dùng issue_date của snapshot; kết thúc thực tế dùng closed_at đã có. Chờ/ngày đến thu/hạn thanh toán dùng bảng lịch/version đã có, không thêm cột trùng. Không đổi status enum: OPEN chưa/đang thu phân biệt qua collection_started_at, CLOSED đã kết thúc.
- `fee_period_timing_changes`: id, fee_period_id FK, revision, previous_end_date nullable, new_end_date bắt buộc, reason VARCHAR(500) tùy chọn, changed_by FK users, changed_at. Unique(period,revision), revision > 0, các FK RESTRICT. Ứng dụng chỉ thêm lịch sử, không có endpoint sửa/xóa.
- V20 là migration cộng thêm, giữ nguyên V1–V19; test nâng V19 có dữ liệu lịch/giá và baseline B20 mới. Chỉ expected_end_date/revision/audit thay đổi khi chỉnh thời gian; đơn giá, snapshot lịch và Settings không đổi. Không tự CLOSED theo ngày kết thúc dự kiến. Database ứng dụng lỗi Flyway V17 chưa được nâng; dùng schema thử nghiệm riêng để kiểm chứng.

### Lịch thu dùng chung và snapshot từng kỳ (V19)

- `billing_schedule_versions`: phiên bản append-only gồm effective_year/month, issue_day/due_day (1–31, due >= issue), collection_wait_days (INT không âm), notification_channel (`IN_APP`), created_by FK users, created_at. Index hiệu lực (năm/tháng/id) chọn phiên bản mới nhất tại kỳ. Không có lịch seed mặc định.
- `billing_schedule_state`: singleton id = 1 với latest_version_id FK nullable. Bản ghi kỹ thuật duy nhất dùng khóa giao dịch và revision để chống lưu đè; Settings không được sửa tại chỗ trong bảng phiên bản.
- `fee_period_schedules`: PK/FK fee_period_id bảo đảm một snapshot mỗi kỳ; schedule_version_id, issue_date, due_date, reminder_from_date, collection_from_date, finalized_by, finalized_at. CHECK thứ tự ngày, index phục vụ mốc phát hành/nhắc/đến thu, các FK RESTRICT. Kênh và quy tắc cấu hình truy vấn từ phiên bản bất biến; không lưu trùng tên kỳ/loại phí.
- V19 chỉ thêm ba bảng và singleton kỹ thuật. Không sửa giá, dữ liệu cư trú hoặc tự chốt lịch các kỳ cũ. B18 được giữ nguyên; kiểm tra nâng V18 → V19 và B19 rỗng trên schema riêng. Database ứng dụng đang lỗi V17/bảng tạo ngoài Flyway cần đối chiếu riêng, không skip/repair history để vượt qua.

### Phase 10A — fee_periods và period_fee_items (V18)

- `fee_periods`: id BIGINT, year SMALLINT (1–9999), month TINYINT (1–12), status ENUM OPEN/CLOSED mặc định OPEN, pricing_locked_at/closed_at DATETIME(6) nullable, created_by FK users, created_at. Unique(year,month); CHECK tháng/năm và tương ứng CLOSED ↔ closed_at khác NULL. Index status/year/month, created_by, pricing_locked_at. Không lưu name suy ra từ tháng/năm.
- `period_fee_items`: id BIGINT, fee_period_id FK fee_periods, fee_type_id FK fee_types, unit VARCHAR(32) cố định/mặc định VND/M2/MONTH, unit_price DECIMAL(15,2) > 0, created_at. Unique(fee_period_id,fee_type_id), index fee_type_id; không snapshot tên/mã phí và không có float/double.
- Ba FK mới đều RESTRICT khi xóa/cập nhật khóa; không cascade xóa dữ liệu tài chính. V18 chỉ tạo thêm hai bảng rỗng, không seed kỳ/giá hoặc thay bảng cư trú. MySQL DDL không được giả định rollback; chạy backup/validate trước nâng cấp ứng dụng, không sửa checksum hoặc reset dữ liệu cũ.
- OPEN/CLOSED và pricing_locked_at là hai chiều độc lập: kỳ OPEN có thể đã khóa giá, kỳ đóng chưa phát hành có thể không có pricing_locked_at. Điều kiện không cấu hình khi đóng/khóa là kiểm tra service trong transaction với khóa dòng kỳ; không dùng CHECK liên bảng hay giả định direct SQL cũng chịu khóa nghiệp vụ. Mọi code phát hành sau này phải tham gia service khóa giá chung trước khi tạo chứng từ.
- Schema hiện tại có 11 bảng (9 nghiệp vụ, 2 kỹ thuật). Chưa có Settings lịch thu, hóa đơn hoặc thanh toán.

### Phase 9A — fee_types (V17)

V17 chỉ thêm `fee_types`, không chỉnh dữ liệu/tables cư trú. Bảng gồm id BIGINT, code VARCHAR(32), name VARCHAR(120), description VARCHAR(500) nullable, calculation_method ENUM('BY_AREA'), active BOOLEAN mặc định TRUE, created_at/updated_at DATETIME(6). Code chỉ SERVICE/MANAGEMENT với collation phân biệt hoa/thường và CHECK; name dùng utf8mb4_unicode_ci, unique mã/tên kể cả phí ngừng dùng; CHECK tên không rỗng, method BY_AREA, active 0/1. Không seed danh mục hoặc đơn giá. Phase 10 dùng id làm FK RESTRICT/NO ACTION, giá thuộc period_fee_items theo spec, không thuộc bảng này.

Tại mốc V17 có 9 bảng (7 nghiệp vụ và 2 kỹ thuật), gồm danh mục phí độc lập; V18 bổ sung kỳ thu/đơn giá như mô tả trên. Khi nâng database đang dùng: sao lưu, chạy Flyway validate/migrate và Hibernate validate; không chạy lại schema tạo mới, không reset hoặc sửa checksum. V17/V18 là DDL cộng thêm trên MySQL; nếu đã tồn tại bảng cùng tên ngoài Flyway, dừng để đối chiếu thay vì tự bỏ bảng hoặc dùng CREATE TABLE IF NOT EXISTS.

`V1–V17`, `B10`, `B12`, `B13` và `B14` trong `backend/src/main/resources/db/migration/` là lịch sử kỹ thuật, không phải schema hiện tại để team chọn/sửa. Các baseline cũ giữ nguyên bytes/checksum để database đã cài tiếp tục validate được. Chỉ sửa `database/database.sql` khi thiết kế schema hiện tại, đồng thời thêm migration nâng cấp; không sửa lịch sử đã áp dụng.

Các mốc nâng cấp chính:
- **V11:** dừng với lỗi rõ ràng nếu còn user role `OWNER`, không tự chuyển tài khoản hoặc xóa dữ liệu.
- **V12 (`V12__independent_apartments.sql`):** chuẩn hóa `apartments` về đúng 6 cột (`id`, `code`, `floor` 1–30, `area` `DECIMAL(10,2) > 0`, `created_at`, `updated_at`), bỏ `status`, `payer_*`, `owner_user_id` và `apartment_code_sequence`.
- **V13–V14:** mở rộng `residence_requests.request_type` cho `ADD_RESIDENT` (`resident_id` nullable trước khi duyệt) và tạo bảng `residence_events`.
- **V15 (`V15__household_residency_lifecycle.sql`):** chuẩn hóa mô hình mỗi hộ gia đình là một đợt cư trú tại căn hộ (`move_in_date NOT NULL`, thêm `move_out_date`, `CHECK (move_out_date IS NULL OR move_out_date >= move_in_date)`, cột sinh `current_apartment_id` stored unique để tại một thời điểm mỗi căn hộ chỉ có tối đa một hộ đang cư trú và `user_id NOT NULL UNIQUE`); chuẩn hóa `residents` (`birth_date NOT NULL`, `gender NOT NULL`, `identity_number`, `active BOOLEAN NOT NULL DEFAULT TRUE`, hai cột sinh `active_head_household_id` unique và `active_identity_number` unique); bỏ `households.code`, `households.status`, `households.representative_resident_id`, cột `residents.status` cũ và bảng `household_code_sequence`. Migration chặn rõ ràng nếu còn hộ có `move_in_date IS NULL` (không tự suy diễn từ `created_at`) hoặc dữ liệu vi phạm khóa duy nhất.
- **V16 (`V16__intake_identity_constraints.sql`):** chuẩn hóa `residents.identity_number` thành `VARCHAR(12) NOT NULL`, `UNIQUE uk_residents_identity_number` toàn hệ thống và `CHECK (REGEXP_LIKE(identity_number, '^[0-9]{12}$', 'c'))`; bỏ `active_identity_number`.
- **V17 (`V17__residence_registrations_and_requests.sql`):** mở rộng `residence_requests.request_type` thành 8 loại (`UPDATE_RESIDENT`, `ADD_RESIDENT`, `REMOVE_RESIDENT`, `CHANGE_REPRESENTATIVE`, `PERMANENT_RESIDENCE`, `TEMPORARY_RESIDENCE`, `TEMPORARY_ABSENCE`, `MOVE_OUT_HOUSEHOLD`); tạo bảng `residence_registrations` cho thường trú / tạm trú / tạm vắng kèm `start_date`, `end_date` (`end_date >= start_date`, bắt buộc có `end_date` khi không phải `PERMANENT_RESIDENCE`), `address_or_destination`, `reason`, `registered_by`, `ended_by`, `status` (`ACTIVE`/`ENDED`/`CANCELLED`).

Cơ chế baseline: [tài liệu Flyway](https://documentation.red-gate.com/fd/baseline-migrations-273973336.html).

## Khởi tạo và vận hành

Dùng `scripts/setup-local.ps1` theo [README](../README.md). Script tạo database `bluemoon`, database test riêng theo `TEST_DB_URL` (mặc định `bluemoon_test`), tài khoản ứng dụng và server MySQL portable tại `127.0.0.1:3307`. Backend tự chạy Flyway, sau đó Hibernate validate. Không bật đồng thời Spring SQL initialization hoặc tự import schema trước Flyway.

Nếu dùng MySQL khác, tạo database rỗng `utf8mb4` với collation `utf8mb4_unicode_ci`, cấp quyền và cấu hình `DB_*`/`TEST_DB_*` theo mẫu môi trường. Không cần một file `create_database.sql` riêng: setup script đã quản lý việc tạo database local.

Dữ liệu thật ở `.local/mysql/data/`; backup ở `database/backups/` và bị Git bỏ qua. Sao lưu trước khi nâng cấp; không sửa lịch sử hoặc reset database để xử lý lỗi checksum. Không nạp seed viết theo schema cũ vào database hiện tại. Tài khoản dev do `DevDataInitializer` tạo từ biến môi trường; dữ liệu hộ/cư dân tạo qua API/UI để giữ transaction và liên kết tài khoản đúng.

Database kiểm thử có schema riêng kết thúc `_test`, khác tên schema ứng dụng cả khi đổi hoa/thường hoặc host. Cùng một MySQL server local có thể chứa cả hai schema. Bộ chặn đối chiếu `DB_URL`/`TEST_DB_URL` trước khi Spring khởi tạo; không cho Flyway dùng kết nối khác datasource test. Test migration còn phải dùng schema rỗng khác cả hai. Chi tiết và lệnh kiểm tra bộ chặn trong [docs/TESTING.md](../docs/TESTING.md).

## Quy tắc liên hệ, vòng đời cư trú và dữ liệu cũ

- Email chỉ ở `users.email`. `users.phone` chỉ dành cho `ADMIN`/`STAFF`; `RESIDENT` phải `NULL`.
- Điện thoại cư dân chỉ ở `residents.phone`. Hồ sơ `RESIDENT` đọc từ `HEAD` đang `active = TRUE` của hộ có `move_out_date IS NULL` qua `households.user_id`.
- V9 giữ email/điện thoại cũ cần đối chiếu trong `legacy_contact_archive` trước khi bỏ `residents.email` và xóa điện thoại trùng trong `users`. Bảng này không có API cho cư dân.
- Sau V15, `households.user_id` là `NOT NULL UNIQUE`: mỗi đợt cư trú mới cấp một tài khoản `RESIDENT` riêng; khi đổi chủ hộ hoặc hộ chuyển đi, tài khoản cũ bị khóa và thu hồi phiên. Một hộ mới (hoặc hộ chuyển đến ở đợt mới) tạo bản ghi `households` mới mà không ghi đè dữ liệu lịch sử hộ trước.
- V10/V13 lưu yêu cầu `UPDATE_RESIDENT` và `ADD_RESIDENT`, snapshot trước thay đổi và kết quả xét duyệt. Duyệt và sửa dữ liệu chính thức trong cùng transaction; điện thoại/email không nằm trong payload xét duyệt.
- Thành viên rời hộ/qua đời đặt `active = FALSE` thay vì xóa bản ghi; nhờ `active_identity_number` chỉ xét `active = TRUE`, CCCD của người đã rời hộ có thể tiếp nhận lại ở hộ/đợt cư trú mới.

## ERD của schema hiện tại

```mermaid
erDiagram
  USERS ||--o| HOUSEHOLDS : login
  APARTMENTS ||--o{ HOUSEHOLDS : residency_stints
  HOUSEHOLDS ||--o{ RESIDENTS : members
  HOUSEHOLDS ||--o{ RESIDENCE_REQUESTS : requests
  RESIDENTS o|--o{ RESIDENCE_REQUESTS : target
  USERS ||--o{ RESIDENCE_REQUESTS : requester
  USERS o|--o{ RESIDENCE_REQUESTS : reviewer
  RESIDENTS o|--o{ RESIDENCE_EVENTS : subject
  HOUSEHOLDS o|--o{ RESIDENCE_EVENTS : household
  APARTMENTS o|--o{ RESIDENCE_EVENTS : context
  USERS ||--o{ RESIDENCE_EVENTS : actor
  USERS ||--o{ FEE_PERIODS : creator
  FEE_PERIODS ||--o{ PERIOD_FEE_ITEMS : prices
  FEE_TYPES ||--o{ PERIOD_FEE_ITEMS : fee
  FEE_TYPES {
    bigint id PK
    varchar code UK
    varchar name UK
    varchar description
    enum calculation_method
    boolean active
    datetime created_at
    datetime updated_at
  }
```

Tổng cộng có **11 bảng**: 9 bảng nghiệp vụ (`users`, `apartments`, `households`, `residents`, `residence_requests`, `residence_events`, `fee_types`, `fee_periods`, `period_fee_items`) và 2 bảng kỹ thuật (`account_management_lock`, `legacy_contact_archive`; đã bỏ household_code_sequence ở V15 và apartment_code_sequence ở V12). Flyway tự quản lý bảng lịch sử của nó. Chưa có bảng Settings lịch thu, hóa đơn hoặc thanh toán; ERD mục tiêu v1.0 nằm trong spec.

## Database test có lịch sử của nhánh cũ

Không sửa checksum hoặc reset schema cũ để làm test qua. Có thể cấu hình `TEST_DB_URL` sang một tên mới kết thúc `_test` trên server local, rồi chạy `setup-local.ps1 -SkipDownloads` để tạo/cấp quyền schema đó. Setup portable dùng chung tài khoản local cho hai schema, nên `DB_USERNAME`/`TEST_DB_USERNAME` và password tương ứng phải khớp; dùng tài khoản test riêng thì tự chuẩn bị quyền thay vì dùng setup portable.

Trong đợt Phase 1 trên máy hiện tại, cấu hình test đã chuyển sang `bluemoon_v1_test` và giữ nguyên `bluemoon_test` mang lịch sử cũ. File `.env.local` không commit; thành viên mới với cấu hình mặc định vẫn dùng `bluemoon_test` được tạo rỗng trên máy của họ.


## Cập nhật tiếp nhận hộ gia đình (02/12/2026)

Ban quản trị tiếp nhận chủ hộ và toàn bộ thành viên trong một transaction qua `POST /api/household-intake`. Payload giữ `representative`, `account`, `apartmentId`, `moveInDate`, bổ sung `members` (mặc định rỗng). Mỗi thành viên có fullName, birthDate, gender, relationship, identityNumber và phone tùy chọn; không có email hoặc tài khoản riêng. Chủ hộ được gán HEAD, tài khoản RESIDENT. Mỗi nhân khẩu có MOVE_IN trong residence_events, không tạo residence_requests hay đăng ký thường trú tự động. Khóa căn hộ và unique current_apartment_id bảo vệ tiếp nhận đồng thời.

Giao diện có bốn bước: cư trú, chủ hộ/tài khoản, thành viên, xác nhận. Giữ dữ liệu khi quay lại; chủ hộ không thể bị xóa. Tổng nhân khẩu gồm chủ hộ. Yêu cầu nhân khẩu dùng cho thay đổi sau tiếp nhận; cập nhật số điện thoại tiếp tục dùng API liên hệ hiện có và kiểm tra phạm vi hộ.

V16 kiểm tra dữ liệu cũ trước ALTER; identity_number VARCHAR(12) NOT NULL, UNIQUE toàn hệ thống và CHECK đúng 12 chữ số; phone vẫn NULL. Không tạo định danh giả, không xóa hoặc ghi đè dữ liệu cũ. Chạy truy vấn rà soát NULL, sai định dạng và GROUP BY identity_number HAVING COUNT(*) > 1 trước triển khai; sửa bằng giấy tờ xác thực và sao lưu trước migration.

Giới hạn: mô hình residents gắn một household chưa hỗ trợ đầy đủ tái tiếp nhận/chuyển hộ qua nhiều đợt. Khi định danh đã có trong lịch sử, từ chối tạo bản ghi trùng. Cần thiết kế luồng tái sử dụng nhân khẩu và liên kết các đợt cư trú, giữ events của hộ cũ, trước khi mở chức năng tái tiếp nhận.
### Task 12 — V26/B26

Schema mới nhất V26, baseline build B26. V25 thêm kết quả bắt đầu thu/thông báo; V26 thêm receipts dùng chung Phase 14 và khóa chống trùng thanh toán. B25 giữ nguyên cho kiểm tra nâng cấp, không sửa migration cũ. Hợp đồng/khác biệt Phase 14 tại docs/API.md. Không import V24__receipts.sql của nhánh Phase 14 lên lịch sử hiện tại. Không tự migrate/repair DB ứng dụng; các mục V24/B24 bên dưới là lịch sử trước Task 12.
# Tạm dừng / tiếp tục đợt thu (V27)

V27 thêm `fee_periods.collection_paused BOOLEAN NOT NULL DEFAULT FALSE`. Baseline hiện tại B28 được đóng gói từ `database.sql`; B26/B27 cũ được giữ nguyên trong resources để nâng cấp có lịch sử. Không sửa checksum migration cũ. V27 đã áp ở schema test từ lượt trước; V28 chưa được thử migration MySQL hoặc áp vào database ứng dụng.
## Phương tiện và lịch sử gửi xe — Task 01, V33/B33

- `vehicles`: hộ sở hữu (FK households), biển số chuẩn hóa, loại MOTORBIKE/CAR và thời điểm tạo. MOTORBIKE bao gồm xe máy điện. Không lưu hãng/màu hoặc hỗ trợ xe đạp, xe đạp điện.
- `parking_registrations`: mỗi lần đăng ký là một dòng, có ngày bắt đầu, ngày kết thúc, trạng thái ACTIVE/INACTIVE và thời điểm tạo/cập nhật. ACTIVE chưa có ngày kết thúc; INACTIVE bắt buộc có ngày kết thúc không trước ngày bắt đầu. Kết thúc cùng ngày được phép.
- Chuẩn hóa bằng `LicensePlate.normalize`: bỏ khoảng trắng ASCII, dấu chấm và gạch nối, chuyển chữ hoa, sau đó kiểm tra 1–20 ký tự A–Z/0–9. Entity chuẩn hóa trước khi lưu; hàm kiểm tra biển số ACTIVE của repository cũng chuẩn hóa trước khi tìm. DB từ chối biển số chưa chuẩn hóa.
- Cột sinh `active_license_plate` và UNIQUE bảo đảm một biển số chỉ có một đăng ký ACTIVE trên toàn hệ thống, kể cả hai transaction ghi đồng thời. FK ghép bảo đảm biển số đăng ký khớp phương tiện. Khi triển khai service đăng ký, cần flush và xử lý lỗi UNIQUE; kiểm tra tồn tại trước khi ghi chỉ phục vụ thông báo.
- Danh tính phương tiện (hộ, biển số, loại) không sửa qua entity. Khi chuyển hộ, kết thúc đăng ký cũ và tạo hồ sơ phương tiện cho hộ mới; bản ghi cũ giữ nguyên để tra lịch sử. Có thể đăng ký lại cùng phương tiện bằng dòng đăng ký mới.
- Repository không cung cấp thao tác xóa; kết thúc qua `ParkingRegistration.end`, chỉ cho chuyển ACTIVE sang INACTIVE một lần. FK dùng RESTRICT, không cascade xóa lịch sử. Đây là nền tảng lưu trữ; chưa thêm API/UI, tính phí, tự kết thúc theo ngày hoặc tự kết thúc khi hộ chuyển đi.
- DB mới dùng baseline B33 sinh từ `database.sql`; DB V32 nâng bằng V33. Giữ snapshot B32 và không sửa migration cũ. Task này không chạy migration trên DB ứng dụng.
- Kiểm thử: `scripts/backend.ps1 -Task test -TestClass 'VehicleTest,VehicleRepositoryIntegrationTest,SchemaResourceTest'`. Test tích hợp dùng schema riêng qua TestDatabaseGuard.
## Quản lý phương tiện — Task 02, V34/B34

V34 bổ sung snapshot household_id/vehicle_type cho mỗi lần đăng ký và backfill từ phương tiện hiện có. Thay FK ghép biển số bằng FK vehicle_id RESTRICT để cho sửa thông tin hiện tại mà không sửa lịch sử đã kết thúc; snapshot biển số có CHECK chuẩn hóa riêng. Các snapshot của lần ACTIVE được cập nhật cùng phương tiện trong một transaction. UNIQUE biển số ACTIVE vẫn được giữ nguyên.

Cho sửa hộ/biển số/loại/ngày bắt đầu khi ACTIVE; INACTIVE chỉ đăng ký lại, tạo dòng mới và giữ nguyên dòng cũ. Quy tắc này thay thế giới hạn entity bất biến ở mô tả Task 01 bên dưới. Service khóa phương tiện trước thay đổi, khóa hộ khi chọn hộ đăng ký, không cung cấp xóa cứng. Không tự ngừng gửi khi hộ chuyển đi.

Baseline mới B34 đóng gói từ database.sql, giữ snapshot B33. Nâng V33 lên V34 đã được chạy trên schema kiểm thử riêng; DB ứng dụng chưa được migrate trong task này.
## Yêu cầu phương tiện — Task 03/04, V35/B35

V35 mở rộng residence_requests với REGISTER_VEHICLE/STOP_VEHICLE, thêm FK vehicle_id và parking_registration_id cùng index loại/trạng thái. Payload đăng ký được chuẩn hóa; yêu cầu ngừng lưu snapshot và tham chiếu đúng lần gửi xe để kiểm tra lại khi duyệt. Không tạo hệ thống xét duyệt thứ hai.

request_result_notifications lưu kết quả trong ứng dụng cho requested_by; request_id là PK chống thông báo lặp, FK RESTRICT tới yêu cầu/tài khoản, index theo người nhận/thời điểm. Duyệt, cập nhật phương tiện và ghi thông báo dùng một transaction. Không có cascade xóa dữ liệu.

Baseline mới B35 được đóng gói từ database.sql, giữ snapshot B34; DB V34 nâng bằng V35. Kiểm thử đã nâng schema MySQL riêng từ V34 lên V35. DB local cũng đã nâng V35 thành công sau khi sao lưu tại .local/mysql/backups/bluemoon-20261210-180747-584.sql; không repair hoặc sửa migration cũ.
## Phí phương tiện — V36/B36, Task 05/06

V36 mở rộng phương thức tính phí BY_VEHICLE, thêm hai mã danh mục PARKING_MOTORBIKE/PARKING_CAR và đơn giá mặc định 70.000/1.200.000 đ/xe/tháng. Cho phép đơn vị VND/VEHICLE/MONTH trong cấu hình đợt thu. Không sửa hoặc tự thêm khoản phí trong các đợt cũ.

invoice_items bổ sung calculation_method_snapshot và quantity_snapshot; backfill số lượng dòng BY_AREA từ diện tích cũ, giữ nguyên đơn giá/thành tiền/tổng hóa đơn. CHECK phân biệt diện tích và số xe nguyên dương, kiểm tra đơn vị phù hợp phương thức và amount=ROUND(quantity*unit_price,0). quantity_snapshot NULL chỉ được chấp nhận cho dòng BY_AREA cũ được nhập qua các tương tác tương thích, khi đó quantity dùng area_snapshot; các dòng mới qua entity luôn lưu số lượng rõ ràng.

Thêm index phục vụ tra lịch gửi theo hộ/loại/ngày. Phí tháng đếm biển số chuẩn hóa khác nhau có ít nhất một ngày gửi trong tháng sử dụng dịch vụ; gồm đăng ký đã kết thúc để giữ đúng nghĩa vụ cũ. Ngày kết thúc được tính trong khoảng sử dụng.

B36 đóng gói database.sql; giữ snapshot B35 và migration cũ. Kết thúc gửi xe khi hộ chuyển đi là nghiệp vụ transaction, không dùng trigger sửa dữ liệu tài chính. DB local đã nâng V36 sau sao lưu .local/mysql/backups/bluemoon-20261210-202211-038.sql; số dòng và tổng tiền của invoices/invoice_items/receipts đối chiếu trước/sau giữ nguyên.

## Hóa đơn theo hộ và tháng sử dụng — V37/B37

Đợt thu tạo mới dùng billing_version=2: năm/tháng là tháng sử dụng dịch vụ; giao diện mặc định chọn tháng trước. Ví dụ phí tháng 11 thu từ tháng 12. Không bắt đầu thu khi tháng sử dụng chưa kết thúc; hạn thanh toán phải sau tháng sử dụng. Có thể thu muộn các tháng cũ. Đợt thu trước V37 giữ billing_version=1 và cơ chế chốt cũ; không thay đổi hóa đơn hoặc nghĩa vụ đã phát sinh. SQL mặc định 1 để tương thích dữ liệu nhập cũ; ứng dụng tạo mới luôn ghi 2.

Căn hộ có nhiều hộ cư trú trong tháng được lập hóa đơn riêng theo từng hộ. Quản lý phải xác nhận một hộ chịu phí dịch vụ/quản lý; phí xe thuộc từng hộ theo lịch sử. Hộ không có khoản phải thu không sinh hóa đơn rỗng. Khóa duy nhất đổi sang (household_id,fee_period_id); index (apartment_id,fee_period_id) bảo toàn khóa ngoại. Số căn hộ bỏ qua tính theo căn hộ phân biệt.

Lịch sử gửi xe giao tháng sử dụng (bao gồm ngày đầu/cuối) được tính đủ tháng, không lọc trạng thái hiện tại. Cùng xe/hộ/tháng chỉ tính một lần; đăng ký lại cùng biển số cũng gộp. Khi xe đổi loại/biển số rồi đăng ký lại trong tháng, phân loại theo lần đăng ký hiệu lực cuối trong tháng, tránh tính xe ở cả hai loại. invoice_items.vehicles_snapshot lưu JSON gồm vehicleId, registrationId, licensePlate, vehicleType, startDate, endDate. Hộ/tháng nằm trên hóa đơn/đợt thu bất biến; số lượng, đơn giá, thành tiền giữ snapshot V36. Không dựng snapshot xe cho hóa đơn cũ.

Phát hành toàn đợt, lựa chọn hộ chịu phí chung, khóa giá, hóa đơn, snapshot, thông báo và kết quả bắt đầu nằm trong cùng transaction. Khóa đợt thu tuần tự hóa phát hành đồng thời; khóa căn hộ, hộ và lịch sử xe khi chốt. Retry trả kết quả đã lưu. B36 được lưu trữ; Maven đóng gói database.sql thành B37.
