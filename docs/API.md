# API hiện tại của BlueMoon

## Cấu hình thanh toán và Gmail (05/12/2026)

`GET /api/admin/integration-settings` và `PUT /api/admin/integration-settings`: chỉ ADMIN, session hợp lệ; PUT bắt buộc CSRF. STAFF/RESIDENT trả 403, chưa đăng nhập trả 401.

Các trường thường: `bankId`, `accountNo`, `accountName`, `template` (compact/compact2/qr_only/print), `mailEnabled` (boolean), `mailUsername`, `mailFromName`. PUT nhận thêm `sepayApiToken`, `webhookSecret` (ít nhất 32 ký tự nếu có), `mailPassword`. Không trả bí mật; GET/PUT trả các cờ `sepayApiTokenConfigured`, `webhookSecretConfigured`, `mailPasswordConfigured`. Để trống hoặc bỏ qua trường bí mật khi PUT sẽ giữ giá trị hiện tại. Dữ liệu không hợp lệ trả 400 `INVALID_INTEGRATION_SETTINGS`; lỗi lưu trả 500 `SETTINGS_SAVE_FAILED`.

Áp dụng cấu hình cho lần tạo VietQR, polling SePay, xác thực webhook và gửi Gmail tiếp theo. Đây là cấu hình tích hợp VietQR/SePay hiện có; không cung cấp đổi sang nhà cung cấp tùy ý. Webhook hiện tại là hợp đồng bộ chuyển tiếp: POST `/api/payments/webhook`, header `X-Webhook-Secret`, không phải payload webhook SePay gốc. Gmail dùng SMTP Gmail cổng 587/STARTTLS; `mailPassword` là mật khẩu ứng dụng.

Cấu hình lưu trong `.local/integrations/settings.enc` tương đối với thư mục chạy backend, mã hóa AES-256-GCM; khóa nằm trong `settings.key` cùng thư mục. Cần hạn chế quyền truy cập thư mục bằng tài khoản hệ điều hành và sao lưu cả hai file cùng nhau. Có thể đổi thư mục bằng `bluemoon.integrations.directory`; khi triển khai cần gắn ổ lưu bền vững và dùng một backend ghi cấu hình. Chưa có file lưu thì dùng biến môi trường hiện tại; sau khi lưu, cấu hình Admin được ưu tiên. Không cần migration database.

## Task 11 — Thống kê hóa đơn P15.02

`GET /api/invoice-statistics?feePeriodId={id}` — chỉ ADMIN/STAFF có session hợp lệ. Không truyền feePeriodId để tổng hợp tất cả đợt; ID phải dương, không tồn tại trả 404 FEE_PERIOD_NOT_FOUND, không hợp lệ trả 400. RESIDENT trả 403, thiếu/hết phiên trả 401. API chỉ đọc, không yêu cầu CSRF, không tạo bảng hoặc ghi số liệu thống kê.

Response gồm `asOfDate` (ngày tại Asia/Ho_Chi_Minh), `totals` (tổng hợp toàn bộ phạm vi đã chọn) và `periods` (một dòng mỗi đợt, thứ tự year/month/id giảm dần). Mỗi dòng có feePeriodId/name/year/month/dueDate/totals; đợt chưa có hóa đơn vẫn có dòng với số liệu 0. Không phân trang bảng tổng hợp đợt trong hợp đồng này.

| Trường trong totals | Công thức/ý nghĩa |
| --- | --- |
| totalAmount / invoiceCount | SUM(invoices.total_amount) / COUNT(invoice.id), gồm UNPAID và PAID đã phát hành, không phải dự toán từ giá hiện tại |
| paidAmount / paidCount | Tổng tiền / số hóa đơn status=PAID |
| unpaidAmount / unpaidCount | Tổng tiền / số hóa đơn status=UNPAID |
| overdueAmount / overdueCount | Tổng tiền / số hóa đơn UNPAID có dueDate trước asOfDate; hạn hôm nay hoặc NULL không quá hạn |
| collectionRate | paidAmount / totalAmount ×100, HALF_UP 2 chữ số; totalAmount=0 trả "0.00" |

Các Amount và collectionRate là **chuỗi decimal**, các Count là số nguyên. Tiền tổng hợp dùng BigDecimal; tỷ lệ toàn phạm vi tính từ tổng tiền đã thu/tổng phải thu, không lấy trung bình tỷ lệ các đợt. totalAmount=paidAmount+unpaidAmount; overdue là tập con của unpaid, không cộng thêm overdue vào tổng phải thu. Đợt CLOSED vẫn được thống kê.

SQL bắt đầu từ fee_periods LEFT JOIN invoices theo đợt và GROUP BY đợt, không JOIN invoice_items/phiếu thu/giao dịch/thông báo nên mỗi invoice chỉ được cộng một lần. Không tính lại theo đơn giá hoặc diện tích hiện tại. Một aggregate query, không gọi API từng đợt, không lưu cache tổng dư thừa; transaction readOnly. Service kiểm tra lại phiên/quyền quản lý qua AdminWriteGuard, không chỉ dựa vào menu frontend.

**Phân biệt kỳ hóa đơn và dòng tiền:** đây là công nợ theo đợt phát hành dựa trên trạng thái invoice. Không có lọc ngày paid_at, không phải báo cáo tiền thực nhận theo ngày, không cộng giao dịch pending hoặc ngoại lệ đối soát. Phase 12 phải bảo đảm chỉ đánh dấu PAID khi đã xác nhận đủ tiền hợp lệ. Module này không sửa hoặc đối chiếu nghiệp vụ thanh toán/phiếu thu. Hiện chưa có module thanh toán Phase 12 trong mã được rà soát, nên số đã thu chỉ kiểm chứng được ở mức trạng thái PAID; chưa kiểm chứng với phiếu thu, callback hoặc tiền thật. Không tạo bản ghi thanh toán giả để trình diễn số liệu.

Frontend quản lý: `/invoice-statistics`, menu Thống kê thu phí. Service/DTO/repository backend nằm riêng trong `modules.invoice.statistics`; frontend nằm riêng ở `features/invoice-statistics`, Cards/Chart nhận totals qua props để thành viên 3 tái sử dụng. Không thay Dashboard hoặc thống kê cư trú/đóng góp. Chọn thẻ mở /invoices với feePeriodId và status/overdue tương ứng; icon mắt ở bảng mở hóa đơn của từng đợt.

## Task 10 — hợp đồng bàn giao Phase 11 → Phase 12

**Trạng thái:** mã Task 01–09 đã có, Task 10 đã rà soát và sửa lỗi serialization tổng tiền; chưa nghiệm thu end-to-end/UI thật. Không có API thu tiền, QR, phiếu thu hoặc thay đổi trạng thái hóa đơn trong Phase 11. Các mô tả “chưa triển khai” trong mốc Task cũ bên dưới là lịch sử; mục này và hợp đồng Task 07 là hiện hành.

**Sửa hợp đồng tiền:** response `POST /fee-periods/{id}/start` trả `totalAmount` dưới dạng **chuỗi decimal nguyên đồng**, ví dụ `"960000"`, giống các trường tiền ở GET hóa đơn. Trước Task 10 trường này là JSON number và có thể mất chính xác qua JavaScript khi vượt 2^53−1. Java vẫn dùng BigDecimal, công thức/transaction/cutoff không đổi. Frontend đã nhận chuỗi và formatMoney dùng BigInt; không chuyển số tiền sang Number khi tích hợp Phase 12.

| Nguồn Phase 11 | Dữ liệu/hợp đồng cho thành viên 2 |
| --- | --- |
| GET /invoices, /invoices/{id}, /invoices/{id}/items | DTO đủ snapshot, status, totalAmount, dueDate, responsibleUserId; ID/decimal dạng chuỗi, issuedAt ISO Instant; không dùng tên hoặc household.user_id hiện tại làm quyền |
| invoices | total_amount DECIMAL(18,0) dương, chỉ UNPAID/PAID, snapshot/FK hộ/căn/người chịu trách nhiệm bất biến, UNIQUE apartment_id/fee_period_id và invoice_no |
| invoice_items | area DECIMAL(10,2), unit_price DECIMAL(15,2), amount DECIMAL(18,0); HALF_UP từng dòng tới đồng rồi cộng; tổng và ít nhất một dòng do service phát hành kiểm tra |
| Khóa/chống trùng | Khóa dòng đợt cho cấu hình/bắt đầu/đóng; MANDATORY phát hành/thông báo; PK kết quả bắt đầu và UNIQUE notification/invoice; chưa có khóa/transaction thu tiền hoặc chống trùng phiếu thu Phase 12 |
| Cư dân | Backend scope responsible_user_id ở list/count/detail/items; 404 cho ID không tồn tại hoặc ngoài quyền; tài khoản bị khóa/hết phiên 401, không chuyển công nợ sang chủ hộ mới |

**Nguyên tắc thu 100% một lần:** Phase 11 cung cấp tổng phải thu nguyên đồng và UNIQUE(id,total_amount) trên invoices để Phase 12 có thể thêm FK ghép số tiền phiếu thu. Đây là nền dữ liệu, chưa phải cơ chế xác nhận thanh toán. Thành viên 2 cần transaction riêng: xác thực/quyền → khóa current invoice → kiểm tra UNPAID và số tiền thực nhận **bằng toàn bộ total_amount**, không cộng dồn/trả góp → ghi tối đa một phiếu thu hợp lệ bằng UNIQUE invoice_id (và khóa idempotency giao dịch) → đổi PAID cùng transaction. Thất bại phải rollback phiếu thu và trạng thái. Đối chiếu BigDecimal/nguyên đồng ở backend, không tin số tiền hoặc status client gửi. Việc nhận tiền sai/thiếu/thừa/trùng cần ghi nhận để xử lý theo NV12, không tự PAID. Không dùng BillingContext/điều kiện đợt OPEN để thu hóa đơn cũ: CLOSED chỉ chặn phát hành, hóa đơn UNPAID cũ vẫn được tra cứu và nghiệp vụ Phase 12 phải xem xét thu theo đặc tả.

API phụ Phase 12 (QR, trạng thái giao dịch, chứng từ/phiếu thu, xuất/in) phải áp dụng cùng phạm vi hóa đơn trước khi đọc hoặc trả dữ liệu. Payment state chờ/lỗi nằm ở giao dịch, không thêm trạng thái invoice. Chưa chốt kênh/ai thanh toán khi tài khoản chủ hộ cũ bị khóa; không mở quyền cho chủ hộ mới để giải quyết việc đó. Frontend cư dân đã có vị trí `invoice-payment-slot` nhưng không nút hoặc hành vi thanh toán.

**Thời điểm chốt:** vẫn dùng collection_started_at cố định. Khi ngày chuyển hộ/đổi chủ hộ trùng ngày chốt, trả INVOICE_CUTOFF_TIME_AMBIGUOUS và rollback; không suy giờ từ recorded_at, không lấy lại now, không tự áp 00:00 hoặc sửa ngày lịch sử. Đề xuất cần phê duyệt: bổ sung giờ hiệu lực thật và quy tắc biên [từ, đến) có múi giờ, phối hợp module cư trú; chỉ backfill dữ liệu có chứng cứ, dữ liệu chưa đủ tiếp tục chặn. Phương án vận hành tạm là chọn ngày bắt đầu không có biến động sau khi đối chiếu, nếu chủ dự án duyệt; chưa triển khai quy tắc mới.

**DB ứng dụng được kiểm tra chỉ đọc trong Task 10:** `bluemoon` trên MySQL 8.4.13 có V1–V24 thành công, 24 checksum khớp nguồn; không còn lỗi V17 cũ. Mã nguồn hiện yêu cầu V25, DB chưa có `fee_period_start_results`/`payment_notifications`. Còn các bảng `phase11_legacy_*` đã lưu trữ từ lần sửa trước, không phải dữ liệu/runtime Phase 12; migration phiếu thu của thành viên 2 phải kiểm tra cả tên FK hiện có để tránh trùng với archive. Không chạy start API hoặc khởi động app mới vào DB chưa chuẩn bị chỉ để “thử”: startup Flyway có thể tự migrate. Task 10 không start backend, migrate, repair hoặc ghi DB ứng dụng; việc nâng DB cần kế hoạch riêng được chủ dự án cho phép.

**Cần xác nhận trước nghiệm thu:** hiện batch toàn căn trống vẫn có thể trả 0 hóa đơn và ghi mốc bắt đầu/khóa giá; đặc tả diễn đạt “hóa đơn đầu tiên thành công”, nên cần chốt trường hợp này trước nghiệm thu, chưa tự đổi cách xử lý. Đợt legacy đã khóa giá nhưng thiếu mốc chốt/kết quả hoàn tất cần đối chiếu riêng, không dùng bắt đầu lại để suy lịch sử. Thông báo mới là bản ghi IN_APP đã commit, chưa có API/UI hộp thư cư dân. Checklist và các giới hạn còn lại ở docs/TESTING.md.

Task 09 đã nối giao diện RESIDENT `/my-invoices` và `/my-invoices/:id` vào các GET hóa đơn Task 07, dùng session hiện tại và scope responsible_user_id tại backend. Không thay hợp đồng/backend. Cư dân mặc định lọc UNPAID; Tất cả không gửi status. Bộ lọc đợt lấy từ chính các trang hóa đơn đã được giới hạn quyền, không gọi endpoint quản trị đợt thu. Chưa có thanh toán hoặc QR/phiếu thu.

Task 08 đã nối giao diện quản lý ADMIN/STAFF tại `/invoices` và `/invoices/:id` vào các GET Task 07 bên dưới. Không đổi hợp đồng/backend; chưa có giao diện hóa đơn cư dân Task 09 hoặc thao tác thanh toán/phiếu thu/thống kê.

## Task 07 — Tra cứu hóa đơn, P11.05/P11.06 (BE)

Các API chỉ đọc, yêu cầu session hợp lệ, cho ADMIN/STAFF/RESIDENT:

| Method | Path | Kết quả |
| --- | --- | --- |
| GET | `/invoices` | PageResponse gồm items/page/size/totalElements/totalPages |
| GET | `/invoices/{id}` | InvoiceResponse gồm toàn bộ snapshot và items |
| GET | `/invoices/{id}/items` | Danh sách dòng phí, dùng cùng kiểm tra quyền với chi tiết |

Query danh sách: `q` (tối đa 150 ký tự, tìm không phân biệt hoa thường theo invoiceNo/apartmentCodeSnapshot/payerNameSnapshot, escape `%`, `_`, `!`); `feePeriodId`, `apartmentId`, `householdId` (ID dương); `status=UNPAID|PAID`; `overdue=true|false` (bỏ qua nếu không gửi); `page=0`, `size=20` (1–100); `sort=issuedAt,desc` mặc định. Cho sort theo invoiceNo/issuedAt/totalAmount/status và asc/desc, thêm id làm thứ tự phụ để phân trang ổn định. Các bộ lọc kết hợp AND; tìm q kết hợp OR trên ba trường snapshot/mã hóa đơn.

Mọi InvoiceResponse có `id`, `invoiceNo`, `feePeriodId`, `feePeriodName`, `apartmentId`, `householdId`, `responsibleUserId`, `apartmentCodeSnapshot`, `apartmentAreaSnapshot`, `payerNameSnapshot`, `totalAmount`, `status`, `dueDate`, `overdue`, `issuedBy`, `issuedAt`, `items`. Mỗi item có id/feeTypeId/feeNameSnapshot/unitSnapshot/areaSnapshot/unitPriceSnapshot/amount. ID và các số decimal/tiền là **chuỗi** để không mất độ chính xác khi JavaScript parse JSON. Danh sách cũng trả đủ items. Tên đợt/hạn lấy từ đợt; mã căn/diện tích/tên chủ hộ và tên phí/đơn vị/giá/thành tiền lấy từ snapshot hóa đơn, không lấy nguồn hiện tại.

Chỉ có status UNPAID/PAID. `overdue = status == UNPAID && dueDate != null && dueDate < hôm nay tại Asia/Ho_Chi_Minh`; đúng ngày hạn chưa quá hạn, PAID hoặc thiếu hạn không được coi quá hạn. Cờ này chỉ được suy ra, không lưu hoặc tạo trạng thái OVERDUE; lọc `overdue=false` gồm cả PAID và hóa đơn thiếu hạn.

ADMIN/STAFF thấy mọi hóa đơn trong phạm vi quản lý hiện tại. RESIDENT luôn có điều kiện SQL `responsible_user_id = actor.id`, áp dụng đồng thời với mọi bộ lọc và count. Không dùng tài khoản chủ hộ hiện tại, tên snapshot hay householdId do client gửi để mở rộng quyền. Service kiểm tra lại tài khoản active/auth_version/role, kể cả khi được gọi ngoài HTTP. Chi tiết và API items trả **404 INVOICE_NOT_FOUND** giống ID không tồn tại khi ngoài phạm vi; list ngoài phạm vi trả trang rỗng, không lộ số lượng. Không có API tra cứu người nhận/tài khoản hoặc filter metadata riêng trong Task 07; endpoint phụ tương lai phải tái sử dụng cùng scope.

Transaction readOnly. Repository phân trang invoice và fetch to-one feePeriod, count riêng không join collection; sau đó lấy invoice_items của các ID trong trang bằng một truy vấn batch có scope tài khoản. DTO chỉ đọc ID từ các proxy còn lại. Không fetch collection trong query phân trang, không N+1 theo từng hóa đơn hoặc từng dòng. Trang rỗng không truy vấn items. Không thêm migration, frontend, thanh toán, phiếu thu hoặc thống kê.

Lỗi: 401 thiếu/hết phiên/tài khoản bị khóa hoặc session không còn hợp lệ; 404 hóa đơn không tồn tại/ngoài quyền; 400 ID lọc, status, page/size/sort hoặc kiểu query không hợp lệ. Các GET dùng cookie session, không yêu cầu CSRF; không thêm API ghi hóa đơn.

Task 06 đã nối frontend danh sách/chi tiết đợt thu vào API Bắt đầu thu phí bên dưới, dùng session/CSRF hiện có. Task 07 bổ sung API tra cứu hóa đơn như trên; frontend hóa đơn và thông báo cư dân chưa triển khai.

## Task 05 — Bắt đầu thu phí (BE)

`POST /api/fee-periods/{id}/start` — ADMIN/STAFF có phiên hợp lệ, bắt buộc CSRF như các API ghi hiện tại. Body bỏ trống hoặc `{}`; từ chối trường lạ, không nhận cutoff, đơn giá hay tài khoản chịu phí từ client. Trả HTTP 200:

```json
{
  "periodId": "123",
  "collectionStartedAt": "2026-12-04T03:00:00.123456Z",
  "invoiceCount": 1,
  "skippedApartmentCount": 1,
  "totalAmount": "960000"
}
```

Số liệu là kết quả toàn bộ lần bắt đầu thành công đầu tiên, không phải số mới tạo của request retry. `skippedApartmentCount` đếm căn không có hộ tại thời điểm chốt trong danh sách căn của batch; tổng tiền cộng hóa đơn của batch. Kết quả được lưu bất biến trong `fee_period_start_results`, retry trả cùng kết quả dù sau đó thêm căn hoặc đổi chủ hộ. Đợt CLOSED vẫn bị từ chối khi retry. Không có API phát hành độc lập.

`FeePeriodCollectionService.start` mở transaction ghi, gọi `FeePeriodTimingService.requireReady` (MANDATORY) để kiểm tra quyền/OPEN/ngày và giữ khóa dòng đợt. Nếu chưa có kết quả hoàn tất, gọi lại nguyên service Task 04 `InvoiceIssuanceService.issuePeriod` (MANDATORY): BillingContext kiểm tra đủ SERVICE/MANAGEMENT, khóa giá/cấu hình, ghi mốc bắt đầu một lần, dùng mốc này làm cutoff và phát hành nguyên tử. Không sửa cách tính tiền, resolver hoặc quy tắc DATE cùng ngày chốt.

Mỗi hóa đơn có đúng một thông báo IN_APP trong `payment_notifications`, chứa recipient_user_id lấy từ responsible_user_id của hóa đơn, tên đợt, mã hóa đơn, số tiền, hạn thanh toán và nội dung hiển thị. Không suy người nhận từ hộ/chủ hộ hiện tại. `PaymentNotificationService.record` là MANDATORY, ghi cùng datasource/transaction với JPA. Thông báo là bản ghi IN_APP đã commit, không có email, push, scheduler hay lời gọi mạng trong transaction. Chưa có API đọc thông báo hoặc frontend ở Task 05.

Khóa đợt dùng chung với thêm/xóa khoản phí, sửa giá, metadata, thời gian và đóng đợt. Khóa giữ đến commit; concurrent start trả một kết quả, UNIQUE hóa đơn/căn/đợt, UNIQUE notification/invoice và PRIMARY KEY kết quả/đợt bảo vệ tại DB. Không upsert hoặc nuốt lỗi ghi. Nếu phát hành hoặc ghi thông báo/kết quả lỗi, rollback toàn bộ hóa đơn, dòng phí, thông báo, pricing_locked_at và collection_started_at. JDBC lưu/đọc DATETIME theo UTC tường minh, khớp JPA; response Instant không đổi khi retry.

Sau bắt đầu, không sửa khoản phí/giá/metadata hoặc hạn thanh toán; vẫn dùng API thời gian hiện có để sửa expectedEndDate khi OPEN. Mã lỗi: 401 UNAUTHENTICATED; 403 FORBIDDEN/CSRF_INVALID; 400 body không hợp lệ; 404 FEE_PERIOD_NOT_FOUND; 422 FEE_PERIOD_PRICING_EMPTY/FEE_PERIOD_PRICING_INCOMPLETE; 409 FEE_PERIOD_CLOSED và các lỗi dữ liệu/snapshot/resolver Task 02–04, gồm INVOICE_CUTOFF_TIME_AMBIGUOUS. Lỗi constraint trả 409 DATA_CONFLICT theo handler hiện có.

## Task 04 — phát hành hóa đơn nội bộ

- `InvoiceIssuanceService.issueApartment(actor, periodId, apartmentId)` trả `Optional<Invoice>`, rỗng nếu căn trống tại cutoff. `issuePeriod(actor, periodId)` trả danh sách gồm cả hóa đơn đã tồn tại. Không thêm endpoint.
- Cả hai dùng `MANDATORY`: caller nghiệp vụ mở transaction ghi và gọi qua Spring bean. Luôn gọi `FeePeriodBillingContextService.forIssuance` để kiểm tra quyền ADMIN/STAFF, OPEN, ngày hợp lệ, đủ SERVICE/MANAGEMENT và lấy khóa đợt/giá hiện có. Cutoff chỉ lấy từ `timing.actualStartedAt`, không nhận thời điểm tùy ý hoặc lấy now làm cutoff khi retry.
- Tái sử dụng resolver qua `InvoiceCalculationService.calculateForIssuance`, dùng chung công thức/snapshot Task 03. Đường tính khi phát hành đọc danh sách giá bằng current locking read để không bỏ sót dòng do snapshot MySQL REPEATABLE READ cũ.
- Giữ khóa đợt đến commit/rollback để tuần tự hóa phát hành từng căn/cả đợt, kể cả khác người gọi. `findExistingForIssuance` đọc có khóa; hóa đơn tồn tại được trả nguyên trạng trước khi chạy resolver/tính toán. UNIQUE căn/đợt và mã hóa đơn V24 bảo vệ ở DB; không upsert/ghi đè hoặc nuốt lỗi trùng.
- Lưu snapshot, hộ/tài khoản lịch sử, người/thời điểm phát hành (microsecond), UNPAID và chi tiết. Mã `INV-<UUID>` dài 40 ký tự. Kiểm tra ít nhất một dòng và tổng bằng tổng dòng; flush trong boundary để phát hiện lỗi DB. Một transaction bao trùm cả batch, khóa giá và mốc bắt đầu; không commit riêng từng căn.
- Giữ nguyên `INVOICE_CUTOFF_TIME_AMBIGUOUS`. Task 04 chỉ cung cấp service nội bộ; Task 05 đã nối API Bắt đầu thu phí/thông báo như mô tả trên. UI dành cho Task 06; không có scheduler.

Prefix `/api`; JSON UTF-8. Đã triển khai danh mục phí, đợt thu phí/đơn giá, thời gian độc lập, API bắt đầu thu/phát hành/thông báo IN_APP ở Task 05 (**V25**), frontend bắt đầu thu ở Task 06 và API tra cứu hóa đơn ở Task 07. Settings/chốt lịch đã gỡ khỏi nghiệp vụ; dữ liệu cũ chỉ lưu trữ. [Spec](../BlueMoon_v1.0_Codex_Spec.md) mô tả đích v1.0. Chưa có frontend hóa đơn, API thông báo cư dân, QR, thanh toán hoặc đóng góp.

Mốc lịch sử P11.01 bổ sung schema V24/B24, entity/repository invoices/invoice_items chỉ ở tầng lưu trữ. Task 02–04 bổ sung resolver, tính tiền và phát hành; Task 05 nối API bắt đầu thu; Task 07 bổ sung tra cứu/phân quyền hóa đơn. Chưa có frontend hóa đơn hoặc API thanh toán/phiếu thu.

P11.04 bổ sung service nội bộ `InvoiceResponsibilityService.resolve(actor,apartmentId,cutoff)` chỉ ADMIN/STAFF; cutoff là Instant bắt đầu thu thực tế đã cố định. Trả Optional<InvoiceResponsibility> gồm apartmentId/householdId/responsibleUserId/representativeResidentId/cutoff, rỗng khi căn trống. Không có endpoint mới, không phát hành hoặc cập nhật invoice. Lỗi 409: INVOICE_RESIDENCE_OVERLAP, INVOICE_CUTOFF_TIME_AMBIGUOUS, INVOICE_RESPONSIBILITY_HISTORY_MISSING/INVALID; không chọn thay thế khi dữ liệu thiếu/không nhất quán. Tài khoản chịu phí bị khóa vẫn được giữ, chỉ tài khoản người gọi phải có phiên/quyền quản lý hợp lệ.

## Đợt thu phí và đơn giá — Phase 10 (V22)

P11.02 cung cấp `InvoiceCalculationService.calculate(actor, periodId, apartmentId, cutoff)` cho backend. Service trả snapshot bất biến trong bộ nhớ dựa trên định danh đã xác định bởi P11.04. Tên chủ hộ lấy từ hồ sơ của nhân khẩu được chọn, kể cả khi chủ hộ hiện tại là người khác. Mỗi dòng BY_AREA với đơn vị `VND/M2/MONTH` nhân diện tích với đơn giá và làm tròn `HALF_UP` đến nguyên đồng. Tổng bằng tổng các dòng sau làm tròn. Kết quả chỉ dùng nội bộ, chưa có endpoint hoặc lưu hóa đơn.

Frontend giữ `/fee-periods` và `/fee-periods/:id`, chỉ ADMIN/STAFF. UI dùng thuật ngữ Đợt thu phí, nhập giá kiểu Việt Nam (5.000 hoặc 5.000,50), gửi unitPrice dưới dạng chuỗi canonical 5000.00/5000.50, không tính tiền bằng Number. Không có nút bắt đầu hoặc khóa/mở khóa giá thủ công. Chi tiết/quay lại giữ bộ lọc/trang.

Chỉ ADMIN/STAFF cho mọi `/fee-periods` và `/fee-periods/**`, kể cả GET. RESIDENT nhận 403; thiếu/hết phiên nhận 401. Thao tác ghi cần CSRF và kiểm tra lại người gọi trong transaction bằng AdminWriteGuard, không nhận createdBy/userId/role do client gửi.

| Method | URL | Payload / kết quả |
|---|---|---|
| POST | `/fee-periods` | `{year,month,name,description?,dueDate,expectedEndDate}`; 201, Location, OPEN/chưa bắt đầu |
| PUT | `/fee-periods/{id}` | `{name,description?}`; chỉ trước bắt đầu, không đổi tháng/năm |
| GET | `/fee-periods` | `q`, `year`, `month`, `status` cũ và/hoặc `state`, `page`, `size`, `sort`; PageResponse |
| GET | `/fee-periods/statistics` | `{total,notStarted,collecting,ended}` toàn bộ, không chỉ trang hiện tại |
| GET | `/fee-periods/{id}` | `{period,items}`; bao gồm giá đã khóa/kỳ CLOSED/loại phí đã ngừng dùng |
| POST | `/fee-periods/{id}/items` | `{feeTypeId,unitPrice}`; 201 và Location tới dòng giá theo loại phí |
| GET | `/fee-periods/{id}/items/{feeTypeId}` | Chi tiết đơn giá của loại phí trong kỳ |
| PUT | `/fee-periods/{id}/items/{feeTypeId}` | `{unitPrice}`; không thay loại phí, đơn vị hoặc kỳ |
| DELETE | `/fee-periods/{id}/items/{feeTypeId}` | 204; chỉ trước bắt đầu, đánh dấu không áp dụng trong bản cấu hình, không xóa danh mục |
| POST | `/fee-periods/{id}/close` | Không body hoặc `{}`; chỉ đợt đang thu mới kết thúc, đợt chưa bắt đầu trả 409 FEE_PERIOD_NOT_STARTED; CLOSED gọi lại không đổi closedAt |
| POST | `/fee-periods/{id}/start` | Không body hoặc `{}`; ADMIN/STAFF + CSRF; 200 kết quả batch đầu tiên, khóa cấu hình/phát hành/thông báo IN_APP nguyên tử; retry không tạo trùng |

Validation và hợp đồng:

- Năm nguyên 1–9999, tháng nguyên 1–12; unique năm/tháng. Name bắt buộc/không trắng/tối đa 150 ký tự, description tùy chọn/tối đa 500. `displayName` vẫn là MM/YYYY suy ra để giữ tương thích; `name` là tên người dùng đặt. Không chỉnh năm/tháng sau tạo.
- Đơn giá BigDecimal/DECIMAL(15,2), phải dương, tối đa 13 chữ số nguyên và 2 số lẻ; không tự làm tròn input vượt scale. API nhận số thập phân hoặc chuỗi thập phân; response `unitPrice` luôn là **chuỗi** với hai số lẻ để client không mất độ chính xác. Đơn vị cố định VND/M2/MONTH, không nhận từ client. Không hardcode đơn giá thực tế.
- Một feeTypeId chỉ có một dòng trong kỳ. Khi thêm hoặc sửa, kỳ phải OPEN, pricingLockedAt NULL và loại phí phải đang active. Phí ngừng dùng vẫn giữ mọi dòng giá cũ và được tra cứu; kích hoạt lại rồi mới tiếp tục cấu hình nếu kỳ chưa khóa/đóng. PUT chỉ sửa dòng đã tồn tại; không phải upsert.
- FeePeriodResponse giữ các trường cũ và bổ sung `name,description,displayState,collectionStartedAt,dueDate,expectedEndDate,managementUnitPrice,serviceUnitPrice,managementFeeState,serviceFeeState`. Giá là chuỗi hoặc null; trạng thái khoản phí APPLIES/NOT_CONFIGURED/NOT_APPLICABLE. Loại đã bỏ khỏi bản cấu hình không xuất hiện trong `items`; thêm lại khôi phục cùng dòng với giá mới, không thêm trùng. Dòng giá giữ `{id,feeTypeId,feeCode,feeName,feeActive,unit,unitPrice,createdAt}`. List lấy giá theo tập ID; thời gian đọc trực tiếp từ fee_periods, không đọc archive lịch hoặc gọi từng dòng/N+1.
- `q` tối đa 150 ký tự, tìm tên hoặc MM/YYYY/YYYY-MM/năm, escape wildcard. `state` rỗng hoặc NOT_STARTED/COLLECTING/ENDED, suy từ OPEN+pricing_locked_at/CLOSED; status cũ OPEN/CLOSED vẫn được hỗ trợ. Không suy từ collectionStartedAt vì legacy có thể thiếu mốc. Page từ 0, size 1–100. Sort year/month/name/status/expectedEndDate/createdAt/closedAt/pricingLockedAt, thêm id ổn định.
- JSON ngoài DTO bị 400: status/pricingLockedAt/createdBy khi tạo, year/month khi PUT metadata, feeName/unit khi tạo giá, feeTypeId khi PUT giá, trường dư trong body kết thúc. Không có DELETE đợt thu, API mở lại hoặc khóa/mở khóa giá thủ công.
- 409: FEE_PERIOD_EXISTS, PERIOD_FEE_ITEM_EXISTS, FEE_PERIOD_CLOSED, FEE_PERIOD_PRICING_LOCKED, FEE_TYPE_INACTIVE. 404: FEE_PERIOD_NOT_FOUND, PERIOD_FEE_ITEM_NOT_FOUND hoặc FEE_TYPE_NOT_FOUND. Unique database bảo vệ cả các request tạo đồng thời, lỗi trùng kèm fieldErrors. Sai input 400; quyền/phiên/CSRF theo quy ước chung.

Transaction và ranh giới Phase 11:

- Mọi thay đổi đơn giá và đóng kỳ đều khóa PESSIMISTIC_WRITE trên **cùng dòng fee_periods**. Cấu hình khóa thêm dòng fee_types để đồng bộ với ngừng dùng; trạng thái kỳ/phí và giá được refresh bằng locking read, kể cả khi caller đã có entity hoặc snapshot MySQL REPEATABLE READ cũ. Sửa giá chỉ thay dòng được chọn trong kỳ chưa khóa, không xóa giá kỳ khác hay giá lịch sử.
- `FeePeriodPricingService.lockForIssuance(actor,periodId)` là boundary nội bộ MANDATORY, caller phải có transaction. Kiểm tra OPEN và đủ cả SERVICE/MANAGEMENT đang áp dụng (rỗng: 422 FEE_PERIOD_PRICING_EMPTY, thiếu khoản: 422 FEE_PERIOD_PRICING_INCOMPLETE), bỏ qua các dòng applicable=false. Lấy giá bằng locking/current reads, khóa phí theo ID, đặt pricing_locked_at một lần, trả DTO bất biến. Phase 11 phải dùng BillingContext boundary dùng thời gian riêng của đợt và lưu hóa đơn nguyên tử; không có HTTP endpoint bắt đầu/khóa thủ công ở Phase 10.
- Phase 11 phải gọi service này **trước khi thay đổi dữ liệu phát hành**, rồi tạo hóa đơn/snapshot trong cùng transaction; mọi lỗi sau đó phải rollback cả khóa giá. Phải giữ khóa kỳ tới commit và cùng thứ tự khóa người gọi → kỳ → dữ liệu đơn giá/loại phí. Không tách thành transaction REQUIRES_NEW, không dùng read thông thường có snapshot cũ để lấy giá phát hành. Chưa tạo hóa đơn, tính tiền hoặc triển khai task Phase 11 tại đây.
- Đóng kỳ không yêu cầu đã thu hết tiền, không sửa đơn giá và không chuyển trạng thái hóa đơn. Kỳ đóng không cho cấu hình/phát hành mới; nghiệp vụ thanh toán Phase 11 vẫn phải cho thu hóa đơn cũ mà không áp điều kiện kỳ OPEN. Không có API thanh toán trong 10A.

## Danh mục khoản phí — Phase 9A

Frontend Phase 9B: trang `/fee-types`, route và menu chỉ ADMIN/STAFF. Form tạo chỉ gửi `{code,name,description}`, form sửa chỉ `{name,description}`; trạng thái dùng PATCH riêng sau ConfirmDialog. Bảng/chi tiết lấy dữ liệu thật từ các endpoint dưới đây; đơn vị hiển thị VNĐ/m²/tháng theo BY_AREA, không có trường đơn giá. Không bổ sung endpoint hoặc thay hợp đồng 9A.

Tất cả endpoint `/fee-types` và `/fee-types/**` chỉ dành cho ADMIN/STAFF; RESIDENT nhận 403, thiếu phiên nhận 401. Mọi thao tác ghi cần CSRF và kiểm tra lại tài khoản/`auth_version` trong transaction.

| Method | URL | Payload / query |
|---|---|---|
| POST | `/fee-types` | `{code,name,description?}`; trả 201 và Location |
| PUT | `/fee-types/{id}` | `{name,description?}`; thay tên/mô tả, bỏ mô tả hoặc chuỗi trống lưu NULL |
| GET | `/fee-types/{id}` | Chi tiết, kể cả loại đã ngừng dùng |
| GET | `/fee-types` | `q`, `code`, `active`, `page`, `size`, `sort` |
| PATCH | `/fee-types/{id}/status` | `{active:true|false}`; ngừng sử dụng/kích hoạt lại, giữ ID/mã và dữ liệu lịch sử |

- Mã chỉ SERVICE/MANAGEMENT; khi tạo chuẩn hóa trim và uppercase. Tên trim, bắt buộc 1–120 ký tự; mô tả tùy chọn tối đa 500 ký tự, trim và trống thành NULL. Tên duy nhất theo collation MySQL `utf8mb4_unicode_ci` (không phân biệt hoa/thường/dấu), kể cả loại đang ngừng dùng. Mã cũng không được tái sử dụng sau ngừng dùng.
- Response: `{id,code,name,description,calculationMethod,active,createdAt,updatedAt}`. ID là chuỗi BIGINT; `calculationMethod` luôn BY_AREA (m²/tháng), active mặc định true. Không có đơn giá, kỳ thu hay số tiền.
- Mã và cách tính cố định sau tạo. JSON có trường dư (`unitPrice`, `price`, `calculationMethod`, `code` trong PUT, v.v.) bị từ chối 400; không âm thầm bỏ qua. Không cung cấp DELETE, trả 405 với quản trị có CSRF hợp lệ.
- `q` tối đa 120 ký tự, tìm mã/tên/mô tả; `%`, `_`, `!` được escape thành ký tự thường. `code` rỗng hoặc SERVICE/MANAGEMENT; `active` rỗng hoặc `true`/`false`. Trang từ 0, size 1–100, mặc định 20. Sort mặc định `code,asc`, cho phép code/name/active/createdAt/updatedAt với asc/desc, thêm id để ổn định thứ tự. Response phân trang theo quy ước chung.
- Trùng mã/tên trả 409 `FEE_TYPE_CODE_TAKEN`/`FEE_TYPE_NAME_TAKEN`, kèm `fieldErrors`. Unique database bảo vệ cả thao tác đồng thời; không chỉ kiểm tra trước khi lưu. Không tìm thấy trả 404 `FEE_TYPE_NOT_FOUND`. Đổi trạng thái cùng giá trị là thao tác an toàn, không tạo bản ghi mới.

Liên kết Phase 10A đã triển khai: `period_fee_items.fee_type_id` tham chiếu `fee_types.id` BIGINT bằng FK RESTRICT, unique `(fee_period_id,fee_type_id)`; đơn vị VND/M2/MONTH và đơn giá dương nằm ở từng kỳ, không thêm vào fee_types. Cấu hình giá khóa/kiểm tra lại loại phí active trong cùng transaction, đồng bộ với PATCH status. Ngừng dùng không xóa dữ liệu kỳ hoặc chứng từ cũ; hóa đơn sau này lưu snapshot tên theo đặc tả. API và giao diện đợt thu ở mục Phase 10 phía trên; Settings lịch chung đã gỡ. Danh mục ban đầu rỗng; tạo SERVICE và MANAGEMENT qua POST, không seed đơn giá hay tự tạo loại phí khác.

## Xác thực, phân trang và lỗi chung

Xác thực bằng session cookie `JSESSIONID`. Gọi `GET /api/auth/csrf` và gửi header có tên/value do response cung cấp trước mọi POST/PUT/PATCH; token trước login mất hiệu lực và mỗi thao tác ghi lấy CSRF mới trước khi gửi. Frontend không cần một request lấy CSRF phụ để quyết định login đã thành công hay chưa. Client dùng credentials và không tự gửi role/userId để quyết định quyền. Backend kiểm tra `active`/`auth_version` ở mỗi request và kiểm tra lại trước khi ghi.

Danh sách nghiệp vụ dùng `page` từ 0, `size` mặc định 20 và tối đa 100, `sort` dạng `field,asc|desc`; response `{items,page,size,totalElements,totalPages}`. `residence-requests` trả mảng hoặc trang 20 bản ghi/trang theo endpoint tương ứng. ID nghiệp vụ thường trả chuỗi để bảo toàn `BIGINT`; API auth hiện dùng ID số. Ngày `DATE` dạng `YYYY-MM-DD`; timestamp ISO UTC.

Lỗi JSON có `code`/`message`/`fieldErrors`/`details`/`timestamp`. `400`: validation hoặc trường JSON không được hỗ trợ; `401`: thiếu/hết phiên; `403`: quyền hoặc CSRF; `404`: không tìm thấy hoặc nằm ngoài phạm vi; `409`: trùng/xung đột; `422`: điều kiện nghiệp vụ; `503`: database chưa sẵn sàng. Các trường không thuộc DTO (bao gồm các trường cũ đã gỡ như `code`, `status`, `representativeResidentId`, `dateOfBirth`, `nationalId`) bị từ chối `400 INVALID_REQUEST`.

## Xác thực và hồ sơ

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/health` | Công khai; `SELECT 1` rồi trả `status: "UP"` |
| GET | `/auth/csrf` | Công khai; trả `headerName`/`token` |
| POST | `/auth/login` | `{username,password}`; đổi mã phiên, trả `id`/`username`/`fullName`/`role` |
| GET | `/auth/me` | Phiên hợp lệ; đọc lại tài khoản hiện tại |
| POST | `/auth/logout` | Hủy phiên, trả `204` |
| POST | `/auth/change-password` | Đổi mật khẩu, thu hồi phiên cũ |
| GET, PUT | `/users/me` | Hồ sơ của người đăng nhập |
| GET | `/dev/overview` | Chỉ profile `dev`; thống kê tài khoản, không trả bí mật |

`PUT /users/me` nhận `{fullName,email,phone}`. `ADMIN`/`STAFF` sửa hồ sơ và lưu điện thoại tại `users`. `RESIDENT` phải giữ nguyên họ tên `HEAD` đang hoạt động của hộ đang cư trú (`moveOutDate IS NULL`); `email` lưu `users.email`, `phone` ghi `residents.phone` của `HEAD`, `users.phone` luôn `NULL`. Đổi họ tên trực tiếp trả `403 RESIDENT_APPROVAL_REQUIRED`. Email/phone trống chuẩn hóa `NULL`; email tối đa 254 ký tự, điện thoại 7–15 chữ số với dấu `+` tùy chọn. Mật khẩu không được ghi log/trả ra API.

Login chỉ nhận `username`/`password`; JSON có `role`/`userId`/`active` hoặc trường dư trả `400 INVALID_REQUEST`, không dùng giá trị client để cấp quyền. `username` được trim; `password` giữ nguyên khoảng trắng. Đăng nhập hỗ trợ `ADMIN`/`STAFF`/`RESIDENT`.

Khi một phiên đang tồn tại bị khóa/thu hồi hoặc sai `auth_version`, filter hủy phiên và xóa `JSESSIONID`. API được bảo vệ trả **401 UNAUTHENTICATED**, kể cả POST/PUT còn giữ token CSRF cũ. Nếu database tạm lỗi khi kiểm tra tài khoản của phiên, trả `503 DATABASE_UNAVAILABLE` dạng JSON và không hủy phiên server chỉ vì lỗi kết nối.

## Tài khoản — ADMIN và STAFF

| Method | URL | Payload / query |
|---|---|---|
| GET | `/users` | `q`, `role`, `status`, `page`, `size`, `sort` |
| POST | `/users` | Chỉ ADMIN; `username`, `password`, `fullName`, `role` chỉ ADMIN/STAFF (mặc định STAFF) |
| PUT | `/users/{id}` | `fullName`, `email`, `phone`; điện thoại `RESIDENT` sửa ở nhân khẩu |
| PATCH | `/users/{id}/role` | Chỉ ADMIN; `{role}` chỉ ADMIN/STAFF, tài khoản đích không được là RESIDENT |
| PATCH | `/users/{id}/status` | `{active}` |

Chỉ có `ADMIN`/`STAFF`/`RESIDENT` từ DB đến DTO. ADMIN xem/tìm/lọc đủ ba vai trò, nhưng chỉ cấp trực tiếp ADMIN/STAFF. STAFF chỉ xem danh sách RESIDENT (backend tự giới hạn), sửa email và khóa/mở RESIDENT theo quy tắc cư trú; không cấp tài khoản trực tiếp, không đổi role hoặc sửa/khóa ADMIN/STAFF. Lọc ADMIN/STAFF bằng phiên STAFF trả 403. POST của STAFF trả 403; ADMIN gửi role RESIDENT trả 400 với `fieldErrors.role`. RESIDENT chỉ được tạo cùng nghiệp vụ tiếp nhận hộ hoặc thay đổi chủ hộ, không qua endpoint này.

Bảo vệ ADMIN hoạt động cuối cùng kể cả thao tác đồng thời; đổi quyền/trạng thái tăng `auth_version`. Không cho chuyển đổi giữa RESIDENT và ADMIN/STAFF: role đích RESIDENT trả 400; role đích ADMIN/STAFF trên tài khoản RESIDENT trả `409 RESIDENT_ROLE_IMMUTABLE`, kể cả tài khoản chưa liên kết hộ hoặc đã chuyển đi. RESIDENT đang gắn hộ chưa chuyển đi (`move_out_date IS NULL`) khi khóa trả `409 HOUSEHOLD_STILL_RESIDING`; tài khoản chưa gắn hộ không có ràng buộc khóa này và không bị tự xóa. Giữ nguyên nghiệp vụ tự khóa khi hộ chuyển đi hoặc đổi chủ hộ.

DTO quản lý tài khoản bổ sung `residing: boolean` suy ra từ hộ đang cư trú gắn tài khoản (ADMIN/STAFF là false), dùng để vô hiệu hóa Khóa trên UI. Không thêm cột DB; backend vẫn kiểm tra lại trong transaction trước khi ghi. Giao diện Việt hóa nhãn vai trò, API tiếp tục dùng enum gốc.

## Căn hộ — mô hình độc lập & lịch sử cư trú

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/apartments` | `ADMIN`/`STAFF` tra cứu toàn bộ; `RESIDENT` chỉ nhận căn hộ thuộc hộ đang cư trú (`move_out_date IS NULL`) của chính mình (hoặc rỗng nếu chưa có hộ) |
| GET | `/apartments/{id}` | `ADMIN`/`STAFF` xem mọi căn hộ; `RESIDENT` chỉ xem đúng căn hộ của hộ đang cư trú mình (ID khác hoặc không có hộ đang cư trú trả `403 FORBIDDEN`) |
| GET | `/apartments/statistics` | `ADMIN`/`STAFF`; `{ total, occupied, vacant }` độc lập bộ lọc/phân trang (`RESIDENT` trả `403`) |
| GET | `/apartments/{id}/residence-history` | `ADMIN`/`STAFF`; danh sách mọi đợt cư trú `{ id, headName, moveInDate, moveOutDate, current }` tại căn hộ |
| GET | `/apartments/{id}/events` | `ADMIN`/`STAFF`; danh sách `ResidenceEventResponse` phát sinh tại căn hộ |
| POST | `/apartments` | `ADMIN`/`STAFF` tạo căn hộ độc lập mới (`201 Created`) |
| PUT | `/apartments/{id}` | `ADMIN`/`STAFF` cập nhật `code`, `floor`, `area` |

- Query danh sách: `q` (mã căn tối đa 32 ký tự, escape wildcard `%`/`_`), `floor` (`1..30`), `occupancy` (`VACANT` hoặc `OCCUPIED`), `page`, `size`, `sort` (`code|floor|area|createdAt|updatedAt,asc|desc`).
- Payload tạo/sửa chỉ nhận `{code, floor, area}` (`code` in hoa `1..32`, unique `409 APARTMENT_CODE_TAKEN`; `floor` `1..30`; `area > 0`, `DECIMAL(10,2)`).
- Response trả `occupied` (`boolean`), `occupancyStatus` (`"OCCUPIED"` | `"VACANT"`) và `household` suy ra động từ điều kiện `households.move_out_date IS NULL`. Khi căn trống hoặc mọi đợt hộ trước đều đã có `move_out_date`, `household` là `null`.
- Không cung cấp `DELETE /apartments/{id}` (`ADMIN`/`STAFF` nhận `405 Method Not Allowed`, `RESIDENT` nhận `403 Forbidden`).

## Hộ gia đình, tiếp nhận và vòng đời cư trú (V15)

| Method | URL | Quyền | Nội dung |
|---|---|---|---|
| GET | `/households` | `ADMIN`/`STAFF` | Tìm `q`, `active` / `status` (`true`/`ACTIVE`/`RESIDING` hoặc `false`/`INACTIVE`/`MOVED_OUT`), `apartmentId`, `page`, `size`, `sort` (`moveInDate,desc` mặc định; hợp lệ `moveInDate`, `moveOutDate`, `createdAt`, `updatedAt`) |
| GET | `/households/me` | `RESIDENT` | Đọc `HouseholdDetailResponse` của hộ đang cư trú (`move_out_date IS NULL`) gắn phiên; chưa có hộ/hộ đã đi trả `404` |
| GET | `/households/{id}` | `ADMIN`/`STAFF` | Chi tiết hộ + thông tin `account` + danh sách thành viên (cả `active = true` và `active = false`) |
| GET | `/households/{id}/events` | `ADMIN`/`STAFF` | Lịch sử `ResidenceEventResponse` thuộc hộ |
| GET | `/household-intake/apartment-candidates`, `/households/apartment-candidates` | `ADMIN`/`STAFF` | Danh sách căn hộ đang trống (`move_out_date IS NULL` không tồn tại) |
| POST | `/household-intake`, `/households` | `ADMIN`/`STAFF` | Tiếp nhận đợt cư trú mới nguyên tử (căn đang trống + tài khoản `RESIDENT` mới + hộ mới + nhân khẩu `HEAD` mới + sự kiện `MOVE_IN`) |
| PUT | `/households/{id}` | `ADMIN`/`STAFF` | Cập nhật `moveInDate`, `note` (không cho sửa khi hộ đã chuyển đi; chặn `code` cũ) |
| PUT | `/households/{id}/representative` | `ADMIN`/`STAFF` | Đổi chủ hộ nguyên tử: chuyển `HEAD` sang thành viên đang `active`, cấp tài khoản `RESIDENT` mới, khóa & thu hồi phiên tài khoản cũ, xử lý chủ hộ cũ (đặt quan hệ mới hoặc rời hộ), ghi `CHANGE_REPRESENTATIVE` (và `MOVE_OUT` nếu chủ hộ cũ rời hộ) |
| POST | `/households/{id}/move-out` | `ADMIN`/`STAFF` | Xác nhận cả hộ chuyển đi: nhận `{moveOutDate, reason}`, chặn ngày tương lai và ngày trước `moveInDate`, đánh dấu toàn bộ nhân khẩu `active = false`, khóa & thu hồi phiên tài khoản `RESIDENT`, ghi sự kiện `MOVE_OUT`, giải phóng căn hộ về `VACANT` |

Payload tiếp nhận (`POST /household-intake` hoặc `POST /households`):

```json
{
  "apartmentId": 1,
  "moveInDate": "2026-12-01",
  "note": null,
  "account": {"username": "head_demo", "password": "<mat-khau-khoi-tao>", "email": null},
  "representative": {
    "fullName": "Chủ hộ demo",
    "birthDate": "1990-01-01",
    "gender": "MALE",
    "phone": "0900000001",
    "identityNumber": null,
    "note": null
  }
}
```

Payload đổi chủ hộ (`PUT /households/{id}/representative`):

```json
{
  "residentId": 2,
  "account": {"username": "head_moi", "password": "<mat-khau-khoi-tao>", "email": "moi@example.com"},
  "previousHeadMoveOut": false,
  "previousHeadRelationship": "Vợ",
  "effectiveDate": "2026-12-02",
  "reason": "Thay đổi chủ hộ theo nguyện vọng gia đình"
}
```

- Khi `previousHeadMoveOut = false`, `previousHeadRelationship` bắt buộc và không được là `HEAD`. Khi `previousHeadMoveOut = true`, chủ hộ cũ được chuyển `active = false` cùng sự kiện `MOVE_OUT` (giữ quan hệ không phải `HEAD`).
- Mỗi `households` là một đợt cư trú độc lập gắn `user_id NOT NULL UNIQUE`. Khi tiếp nhận hộ mới (hoặc hộ cũ chuyển lại/chuyển căn), luôn tạo bản ghi hộ mới với tài khoản `RESIDENT` riêng; căn trống mới nhận được (`uk_households_current_apartment`).

## Nhân khẩu và biến động (`ADMIN`/`STAFF`)

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/residents` | `q`, `apartmentId`, `householdId`, `active`/`status` (`true`/`false`), `page`, `size`, `sort` (`fullName`, `birthDate`, `active`, `createdAt`, `updatedAt`) |
| GET | `/residents/{id}` | Chi tiết nhân khẩu (`birthDate`, `gender`, `relationship`, `representative`, `phone`, `identityNumber`, `active`, `note`) |
| GET | `/residents/{id}/events` | Lịch sử `ResidenceEventResponse` của nhân khẩu |
| POST | `/residents` | Thêm thành viên vào hộ đang cư trú (`householdId`, `fullName`, `birthDate`, `gender`, `relationship`, `phone`, `identityNumber`, `note`), ghi `MOVE_IN` |
| PUT | `/residents/{id}` | Cập nhật nhân khẩu đang `active` (`fullName`, `birthDate`, `gender`, `relationship`, `phone`, `identityNumber`, `note`), ghi `UPDATE` với `beforeSnapshot`/`afterSnapshot` |
| POST | `/residents/{id}/move-out` | Ghi nhận thành viên rời hộ / qua đời (`{effectiveDate, reason}`): chặn ngày tương lai và trước `moveInDate`, chặn trực tiếp trên `HEAD`, giữ bản ghi với `active = false` và ghi `MOVE_OUT` |

- `birthDate` (không ở tương lai) và `gender` (`MALE`/`FEMALE`/`OTHER`) là bắt buộc trên cả tạo mới và cập nhật nhân khẩu.
- `identityNumber` tùy chọn (8–20 ký tự chữ/số, chuẩn hóa in hoa), duy nhất trong tập `active = true` (`uk_residents_active_identity_number`, trùng trả `409 RESIDENT_IDENTITY_NUMBER_TAKEN`). Người đã rời hộ (`active = false`) giải phóng CCCD để tiếp nhận lại ở đợt/hộ mới.
- Không hỗ trợ `DELETE` nhân khẩu hay hộ gia đình.

## Cổng liên hệ & yêu cầu của `RESIDENT`

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/households/me` | `RESIDENT` có hộ đang cư trú (`move_out_date IS NULL`) đọc chi tiết hộ hiện tại từ phiên; quản trị (`ADMIN`/`STAFF`) nhận `403` |
| GET | `/household-contacts/household` | Endpoint tương thích cho `RESIDENT` đọc hộ đang cư trú hiện tại từ phiên |
| GET | `/household-contacts` | Danh sách thành viên đang `active` trong hộ hiện tại (`id`, `fullName`, `relationship`, `phone`) |
| PUT | `/household-contacts/members/{id}/phone` | `RESIDENT` cập nhật `{phone: string|null}` trực tiếp cho thành viên đang `active` thuộc hộ mình |
| GET | `/residence-requests/members/{id}` | `RESIDENT` đọc thông tin chuẩn hóa (`fullName`, `birthDate`, `gender`, `relationship`, `identityNumber`) của thành viên đang `active` thuộc hộ mình |
| POST | `/residence-requests/add-member` | `RESIDENT` gửi đề nghị thêm thành viên mới `{reason, data, phone, startDate, note}` -> tạo yêu cầu `PENDING`, chưa tạo nhân khẩu |
| POST | `/residence-requests` | `RESIDENT` gửi đề nghị sửa hồ sơ thành viên `{residentId, reason, data}` -> tạo yêu cầu `PENDING` |
| POST | `/residence-requests/remove-member` | `RESIDENT` gửi đề nghị báo thành viên rời hộ / qua đời `{residentId, effectiveDate, reason}` (chặn `HEAD`) -> `PENDING` |
| POST | `/residence-requests/change-representative` | `RESIDENT` gửi đề nghị đổi chủ hộ `{residentId, previousHeadMoveOut, previousHeadRelationship?, effectiveDate, reason}` -> `PENDING` |
| POST | `/residence-requests/move-out-household` | `RESIDENT` gửi đề nghị xác nhận cả hộ chuyển đi `{moveOutDate, reason}` (cho phép đề xuất ngày dự kiến tương lai) -> `PENDING` |
| POST | `/residence-requests/registrations` | `RESIDENT` gửi đề nghị `PERMANENT_RESIDENCE` / `TEMPORARY_RESIDENCE` / `TEMPORARY_ABSENCE` (`residentId` hoặc `newResident` khi tạm trú mới, `startDate`, `endDate?`, `addressOrDestination?`, `reason`) -> `PENDING` |
| GET | `/residence-requests/mine` | `RESIDENT` xem `{ items, statistics: { PENDING, APPROVED, REJECTED, CANCELLED }, totalElements, totalPages, page, size }` hỗ trợ lọc `status`, `requestType`, `q` |
| GET | `/residence-requests` | `ADMIN`/`STAFF` xem/lọc (`status`, `requestType`, `q`, `page`) tất cả yêu cầu để xét duyệt; `RESIDENT` chỉ xem yêu cầu mình gửi trong hộ hiện tại |
| GET | `/residence-requests/statistics` | `ADMIN`/`STAFF` đọc thống kê tổng số yêu cầu theo `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED` |
| PUT | `/residence-requests/{id}/review` | `ADMIN`/`STAFF` duyệt hoặc từ chối (`{approved, note?, account?, effectiveDate?}`); duyệt nguyên tử cho cả 8 loại yêu cầu + ghi `residence_events` / `residence_registrations`. Riêng `CHANGE_REPRESENTATIVE` yêu cầu `account`; `MOVE_OUT_HOUSEHOLD` từ chối duyệt nếu ngày hiệu lực ở tương lai |
| PUT | `/residence-requests/{id}/cancel` | `RESIDENT` hủy yêu cầu `PENDING` của chính mình |

## Đăng ký thường trú / tạm trú / tạm vắng (`/api/residence-registrations`)

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/residence-registrations` | `ADMIN`/`STAFF` tra cứu phân trang toàn khu (`q`, `householdId`, `residentId`, `registrationType`, `status`, `effectiveState`, `asOfDate`, `page`, `size`, `sort`); `RESIDENT` chỉ xem đăng ký thuộc hộ đang cư trú của mình (trả `403` nếu truy vấn hộ/nhân khẩu khác) |
| GET | `/residence-registrations/{id}` | Xem chi tiết hồ sơ đăng ký; `RESIDENT` bị chặn nếu thuộc hộ khác |
| POST | `/residence-registrations` | `ADMIN`/`STAFF` tạo trực tiếp hồ sơ `PERMANENT_RESIDENCE`, `TEMPORARY_RESIDENCE` (chọn `residentId` có sẵn hoặc `newResident` tạm trú mới với CCCD 12 số) hoặc `TEMPORARY_ABSENCE`; chặn chồng lấn `ACTIVE` cùng loại + cùng nhân khẩu; ghi `REGISTER_RESIDENCE` (và `MOVE_IN` nếu có người tạm trú mới) |
| POST | `/residence-requests/registrations` | Luồng cư dân gửi yêu cầu tạo đăng ký để Ban quản trị duyệt |
| POST | `/residence-registrations/{id}/end` | `ADMIN`/`STAFF` kết thúc/hủy đăng ký đang `ACTIVE` (`{effectiveDate, reason}`) -> đặt `ENDED` (hoặc `CANCELLED` nếu `effectiveDate < startDate`), ghi `ended_by` và sự kiện `END_REGISTRATION` |

Cho phép cùng một nhân khẩu đồng thời giữ đăng ký `PERMANENT_RESIDENCE` và `TEMPORARY_ABSENCE` đang hiệu lực mà không tự đặt `residents.active = FALSE`. Khi thành viên rời hộ hoặc cả hộ chuyển đi, các đăng ký `TEMPORARY_RESIDENCE` / `TEMPORARY_ABSENCE` đang `ACTIVE` sẽ tự động đóng và ghi `END_REGISTRATION`, đồng thời giữ nguyên lịch sử thường trú pháp lý.

`data` trong `ADD_RESIDENT` và `UPDATE_RESIDENT` sử dụng bộ trường `{ fullName, birthDate, gender, relationship, identityNumber }` (không chứa `status` hay `dateOfBirth`/`nationalId`; `birthDate` không ở tương lai và `gender` bắt buộc). Không dùng luồng `ADD_RESIDENT`/`UPDATE_RESIDENT` để gán `HEAD`, đổi chủ hộ hoặc chuyển cả hộ đi.

## Biến động cư trú (`ResidenceEventResponse`)

Các endpoint `GET /api/residence-events` (`ADMIN`/`STAFF` tra cứu phân trang toàn khu theo `q`, `eventType`, `householdId`, `apartmentId`, `residentId`, `fromDate`, `toDate`, `page`, `size`, `sort`), `GET /api/households/{id}/events`, `GET /api/residents/{id}/events` (`ADMIN`/`STAFF`) và `GET /api/apartments/{id}/events` (`ADMIN`/`STAFF`) trả danh sách biến động theo thứ tự mặc định `effectiveDate DESC, recordedAt DESC, id DESC`:

```json
{
  "id": "10",
  "residentId": "5",
  "residentName": "Nguyễn Văn B",
  "householdId": "2",
  "apartmentId": "1",
  "apartmentCode": "CH-000001",
  "eventType": "MOVE_OUT",
  "effectiveDate": "2026-12-01",
  "reason": "Chuyển ra ở riêng",
  "beforeSnapshot": "{...}",
  "afterSnapshot": "{...}",
  "recordedById": "1",
  "recordedByName": "Quản trị viên",
  "recordedAt": "2026-12-01T10:15:30Z"
}
```

Loại biến động hỗ trợ trong schema `residence_events`: `MOVE_IN`, `MOVE_OUT`, `TRANSFER_HOUSEHOLD`, `TRANSFER_APARTMENT`, `UPDATE`, `CHANGE_REPRESENTATIVE`, `REGISTER_RESIDENCE`, `END_REGISTRATION`.

## Thời gian độc lập của đợt thu — V22

- POST `/api/fee-periods` bắt buộc dueDate và expectedEndDate (ISO yyyy-MM-dd), ngoài year/month/name và description tùy chọn. Không dùng Settings hoặc tự sinh ngày. End >= due; năm 1–9999. Giá và trạng thái bắt đầu không thay đổi khi tạo.
- GET `/api/fee-periods/{id}/timing`: `{periodId,revision,actualStartedAt,dueDate,expectedEndDate,actualEndedAt,canEdit,canEditDueDate,blockedReason}`. Không có plannedStartDate/reminder/collection/wait/schedule version. Ngày thực tế thiếu trả null, không suy từ pricingLockedAt.
- PUT cùng URL: `{expectedRevision,expectedEndDate,dueDate?,reason?}`. Trước bắt đầu được sửa cả hai; sau bắt đầu chỉ sửa end, body thay due bị 409 FEE_PERIOD_DEADLINE_LOCKED. Bỏ due trong body thì giữ hạn hiện có. End không trước due hoặc ngày thực tế bắt đầu theo giờ Việt Nam; reason tùy chọn tối đa 500. Revision cũ 409, CLOSED 409, cùng dữ liệu no-op. ADMIN/STAFF, CSRF bắt buộc; RESIDENT 403.
- GET `/{id}/timing/history?page=0&size=10`: PageResponse, tối đa 100/trang, id giảm dần; có ngày kết thúc cũ/mới, previousDueDate/newDueDate, actor/name/time/reason. Mốc hạn của audit cũ không biết thì null. Endpoint chỉ đọc, không sửa/xóa lịch sử.
- **Đã gỡ** `/api/billing-settings` và `/api/fee-periods/{id}/schedule` (GET/POST); không còn nghiệp vụ chốt/preview/Settings chung. Bảng lịch cũ chỉ lưu trữ; không có entity/service/controller vận hành chúng. Không có API bắt đầu/phát hành/thanh toán ở Phase 10.
- `FeePeriodBillingContextService.forIssuance` là boundary MANDATORY trả timing độc lập và pricing; đòi OPEN, hai ngày hợp lệ, đủ hai loại phí. Task 05 đã kết nối qua API bắt đầu thu và service phát hành Task 04; hóa đơn/thông báo/kết quả cùng transaction, thất bại rollback cả giá khóa và bắt đầu thực tế. Không có scheduler, lịch nhắc/ngày đến thu/chờ trong hợp đồng này.
- V22 copy hạn có thật từ snapshot cũ, không sửa expected_end_date/start/close/giá hoặc audit cũ. Legacy thiếu hạn: pending được nhập rõ ràng, active cần đối chiếu; không tự gia hạn khi chưa có nghiệp vụ đồng bộ hóa đơn. Ngày kết thúc chỉ là mốc quản lý, không tự CLOSED. Công nợ/hóa đơn cũ vẫn được thanh toán sau kết thúc theo Phase 11/12.

# Phiếu thu và chứng từ (Phase 14 — V24)

## Endpoints HTTP chỉ đọc (Immutable Receipts)

Phiếu thu là chứng từ kế toán bất biến: **không có** endpoint `POST`/`PUT`/`PATCH`/`DELETE` trên `/api/receipts` hoặc `/api/receipts/{id}` (gửi các method này trả `405 METHOD_NOT_ALLOWED`).

| Method & Path | Quyền | Mô tả & Tham số |
| --- | --- | --- |
| `GET /api/receipts` | `ADMIN`, `STAFF`, `RESIDENT` | Danh sách phiếu thu phân trang (`page`, `size`, `sort` thuộc `{paidAt, amount, receiptCode, createdAt}`, mặc định `paidAt,desc`). Hỗ trợ lọc `fromDate`, `toDate` (`YYYY-MM-DD`, quy đổi theo ranh giới ngày giờ Việt Nam `Asia/Ho_Chi_Minh`, bắt buộc `fromDate <= toDate`), `receiptType` (`INVOICE`/`DONATION`), `paymentMethod` (`CASH`/`QR`), `householdId`, `donationCampaignId`, `invoiceId`, `q` (tìm theo mã phiếu, căn hộ, người nộp, tiêu đề). Với `RESIDENT`: chỉ trả phiếu có `payer_user_id == currentUser.id`; truyền `householdId` của hộ khác trả `403 FORBIDDEN`. |
| `GET /api/receipts/me` | `ADMIN`, `STAFF`, `RESIDENT` | Alias danh sách chứng từ của tài khoản đang đăng nhập (`fromDate`, `toDate`, `receiptType`, `paymentMethod`, `q`, `page`, `size`, `sort`), luôn giới hạn `payer_user_id == currentUser.id` đối với `RESIDENT`. |
| `GET /api/receipts/{id}` | `ADMIN`, `STAFF`, `RESIDENT` | Chi tiết một phiếu thu kèm `items` snapshot, `payerUserId`, `payerName`, `confirmedById`, `confirmedByName`, `paymentChannel`, `paidAt`, `note`. Với `RESIDENT`: chỉ xem được khi `payer_user_id == currentUser.id`, trả `403 FORBIDDEN` nếu chứng từ thuộc tài khoản khác — bao gồm chứng từ của chủ hộ cũ trên cùng hộ/căn hộ sau khi đổi chủ hộ (`T27`) hoặc chuyển đến mới. |

## Hợp đồng nội bộ cho Phase 11–12 & Phase 13 (`ReceiptService`)

- `ReceiptService.createInvoiceReceipt(CreateInvoiceReceiptCommand)` (`@Transactional` tham gia giao dịch thanh toán hóa đơn ở Phase 11–12): khóa hàng hộ gia đình trước khi kiểm tra trùng `invoiceId`, từ chối kênh chứa `PENDING`/`MISMATCH`/`FAILED`, bắt buộc `payerUserId` (`RESIDENT`) và `confirmedByUserId` (`ADMIN`/`STAFF` khi `CASH`), trùng `invoiceId` trả `409 RECEIPT_ALREADY_EXISTS`.
- `ReceiptService.createDonationReceipt(CreateDonationReceiptCommand)` (`@Transactional` tham gia giao dịch thu đóng góp ở Phase 13): chỉ nhận `PaymentMethod.CASH` có `confirmedByUserId` (`ADMIN`/`STAFF`), cho phép một hộ đóng góp nhiều lần trong cùng `donationCampaignId`, tự gắn `payerUserId` theo tài khoản chủ hộ nếu hộ đang cư trú (`null` nếu hộ đã chuyển đi) và giữ nguyên snapshot tên chủ hộ/căn hộ tại thời điểm thu.

## Phase 13 — Đóng góp tự nguyện (V25)

| Method | Endpoint | Quyền | Mô tả |
| --- | --- | --- | --- |
| GET | `/donation-campaigns` | `ADMIN`, `STAFF`, `RESIDENT` | Danh sách phân trang, lọc `status=OPEN/CLOSED`, tìm `q`; cư dân chỉ đọc thông tin đợt. |
| POST | `/donation-campaigns` | `ADMIN`, `STAFF` | Tạo đợt với `name`, `purpose`, `startsOn`, `endsOn`; mã được sinh tự động. |
| PUT | `/donation-campaigns/{id}` | `ADMIN`, `STAFF` | Sửa khi đợt còn OPEN và trước ngày bắt đầu. |
| POST | `/donation-campaigns/{id}/close` | `ADMIN`, `STAFF` | Đóng đợt; không mở lại. |
| POST | `/donation-campaigns/{id}/donations` | `ADMIN`, `STAFF` | `{householdId, amount, note?}`; tiền mặt VND số nguyên dương, chỉ trong thời gian OPEN; phát hành phiếu DONATION và cho phép nhiều lần/hộ. Không tạo công nợ. |
| GET | `/donation-campaigns/{id}/statistics` | `ADMIN`, `STAFF` | Tổng tiền thực thu, số hộ DISTINCT và số giao dịch từ phiếu DONATION. |

Lịch sử hộ tra qua `GET /receipts?receiptType=DONATION&householdId={id}`; RESIDENT vẫn bị giới hạn theo `payer_user_id` hiện tại và không kế thừa phiếu của chủ hộ cũ. CSRF bắt buộc cho thao tác ghi. QR đóng góp chưa hỗ trợ.

# Quy tắc mật khẩu

Quản lý tài khoản chỉ cho tạo/gán `ADMIN`, `STAFF` hoặc `RESIDENT`. Tạo tài khoản, cấp tài khoản chủ hộ khi tiếp nhận/đổi chủ hộ và đổi mật khẩu: tối thiểu **6 ký tự**, tối đa **72 byte UTF-8**, không chỉ gồm khoảng trắng và không tự trim mật khẩu.
## Task 12 — hợp đồng nội bộ hoàn tất thanh toán (04/12/2026)

Chưa thêm HTTP API. Cash API, QR/callback, tra cứu/in phiếu thu thuộc task sau.

`PaymentCompletionService.complete(CompleteInvoicePaymentCommand, SessionUser)` chạy **MANDATORY**: caller phải mở transaction nghiệp vụ. Thứ tự khóa: tài khoản xác nhận (nếu có) → invoice FOR UPDATE. Refresh invoice bằng khóa để thay trạng thái cũ trong persistence context. Khóa giữ tới commit/rollback của caller. Không yêu cầu đợt OPEN, tài khoản chịu trách nhiệm active hay hộ đang cư trú: công nợ lịch sử vẫn thu được.

| Command | Hợp đồng |
|---|---|
| invoiceId, amount | BigDecimal nguyên VND dương, tối đa 18 chữ số, đúng tuyệt đối total_amount. Không làm tròn hoặc thu từng phần. |
| paymentMethod | CASH hoặc QR, cùng enum Phase 14. QR chỉ dùng cho chuyển khoản thực nhận đã được adapter xác minh. |
| requestId | Khóa ASCII phân biệt hoa/thường, tối đa 100 ký tự, duy nhất toàn bảng. Giữ ổn định cho một lần thu tiền mặt; lần thực thu khác dùng khóa khác. |
| paymentChannel | Namespace nguồn xác nhận ổn định, tối đa 64 ký tự ASCII; CASH_COUNTER hoặc mã tài khoản/provider do adapter cấu hình, không nhận tùy ý từ cư dân. |
| sourceTransactionId | CASH: null. QR: mã giao dịch ngân hàng thực nhận, không phải QR session/webhook delivery ID; tối đa 100 ký tự, duy nhất trong paymentChannel. |
| payerName, paidAt, note | Tên người thực nộp 1–120 ký tự, thời điểm thu thực tế bắt buộc UTC (lưu microsecond), ghi chú tối đa 500. Giữ nguyên khi retry. |
| actor | CASH bắt buộc ADMIN/STAFF active, phiên hợp lệ. QR cho phép null chỉ từ adapter nội bộ đã xác minh; nếu có actor cũng kiểm tra quyền quản lý. Không dựng actor từ dữ liệu client. |

Result Java nội bộ: receiptId, receiptCode, invoiceId, amount (BigDecimal), paidAt, replay. Khi mở HTTP API sau này phải serialize tiền dạng decimal string theo quy ước hóa đơn.

Service kiểm tra dòng phí không rỗng và tổng đúng invoice; copy tên phí/đơn vị/số lượng/đơn giá/thành tiền từ invoice_items, giữ phần lẻ của đơn giá bằng BigDecimal. receipt.payer_user_id lấy invoice.responsible_user_id, household/apartment lấy invoice, không tra chủ hộ mới. payer_name_snapshot là tên người thực nộp; tên người chịu trách nhiệm lịch sử vẫn nằm tại invoice.payer_name_snapshot. Receipt và PAID flush cùng transaction; lỗi constraint hoặc lỗi caller trước commit rollback toàn bộ. Không sửa snapshot/tổng/người chịu trách nhiệm invoice.

**Retry:** CASH cùng requestId và metadata xác nhận; QR cùng paymentChannel + sourceTransactionId thật và metadata, có thể khác requestId nếu khóa mới chưa thuộc khoản thu khác. Metadata khác báo PAYMENT_RETRY_CONFLICT. Giao dịch khác cho invoice đã thu báo INVOICE_ALREADY_PAID, kể cả dùng requestId cũ. Không che giao dịch thực nhận thứ hai dưới dạng retry. UNIQUE invoice_id/request_id/(payment_channel,source_transaction_id) bảo vệ cuối; xung đột global key đồng thời có thể phát sinh constraint exception và rollback, không nuốt lỗi thành thành công.

Lỗi nội bộ: PAYMENT_INVALID, INVOICE_NOT_FOUND, PAYMENT_AMOUNT_MISMATCH, PAYMENT_IDENTITY_CONFLICT, PAYMENT_RETRY_CONFLICT, INVOICE_ALREADY_PAID, PAYMENT_DATA_INCONSISTENT, INVOICE_ITEMS_INVALID; quyền dùng UNAUTHENTICATED/FORBIDDEN. PAID thiếu receipt hoặc receipt có nhưng invoice chưa PAID báo lỗi đối soát, không tự sửa lịch sử.

**Bàn giao thành viên 2:** callback phải xác thực nguồn, SUCCESS/đã ghi có và tài khoản nhận trước khi gọi. Pending, sai tiền và giao dịch thứ hai phải lưu giao dịch/ngoại lệ riêng; exception completion làm rollback transaction hiện tại nên ghi ngoại lệ sau rollback bằng transaction đối soát riêng, hoặc tổ chức boundary phù hợp. Không catch rồi tiếp tục commit transaction rollback-only. Deadlock/unique conflict chỉ retry với danh tính và paidAt ban đầu; service không tự mở transaction mới. Chưa triển khai provider/callback/đối soát ở Task 12.

**Schema Phase 13–14:** V26 tạo một bảng receipts và package modules.receipt theo tên trường nhánh `origin/feat/phase14-receipts` tại baa42f4. INVOICE có UNIQUE invoice_id và FK (invoice_id,amount) → invoices(id,total_amount); DONATION không invoice_id, bắt buộc donation_campaign_id dương, không UNIQUE campaign/household. FK household/apartment giữ cặp lịch sử, FK users/invoice RESTRICT xóa. Snapshot payer_name/apartment_code/title/items JSON; confirmed_by hoặc nguồn QR + mã giao dịch, paid_at và created_at.

Chưa có bảng campaign ở schema hiện tại: donation_campaign_id là scalar theo Phase 14, chưa FK. Phase 13 phải xác thực campaign/hộ/snapshot trước ghi DONATION; Task 12 chỉ cung cấp entity/repository lưu trữ, chưa service nghiệp vụ nhận đóng góp.

Khi merge Phase 14 cần hòa giải add/add, dùng một entity chuẩn và chuyển writer createInvoiceReceipt cũ sang completion. Không import V24__receipts.sql (trùng V24 hiện có). Khác biệt cần hòa giải: amount SQL BIGINT → DECIMAL(18,0) để FK tổng invoice cùng kiểu (getter Java long giữ nguyên); ReceiptItemSnapshot.unitPrice Long → BigDecimal; constructor Receipt thêm requestId/sourceTransactionId. Thêm confirmed_by_name_snapshot/getConfirmedByNameSnapshot để tên người xác nhận không đổi theo tài khoản; API/in Phase 14 cần dùng snapshot này. Không kéo nguyên nhánh feature/qr-payment-gmail với invoice/schema trùng vào nhánh này.

Database mới dùng B26 sinh từ database.sql, giữ B25 nguyên trạng để kiểm tra nâng V25→V26. Không sửa checksum đã áp, không tự migrate/repair DB ứng dụng.

## Task 13–14 — P12.02 thu tiền mặt (04/12/2026)

### Bổ sung tạm dừng / tiếp tục đợt thu

`POST /api/fee-periods/{id}/pause` và `POST /api/fee-periods/{id}/resume`, body `{}` hoặc không body, yêu cầu ADMIN/STAFF active và CSRF. Trả FeePeriodResponse với displayState `PAUSED`/`COLLECTING`. Lặp lại cùng thao tác giữ nguyên kết quả; chỉ áp dụng đợt OPEN đã có collectionStartedAt. Đợt chưa bắt đầu trả 409 FEE_PERIOD_NOT_STARTED; đợt kết thúc trả 409 FEE_PERIOD_CLOSED.

Lưu `collection_paused` riêng, không thay status OPEN/CLOSED, ngày bắt đầu, hạn thanh toán, đơn giá, hóa đơn hay số tiền đã thu. Danh sách hỗ trợ `state=PAUSED`; statistics thêm `paused`, `collecting` không tính đợt tạm dừng. Có icon Tạm dừng/Tiếp tục trực tiếp tại cột Thao tác và trang chi tiết, kèm xác nhận và khóa submit trong khi gửi.

Đợt tạm dừng từ chối thanh toán mới bằng 409 FEE_PERIOD_PAUSED và từ chối phát hành thêm hóa đơn. Retry khoản đã thanh toán vẫn trả phiếu thu cũ. Thứ tự khóa chung actor → period → invoice → receipt: nếu thanh toán lấy khóa trước thì được hoàn tất trước khi pause thành công; nếu pause lấy khóa trước thì thanh toán chờ và bị chặn sau commit. Resume không phát hành lại hóa đơn/thông báo. Kết thúc đợt vẫn được phép từ PAUSED, sau đó không resume; công nợ đợt đã kết thúc tiếp tục theo quy tắc thu công nợ hiện hành, không bị cờ pause cũ chặn.

Schema V27 thêm một boolean mặc định false; baseline mới khi đó là B27. B28 hiện được đóng gói từ `database/database.sql` và giữ nguyên migration cũ. V27 đã áp ở schema test từ lượt trước; V28 chưa thử migration MySQL và chưa áp vào database ứng dụng.

`POST /api/invoices/{id}/cash-payment` — ADMIN/STAFF active, session đăng nhập và CSRF header lấy từ `GET /api/auth/csrf`.

```json
{ "requestId": "d34d9eaa-8bf1-45b0-bdbe-39a23b47fd20", "confirmed": true }
```

`requestId` bắt buộc, 1–100 ký tự `[A-Za-z0-9_.:/-]`, giữ nguyên khi retry cùng lần thu. `confirmed` phải là true. Không nhận số tiền hay tên người nộp từ client; các trường dư không được dùng. Server lấy đúng totalAmount và payerNameSnapshot của hóa đơn, lưu người nộp theo snapshot chủ hộ chịu trách nhiệm; không cung cấp nhập người nộp thay ở v1.0. Nhân viên xác nhận lấy từ session, thời điểm thu do server cấp.

Response 200 (ID và tiền là string):

```json
{
  "invoiceId": "100001", "status": "PAID", "receiptId": "123",
  "receiptCode": "PT...", "amount": "960000",
  "paidAt": "2026-12-04T10:00:00.123456Z", "replay": false
}
```

CashPaymentService mở transaction, khóa và refresh invoice, gọi PaymentCompletionService Task 12. Tạo INVOICE/CASH và đổi PAID cùng commit; lỗi rollback toàn bộ. Chỉ thu UNPAID, kể cả quá hạn/đợt CLOSED/chủ hộ cũ inactive hoặc đã chuyển đi; không đổi responsible_user_id. UNIQUE invoice/request và khóa invoice bảo vệ thao tác đồng thời. Cùng requestId, cùng nhân viên trả lại phiếu thu và paidAt cũ với replay=true; request khác cho invoice đã thu trả 409 INVOICE_ALREADY_PAID; đổi nhân viên cùng key trả 409 PAYMENT_RETRY_CONFLICT.

Lỗi: 400 VALIDATION_ERROR (DTO)/CASH_CONFIRMATION_REQUIRED (service); 401 UNAUTHENTICATED; 403 FORBIDDEN/CSRF_INVALID; 404 INVOICE_NOT_FOUND; 409 PAYMENT_IDENTITY_CONFLICT, PAYMENT_RETRY_CONFLICT, INVOICE_ALREADY_PAID, PAYMENT_DATA_INCONSISTENT, INVOICE_ITEMS_INVALID, PAYMENT_INVALID hoặc DATA_CONFLICT khi constraint bị vi phạm. Lỗi khóa/kết nối DB có thể trả 503 DATABASE_UNAVAILABLE; retry giữ cùng requestId. Không suy luận đã thu thành công từ lỗi mạng.

## P12.03–P12.08 — QR mock và đối soát (V28)

- `POST /api/invoices/{id}/qr-payment` nhận `{requestId}`. Backend lấy tổng tiền/đơn vị tiền từ invoice, tạo phiên `PENDING` hết hạn sau 15 phút và trả transaction/reference/amount/currency/payload. Request lặp cùng key/hóa đơn trả cùng phiên; key dùng cho hóa đơn khác conflict. Chỉ hoạt động trong profile `dev` với `QR_PAYMENT_MODE=mock`.
- `GET /api/payment-transactions/{id}` trả trạng thái từ backend; quyền được kiểm tra theo invoice. Trong dev, `POST /api/payment-transactions/{id}/simulate-success` đi qua cùng callback/signature/settlement pipeline. Payload trên UI là dữ liệu mô phỏng, không phải QR ngân hàng thật.
- `POST /api/payments/qr/callback` không yêu cầu session/CSRF; kiểm tra HMAC-SHA256 header `X-Payment-Signature`. Chuỗi ký UTF-8 là `eventId\nproviderReference\nsourceTransactionId\namount\ncurrency\nstatus`; chữ ký hex. Callback event ID trùng idempotent. Callback lạ, chữ ký sai, sai tiền/tiền tệ, hết hạn, giao dịch thứ hai và settlement conflict được lưu trong `payment_events`; không cộng dồn thanh toán thiếu.
- V28 thêm `payment_transactions` và `payment_events`; receipt V26 dùng chung cho CASH/QR. Chỉ SUCCESS hợp lệ, đủ tổng VND mới gọi `PaymentCompletionService`; receipt QR và invoice PAID cùng transaction. Sai lệch/giao dịch thứ hai không tạo receipt hợp lệ thứ hai.
- `GET /api/payment-reconciliation?page=&size=` chỉ ADMIN/STAFF; liệt kê mismatch, giao dịch thứ hai, callback unmatched/chữ ký lỗi, tiền đến sau hạn và settlement cần rà soát. Không tự sửa, cộng tiền thiếu hoặc hoàn tiền.
- Chưa có thông tin provider/tài khoản nhận nên chỉ cung cấp adapter mock trong dev; không bật mock ở production. Tích hợp provider thật cần adapter và secret riêng theo provider.

UI chỉ đặt nút Thu tiền mặt tại chi tiết hóa đơn quản trị UNPAID, không chặn quá hạn. Dialog có bốn thông tin hóa đơn/căn hộ/chủ hộ/số tiền và checkbox xác nhận nhận đủ/trả tiền thừa; khóa submit/đóng trong khi xử lý. Key được giữ trong sessionStorage theo nhân viên+hóa đơn qua lỗi mạng/reload. Thành công cập nhật PAID, bỏ quá hạn, hiển thị mã phiếu thu. Tra cứu/in phiếu thu Phase 14, QR/callback/đối soát, hoàn/hủy, thu từng phần và trang thu tiền riêng nằm ngoài phạm vi.

# Thống kê và Dashboard (Phase 15 — V32)

- `GET /api/invoice-statistics/cash-flow?fromDate=&toDate=` (`ADMIN`, `STAFF`): Tổng hợp dòng tiền thực thu từ `receipts` (`receipt_type='INVOICE'`) theo ngày nộp `paid_at` quy đổi `Asia/Ho_Chi_Minh` (`totalCollected`, `cashAmount`, `qrAmount`, `receiptCount`, `cashCount`, `qrCount`, `dailyBreakdown`), tách biệt khỏi công nợ kỳ hóa đơn và liệt kê riêng `openExceptionCount` từ `payment_events` mà không cộng ngoại lệ vào doanh thu.
- `GET /api/reports/donations?fromDate=&toDate=&status=` (`ADMIN`, `STAFF`): Thống kê đóng góp tự nguyện từ `donation_campaigns` và `receipts` (`receipt_type='DONATION'`), trả `totalAmount`, `distinctHouseholdCount` (`COUNT(DISTINCT household_id)`), `donationCount`, `campaignCount` và bảng chi tiết theo từng đợt. Trả `403` với `RESIDENT`.
- `GET /api/reports/residency?asOfDate=&fromDate=&toDate=` (`ADMIN`, `STAFF`): Thống kê căn hộ đang ở/trống, hộ đang cư trú (`move_out_date IS NULL`), nhân khẩu đang hoạt động, đăng ký cư trú còn hiệu lực tại `asOfDate` (`PERMANENT_RESIDENCE`, `TEMPORARY_RESIDENCE`, `TEMPORARY_ABSENCE`) và biến động cư trú (`residence_events`) trong khoảng `[fromDate, toDate]`. Trả `403` với `RESIDENT`.
- `GET /api/dashboard` (mọi vai trò đăng nhập; kiểm tra `isActive` và `authVersion`):
  - Với `ADMIN`/`STAFF` (`scope="MANAGEMENT"`): trả việc cần xử lý hôm nay, công nợ & dòng tiền tháng hiện tại, căn hộ & cư trú, đóng góp tháng hiện tại và 5 biến động gần nhất (`resident=null`).
  - Với `RESIDENT` (`scope="RESIDENT"`): trả hộ gia đình đang cư trú của chính tài khoản (`user_id`), thành viên/đăng ký hiệu lực, yêu cầu `PENDING`, hóa đơn `UNPAID`/quá hạn theo `responsible_user_id` và tối đa 5 phiếu thu gần nhất theo `payer_user_id` (`management=null`), bảo đảm cách ly chủ hộ cũ/hộ khác.
# Quản lý phương tiện — Task 02 (V34)

Tất cả endpoint dưới đây chỉ dành cho ADMIN/STAFF. Các thao tác ghi dùng CSRF hiện có và kiểm tra lại tài khoản/quyền trong transaction.

| Method | Endpoint | Nội dung |
|---|---|---|
| GET | /api/vehicles?q=&type=&status=&householdId=&page=0&size=20 | Danh sách phân trang; tìm biển số đã chuẩn hóa, mã căn hộ, tên chủ hộ; type MOTORBIKE/CAR; status ACTIVE/INACTIVE |
| GET | /api/vehicles/{id} | Chi tiết phương tiện và lần đăng ký gần nhất |
| GET | /api/vehicles/{id}/history | Các lần đăng ký, mới nhất trước; giữ biển số, loại xe, hộ tại từng lần |
| POST | /api/vehicles | Đăng ký trực tiếp; trả 201 và Location |
| PUT | /api/vehicles/{id} | Sửa biển số, loại xe, hộ và ngày bắt đầu của đăng ký ACTIVE |
| POST | /api/vehicles/{id}/stop | Ngừng gửi xe; body endDate |
| POST | /api/vehicles/{id}/registrations | Đăng ký lại phương tiện đã INACTIVE, tạo dòng lịch sử mới |

Body đăng ký/sửa/đăng ký lại: `{ householdId, licensePlate, vehicleType, startDate }`. ID trả dưới dạng chuỗi. Hộ phải đang cư trú; ngày bắt đầu từ ngày hộ chuyển đến đến hôm nay theo Asia/Ho_Chi_Minh. Ngày kết thúc từ ngày bắt đầu đến hôm nay. Lần đăng ký mới và ngày bắt đầu sửa phải sau các lần đã kết thúc. Bản ghi đã INACTIVE không sửa lại; dùng đăng ký lại. Không có DELETE.

Lỗi 400 cho dữ liệu/bộ lọc không hợp lệ, 404 khi không có xe/hộ, 409 VEHICLE_PLATE_ACTIVE khi trùng biển số ACTIVE (gồm xung đột ghi đồng thời), 409 VEHICLE_ACTIVE/VEHICLE_INACTIVE khi trạng thái đã thay đổi. Query size 1–100, page >= 0, q tối đa 120 ký tự. Tìm kiếm escape ký tự LIKE; danh sách đọc thông tin lần đăng ký và chủ hộ theo lô.

Giao diện `/vehicles` có tìm kiếm/bộ lọc giữ trên URL, modal chi tiết/lịch sử, đăng ký/sửa và xác nhận ngừng gửi có ngày kết thúc. Chi tiết hộ gia đình sử dụng cùng danh sách với householdId cố định.
# Yêu cầu phương tiện — Task 03/04 (V35)

Tận dụng bảng residence_requests, trạng thái PENDING/APPROVED/REJECTED/CANCELLED, endpoint review/cancel và màn hình yêu cầu hiện có. Hai loại mới: REGISTER_VEHICLE và STOP_VEHICLE.

| Method | Endpoint | Quyền và hành vi |
|---|---|---|
| GET | /api/my-vehicles?q=&type=&status=&page=0&size=20 | RESIDENT; chỉ phương tiện của hộ đang cư trú do tài khoản hiện tại làm chủ hộ |
| GET | /api/my-vehicles/{id} | RESIDENT; xe ngoài hộ trả 404 |
| POST | /api/residence-requests/register-vehicle | RESIDENT; body licensePlate, vehicleType, startDate, reason |
| POST | /api/residence-requests/stop-vehicle | RESIDENT; body vehicleId, endDate, reason |
| GET | /api/residence-requests/mine?scope=VEHICLE | RESIDENT; danh sách và thống kê yêu cầu của chính tài khoản/hộ |
| PUT | /api/residence-requests/{id}/cancel | RESIDENT; chỉ yêu cầu PENDING của chính mình |
| GET | /api/residence-requests?scope=VEHICLE&requestType=&status=&q=&page=0 | ADMIN/STAFF; tìm biển số, căn hộ, chủ hộ, người gửi, lý do |
| GET | /api/residence-requests/statistics?scope=VEHICLE | ADMIN/STAFF; thống kê riêng hai loại yêu cầu phương tiện |
| PUT | /api/residence-requests/{id}/review | ADMIN/STAFF; body approved và note; lý do bắt buộc với cả hai quyết định phương tiện |
| GET | /api/my-vehicles/notifications | RESIDENT; tối đa 50 kết quả xét duyệt mới nhất gửi đến tài khoản, không lộ thông báo của hộ khác |

Không nhận householdId hoặc trạng thái chính thức trong payload chủ hộ. Các trường không hỗ trợ bị từ chối. Biển số chuẩn hóa trước kiểm tra trùng; ngày nghiệp vụ dùng Asia/Ho_Chi_Minh như Task 02. Gửi yêu cầu không thay đổi vehicles/parking_registrations. Chặn yêu cầu đăng ký trùng biển số PENDING trong cùng hộ và yêu cầu ngừng trùng lần gửi xe.

Review khóa yêu cầu, chỉ cho PENDING sang trạng thái cuối một lần. Khi chấp thuận kiểm tra lại hộ còn cư trú, tài khoản chủ hộ chưa đổi/còn hoạt động, chủ hộ hợp lệ, biển số ACTIVE và ngày. STOP_VEHICLE lưu vehicle_id, parking_registration_id và snapshot; phải khớp lần gửi xe, biển số, loại, hộ và ngày bắt đầu hiện tại. Không cho yêu cầu cũ ngừng một lần đăng ký mới.

Dữ liệu xe, kết quả review và thông báo trong ứng dụng được ghi trong cùng transaction; lỗi thì rollback, yêu cầu vẫn PENDING. Mỗi yêu cầu có tối đa một thông báo kết quả, gửi đến requested_by. Kết quả hiển thị ở chuông thông báo, trang Thông báo và danh sách yêu cầu; chuông tải lại khi focus và mỗi 30 giây. Không phụ thuộc SMTP, không gửi email cho nghiệp vụ này.

Giao diện: chủ hộ /my-vehicles; ADMIN/STAFF /vehicle-requests. Hai trang dùng lại phần chi tiết, bộ lọc, xét duyệt và hủy của cơ chế yêu cầu cũ. API chính thức /api/vehicles vẫn chỉ dành cho ADMIN/STAFF.
# Hộ gia đình và phí phương tiện — Task 05/06 (V36)

- Chuyển đi cả hộ qua HouseholdService (gồm chuyển đi trực tiếp và duyệt yêu cầu) khóa hộ, phương tiện và các đăng ký ACTIVE, kết thúc gửi xe vào ngày chuyển đi trong cùng transaction. Không sửa bản ghi đã kết thúc, hóa đơn, người chịu trách nhiệm hay phiếu thu cũ. Nếu ngày chuyển đi trước ngày bắt đầu của xe đang gửi, trả 409 MOVE_OUT_BEFORE_PARKING và rollback toàn bộ.
- Đổi chủ hộ chỉ đổi tài khoản/chủ hộ trong cùng household_id; xe và lịch sử vẫn thuộc hộ đó. household_id của phương tiện là bất biến. PUT/đăng ký lại xe với hộ khác trả 409 VEHICLE_HOUSEHOLD_IMMUTABLE; hộ mới phải tạo hồ sơ riêng, không nhận xe của hộ cũ.
- Danh mục thêm PARKING_MOTORBIKE (BY_VEHICLE, VND/VEHICLE/MONTH, mặc định 70000.00) và PARKING_CAR (BY_VEHICLE, VND/VEHICLE/MONTH, mặc định 1200000.00). MOTORBIKE bao gồm xe máy điện. SERVICE/MANAGEMENT vẫn BY_AREA, VND/M2/MONTH.
- GET /api/fee-types trả thêm unit và defaultUnitPrice. Đơn giá mặc định là gợi ý; giá áp dụng vẫn nhập/sửa tại /api/fee-periods/{id}/items trước khi bắt đầu thu. Không tự thêm phí vào đợt đã tồn tại hoặc thay giá đã khóa.
- FeePeriod.year/month xác định tháng sử dụng dịch vụ, trả thêm serviceMonth (YYYY-MM); collectionStartedAt, dueDate và expectedEndDate là các mốc độc lập. Danh sách đợt thu trả motorbikeUnitPrice/carUnitPrice và trạng thái cấu hình tương ứng.
- Quy tắc đã xác nhận: trong tháng sử dụng dịch vụ, mỗi biển số chuẩn hóa thuộc hộ và loại xe được tính một lần nếu startDate <= ngày cuối tháng và endDate NULL hoặc >= ngày đầu tháng. Tính đủ tháng dù gửi một ngày; nhiều lần đăng ký cùng biển số không tính lặp. Xe không có ngày gửi trong tháng không tính; không lấy xe hộ khác dù cùng căn hộ.
- Phát hành lấy đơn giá đã khóa và số lượng tại thời điểm phát hành, khóa hộ và dữ liệu gửi xe để chuẩn bị snapshot. Dòng hóa đơn lưu calculationMethodSnapshot, quantitySnapshot, đơn giá, đơn vị và thành tiền. Hộ không có xe thì không tạo dòng phí xe. areaSnapshot vẫn là diện tích căn hộ, không dùng để chứa số xe. Phiếu thu lấy số lượng từ snapshot hóa đơn.

## Hóa đơn theo hộ, thu phí tháng trước (V37)

- Đợt thu mới: year/month là tháng sử dụng; ví dụ year=2026, month=11 thu từ tháng 12/2026. Hạn thanh toán phải sau tháng sử dụng. Bắt đầu trước khi tháng sử dụng kết thúc trả 409 SERVICE_MONTH_NOT_ENDED. Các đợt có trước V37 giữ cơ chế cũ.
- GET /api/fee-periods/{id}/payer-check thay cho kiểm tra chốt chung ở giao diện bắt đầu đợt. Nếu có nhiều hộ trong tháng, issues có code=MONTHLY_COMMON_PAYER_REQUIRED và options theo từng hộ, tên chủ hộ từ lịch sử cuối tháng/ngày chuyển đi. Không suy đoán hộ từ cư dân hiện tại. Thiếu hoặc sai lịch sử chặn phát hành.
- POST /api/fee-periods/{id}/start giữ payload payerChoices [{apartmentId,optionKey}]. Với đợt mới, lựa chọn chỉ xác định hộ chịu phí dịch vụ/quản lý. Phí xe của các hộ khác vẫn phát hành riêng trong cùng đợt. Bỏ lựa chọn khi nhiều hộ trả 409 MONTHLY_COMMON_PAYER_REQUIRED. Mỗi hộ/đợt chỉ có một hóa đơn; các khoản xe gộp vào hóa đơn chung của chính hộ đó. Không chia thêm phí diện tích cho hộ khác.
- Response invoiceCount đếm hóa đơn; skippedApartmentCount đếm căn hộ không phát hành. Hai số không nhất thiết cộng thành số căn hộ khi có nhiều hộ/tháng.
- GET /api/invoices/{id} có serviceMonth (YYYY-MM) và items[].vehiclesSnapshot [{vehicleId,registrationId,licensePlate,vehicleType,startDate,endDate}]. API /api/billing/invoices/{id} cũng trả items[].vehiclesSnapshot. Các trường số lượng, giá, tiền giữ nguyên hợp đồng hiện có. Hóa đơn cũ không có bằng chứng xe trả mảng rỗng, không suy diễn từ dữ liệu hiện tại.
- Đăng ký hiệu lực ít nhất một ngày trong tháng được tính nguyên tháng, kể cả đã INACTIVE khi thu. Gộp cùng vehicleId, sau đó cùng biển số; khi có điều chỉnh loại xe trong tháng, dùng lần đăng ký hiệu lực cuối để không tính một xe ở cả hai loại. Snapshot đóng băng lúc phát hành.
- Toàn bộ bắt đầu thu vẫn atomic; lỗi ở bất kỳ hộ/thông báo nào rollback toàn đợt, cả khóa giá, lựa chọn và kết quả bắt đầu. Phát hành lại/đồng thời trả cùng kết quả, không cập nhật hóa đơn cũ.
# Khoản phí khi tạo đợt thu (11/12/2026)

`PUT /fee-types/{id}` nhận `defaultUnitPrice` là chuỗi thập phân dương (13 chữ số nguyên, tối đa 2 số lẻ), hoặc NULL để bỏ giá mặc định. Với PUT, không truyền trường này cũng xóa giá mặc định. Chỉ khoản phí cố định có giá mặc định; BY_METER từ chối giá này vì sử dụng biểu giá bậc thang. Đổi giá danh mục không thay giá các đợt đã tạo; đợt mới sao chép giá mặc định hiện tại.

`POST /fee-periods` tự thêm tất cả khoản phí cố định đang sử dụng khi không truyền `items`, lấy giá mặc định trong danh mục. Giá chưa có được lưu NULL và trả `unitPrice: null`; chặn bắt đầu thu bằng lỗi `FEE_PERIOD_PRICE_MISSING` nếu còn khoản thiếu giá. `items` tùy chọn (tối đa 100 phần tử `{ feeTypeId, unitPrice }`) cho client cần cấu hình rõ; mảng rỗng tạo đợt không có khoản phí. Lưu nguyên tử cùng đợt thu. Đợt `UTILITY` vẫn dùng chỉ số/biểu giá bậc thang. Sửa/xóa qua API items hiện có khi chưa bắt đầu. Migration V40 cho phép giá chưa nhập trong bản nháp.
