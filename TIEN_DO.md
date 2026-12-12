# Tiến độ và phân chia công việc BlueMoon v1.0

**Phase 16 — cập nhật kiểm chứng (07/12/2026):** Đã thêm profile `prod`, chốt fail-fast cookie Secure/seed dev/QR mock/secret callback và hướng dẫn TLS/proxy trong README. Maven verify + package trên MySQL 8.4.13 qua **297/297 test, 0 skip**, gồm cả 11 migration test opt-in chạy trên 21 schema `_test` cô lập. Backup/restore schema kiểm thử qua 28 bảng và `mysqlcheck`; frontend build, ESLint và 16 unit assertions qua. `-CheckOnly` xác nhận DB ứng dụng `bluemoon_invoice_demo` V32, khớp code. Bằng chứng và giới hạn tại `docs/TESTING.md`. Phase 16 vẫn **chưa nghiệm thu**: chưa có browser QA/host production/proxy/chứng thư/provider thật; Phase 15 còn P15.03–P15.05; T27 tiền mặt trong spec chưa được cashier hỗ trợ phần tiền đưa/thối lại.

**Cấu hình tích hợp Admin (05/12/2026):** Thêm trang `/settings/integrations`, liên kết trong sidebar và hồ sơ ADMIN. API GET/PUT chỉ ADMIN, CSRF khi lưu; đổi ngân hàng VietQR, token SePay, secret webhook và Gmail gửi thông báo, áp dụng cho thao tác tiếp theo mà không restart. Bí mật không trả về client, để trống giữ nguyên, lưu file mã hóa trong `.local/integrations` thay vì thay đổi schema. Không đổi nhà cung cấp ngoài VietQR/SePay. Xem API.md về lưu trữ và TESTING.md về kiểm chứng.

**Bổ sung tạm dừng / tiếp tục đợt thu (04/12/2026):** ADMIN/STAFF có icon Tạm dừng/Tiếp tục trực tiếp tại cột Thao tác và trang chi tiết. Thêm PAUSED cho hiển thị/lọc/thống kê, giữ trạng thái lưu OPEN/CLOSED và khóa cấu hình. Pause chặn thanh toán mới và phát hành thêm; resume giữ hóa đơn/ngày bắt đầu/đơn giá/hạn, không phát hành lại. Retry giao dịch đã thu vẫn trả phiếu cũ; khóa period trước invoice để đồng bộ với pause. V27 thêm collection_paused; B28 hiện là baseline từ database.sql, giữ B26/B27 cũ. V27 đã áp ở schema test từ lượt trước; V28 chưa chạy MySQL migration, không áp migration/restart backend ứng dụng. Kiểm tra tập trung và giới hạn xem docs/TESTING.md.

**Task 13–14 — P12.02 (04/12/2026):** Đã tích hợp API ADMIN/STAFF POST /api/invoices/{id}/cash-payment và nút Thu tiền mặt tại chi tiết hóa đơn quản trị. Server lấy đủ 100% tổng và tên chủ hộ từ snapshot hóa đơn, lưu nhân viên/thời điểm thu, tái sử dụng completion Task 12; khóa invoice + identity retry + UNIQUE chống trùng, receipt và PAID cùng transaction. Thu được UNPAID quá hạn và công nợ chủ hộ cũ, giữ nguyên người chịu trách nhiệm. Dialog bốn thông tin, checkbox bắt buộc, khóa khi gửi, giữ key qua retry/reload, cập nhật PAID/mã phiếu thu và lỗi API tiếng Việt. Backend compile, frontend build và CashPaymentEssentialTest 5/5 PASS trên schema task13_cash_20261204_test riêng. Chờ người dùng tự kiểm thử trình duyệt. Không full test/Maven verify, không migrate/repair DB ứng dụng, không commit/push; không triển khai QR, trang thu riêng hoặc tra cứu/in phiếu thu Phase 14. Dừng sau Task 14.

**P12.03–P12.07 (04/12/2026):** V28 thêm payment_transactions/payment_events; PaymentCompletionService là writer dùng chung cho CASH và QR. QR mock chỉ bật trong profile dev; SVG được ghi rõ là mô phỏng, backend cấp số tiền/tham chiếu/hạn và frontend poll trạng thái. Callback HMAC kiểm tra chữ ký, VND/số tiền/hạn; callback lỗi được lưu riêng và có trang đối soát ADMIN/STAFF. Không có provider/tài khoản nhận thật nên chưa tích hợp thu tiền thật. 3 unit signature/schema resource PASS; backend compile và frontend build PASS (Node hiện cảnh báo cần phiên bản mới hơn), chưa chạy lint. Chưa thử migration MySQL V28, e2e/race/rollback; không nâng database ứng dụng.


**Task 12 — P12.01 (04/12/2026):** Đã thêm V26/receipts cùng entity/package Phase 14, giữ B25 và sinh B26. Lưu INVOICE/DONATION, snapshot gồm tên người xác nhận, UNIQUE invoice/request/mã giao dịch nguồn, FK số tiền bằng tổng invoice. PaymentCompletionService MANDATORY khóa+refresh invoice, thu đúng 100% nguyên VND, receipt+PAID nguyên tử, giữ người chịu trách nhiệm cũ và phân biệt retry với thực thu khác. Backend compile PASS; lần kiểm tra cuối 9/9 ca thiết yếu PASS trên MySQL riêng (7 service, 1 migration, 1 packaging), sau sửa fixture thiếu quyền trigger thành CHECK và bổ sung snapshot tên người xác nhận. Không full test/verify, chưa cash API/QR callback/UI/Phase 14 read/print, không migrate/repair DB ứng dụng hoặc commit/push. Cần hòa giải add/add khi merge Phase 14 (V24 trùng, kiểu amount/đơn giá, snapshot người xác nhận và constructor identity); chưa campaign table/FK, Phase 13 cần xác thực trước ghi DONATION. Chưa kiểm chứng tiền thật/đối soát hoặc nghiệm thu toàn Phase 12. Hợp đồng và kết quả tại API.md/TESTING.md; [danh sách task thành viên 1](docs/TASKS_MEMBER_1.md). Dừng Task 12.

**Task 11 — thống kê hóa đơn P15.02, thành viên 1 (04/12/2026):** Đã thêm GET /api/invoice-statistics (feePeriodId tùy chọn) cho ADMIN/STAFF, tổng tiền/count phải thu/đã thu/chưa thu/quá hạn và tỷ lệ thu từ invoice thật theo đợt hoặc tất cả. SUM tại invoice, không JOIN items/giao dịch gây nhân tiền; không tính lại giá, không bảng thống kê mới. UI /invoice-statistics có 4 thẻ, biểu đồ so sánh/tỷ lệ, bộ lọc, bảng đợt và link tra cứu hóa đơn; component/service/DTO riêng để thành viên 3 tích hợp, không sửa Dashboard/cư trú/đóng góp hoặc thanh toán thành viên 2. Backend compile/frontend build qua; 3/3 test thiết yếu tổng hợp/phân quyền trên DB thử qua, không chạy suite cũ/full test/verify. Build vẫn warning bundle chính >500 kB. Đã thu dựa trên PAID, chưa kiểm chứng phiếu thu/callback/tiền thật Phase 12; không tạo thanh toán giả trong ứng dụng, chưa nghiệm thu UI thực tế. Checklist tại docs/TESTING.md. Không tự migrate/repair DB ứng dụng, không commit/push; dừng Task 11.

**Task 10 — rà soát/bàn giao Phase 11 (04/12/2026):** Đã rà soát mã Task 01–09 và hợp đồng NV11/NV12, giữ nguyên công thức HALF_UP/tổng dòng, snapshot, cutoff, scope responsible_user_id và khóa/transaction hiện có. Sửa lỗi duy nhất trong runtime: totalAmount response bắt đầu thu chuyển JSON number → decimal string để tránh mất chính xác VND ở JavaScript; đồng bộ type/fixture. Backend compile, frontend build và 2/2 test serialization riêng qua; không full test/verify hoặc chạy lại suite cũ, không nghiệm thu browser/E2E. DB ứng dụng kiểm tra SELECT: V1–V24 thành công, 24 checksum khớp, còn thiếu V25/start result/notification; không còn lỗi V17 trước đây, không tự migrate/repair/start backend. API.md đã có hợp đồng bàn giao thành viên 2: thu 100% một lần, khóa invoice, amount bằng total, UNIQUE phiếu thu/invoice và PAID nguyên tử là trách nhiệm Phase 12, chưa triển khai thay. TESTING.md có dữ liệu chuẩn bị và checklist toàn luồng. Còn ngày chốt mơ hồ, cần chốt start khi toàn căn trống/legacy thiếu cutoff, thu invoice chủ hộ cũ bị khóa; chưa UI hộp thư/đo tải, warning bundle >500 kB. **Chỉ sẵn sàng bàn giao có điều kiện; chưa nghiệm thu hoặc đánh dấu hoàn thành Phase 11.** Dừng Task 10, chưa Task 11, không commit/push.

**Task 09 — hóa đơn RESIDENT (04/12/2026):** Đã thêm `/my-invoices` và `/my-invoices/:id`, menu Hóa đơn của tôi chỉ RESIDENT. Danh sách thẻ responsive gọi GET /invoices theo scope backend responsible_user_id; mặc định UNPAID, có Tất cả/PAID, tìm kiếm/lọc đợt/phân trang và giữ query khi quay lại. Đợt thu lấy từ toàn bộ các trang hóa đơn của chính tài khoản, không gọi API quản trị /fee-periods. Dùng lại badge/định dạng và chi tiết snapshot Task 08; xử lý URL ngoài quyền bằng lỗi 403/404 từ backend, xóa state bằng remount theo tài khoản khi đổi phiên. Có vị trí code cho Phase 12 nhưng chưa nút/thao tác thanh toán. Chỉ chạy frontend build TypeScript + Vite: qua; còn warning bundle chính >500 kB. Không lint/test tự động/browser/full test/backend/verify, không đổi backend, không migrate/repair DB ứng dụng hoặc commit/push. Chờ chủ dự án kiểm tra thủ công theo docs/TESTING.md, chưa đánh dấu nghiệm thu toàn bộ P11.05/P11.06. Dừng Task 09, không chuyển Task 10.

**Task 08 — giao diện quản lý hóa đơn ADMIN/STAFF (04/12/2026):** Đã thêm `/invoices` và `/invoices/:id` trong route quản lý, mục Hóa đơn trên sidebar. Danh sách gọi API Task 07, tìm mã hóa đơn/mã căn/tên chủ hộ snapshot, lọc đợt/trạng thái/quá hạn, phân trang và giữ query khi xem chi tiết/quay lại. Chi tiết dùng toàn bộ snapshot hóa đơn/dòng phí; đơn giá kèm đơn vị, diện tích làm số lượng, tổng VND nổi bật. Badge Chưa thanh toán/Đã thanh toán/Quá hạn dùng status và overdue từ backend, không tạo status mới. Có tải/trống/lỗi/thử lại, icon thao tác có tooltip; không có tạo/sửa/xóa/phát hành/thanh toán/thống kê. Chỉ chạy frontend build (TypeScript + Vite), qua; còn warning bundle chính >500 kB. Không chạy lint/test tự động/backend/verify hoặc kiểm thử trình duyệt; chủ dự án kiểm tra thủ công theo docs/TESTING.md. Không sửa backend hoặc DB, không giao diện cư dân Task 09, không commit/push; dừng Task 08.

**Task 07 — API tra cứu/phân quyền hóa đơn, P11.05/P11.06 BE (04/12/2026):** Đã thêm GET /api/invoices, /{id}, /{id}/items; tìm trên mã hóa đơn/mã căn snapshot/tên chủ hộ snapshot; lọc đợt/căn/hộ/status/quá hạn và phân trang ổn định. DTO đủ snapshot/chi tiết, decimal dạng chuỗi; chỉ UNPAID/PAID, quá hạn suy từ hạn và ngày Việt Nam. RESIDENT bị giới hạn responsible_user_id tại SQL, kể cả count/detail/items; chủ hộ mới cùng hộ/căn không thấy hóa đơn cũ. Batch items sau phân trang, không collection fetch/N+1. Compile qua và 6/6 ca phân quyền thiết yếu Task 07 qua trên schema MySQL thử riêng; không chạy test cũ/full test/verify. Chức năng thông thường chưa chạy tự động, checklist tại docs/TESTING.md để chủ dự án kiểm tra sau Task 08–09. Không frontend/thanh toán/phiếu thu/thống kê, không migrate/repair DB ứng dụng hoặc commit/push; dừng Task 07. P11.05/P11.06 còn phần frontend/nghiệm thu thủ công nên chưa đánh dấu hoàn thành toàn bộ.

**Task 06 — Bắt đầu thu phí frontend (04/12/2026):** Đã tích hợp bắt đầu tại danh sách/chi tiết, CSRF, xác nhận hậu quả và chống gửi lặp. Kết quả lấy từ response; GET tải lại trạng thái/thời điểm, khóa phí/giá có icon và tooltip; vẫn sửa expectedEndDate khi OPEN. Lỗi API/mất phản hồi không báo thành công giả. Lint/typecheck/build qua (còn warning bundle >500 kB), 10/10 test đơn giá/định dạng và 36/36 kiểm tra Chrome với API giả lập qua ở 1440/768/390px. Chưa chạy E2E API/DB thật; không sửa backend, không chạy backend/MySQL/migration/full test hoặc migrate/repair DB ứng dụng. Hướng dẫn kiểm tra thủ công tại docs/TESTING.md. Dừng Task 06, không Task 07, không commit/push.

**Task 05 — tích hợp Bắt đầu thu phí BE, P11.03/P11.07 (04/12/2026):** Đã xác minh Task 04 bằng 8/8 test trước khi tích hợp. Thêm POST /api/fee-periods/{id}/start cho ADMIN/STAFF có CSRF; transaction ngoài gọi service phát hành MANDATORY, ghi thông báo IN_APP đúng responsible_user_id và lưu kết quả bắt đầu bất biến. V25/B25 thêm bảng kết quả/thông báo, giữ B24. Retry/đồng thời không đổi cutoff hoặc tạo trùng; rollback toàn bộ khi lỗi, cấu hình giá bị khóa còn expectedEndDate vẫn sửa được khi OPEN. 80/80 test MySQL riêng qua, gồm nâng cấp/baseline và hồi quy Task 01–04. Chi tiết tại docs/API.md và docs/TESTING.md. Phạm vi BE Task 05 đã triển khai; chưa đánh dấu nghiệm thu toàn bộ P11.03/P11.07, chưa làm Task 06/frontend, thanh toán, scheduler hoặc nhắc phí; không xử lý DB ứng dụng trong task này, không commit/push.

**Task 04 — một phần P11.03/P11.07 (04/12/2026):** Đã thêm service nội bộ phát hành từng căn/cả đợt, MANDATORY, dùng BillingContext/khóa đợt hiện có. Tái sử dụng resolver/tính toán, cutoff cố định, lưu snapshot và UNPAID; retry giữ hóa đơn cũ, batch rollback nguyên tử. 50/50 test MySQL qua, gồm 8 ca phát hành; bằng chứng tại docs/TESTING.md. Chưa thêm endpoint, thông báo, UI, scheduler hoặc thanh toán; chưa đánh dấu hoàn thành toàn bộ P11.03/P11.07. DB ứng dụng lệch migration vẫn chưa xử lý. Dừng tại Task 04, không commit/push.


Cập nhật: **04/12/2026**. Đây là **file duy nhất theo dõi tiến độ, phase và phân công**. Nghiệp vụ theo [spec](BlueMoon_v1.0_Codex_Spec.md); API theo [docs/API.md](docs/API.md); bằng chứng kiểm thử theo [docs/TESTING.md](docs/TESTING.md). Không tạo lại checklist phase trong các file đó.

## 1. Hiện đang ở đâu?

Hiện tại: đang làm Phase 16 sau các phần mã Task 01–14 và thống kê hóa đơn P15.02. Backend/full migration QA đã qua trên database thử; DB ứng dụng `bluemoon_invoice_demo` hiện V32. Phase 16 còn browser QA, kiểm tra demo xuyên suốt, triển khai thật và các điểm chặn v1.0 nêu ở đầu file. P15.03–P15.05 và nghiệm thu trình duyệt P15.02 vẫn chưa hoàn tất.

### Các mốc trước — lịch sử, không phải trạng thái hiện tại

**Task 02 — P11.04 (03/12/2026):** service nội bộ xác định hộ/tài khoản chủ hộ theo Instant bắt đầu thu được truyền vào; dùng lịch sử hộ và snapshot tiếp nhận/đổi chủ hộ hiện có. Căn trống trả rỗng, chọn hộ tại mốc chốt trong tháng, không chia ngày hoặc phát sinh bổ sung cho hộ đến sau. Không lọc bỏ tài khoản chịu phí bị khóa, không sửa invoice/công nợ. DATE không đủ phân biệt thay đổi trong ngày chốt thì báo lỗi đối chiếu; không lấy recorded_at làm giờ hiệu lực. Không thêm migration/API/UI hoặc logic tính tiền/phát hành/thanh toán; P11.02/P11.03 và task tiếp theo vẫn chưa làm. DB ứng dụng lệch history tiếp tục không xử lý.

Mốc Task 01 trước đó:

**Phase 11 — chỉ P11.01 (03/12/2026):** V24/B24 tạo cấu trúc invoices/invoice_items, snapshot và liên kết hộ/căn/tài khoản chịu trách nhiệm lịch sử; entity/repository lưu tiền BigDecimal. Không có API/service tính tiền, phát hành, bắt đầu thu, thanh toán hoặc UI hóa đơn. Giữ nguyên migration V1–V23 và snapshot B23, kiểm thử trên DB MySQL riêng; chưa nâng DB ứng dụng hoặc xử lý history V17 cư trú cũ. Các task P11.02 trở đi tiếp tục chưa thực hiện; snapshot ở P11.01 chỉ là trường lưu trữ.

**Hợp nhất Phase 8 và billing (03/12/2026):** giữ cả đăng ký/biến động cư trú và danh mục/đợt thu phí, sidebar bốn nhóm có các chức năng của hai nhánh. Xử lý trùng V17: migration cư trú chuyển nguyên nội dung sang V23, billing V17–V22 giữ nguyên; schema chung B23 và snapshot billing B22. Database Phase 8 đã áp V17/B17 cũ cần đối chiếu riêng trước nâng cấp, không tự repair/reset. Xem database/README.md và kết quả kiểm thử hợp nhất ở docs/TESTING.md.

**Phase 10 — đơn giản hóa theo đợt độc lập, V22 (03/12/2026): đã triển khai và kiểm chứng phạm vi.** Sidebar chia 4 nhóm theo quyền, giảm khoảng cách, giữ thu gọn/mobile. Bỏ Settings, chốt lịch, tính thử và các mốc kế hoạch/nhắc/đến thu/chờ khỏi frontend, API và nghiệp vụ backend. Bảng lịch/Settings cũ chỉ lưu trữ; không xóa lịch sử hoặc sửa migration đã áp dụng.

- Đợt mới nhập hạn thanh toán/ngày kết thúc dự kiến bắt buộc. Trước bắt đầu được sửa cả hai; đang thu chỉ sửa kết thúc; đã kết thúc readonly. Chỉ 4 mốc thời gian, không tự đóng theo hạn. V22/B22 thêm due_date và audit hạn, copy hạn có thật từ snapshot cũ; thiếu dữ liệu không tự điền. Active legacy thiếu hạn cần đối chiếu trước khi chỉnh, không ngầm gia hạn.
- Chi tiết chỉ 2 card, metadata ở tiêu đề; nút sửa/kết thúc trên góc phải, lịch sử mở modal. Bảng phí bỏ mã, bỏ cả cột thao tác khi readonly, giá kèm đơn vị. Modal metadata/thời gian/giá tách riêng, sửa ngay tại danh sách/chi tiết và giữ query/filter/page. Danh sách giữ 4 thống kê/7 cột, thay thời gian bắt đầu dự kiến bằng hạn thanh toán.
- Kiểm chứng: **57/57 backend**, **1 migration V21 → V22/B22 mới** thực chạy (trong nhóm 13 test qua), **59/59 Chrome/API thật** ở 1440/1024/768/390px. Có bảo toàn archive/audit/legacy thiếu hoặc ngày không nhất quán, ngày độc lập qua tháng, quyền/CSRF, retired endpoints 404, concurrent edit/end và rollback. Build/lint/log tại docs/TESTING.md.
- Bắt đầu thu thật, phát sinh nghĩa vụ/hóa đơn và thông báo vẫn thuộc Phase 11. Không thêm nút bắt đầu giả hoặc endpoint đổi trạng thái để mô phỏng tài chính. Database ứng dụng lỗi V17 và fixture cư trú cũ vẫn tách riêng; chưa nâng DB ứng dụng hoặc sửa Phase 8.

Các báo cáo V21 trở về trước bên dưới là lịch sử, không phải quy tắc Settings/lịch đang áp dụng:

**Hoàn thiện Phase 10 — Đợt thu phí, V21 (03/12/2026): đã triển khai phạm vi cấu hình, dừng trước Phase 11.** Thống nhất thuật ngữ hiển thị, CalendarDays trên sidebar, 4 StatCard lấy toàn bộ dữ liệu, bảng đúng 7 cột và API list lấy giá/lịch theo lô. Bổ sung tên bắt buộc/mô tả, form tạo/sửa giữ tên riêng, loại bỏ rồi thêm lại khoản phí trước bắt đầu, tính thử tiền chính xác theo diện tích và định dạng Việt Nam. Giữ nguyên route/entity/API cũ; chỉ bổ sung API cần thiết.

- **Đã xác nhận:** phải đủ cả MANAGEMENT và SERVICE trước khi bắt đầu. Có thể cấu hình dở/loại bỏ trong bản nháp nhưng boundary tích hợp chặn thiếu khoản. Chưa có nút bắt đầu thật hoặc khóa giá thủ công. Không cho kết thúc đợt Chưa bắt đầu; chỉ đợt đang thu được kết thúc bằng xác nhận. OPEN + pricing_locked_at quyết định trạng thái hiển thị, không suy từ mốc thực tế còn thiếu; CLOSED cũ không có bắt đầu được giữ nguyên.
- **Quy tắc thời gian mới thay thế mốc V20:** ngày kết thúc dự kiến không trước ngày bắt đầu dự kiến/thực tế **hoặc hạn thanh toán**. CalendarCog sửa ngày hiện tại/mới/lý do, giữ audit và các lịch/giá khác, không gia hạn thanh toán hoặc tự CLOSED. Settings ADMIN sửa/STAFF xem chỉ áp dụng tương lai; không ghi đè snapshot.
- V21/B21: fee_periods.name VARCHAR(150) bắt buộc, description VARCHAR(500) tùy chọn; backfill tên “Thu phí chung cư tháng MM/YYYY”. period_fee_items.applicable phân biệt chưa cấu hình/đã loại; không xóa danh mục hoặc seed giá/mốc thực tế. Giữ nguyên **20 migration cũ**, kiểm tra 16 refs local/tracking không có V21 đã tồn tại; không khẳng định các remote chưa fetch. Database ứng dụng lỗi Flyway V17 vẫn chưa nâng; chỉ kiểm chứng trên DB thử riêng.
- Kiểm chứng hiện tại: **72/72 backend**, **1/1 migration V20 → V21 và B21 mới**, **94/94 UI/API thật + 12/12 trạng thái/tooltip chỉ đọc**. Có kiểm tra truy vấn <=5 cho list 12 đợt có đủ giá/lịch, thống kê vượt trang, legacy CLOSED/thiếu actualStartedAt, tính thử 80m² = 960.000đ, quyền, state/lock/race/rollback. Bằng chứng/build/lint và giới hạn full verify tại docs/TESTING.md; các mốc kiểm thử V18–V20 bên dưới là lịch sử.

Các báo cáo trước khi hoàn thiện V21:

**Bổ sung Phase 10 — thời gian đợt thu (03/12/2026): đã triển khai và kiểm tra.** V20/B20 thêm expected_end_date, collection_started_at và timing_revision trên kỳ; bảng fee_period_timing_changes lưu người/thời điểm/ngày cũ-mới/lý do. Giữ nguyên V1–V19 và snapshot cũ, không suy diễn thời điểm bắt đầu từ khóa giá hoặc backfill ngày kết thúc. Dùng issue_date làm bắt đầu dự kiến, closed_at làm kết thúc thực tế; hạn thanh toán/chờ/đến thu dùng lịch hiện có, không tạo trường trùng.

- Chi tiết đợt thu có **Chỉnh sửa thời gian** (Pencil), chỉ sửa ngày kết thúc dự kiến trước/khi đang thu, xem lịch sử và **Kết thúc đợt thu** có xác nhận. OPEN đã bắt đầu vẫn sửa thời gian; CLOSED chặn cả FE/BE. Ngày kết thúc chỉ là mốc quản lý, không tự CLOSED; không đụng giá/lịch thanh toán/Settings hoặc kỳ khác.
- **45/45 test backend và migration V19 → V20/B20 qua**, **37/37 Chrome/API thật** tại 1440/768/390px qua, frontend build/lint và backend executable JAR package qua. Dữ liệu trạng thái bắt đầu trong bài UI được seed riêng; backend kiểm tra boundary phát hành/rollback/idempotent nhưng chưa có hóa đơn Phase 11 thật. Bằng chứng tại docs/TESTING.md, `.local/period-timing-regression.log` và `.local/timing-ui-results.json`.
- Boundary Phase 11 chuẩn bị ghi collection_started_at một lần trong transaction phát hành đầu tiên, rollback cùng pricing_locked_at nếu thất bại. Chưa triển khai phát hành, thanh toán, gửi thông báo hoặc gia hạn; thay hạn thanh toán cần xác nhận nghiệp vụ và đồng bộ UNPAID/nhắc/đến thu/thông báo ở Phase 11. Lỗi DB ứng dụng Flyway V17 và fixture cư trú cũ vẫn tách riêng, chưa nâng DB ứng dụng.

Mốc hoàn thành Settings trước khi bổ sung V20:

**Phase 10 — hoàn thành phạm vi P10.01–P10.06 (03/12/2026), dừng trước Phase 11.** Đã chốt ba quy tắc còn mở với người dùng: ADMIN sửa Settings/STAFF xem, hạn cùng tháng và ngày thiếu lấy cuối tháng/chờ sau hạn, thông báo IN_APP và chốt hộ vào ngày phát hành. V19/B19 bổ sung phiên bản lịch append-only, singleton revision/lock và snapshot lịch từng kỳ. Trang `/billing-settings` cùng phần lịch tại chi tiết kỳ dùng API thật; lịch cũ không đổi khi sửa Settings, không chốt thêm khi kỳ đóng/giá khóa, bản xem trước cũ bị từ chối.

- Kiểm chứng: **57/57** test hồi quy tài chính, **1/1 migration V18 → V19/B19** thực chạy, **43/43 Chrome/API thật** về Settings/lịch/quyền/loading/error và 4 kích thước màn hình; backend executable JAR package, frontend build/lint và test đơn giá **3/3 qua**. Chi tiết tại docs/TESTING.md.
- P10.05 hoàn thành **hợp đồng**, DTO/kênh/mốc ngày và boundary MANDATORY kết hợp lịch chốt/khóa giá; chưa tạo hóa đơn, gửi nhắc hoặc danh sách thu thực tế. P11.09 triển khai chống nhắc trùng, loại UNPAID đã trả và kiểm tra lại lúc thu trên hóa đơn thật; các test Phase 10 không thay thế nghiệm thu Phase 11.
- Database ứng dụng đang có lỗi Flyway V17 và bảng tạo ngoài migration đã báo trước: **chưa nâng database ứng dụng**, không xóa dữ liệu/repair history. Kết quả migration và giao diện dùng database thử nghiệm riêng. Lỗi verify toàn dự án ở fixture cư trú cũ được báo riêng, không coi toàn bộ dự án đã xanh.
- Full verify chạy lại: 184 test, 156 qua, 20 failure/4 error ở ba lớp fixture cư trú cũ, 4 migration opt-in skip. Migration lịch chạy riêng qua 1/1; nhóm tài chính không phát sinh lỗi. Không sửa các fixture/nghiệp vụ Phase 8 ở lần này.

Các mốc 10A/10B dưới đây là lịch sử trước khi hoàn thành Settings:

**Phase 10B — hoàn thiện frontend P10.02 (03/12/2026): đã triển khai và kiểm tra, dừng trước Settings/Phase 11.** Trang `/fee-periods` và `/fee-periods/:id` dành ADMIN/STAFF: tạo kỳ, tìm/lọc năm/tháng/trạng thái, sắp xếp/phân trang API thật, xem chi tiết, thêm/sửa đơn giá và xác nhận đóng kỳ. Tái sử dụng component BlueMoon Modern; trạng thái OPEN/CLOSED hiển thị độc lập với đã/chưa khóa giá. Kỳ đóng/giá khóa/phí ngừng dùng vẫn nhận click để mở WarningDialog, không gửi thay đổi dữ liệu; không có nút khóa/mở khóa giá thủ công.

- Chrome + API Spring Boot/MySQL thật: **92/92 kiểm tra qua** ở 5 viewport 1920/1440/1366/768/390px. Có dữ liệu nhiều kỳ tạo qua API thật để kiểm tra phân trang; kiểm tra giá tối đa giữ đủ chữ số, lỗi bắt buộc/trùng kỳ, thêm/sửa giá, hủy/đóng kỳ, giá khóa OPEN, form cũ sau khi request khác đóng kỳ bị backend từ chối, phí ngừng dùng, loading/error/retry và chặn RESIDENT cả trang/API.
- Frontend build/lint qua; **3/3 test xử lý đơn giá qua**. Đơn giá luôn là chuỗi thập phân, nhập dấu phẩy hoặc chấm với tối đa 2 số lẻ; không Number/float hoặc tự làm tròn tiền. Hai route kỳ thu tải theo nhu cầu để giữ bundle chính dưới 500kB; không tăng ngưỡng cảnh báo để che vấn đề.
- Chỉ dùng backend V18 đã kiểm chứng ở 10A; không sửa API/schema/backend, không đụng Phase 8. E2E dùng database mới riêng `bluemoon_periodui_*_test`; không áp V18 hoặc restart backend trên database ứng dụng. Fixture giá khóa được chuẩn bị riêng bằng SQL trong schema test vì không có API khóa thủ công, các thao tác quản trị và dữ liệu danh sách dùng API thật.
- **P10.02 hoàn thành phần quản trị DB/BE/FE hiện có**, không coi là đã triển khai thanh toán: hợp đồng CLOSED vẫn thu hóa đơn cũ sẽ được tích hợp/kiểm thử ở Phase 11 khi có hóa đơn. P10.03–P10.06 và toàn bộ Phase 10 chưa hoàn tất. Lỗi verify cư trú cũ của 10A còn nguyên, không tuyên bố verify toàn dự án đạt. Bằng chứng tại docs/TESTING.md và `.local/period-ui-results.json`/ảnh giao diện (không commit artifact).

**Phase 10A — P10.01 và Backend P10.02 (03/12/2026): đã triển khai và kiểm chứng phạm vi, dừng trước frontend/Settings/Phase 11.** V18 thêm fee_periods và period_fee_items theo spec; baseline mới B18, giữ nguyên snapshot B17. Kỳ duy nhất năm/tháng, giá dương DECIMAL(15,2)/BigDecimal, unique kỳ/loại phí, FK RESTRICT và CHECK; không lưu tên kỳ/loại phí suy ra, không seed đơn giá. API ADMIN/STAFF tạo/tìm/lọc/sắp xếp/phân trang/chi tiết kỳ, thêm/sửa đơn giá, đóng kỳ; RESIDENT bị chặn tại backend.

- Đã kiểm tra **66/66 test** liên quan trên MySQL 8.4, không skip: 14 API kỳ thu, 12 transaction/concurrency kỳ thu, 1 migration V17→V18/B18, cùng hồi quy danh mục phí/migration V17 và security/schema guards. V18 đã áp vào database test; **chưa chạy trên database ứng dụng**. Migration cộng thêm giữ nguyên dữ liệu/cấu trúc cũ, không reset database.
- Khóa dòng kỳ chung cho sửa giá/đóng kỳ/khóa giá; kiểm tra lại phí active và refresh current locking reads chống entity cache/snapshot REPEATABLE READ cũ. Service nội bộ FeePeriodPricingService.lockForIssuance dùng MANDATORY: bắt buộc transaction của caller, khóa giá một lần, lỗi phát hành giả lập rollback cả pricing_locked_at. Không có endpoint khóa/mở khóa giá thủ công và chưa tạo hóa đơn/thanh toán.
- `scripts/backend.ps1 -Task build` / Maven verify: **167 test: 140 qua, 20 failure, 4 error, 3 skip**. 24 lỗi vẫn nằm ở fixture cư trú V16 đã ghi ở 9A; không sửa module/test cư trú. Ba skip là các test migration opt-in khi không đặt URL schema mới; migration phí và kỳ thu đã chạy riêng trong lượt 66 test và qua. Không tuyên bố toàn bộ verify đạt.
- Maven `-DskipTests package`: **BUILD SUCCESS**, JAR đã có controller/service kỳ thu và B17/B18/V18. Đã dừng riêng backend fixture Phase 9B do Codex mở để giải phóng JAR đang bị Windows giữ; backend ứng dụng không được khởi động lại/nâng database trong đợt này. Bằng chứng và hợp đồng tại docs/TESTING.md, docs/API.md và database/README.md.
- **Tại mốc 10A:** P10.01 hoàn thành DB/BE; P10.02 còn frontend (đã tiếp tục ở 10B phía trên). Hợp đồng CLOSED không cản thu hóa đơn cũ dành cho Phase 11, chưa kiểm thử thanh toán chưa tồn tại. Không thực hiện Settings P10.03–P10.05, task Phase 11 hoặc thay đổi Phase 8.

**Phase 9B — P09.03/P09.04 (03/12/2026): hoàn tất triển khai và kiểm tra danh mục phí, chờ nghiệm thu tổng thể.** Trang `/fee-types` và menu chỉ dành ADMIN/STAFF, dùng component BlueMoon Modern chung; sáu cột theo yêu cầu, tìm kiếm/lọc trạng thái/phân trang từ API, form thêm/sửa, chi tiết, xác nhận ngừng dùng/kích hoạt lại và Toast. Không có trường đơn giá, DELETE, loại phí ngoài SERVICE/MANAGEMENT; không làm Phase 10 hay sửa module cư trú.

- Frontend production build và ESLint toàn bộ src đạt (0 warning); 6 test format và 6 test intake đạt. Thêm ESLint/TypeScript ESLint vì repo trước đó chưa có lint; scripts/frontend.ps1 hỗ trợ lint. Dùng Node portable 22.23.5 của dự án.
- Chrome + API Spring Boot/MySQL thật: **70 kiểm tra đạt** trên database riêng `bluemoon_fee9b_*_test` và browser context riêng, không dùng response giả. Bao gồm trùng mã/tên, thiếu bắt buộc, thêm/sửa, hai trạng thái, xác nhận/hủy/lỗi không đổi dữ liệu, tìm/lọc/phân trang, loading/error/retry, hover/focus tooltip, ADMIN/STAFF, RESIDENT bị chặn cả trang/API; kiểm tra trực quan ở 1920/1440/1366/768/390px. Chỉ mô phỏng độ trễ/mất mạng để kiểm tra trạng thái, không giả bản ghi phí.
- Backend regression liên quan: **38/38 test qua** (FeeTypeIntegrationTest, FeeTypeConcurrencyTest, SchemaResourceTest, AccountSessionFilterTest, TestDatabaseGuardTest). Không thay schema/API/backend trong 9B. Kết quả verify toàn dự án ở 9A vẫn còn 24 lỗi fixture cư trú như ghi bên dưới; không sửa ngoài phạm vi. **Chưa đánh dấu nghiệm thu toàn bộ Phase 9 hoàn tất khi verify chung còn đỏ**; P09.01–P09.04 đã thực hiện và kiểm chứng phạm vi danh mục phí. Không tự chuyển Phase 10.
- Chưa áp migration vào database ứng dụng hoặc thay backend đang chạy của người dùng. Cần chạy backend từ mã nguồn mới để Flyway V17 và API danh mục phí sẵn sàng trên môi trường ứng dụng. Bằng chứng và cách chạy E2E tại docs/TESTING.md; file kết quả/screenshot trong `.local/` không commit.

**Phase 9A — P09.01/P09.02 (03/12/2026): đã triển khai, chờ chủ dự án kiểm tra.** V17 thêm `fee_types` chỉ SERVICE/MANAGEMENT, BY_AREA theo m²/tháng, unique mã/tên, mô tả tùy chọn và active; không seed hay lưu đơn giá. Backend có POST/PUT/GET danh sách–chi tiết/PATCH status, kiểm tra ADMIN/STAFF tại security và service, CSRF, khóa khi ghi và unique chống tạo trùng đồng thời. Không cung cấp DELETE; mã/cách tính cố định sau tạo. Chưa làm UI, kỳ thu, đơn giá hoặc hóa đơn, không sửa module cư trú Phase 8.

- Kiểm chứng MySQL 8.4: API 12 test, đồng thời 2 test, schema đóng gói 1 test đều qua; migration riêng 1 test qua trên hai schema test mới (V16 → V17 giữ dữ liệu/cột cũ và baseline B17 có cùng cấu trúc/khóa). V17 đã áp dụng vào database test; **chưa áp dụng database ứng dụng**.
- `scripts/backend.ps1 -Task build` (Maven verify) chạy 140 test: **114 qua, 20 failure, 4 error, 2 skip**. Các lỗi thuộc `HouseholdContactIntegrationTest` (11), `HouseholdResidentIntegrationTest` (9), `ApartmentIntegrationTest` (4): fixture thiếu/sai CCCD theo V16. Giữ nguyên các test/module cư trú theo phạm vi; chưa thể báo toàn bộ backend verify đạt. Hai skip là ContactMigrationTest/FeeTypeMigrationTest do chưa cấu hình schema mới cho lượt chạy toàn bộ; FeeTypeMigrationTest đã được chạy riêng đầy đủ và qua.
- Biên dịch và đóng gói JAR bằng Maven `-DskipTests package` thành công; đây không thay thế kết quả verify. Quyền, payload, migration và hợp đồng FK cho Phase 10 cập nhật tại docs/API.md, database/README.md; bằng chứng tại docs/TESTING.md và `.local/fee9a-*.log` (không commit log).
- Điểm dừng tại thời điểm 9A: chủ dự án kiểm tra DB/BE; UI/QA tiếp tục ở 9B ghi phía trên. Không tự chuyển Phase 10 hoặc xử lý lỗi cư trú ngoài phạm vi.

**Đợt hiện tại — BlueMoon Modern, UI-0 (02/12/2026): READY_FOR_REVIEW.** Đã khảo sát frontend và lập kế hoạch theo mã nguồn; chỉ cập nhật tài liệu, chưa triển khai redesign. Xem [kế hoạch UI](docs/UI_IMPLEMENTATION_PLAN.md) và mục **BlueMoon Modern — UI-0** cuối file này. Chờ chủ dự án duyệt; chưa chuyển UI-1. Các ghi nhận Phase nghiệp vụ dưới đây giữ làm lịch sử, không phải kết quả kiểm thử mới của UI-0. Cập nhật tiếp nhận ngày 02/12 và V16 ở cuối spec có ưu tiên hơn mô tả V15 cũ về CCCD/tái tiếp nhận; docs/TESTING.md đã ghi V16 áp dụng local thành công, UI-0 không tự kiểm tra hoặc nâng database.

**Hiện tại — hoàn tất triển khai Phase 7 (`P07.01` → `P07.13`, 02/12/2026):** toàn bộ Database (`V15__household_residency_lifecycle.sql` + `database/database.sql` / `B15`), Backend và Frontend cho vòng đời cư trú đã đồng bộ và build/test đạt:
- **Database (`V15` / `B15`):** `households` là các đợt cư trú có `move_in_date NOT NULL`, `move_out_date`, `user_id NOT NULL UNIQUE`, cột sinh `current_apartment_id` unique (chỉ 1 hộ đang ở mỗi căn tại một thời điểm, vẫn lưu các đợt lịch sử), bỏ `code`/`status`/`representative_resident_id` và `household_code_sequence`. `residents` chuẩn hóa `birth_date`, `gender`, `identity_number`, `active`, hai cột sinh `active_head_household_id` unique và `active_identity_number` unique (giải phóng CCCD khi `active = false`). Trạng thái căn hộ `VACANT`/`OCCUPIED` và bảo vệ khóa tài khoản `RESIDENT` dựa trên `move_out_date IS NULL`.
- **Backend (`ADMIN`/`STAFF` & `RESIDENT`):** hoàn tất `ResidenceEventService`, tiếp nhận đợt cư trú mới (`POST /api/household-intake`, `/api/households`), đổi chủ hộ nguyên tử + khóa/thu hồi phiên chủ hộ cũ (`PUT /api/households/{id}/representative`), ghi nhận thành viên rời hộ/qua đời không xóa bản ghi (`POST /api/residents/{id}/move-out`), xác nhận cả hộ chuyển đi giải phóng căn hộ + chặn ngày tương lai (`POST /api/households/{id}/move-out`), cổng `RESIDENT` (`GET /api/households/me`) và các endpoint đọc biến động cư trú (`/households/{id}/events`, `/residents/{id}/events`, `/apartments/{id}/events`).
- **Frontend (`frontend/src/`):** đồng bộ trường V15 (`birthDate`, `identityNumber`, `active`, `moveOutDate`), bỏ `code`/`status`/`ResidentStatus`; hoàn thiện màn hình `Hộ gia đình`, `Chi tiết hộ gia đình` (gồm modal Đổi chủ hộ, Ghi nhận rời hộ, Xác nhận cả hộ chuyển đi, Lịch sử biến động & đối chiếu snapshot), `Nhân khẩu`, `Chi tiết căn hộ` (lịch sử đợt cư trú + sự kiện) và cổng `RESIDENT` (`/my-household`, `/my-requests`).
- **Kiểm chứng tự động:** Frontend `test:format` **6/6 PASS**, Frontend `build` (`tsc -b && vite build`) **PASS** (67 modules), Backend `build` **113/113 test thực chạy PASS** (114 tổng, skip 1 `ContactMigrationTest` khi không bật biến môi trường). **Dừng chờ chủ dự án khởi động lại backend (để áp `V15` lên DB `bluemoon`) và kiểm thử tay trên trình duyệt cho 3 role.**

Các ghi nhận bên dưới là lịch sử các đợt trước; đường dẫn/thao tác đã được cập nhật theo Phase 7 ở trên và mục Phase 7 bên dưới.

**Thêm thành viên cho tài khoản cư dân (01/12/2026 — P08.02a):** Hồ sơ cá nhân → Thành viên trong hộ gia đình → Thêm thành viên; cũng có nút tại Yêu cầu nhân khẩu. Gửi ADD_RESIDENT theo hộ ACTIVE của tài khoản, không nhận householdId do client gửi. Chỉ sau ADMIN/STAFF duyệt mới tạo nhân khẩu thường, không tạo tài khoản; hỗ trợ từ chối/hủy, chặn HEAD và duyệt lặp/hộ đã thay đổi. Migration V13 chỉ mở rộng loại yêu cầu và cho resident_id null trước duyệt; giữ B12 lịch sử, schema hiện tại đóng gói B13. Đã kiểm chứng trên database test, chưa áp V13 lên database ứng dụng. Dừng để kiểm tra: khởi động lại backend (Flyway V13), tải lại frontend, đăng nhập RESIDENT có hộ ACTIVE, thêm người, xác nhận chưa có trong danh sách trước duyệt; ADMIN/STAFF mở Yêu cầu nhân khẩu duyệt, quay lại hồ sơ cư dân kiểm tra người mới. Không triển khai REMOVE_RESIDENT hoặc migration vòng đời Phase 7 trong đợt này.

**Cập nhật từng thành viên từ hồ sơ cư dân (01/12/2026):** danh sách Thành viên trong hộ gia đình có Cập nhật thông tin và Sửa số điện thoại cho từng người. Cập nhật mở luồng yêu cầu có sẵn với đúng memberId và thông tin hiện tại điền sẵn; chỉ có hiệu lực sau BQT duyệt. Điện thoại sửa trực tiếp bằng modal, Hủy bỏ nháp. Không cấp quyền sửa trực tiếp dữ liệu nhân khẩu chính thức, không đổi schema. Kiểm tra bằng tài khoản RESIDENT có hộ ACTIVE: Hồ sơ cá nhân → chọn thành viên khác → Cập nhật thông tin → kiểm tra đúng người, sửa/lý do/gửi duyệt; kiểm tra sửa điện thoại/Hủy và mobile. Frontend build và 9 kiểm tra Chrome giả lập qua; bằng chứng docs/TESTING.md. Không chuyển tiếp phần migration Phase 7.

**Giao diện căn hộ theo thiết kế tham khảo (01/12/2026, thay thế bố cục/nút thêm hộ ghi ở dưới):** tận dụng chiều rộng, ba thống kê toàn bộ căn hộ từ API; mỗi dòng chỉ Eye/Chi tiết và Pencil/Chỉnh sửa có tooltip. Không còn nút thêm hộ ở danh sách. Trang chi tiết có ba phần thông tin căn, tổng quan hộ hiện tại, lịch sử các hộ được lưu liên kết; mở hộ hiện tại/cũ qua trang quản lý hộ sẵn có. Căn trống có Tiếp nhận hộ gia đình, gán cố định căn nguồn. Modal sửa vẫn chỉ mã/tầng/diện tích. Không sửa schema. Lịch sử chưa đầy đủ nhiều đợt/ngày đi do giới hạn V12; vẫn chờ phần P07.02b/c, không coi đã hoàn tất vòng đời cư trú. Kiểm tra: xem thống kê, lọc/phân trang; mở Eye/Pencil; kiểm tra căn trống/có hộ và liên kết lịch sử, mobile. Bằng chứng kiểm thử tại docs/TESTING.md. Dừng để chủ dự án kiểm tra giao diện, chưa triển khai phần Phase 7 tiếp theo.

**Thêm hộ ngay từ căn hộ (01/12/2026):** ADMIN/STAFF có nút Thêm hộ gia đình tại dòng căn hộ trống và trang chi tiết. Mở lại form tiếp nhận hiện có, chọn cố định căn hộ nguồn, tạo tài khoản–hộ–HEAD qua API tiếp nhận nguyên tử. Khi căn hộ không còn trống, form báo lỗi và không tự chọn căn khác. Thành công tải lại tình trạng/chủ hộ; giữ bộ lọc danh sách. Frontend build qua; chưa kiểm thử trình duyệt. Kiểm tra: mở nút ở căn trống → kiểm tra căn được chọn → Hủy không tạo dữ liệu; mở lại, nhập đầy đủ/ngày chuyển vào rồi tạo → căn chuyển sang có hộ, hiện chủ hộ và ẩn nút thêm. RESIDENT không có nút. Điểm dừng Phase 7 vẫn là P07.02a.

**Điều chỉnh trang hồ sơ theo góp ý (01/12/2026):** thông tin cá nhân hiển thị dạng văn bản; hai nút Cập nhật thông tin và Đổi mật khẩu mở hộp thoại riêng. Tên đăng nhập chỉ đọc, không nằm trong payload cập nhật. Hủy đóng hộp thoại, bỏ dữ liệu chưa lưu; đổi mật khẩu thành công vẫn yêu cầu đăng nhập lại. Frontend production build qua; chưa kiểm thử trình duyệt. Chủ dự án kiểm tra mở/hủy/lưu từng hộp thoại trên trang Hồ sơ cá nhân. Điểm dừng Phase 7 vẫn là P07.02a.

**Đã chuyển sang Phase 7 theo yêu cầu chủ dự án. Hoàn tất phần nhỏ P07.02a: bắt buộc ngày chuyển vào trên form và API tạo/sửa hộ. Dừng chờ chủ dự án kiểm tra trước khi làm tiếp; mô hình hộ chưa đổi, schema mã nguồn V13 chỉ mở rộng yêu cầu thêm thành viên.**

Đánh giá dựa trên mã nguồn và schema hiện tại, không dựa vào số thứ tự migration hoặc số test:

- Đã có: đăng nhập/session/CSRF, hồ sơ/đổi mật khẩu, quản trị tài khoản 3 role, **căn hộ độc lập** (`V12`, 6 cột, tầng `1..30`, diện tích `DECIMAL(10,2)`, mã phòng nhập tay, trạng thái `VACANT`/`OCCUPIED` động theo `move_out_date IS NULL`), tiếp nhận `RESIDENT`–hộ–`HEAD` nhiều đợt cư trú (`V15`), đổi chủ hộ + thu hồi phiên cũ, thành viên rời hộ (`active = false`), hộ chuyển đi + giải phóng căn, lịch sử `residence_events`, danh sách/chi tiết hộ & nhân khẩu, cổng `/my-household` & `/my-requests` và xét duyệt `ADD_RESIDENT`/`UPDATE_RESIDENT`.
- Phần còn lại cho Phase 8–15: `residence_registrations` (thường trú/tạm trú/tạm vắng) và các loại yêu cầu bổ sung của Phase 8 (`REMOVE_RESIDENT`, `CHANGE_REPRESENTATIVE`, `MOVE_OUT_HOUSEHOLD`); bảng/API phí, kỳ thu, hóa đơn, thanh toán và đóng góp (Phase 9–15).
- Schema mã nguồn hiện có **8 bảng** (6 bảng nghiệp vụ gồm `users`, `apartments`, `households`, `residents`, `residence_requests`, `residence_events` và 2 bảng kỹ thuật `account_management_lock`, `legacy_contact_archive`; đã bỏ `household_code_sequence` ở `V15`). Database local cần khởi động lại backend để nâng từ `V14` lên `V15`.
- Kiểm chứng Phase 6 gần nhất: `backend verify` đạt 105 test chạy / 104 pass (gồm 11 test `ApartmentIntegrationTest` mới) và 1 test skip khi không bật `CONTACT_MIGRATION_TEST_DB_URL`; chạy riêng `ContactMigrationTest` trên schema rỗng riêng đạt 1/1 PASS (khớp từng cột và index giữa `V1..V12` và `database/database.sql`/`B12`); frontend `tests/format.test.ts` đạt 6/6 pass và production build thành công. Đây là bằng chứng kỹ thuật phần đã làm, chờ chủ dự án test tay nghiệm thu Phase 6.

### Đợt rà soát lại theo nghiệp vụ mới

Mỗi phần phải nói rõ làm gì, kết quả cần đạt và cách chủ dự án kiểm tra. Đã gộp và rà soát toàn bộ Phase 1, Phase 2 (`P02.01–P02.04`), Phase 3 (`P03.01–P03.04`), Phase 4 (`P04.01–P04.05`), Phase 5 (`P05.01–P05.07`), và **đã hoàn tất Phase 6 (`P06.01–P06.06`) cùng khảo sát chỉ đọc `P07.01`**, chủ dự án đã yêu cầu sang Phase 7; hiện dừng kiểm tra P07.02a. Checkbox triển khai không đồng nghĩa chủ dự án đã nghiệm thu.

| Phase / phần | Kết quả rà soát | Trạng thái |
|---|---|---|
| Phase 1 — P01.01–P01.05 | database/database.sql là nguồn schema duy nhất; sửa health, guard database và startup; 102 test backend cùng các kiểm tra setup/build/trình duyệt qua ở đợt đó | Đã chuyển sang Phase 2 theo yêu cầu; chưa ghi nhận kết quả test thủ công của chủ dự án |
| P02.01 — form đăng nhập/đăng xuất | Đăng nhập ADMIN/STAFF/RESIDENT, báo lỗi, khóa form và chống gửi trùng; không báo thất bại sau khi login thành công chỉ vì request lấy CSRF phụ bị lỗi | Đã kiểm chứng, chờ kiểm tra chung Phase 2 |
| P02.02 — cookie và CSRF | Đổi mã phiên, vô hiệu token cũ, giữ HttpOnly; login chỉ nhận username/password; token mới được lấy trước mỗi thao tác ghi | Đã kiểm chứng, chờ kiểm tra chung Phase 2 |
| P02.03 — thu hồi phiên | Phiên bị khóa/thu hồi trên yêu cầu ghi trả 401 UNAUTHENTICATED trước kiểm tra CSRF; xóa cookie; database tạm lỗi trả JSON 503 và không hủy phiên hợp lệ | Đã kiểm chứng, chờ kiểm tra chung Phase 2 |
| P02.04 — trạng thái và điều hướng frontend | Chặn route khách/sai quyền; khôi phục phiên; phản hồi cũ không ghi đè login/logout; phiên mất có thông báo, lỗi mạng có thể thử lại | **Đã rà soát xong, chờ chủ dự án kiểm tra chung Phase 2** |

**Phase 2 làm gì?** Cho phép dùng tài khoản được cấp để đăng nhập, giữ phiên khi tải lại trang, đăng xuất và buộc đăng nhập lại khi phiên bị khóa/thu hồi. Người chưa đăng nhập không vào trang nội bộ; người đã đăng nhập không quay lại form login. Việc chuyển toàn bộ mô hình về ba role và bỏ OWNER vẫn thuộc Phase 5, không được coi là đã hoàn thành ở đây.

**Cách chủ dự án kiểm tra Phase 2:**

1. Mở http://127.0.0.1:5173/dashboard khi chưa đăng nhập: phải về /login. Bấm Đăng nhập với form trống hoặc mật khẩu sai: hiện lỗi, cho sửa/thử lại.
2. Dùng ADMIN/STAFF trong cấu hình local (không chia sẻ password) hoặc tài khoản RESIDENT đã được cấp để đăng nhập. Phải vào dashboard; nhấn F5 vẫn giữ phiên. Khi đang đăng nhập, mở /login phải về dashboard.
3. Đăng xuất, rồi dùng Back hoặc mở lại /dashboard: phải về login, không hiện lại trang nội bộ. Nếu gửi logout lỗi mạng thì hiện lỗi và giữ trạng thái hiện tại để thử lại, không báo đã đăng xuất khi server chưa xác nhận.
4. Với STAFF/RESIDENT, mở /users: phải hiện trang không có quyền. Không tự đổi role trong payload để lấy quyền ADMIN.
5. Nếu tài khoản đang dùng bị ADMIN khóa/đổi quyền hoặc mật khẩu được đổi từ phiên khác: ở lần gọi API tiếp theo, phải quay về login với thông báo phiên hết hiệu lực; không chỉ báo lỗi CSRF. Phép thử khóa/đổi quyền nên dùng tài khoản thử nghiệm, không dùng tài khoản ADMIN cuối cùng.
6. Kiểm tra tự động chọn lọc tại gốc dự án:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task test -TestClass AuthIntegrationTest,AccountSessionFilterTest
```

Mong đợi 13 test qua và BUILD SUCCESS; các test tích hợp dùng schema test theo cấu hình. Toàn bộ suite đã chạy 107 test qua; trình duyệt có 9 ca trạng thái/race giả lập trên React thật và 18 ca UI/API thật, trên dịch vụ nối database test riêng. Bằng chứng/giới hạn ở docs/TESTING.md.

Ghi nhận từ Phase 2 về title/header đã được xử lý ở Phase 3; xem kết quả và hướng dẫn test tại mục Phase 3 bên dưới.

## 2. Cách sử dụng và giao việc

- `[x]`: đã có code và bằng chứng tương ứng; `[ ]`: còn việc, kể cả phần đang làm. Không đánh dấu xong chỉ vì đã dựng giao diện.
- Mã `P07.03` là một đầu việc có thể giao thành issue/PR. Giữ nguyên mã khi giao việc hoặc sửa mô tả.
- Vai trò: **DB** thiết kế/migration; **BE** API/nghiệp vụ/bảo mật; **FE** giao diện/kết nối; **QA** kiểm thử/nghiệm thu. Một thành viên có thể đảm nhận nhiều vai trò.
- Chưa có danh sách thành viên/deadline nên chưa gán tên hoặc ước lượng ngày. Khi nhận việc, điền người phụ trách, trạng thái và PR vào bảng phân công ở mục 4.
- Mỗi gói có một người chịu trách nhiệm tích hợp; người làm BE/FE chốt DTO, quyền và lỗi trước khi tách nhánh. Có thể giao từng task hoặc một nhóm task liền nhau.
- Chỉ đóng phase khi các đầu việc của phase qua kiểm tra trên MySQL và UI liên quan, cập nhật API/schema/tài liệu đúng phạm vi. Không dùng phần trăm hoàn thành suy đoán.

## 3. Toàn bộ các phase

Giữ khung **16 phase** để tiếp nối cách gọi trước đây. Trạng thái đã được đánh giá lại theo spec mới; các phase không nhất thiết hoàn thành liên tiếp.

| Phase | Phạm vi | Trạng thái hiện tại | Phụ thuộc chính |
|---|---|---|---|
| 1 | Nền tảng, chạy local và database | Đã rà soát/sửa; đã chuyển sang Phase 2 theo yêu cầu | Không |
| 2 | Đăng nhập, phiên và phân quyền nền tảng | Đã rà soát/sửa P02.01–P02.04; chờ chủ dự án kiểm tra | 1 |
| 3 | Layout, điều hướng, UI dùng chung | Đã rà soát/sửa; chủ dự án cho chuyển tiếp Phase 4 | 2 |
| 4 | Hồ sơ và đổi mật khẩu | Đã rà soát/sửa; chủ dự án cho chuyển tiếp Phase 5 | 2–3 |
| 5 | Tài khoản và quyền ADMIN/STAFF/RESIDENT | Đã rà soát/sửa; chủ dự án cho chuyển tiếp Phase 6 | 2–4 và thiết kế P07.01 |
| 6 | Căn hộ độc lập | Đã hoàn tất P06.01–P06.06; chờ chủ dự án nghiệm thu | Hợp đồng quyền của 5 |
| 7 | Tiếp nhận, hộ, nhân khẩu và vòng đời cư trú | Đã làm P07.02a; chờ chủ dự án kiểm tra trước phần tiếp theo | Chốt thiết kế P07.01; tích hợp 5–6 |
| 8 | Yêu cầu, đăng ký và lịch sử cư trú | Có UPDATE_RESIDENT; còn phần lớn nghiệp vụ | 7 |
| 9 | Danh mục khoản phí | P09.01–P09.04 đã triển khai/kiểm tra; chờ nghiệm thu tổng thể | 70 E2E API thật, 38 backend regression, build/lint qua; verify chung còn lỗi cư trú V16 |
| 10 | Đợt thu, giá và thời gian độc lập | Hoàn thành P10.01–P10.06 trong phạm vi V22; migration/UI kiểm tra trên DB thử riêng | Chưa nâng DB ứng dụng đang lỗi V17; không triển khai Phase 11 |
| 11 | Phát hành và tra cứu hóa đơn | Mã Task 01–09 và rà soát Task 10 đã có; chờ DB V25, quyết định còn mở và nghiệm thu E2E/UI; chưa thanh toán hoặc nghiệm thu toàn Phase | 6–7, 9–10 |
| 12 | Thu tiền mặt, QR và đối soát | Chưa triển khai | 11; thiết kế phiếu thu dùng chung |
| 13 | Đóng góp tự nguyện | Chưa triển khai | 7; hợp đồng phiếu thu của 12 |
| 14 | Lịch sử và chứng từ phiếu thu | Chưa triển khai | 12–13 |
| 15 | Thống kê và dashboard | Task 11 đã có báo cáo hóa đơn P15.02 riêng; Dashboard giữ nguyên, chờ nghiệm thu UI/đối chiếu Phase 12 | 8, 11–14 |
| 16 | Nghiệm thu, hoàn thiện và triển khai | Chưa nghiệm thu toàn bộ | Tất cả phase trước |

Phase 5–7 thuộc cùng một đợt chuyển đổi: làm P07.01 trước, sau đó tách nhánh quyền/căn hộ/hộ theo hợp đồng đã chốt. Không cần chờ đóng cả Phase 6 mới làm P07.02; chỉ đóng các phase sau khi tích hợp phần phụ thuộc và kiểm thử hồi quy.

### Phase 1 — Nền tảng và database

- [x] **P01.01 — BE/FE:** Khởi tạo Spring Boot, React/Vite/TypeScript và API health kết nối MySQL.
- [x] **P01.02 — DB:** Tách database ứng dụng/test; có guard chặn test trên schema không kết thúc `_test`.
- [x] **P01.03 — BE:** Script setup/chạy local, Maven Wrapper, cấu hình môi trường và initializer dev.
- [x] **P01.04 — DB/QA:** Một baseline schema hiện tại tại database/database.sql; kiểm tra cấu trúc khớp đường nâng cấp V1–V10.
- [x] **P01.05 — QA:** Build JAR và kiểm thử nền tảng trên MySQL; hợp nhất tài liệu vận hành.

Đầu ra: thành viên mới cài/chạy được theo README, không tự chọn giữa các bản schema.

### Phase 2 — Đăng nhập và phiên

- [x] **P02.01 — BE/FE:** Form login, lỗi đăng nhập, đăng xuất và khôi phục phiên khi reload.
- [x] **P02.02 — BE:** Session cookie, CSRF và đổi mã phiên sau đăng nhập.
- [x] **P02.03 — BE/QA:** Kiểm tra active/auth_version, thu hồi phiên cũ, trả lỗi 401/403 nhất quán.
- [x] **P02.04 — FE:** ProtectedRoute, xử lý mất phiên và điều hướng theo vai trò hiện tại.

Đầu ra: xác thực hoạt động; việc bỏ OWNER và hoàn thiện quyền v1.0 được theo dõi tại Phase 5.

### Phase 3 — Khung giao diện

**Rà soát lại 01/12/2026: đã sửa P03.01–P03.04; chủ dự án đã cho chuyển tiếp sang Phase 4.** Phase này cung cấp bố cục, menu và component dùng chung; không thay đổi nghiệp vụ hộ/nhân khẩu hay quyền backend.

- Sửa tiêu đề header ở hộ gia đình, chi tiết hộ, cư dân và yêu cầu nhân khẩu; dùng chung một hàm với tiêu đề tab trình duyệt để tránh lệch nhau.
- Đưa yêu cầu nhân khẩu vào menu điều hướng chính, thêm icon và tên truy cập được khi thu gọn.
- Sidebar desktop có thể cuộn khi màn hình thấp; phân trang cho phép xuống dòng trên màn hình hẹp.
- Kiểm chứng: frontend production build qua; 6 test định dạng qua; 25 kiểm tra Chrome qua trên React/router/CSS thật với API đọc giả lập. Chi tiết hộ/căn hộ trong bộ kiểm tra dùng phản hồi 404 giả lập, không nghiệm thu dữ liệu nghiệp vụ của các phase sau. Không đổi backend/database.

**Cách kiểm tra:**

1. Đăng nhập tại http://127.0.0.1:5173, mở hộ gia đình/cư dân/yêu cầu nhân khẩu: header và tên tab phải đúng trang; mở chi tiết hộ/căn hộ phải có tiêu đề chi tiết tương ứng.
2. Thu gọn sidebar: yêu cầu nhân khẩu vẫn có icon, rê chuột thấy tên, bấm vẫn điều hướng được. Thu thấp cửa sổ để thử cuộn menu tới cuối.
3. Thu cửa sổ xuống khoảng 360px: mở menu, chọn trang thì menu đóng; Escape đóng menu và đưa focus về nút mở menu.
4. Với ADMIN trong môi trường dev, mở `/dev/ui`: thử tìm kiếm, Trước/Sau, Đang tải/Trống/Lỗi/Thử lại; bảng hiển thị đúng trạng thái, không làm tràn ngang toàn trang.
5. Tại `/dev/ui`, mở hộp xác nhận: focus ở Hủy; dùng Tab/Shift+Tab trong hộp thoại, Escape để đóng và trả focus về nút mở; mở lại và Xác nhận để thấy kết quả mẫu. Không có dữ liệu thực bị thay đổi.

- [x] **P03.01 — FE:** Layout, sidebar/header, router và trang 403/404.
- [x] **P03.02 — FE:** Button/Input/Modal/Table/Pagination/Badge/PageState dùng chung.
- [x] **P03.03 — FE/QA:** Trạng thái tải/lỗi/rỗng, định dạng tiền/ngày/diện tích và test định dạng.
- [x] **P03.04 — FE:** Khung responsive và điều hướng bàn phím cơ bản trong component dùng chung.

Đầu ra: các phase sau dùng lại khung hiện có; kiểm tra trình duyệt toàn bộ màn hình tại Phase 16.

### Phase 4 — Hồ sơ và thông tin liên hệ

**Điều chỉnh theo yêu cầu:** mật khẩu mới tối thiểu 6 ký tự, tối đa 72 byte UTF-8, áp dụng cả cấp tài khoản/chủ hộ. Đã cập nhật validation backend/frontend, cấu hình seed dev, đặc tả và API; thêm test đổi sang mật khẩu 6 ký tự và dùng mật khẩu này trong test tiếp nhận/đổi chủ hộ.

**Rà soát lại 01/12/2026: đã kiểm tra P04.01–P04.05; chủ dự án đã cho chuyển tiếp Phase 5.** Phase này quản lý hồ sơ tài khoản đang đăng nhập, liên hệ của hộ và đổi mật khẩu.

- Sửa lỗi lưu số điện thoại HEAD làm tải lại cả hồ sơ và mất bản nháp điện thoại thành viên khác. Số chủ hộ trên hồ sơ cập nhật ngay, các bản nháp khác được giữ nguyên.
- Thêm Hủy cho từng số điện thoại thành viên, khôi phục giá trị đã lưu và xóa lỗi; dùng ref để chặn hai lần submit trong cùng một lượt trước khi React cập nhật trạng thái.
- Không hiện khối liên hệ từ hồ sơ cũ khi đang tải lại hồ sơ hoặc hồ sơ bị lỗi; có trạng thái rỗng cho danh sách thành viên.
- Backend đã đáp ứng các quy tắc nguồn dữ liệu và quyền hộ trong phạm vi Phase 4, không cần sửa API/schema: email ở users, phone RESIDENT ở residents HEAD, không cho sửa trực tiếp họ tên cư dân, không sửa hộ khác hoặc chèn trường dư. Chuyển mô hình/loại OWNER vẫn thuộc Phase 5–7.
- Kiểm chứng: 24 test backend (10 hồ sơ, 9 mật khẩu, 5 liên hệ) qua trên MySQL test; 22 kiểm tra UI/API thật qua trên dịch vụ nối database test riêng; frontend production build qua. Đợt này chạy các suite liên quan, không chạy lại toàn bộ backend.

**Cách chủ dự án kiểm tra tại http://127.0.0.1:5173/profile:**

1. ADMIN/STAFF: Chỉnh sửa hồ sơ → sửa tên/email/điện thoại → Hủy phải trả về dữ liệu cũ; Lưu phải cập nhật tên ở header và vẫn đúng sau F5. Email sai hoặc phone có chữ phải báo lỗi. Email/phone có thể để trống.
2. RESIDENT đã gắn hộ: họ tên chỉ đọc, có ghi chú cần xét duyệt. Email và điện thoại được sửa trực tiếp; đăng nhập tài khoản khác không được thấy/sửa hộ này.
3. Trong “Liên hệ thành viên trong hộ”, nhập dở số thành viên A rồi lưu số chủ hộ: bản nháp A phải còn, số trên hồ sơ chủ hộ phải đổi ngay. Hủy ở A khôi phục số đã lưu. Lưu số A rồi F5 để kiểm tra lưu thật.
4. Đổi mật khẩu: thử xác nhận không khớp, mật khẩu hiện tại sai, mật khẩu mới dưới 6 ký tự; phải báo lỗi và giữ phiên. Nút Hủy xóa nội dung đã nhập. Khi chỉnh sửa hồ sơ, form đổi mật khẩu bị khóa.
5. Với tài khoản thử nghiệm, đổi sang mật khẩu mới hợp lệ (6 ký tự trở lên, tối đa 72 byte UTF-8): về login có thông báo thành công. Mật khẩu cũ không đăng nhập được, mật khẩu mới được; phiên đăng nhập cũ ở trình duyệt khác bị thu hồi ở lần gọi API tiếp theo. Không cắt khoảng trắng trong mật khẩu.

Chạy lại backend liên quan:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task test -TestClass ProfileIntegrationTest,PasswordIntegrationTest,HouseholdContactIntegrationTest
```

Mong đợi 25 test qua, BUILD SUCCESS (đã bổ sung ca đổi mật khẩu đúng 6 ký tự). Log kiểm chứng và giới hạn ở docs/TESTING.md.

- [x] **P04.01 — BE/FE:** Đọc/sửa hồ sơ ADMIN/STAFF, validation và thao tác Lưu/Hủy.
- [x] **P04.02 — BE/FE:** Đổi mật khẩu, kiểm tra mật khẩu hiện tại và buộc đăng nhập lại.
- [x] **P04.03 — DB/BE:** Email chỉ ở users; phone cư dân chỉ ở residents; hồ sơ RESIDENT đọc phone từ HEAD.
- [x] **P04.04 — BE/FE:** Chủ hộ trực tiếp sửa email tài khoản và điện thoại thành viên đúng hộ.
- [x] **P04.05 — BE/QA:** Chặn sửa trực tiếp họ tên qua hồ sơ tài khoản, trường dư và truy cập thành viên hộ khác.

Đầu ra: liên hệ không cần duyệt; sửa thông tin chính thức đi qua yêu cầu ở Phase 8.

### Phase 5 — Tài khoản và phân quyền v1.0

**Đã rà soát/sửa toàn bộ P05.01–P05.07; chủ dự án cho chuyển tiếp Phase 6 từng phần nhỏ.**

Phase này quản lý tài khoản và quyền đăng nhập: ADMIN quản lý ba role; STAFF chỉ tra cứu/cấp/sửa email/khóa/mở RESIDENT; RESIDENT không được quản lý tài khoản. STAFF không được đổi quyền hoặc thao tác với ADMIN/STAFF dù tự sửa payload/ID. Họ tên cư dân chỉ đọc trong quản lý tài khoản, điện thoại lấy từ HEAD và sửa qua hồ sơ nhân khẩu/liên hệ hộ.

V11 đã áp dụng trên database local sau khi sao lưu: users.role chỉ còn ADMIN/STAFF/RESIDENT, không mất tài khoản. Khảo sát trước nâng cấp: 0 OWNER, 0 liên kết apartments.owner_user_id, 0 hộ cũ thiếu liên kết; vietanhcho giữ RESIDENT theo yêu cầu trước đó, chưa tự gắn hộ. Database khác còn OWNER sẽ bị migration chặn để xử lý từng tài khoản trước. database/database.sql vẫn là schema hiện tại duy nhất; B11 được sinh khi build, B10 bất biến chuyển vào lịch sử migration để không phá checksum database đã cài bản cũ.

Luồng tìm/gán OWNER cũ đã ngừng (API trả 410), bỏ component chọn OWNER trên căn hộ. Các cột owner/payer/status cũ còn được xử lý ở Phase 6. Cổng RESIDENT đọc căn hộ/hộ vẫn thuộc Phase 6–7; không đổi quyền cũ thành quyền xem toàn bộ dữ liệu cho cư dân.

**Quy tắc khóa đã chốt:** hộ còn cư trú không được khóa tài khoản. Trong schema hiện tại, hộ ACTIVE bị chặn với 409 HOUSEHOLD_STILL_RESIDING; hộ INACTIVE cho phép khóa, không tự đổi trạng thái cư trú. Phase 7 bổ sung luồng chuyển đi/move_out_date đầy đủ. Tài khoản chưa gắn hộ không có hộ ACTIVE để bảo vệ. ADMIN hoạt động cuối cùng vẫn được bảo vệ, kể cả thao tác đồng thời.

**Cách chủ dự án test tại http://127.0.0.1:5173/users:**

1. ADMIN: danh sách, lọc vai trò và form cấp/đổi quyền chỉ có ADMIN/STAFF/RESIDENT. Cấp một tài khoản thử với mật khẩu đúng 6 ký tự, đăng nhập được; 5 ký tự bị từ chối.
2. Đăng nhập STAFF: có menu quản lý tài khoản, chỉ thấy RESIDENT; form cấp cố định RESIDENT, không có nút đổi vai trò. Thử cấp tài khoản cư dân chưa gắn hộ, sửa email, khóa/mở rồi đăng nhập để kiểm tra.
3. Với cư dân đã tiếp nhận vào hộ đang cư trú, dùng ADMIN hoặc STAFF bấm Khóa → Xác nhận: phải báo chỉ được khóa sau khi hộ chuyển đi, không khóa tài khoản. Cư dân vẫn đăng nhập được. Ca khóa sau khi hộ INACTIVE đã được test backend bằng fixture; luồng chuyển đi trên UI hoàn thiện ở Phase 7.
4. ADMIN cuối cùng: thử tự khóa hoặc đổi sang STAFF/RESIDENT phải báo cần giữ ít nhất một quản trị viên hoạt động. Dùng tài khoản thử khác để kiểm tra đổi quyền/khóa làm phiên cũ mất hiệu lực ở lần gọi API tiếp theo.
5. RESIDENT mở `/users` phải về 403. STAFF tự gửi role ADMIN khi cấp hoặc ID ADMIN/STAFF khi sửa/khóa phải nhận 403; role OWNER ở payload nhận 400, database cũng không chấp nhận giá trị đó.

**Kiểm chứng:** 108 test backend qua trong lượt cuối, 0 lỗi/thất bại/bỏ qua (bao gồm baseline B11, nâng cấp V1–V11, guard OWNER chưa xử lý, bảo vệ khóa hộ ACTIVE, quyền STAFF và đồng thời); 17 kiểm tra Chrome UI/API thật trên schema test riêng qua; frontend production build qua. Dữ liệu/dịch vụ UI test đã dọn. Xem docs/TESTING.md, không cần tạo file tiến độ khác.

- [x] **P05.01 — BE/FE:** ADMIN tra cứu, cấp, sửa liên hệ, đổi quyền và khóa/mở tài khoản.
- [x] **P05.02 — BE/QA:** Bảo vệ ADMIN hoạt động cuối cùng, khóa đồng thời và thu hồi phiên khi đổi quyền/trạng thái.
- [x] **P05.03 — DB/BE:** Theo thiết kế P07.01, lập danh sách OWNER/tài khoản cũ và liên kết hộ cần xử lý; không đổi role hoặc đoán danh tính hàng loạt khi thiếu bằng chứng.
- [x] **P05.04 — BE/FE:** Hoàn thiện quyền STAFF cấp/khóa tài khoản RESIDENT trong phạm vi được phép; không cho quản trị ADMIN/STAFF.
- [x] **P05.05 — DB/BE/FE:** Sau khi xử lý liên kết cũ, bỏ OWNER khỏi schema, enum, security, DTO, bộ lọc và giao diện; chỉ giữ 3 role.
- [x] **P05.06 — BE/FE:** Chặn khóa RESIDENT khi hộ còn ACTIVE; chỉ cho khóa khi hộ đã INACTIVE. Không tự cho hộ chuyển đi bằng thao tác khóa đăng nhập. Tài khoản chưa gắn hộ không có hộ ACTIVE để bảo vệ.
- [x] **P05.07 — QA:** Ma trận quyền 3 role, chống nâng quyền qua payload và hồi quy các phiên đã bị thu hồi.

Xong khi: ba role nhất quán từ DB tới UI, STAFF chỉ quản lý tài khoản cư dân theo quyền đã chốt, dữ liệu cũ có phương án xử lý.

### Phase 6 — Căn hộ độc lập

**Đã hoàn tất triển khai toàn bộ P06.01–P06.06 (01/12/2026); chủ dự án đã yêu cầu sang Phase 7, hiện dừng kiểm tra P07.02a.**

- **Database & Schema (`V12__independent_apartments.sql` + `database/database.sql` / `B12`):** trước khi áp dụng, đã sao lưu `bluemoon` tại `database/backups/bluemoon-before-phase6-independent-apartments.sql` và xóa an toàn bản ghi test `id = 2` (`CH-000002`, tầng 32) theo xác nhận của chủ dự án (giữ nguyên `id = 1`, `CH-000001`). Chuẩn hóa `apartments` còn đúng 6 cột (`id`, `code`, `floor` `BETWEEN 1 AND 30`, `area` `DECIMAL(10,2) NOT NULL CHECK (area > 0)`, `created_at`, `updated_at`), bỏ các cột `status`, `payer_*`, `owner_user_id` (cùng FK/index cũ) và xóa bảng kỹ thuật `apartment_code_sequence`.
- **Trạng thái ở (`VACANT` / `OCCUPIED`):** đóng gói tại một điểm dùng chung ở `ApartmentRepository` / `HouseholdRepository` / `ApartmentResponse.isCurrentOccupancy` dựa trên hộ đang cư trú (`households.status = 'ACTIVE'`), trả `household: null` khi căn trống hoặc chỉ có hộ `INACTIVE`. Khi triển khai `P07.02` chỉ cập nhật điều kiện này sang `move_out_date IS NULL` tại một chỗ.
- **API & phân quyền:** `ADMIN` và `STAFF` đều có quyền xem danh sách/chi tiết, lọc theo mã căn `q`, tầng `1..30`, tình trạng `occupancy` (`VACANT`/`OCCUPIED`), thêm mới (`POST /api/apartments`) và sửa `code`, `floor`, `area` (`PUT /api/apartments/{id}`), từ chối trùng mã `409 APARTMENT_CODE_TAKEN` và từ chối trường cũ `400 INVALID_REQUEST`. `RESIDENT` có quyền xem chỉ đọc căn hộ thuộc hộ ACTIVE của chính tài khoản đăng nhập (`GET /api/apartments` chỉ trả 0 hoặc 1 bản ghi của mình; `GET /api/apartments/{id}` khác hoặc chưa có hộ ACTIVE trả `403 FORBIDDEN`); mọi thao tác ghi/xóa của `RESIDENT` trả `403`. Không cung cấp `DELETE /api/apartments/{id}` (`405` cho `ADMIN`/`STAFF`) để bảo vệ lịch sử hộ/hóa đơn.
- **Frontend:** form tạo/sửa căn hộ gồm `code`, `floor` (`1–30`), `area` (`> 0`), giữ ngữ cảnh bộ lọc URL qua trang chi tiết, bỏ hoàn toàn UI `owner`, `payer`, `status` ngừng dùng; mở mục menu & trang `/apartments` chế độ chỉ đọc cho `RESIDENT`.

**Cách test tay trên trình duyệt cho 3 role tại http://127.0.0.1:5173/apartments:**

1. **ADMIN (`admin`):** vào Căn hộ → kiểm tra danh sách chỉ còn cột `Mã căn hộ`, `Tầng`, `Diện tích`, `Tình trạng ở`, `Chủ hộ đang cư trú`, `Thao tác` (không còn người chịu phí / trạng thái ngừng dùng / gắn chủ hộ). Bấm **Thêm căn hộ**: nhập mã trùng `CH-000001` (kể cả viết thường `ch-000001`) phải báo trùng mã; nhập tầng `0` hoặc `31`, diện tích `0` hoặc `-5` hoặc quá 2 chữ số thập phân phải báo lỗi. Tạo căn hợp lệ (ví dụ `A101`, tầng `10`, `72.50`) → hiển thị badge `Còn trống`. Thử lọc `Tình trạng ở = Còn trống / Có hộ đang ở`, lọc tầng, giữ ngữ cảnh khi vào chi tiết và bấm quay lại. Mở **Sửa** căn hộ để đổi mã/tầng/diện tích và kiểm tra lưu đúng.
2. **STAFF (`staff`):** kiểm tra thấy đủ nút **Thêm căn hộ** và **Sửa** trên danh sách/chi tiết; thử thêm căn mới hoặc sửa diện tích căn trống vừa tạo phải lưu thành công; thử lọc/tra cứu và vào chi tiết căn hộ có hộ `HG-000001` phải xem được thành viên (và có thể click sang Hộ gia đình).
3. **RESIDENT (`chuho1`):** đăng nhập và kiểm tra sidebar có mục **Căn hộ** → mở ra chỉ thấy đúng 1 căn hộ của hộ `HG-000001` (không có nút Thêm/Sửa, không có bộ lọc toàn tòa nhà, mã hộ chỉ hiển thị text không dẫn sang route `/households/:id`). Vào chi tiết căn hộ xem thông tin phòng và thành viên; tự sửa URL trên thanh địa chỉ sang `/apartments/<id_căn_trống_vừa_tạo>` hoặc `/apartments/999999999` → phải hiện thông báo không có quyền xem căn hộ này. Thử gửi POST/PUT sang `/api/apartments` phải bị từ chối `403`.

- [x] **P06.01 — BE/FE:** Danh sách/chi tiết, tìm kiếm/lọc/phân trang và thêm/sửa căn hộ theo mô hình hiện tại.
- [x] **P06.02 — BE/FE:** Tạo căn hộ với mã phòng thực tế, tầng 1–30 và diện tích dương; thống nhất quy tắc sửa mã và bảo vệ lịch sử liên quan (`docs/API.md`).
- [x] **P06.03 — DB/BE:** Bỏ mô hình owner/payer/status trên căn hộ theo spec; đã sao lưu `bluemoon`, xóa bản ghi test `CH-000002` và chuẩn hóa schema/V12.
- [x] **P06.04 — DB/BE:** Đóng gói tính `VACANT`/`OCCUPIED` tại một điểm dùng chung dựa trên hộ `ACTIVE`, trả `household: null` khi trống; sẵn sàng chuyển sang `move_out_date IS NULL` sau `P07.02`.
- [x] **P06.05 — BE/FE:** ADMIN/STAFF thêm/sửa/tra cứu; RESIDENT chỉ xem căn của hộ mình; bỏ giao diện gắn OWNER/ngừng quản lý/chịu phí căn hộ.
- [x] **P06.06 — QA:** Đã kiểm thử tự động mã trùng, tầng `1–30`, diện tích `DECIMAL(10,2)`, trường cũ bị từ chối, quyền 3 role (kể cả RESIDENT truy cập căn khác/hộ INACTIVE) và chống xóa căn.

Xong khi: căn hộ tồn tại độc lập, không cần người chịu phí/tài khoản lúc tạo và dùng đúng giới hạn 30 tầng.

### Phase 7 — Hộ, nhân khẩu và vòng đời cư trú

**Đã hoàn tất triển khai & kiểm chứng tự động toàn bộ P07.01–P07.13 (02/12/2026); dừng chờ chủ dự án kiểm tra trên DB `bluemoon` và trình duyệt 3 role.**

| Phần | Kết quả cần đạt | Trạng thái |
|---|---|---|
| P07.02a | Bắt buộc ngày chuyển vào ở UI/API tạo và sửa hộ; cho phép đọc hộ cũ thiếu ngày để bổ sung đúng dữ liệu | Đã hoàn tất |
| P07.02b | Migration ngày đến/đi (`V15`), constraint và chuyển nguồn xác định hộ hiện tại sang `move_out_date IS NULL`; đồng bộ API/UI liên quan | Đã hoàn tất (`V15` + `B15`) |
| P07.02c | Bỏ `code`, `status`, `representative_resident_id` và `household_code_sequence`; chuẩn hóa `birthDate`/`identityNumber`/`active`; đối chiếu schema | Đã hoàn tất |
| P07.07 | Nền tảng lịch sử cư trú (`residence_events`) nối tiếp nhận hộ, thêm/sửa/rời hộ nhân khẩu, đổi chủ hộ và chuyển đi cả hộ | Đã hoàn tất |
| P07.08–P07.12 | Đổi chủ hộ + khóa tài khoản cũ, thành viên rời hộ/qua đời, chuyển đi cả hộ (chặn ngày tương lai), tiếp nhận đợt mới và cổng `RESIDENT` (`/households/me`) | Đã hoàn tất |
| P07.13 | Hồi quy tổng hợp Phase 5–7 (113/113 backend test thực chạy + frontend format/build) và hướng dẫn UI ba role | Đã hoàn tất kiểm thử tự động; chờ test tay |

**Cách chủ dự án kiểm tra Phase 7 trên trình duyệt:**

1. Khởi động lại backend local để Flyway áp dụng `V15` lên `bluemoon` (đã xác nhận `households.id = 1` có `move_in_date = 2026-11-30`), mở frontend và kiểm tra cho 3 vai trò:
2. **ADMIN (`admin`) & STAFF (`staff`):**
   - Vào **Căn hộ** → chọn căn trống (hoặc tạo căn mới) → bấm **Tiếp nhận hộ gia đình**: nhập ngày chuyển đến, chủ hộ (`birthDate`, `gender`, CCCD), tài khoản `RESIDENT` mới → xác nhận căn hộ chuyển `Có hộ đang ở` và có sự kiện `MOVE_IN`.
   - Mở **Chi tiết hộ gia đình** → **Thêm thành viên** (`birthDate`, `gender`, quan hệ khác `HEAD`) → bấm **Đổi chủ hộ**: chọn thành viên đang `active`, nhập tài khoản mới cho chủ hộ mới, chọn quan hệ mới cho chủ hộ cũ (hoặc cho chủ hộ cũ rời hộ), lý do → xác nhận tài khoản cũ bị thu hồi phiên (`401` khi gọi API tiếp theo).
   - Trên danh sách thành viên, kiểm tra nút **Rời hộ** bị khóa với `HEAD` kèm hướng dẫn; bấm **Rời hộ** với thành viên thường → thành viên chuyển `Đã rời hộ` (`active = false`) nhưng không mất dữ liệu và cho phép dùng lại CCCD ở đợt/hộ khác; mở **Lịch sử** xem sự kiện & đối chiếu trước/sau.
   - Bấm **Xác nhận cả hộ chuyển đi**: thử ngày tương lai hoặc trước `moveInDate` phải bị chặn; nhập ngày hợp lệ + lý do → tài khoản `RESIDENT` bị khóa, toàn bộ thành viên `active = false`, căn hộ trở về `Còn trống` và vẫn xem được trong bảng **Lịch sử các đợt cư trú** tại chi tiết căn hộ; sau đó có thể tiếp nhận đợt cư trú mới vào chính căn hộ đó.
3. **RESIDENT (`chuho1` / tài khoản chủ hộ mới):** đăng nhập vào `/my-household`, kiểm tra thông tin hộ hiện tại (ngày chuyển đến, chủ hộ, thành viên `Đang cư trú`/`Đã rời hộ`), cập nhật SĐT trực tiếp, gửi yêu cầu sửa/thêm thành viên (`/my-requests`) với `birthDate` & `gender` hợp lệ; với tài khoản của hộ đã chuyển đi thì không thể đăng nhập lại.

- [x] **P07.01 — DB/BE:** Chốt thiết kế chuyển đổi households/residents theo spec; khảo sát dữ liệu cũ, liên kết tài khoản, HEAD, ngày đến/đi và CCCD. Xuất các dòng cần xác nhận. Đây là task mở đầu, có thể làm trước khi đóng Phase 5–6.
  - **Kết quả khảo sát chỉ đọc `P07.01` trên database `bluemoon` (01/12/2026):**
    - `apartments`: sau sao lưu và xóa bản ghi test `id = 2` (`CH-000002`, tầng 32), còn 1 căn hộ `id = 1` (`code = CH-000001`, `floor = 1`, `area = 36.00`).
    - `households`: 1 hộ (`id = 1`, `code = HG-000001`, `apartment_id = 1`, `user_id = 3`, `representative_resident_id = 1`, `status = ACTIVE`, `move_in_date = NULL` trước khi được xác nhận nhập `2026-11-30`).
    - `residents`: 2 nhân khẩu thuộc `household_id = 1`. `0` nhân khẩu mồ côi, `0` hộ vi phạm `HEAD`, `0` trùng lặp CCCD.
    - `legacy_contact_archive`: 1 bản ghi; `users`: 3 tài khoản đều `active = 1`.
- [x] **P07.02 — DB/BE:** Migration mô hình mỗi đợt cư trú (`V15`): `move_in_date` NOT NULL/`move_out_date`, unique hộ hiện tại/căn hộ (`current_apartment_id`), tài khoản hộ `NOT NULL UNIQUE` và các constraint `active_head_household_id`/`active_identity_number`; bỏ `code`/`status`/`representative_resident_id`/`household_code_sequence`.
- [x] **P07.03 — BE/FE:** Tiếp nhận tạo RESIDENT–hộ–HEAD trong cùng transaction; chống hai người tiếp nhận cùng căn hộ.
- [x] **P07.04 — BE/FE:** Danh sách/chi tiết hộ, thành viên, tìm kiếm và chỉnh sửa bởi quản trị (`ADMIN`/`STAFF`) theo mô hình V15.
- [x] **P07.05 — DB/BE:** Chuẩn hóa HEAD (`active_head_household_id`), chặn HEAD thứ hai và giữ đúng nguồn email/điện thoại.
- [x] **P07.06 — BE/FE:** Đổi HEAD với tài khoản riêng cho người mới và khóa/thu hồi phiên người cũ.
- [x] **P07.07 — DB/BE:** Tạo nền tảng `residence_events` dùng chung: actor, ngày hiệu lực, lý do, trước/sau; không ghi bí mật. Ghi sự kiện cho tiếp nhận và mọi thay đổi thành viên/chủ hộ/chuyển đi.
  - [x] **P07.07a:** V14 và ghi sự kiện nguyên tử khi duyệt `ADD_RESIDENT`/`UPDATE_RESIDENT`.
  - [x] **P07.07b:** Nối tiếp nhận hộ, thêm/sửa/rời hộ trực tiếp, đổi chủ hộ, chuyển đi cả hộ và API tra cứu biến động hộ/nhân khẩu/căn hộ.
- [x] **P07.08 — BE/FE:** Nâng luồng đổi chủ hộ theo mô hình mới: chọn quan hệ chủ hộ cũ hoặc cho rời hộ trong cùng nghiệp vụ, cấp tài khoản mới và khóa tài khoản/phiên cũ.
- [x] **P07.09 — BE/FE:** Chuyển thành viên đi/qua đời: đặt `active = false` và ghi lý do/lịch sử; không xóa hồ sơ; giải phóng CCCD trong tập đang hoạt động (`active_identity_number`) để tái nhận khi cần.
- [x] **P07.10 — BE/FE:** Xác nhận cả hộ chuyển đi, thu hồi phiên và giải phóng căn hộ đúng thời điểm; ngày dự kiến tương lai không giải phóng căn ngay.
- [x] **P07.11 — BE/FE:** Tiếp nhận hộ mới hoặc hộ quay lại/chuyển căn bằng một đợt cư trú mới; giữ lịch sử, không chuyển dữ liệu riêng tư hộ cũ sang hộ mới.
- [x] **P07.12 — BE/FE:** Cổng RESIDENT (`/api/households/me`, `/my-household`, `/my-requests`) xem hộ/căn hộ/thành viên của mình qua liên kết hộ hiện tại (`move_out_date IS NULL`).
- [x] **P07.13 — QA:** Hồi quy Phase 5–7 sau migration; kiểm thử đồng thời, rollback, nhiều đợt ở cùng căn, HEAD và cách ly dữ liệu hộ cũ/mới; chuẩn hóa UI & hướng dẫn ba role.

Xong khi: vòng đời cư trú hoạt động đúng spec (`V15` + BE + FE), có lịch sử đầy đủ và không ghi đè hộ cũ khi đổi người ở (đã hoàn tất triển khai & kiểm chứng tự động; chờ chủ dự án test tay nghiệm thu).

### Phase 8 — Yêu cầu, đăng ký và lịch sử cư trú

- [x] **P08.01 — DB/BE/FE:** UPDATE_RESIDENT: gửi/xem/hủy, duyệt/từ chối, khóa yêu cầu, kiểm tra snapshot và quyền, không ghi đè phone mới; đối chiếu trước/sau khi xét duyệt.
- [x] **P08.02 — BE/FE:** ADD_RESIDENT/REMOVE_RESIDENT: thành viên chính thức chỉ thay đổi sau duyệt, không tạo tài khoản cho thành viên thường.
  - [x] **P08.02a:** ADD_RESIDENT từ hồ sơ cư dân, danh sách yêu cầu, duyệt/từ chối/hủy và V13.
  - [x] **P08.02b:** REMOVE_RESIDENT qua `/api/residence-requests/remove-member`, tự động đóng đăng ký tạm trú/tạm vắng còn mở khi duyệt và ghi sự kiện `MOVE_OUT`/`END_REGISTRATION`.
- [x] **P08.03 — BE/FE:** CHANGE_REPRESENTATIVE/MOVE_OUT_HOUSEHOLD: nối yêu cầu với service Phase 7 (`HouseholdService.changeRepresentative`, `HouseholdService.moveOut`), cấp tài khoản chủ hộ mới khi duyệt, chặn duyệt trước ngày chuyển đi thực tế (`T14`), kiểm tra dữ liệu gốc trước khi duyệt.
- [x] **P08.04 — DB/BE:** Sau hợp nhất dùng `V23__residence_registrations_and_requests.sql` & baseline chung B23 (trước đó nhánh riêng dùng V17/B17): bảng `residence_registrations` cho thường trú/tạm trú/tạm vắng, ràng buộc `end_date >= start_date`, actor và ngữ cảnh hộ/căn hộ tại thời điểm ghi nhận.
- [x] **P08.05 — BE/QA:** Khóa `Household -> Resident -> FOR UPDATE` chống chồng chéo `ACTIVE` cùng loại; cho phép `PERMANENT_RESIDENCE` và `TEMPORARY_ABSENCE` đồng thời (`T11`); tính `effectiveState` (`EFFECTIVE`/`UPCOMING`/`EXPIRED`/`ENDED`/`CANCELLED`) theo `asOfDate`.
- [x] **P08.06 — BE/FE:** Gửi/duyệt yêu cầu đăng ký từ hộ gia đình và tạo/kết thúc trực tiếp từ `/residence-registrations`; người tạm trú mới được tạo nhân khẩu 12 số và đăng ký nguyên tử kèm `MOVE_IN` + `REGISTER_RESIDENCE`.
- [x] **P08.07 — BE/FE:** Trang `/residence-registrations` và `/residence-events` (`GET /api/residence-registrations`, `GET /api/residence-events`) tìm/lọc/phân trang đầy đủ theo BlueMoon Modern UI; nối toàn bộ thay đổi đã duyệt vào `residence_events`.
- [x] **P08.08 — QA:** `ResidenceLifecyclePhase8IntegrationTest` (5 test kịch bản đầy đủ + đồng thời `CyclicBarrier`), `ContactMigrationTest` đối chiếu `V1–V17` vs `B17`, cùng hồi quy backend 130 test và build frontend đạt chuẩn (chờ chủ dự án nghiệm thu tay trên trình duyệt cho 3 role).

Xong khi: các luồng cư trú trong NV06–NV08 hoạt động, không gộp thường trú/tạm vắng thành một trạng thái nhân khẩu.

### Phase 9 — Danh mục khoản phí

- [x] **P09.01 — DB/BE:** fee_types với SERVICE/MANAGEMENT, tên/mô tả và trạng thái sử dụng. V17/B17, không lưu đơn giá; kiểm thử upgrade/baseline MySQL 8.4 qua, chờ kiểm tra thực tế.
- [x] **P09.02 — BE:** API thêm/sửa/tra cứu/ngừng dùng/kích hoạt lại theo quyền; không cung cấp DELETE. Test API và đồng thời qua; toàn bộ verify còn lỗi fixture cư trú V16 như ghi nhận ở mục 1, không sửa Phase 8.
- [x] **P09.03 — FE:** Trang `/fee-types`, tìm/lọc/phân trang API thật, form thêm/sửa/chi tiết, xác nhận trạng thái, Toast và trạng thái tải/lỗi/rỗng; chỉ ADMIN/STAFF.
- [x] **P09.04 — QA:** Mã/tên trùng, thiếu bắt buộc, thao tác hợp lệ, quyền ADMIN/STAFF/RESIDENT, không đơn giá/loại phí ngoài v1.0; 70 E2E Chrome/API thật, 38 test backend liên quan và build/lint qua. Lỗi verify cư trú cũ được giữ và báo riêng; chưa nghiệm thu tổng thể toàn Phase 9.

Xong khi: quản lý được hai khoản phí tính theo m²/tháng và dùng được cho kỳ thu.

### Phase 10 — Đợt thu phí, đơn giá và thời gian độc lập

- [x] **P10.01 — DB/BE:** Đến V22/B22: định danh/giá/áp dụng và bốn mốc thời gian riêng. due_date lấy dữ liệu đã biết từ archive, audit cả hạn/kết thúc; legacy không biết giữ NULL, không sửa lịch sử. Migration/constraints đã kiểm chứng, chưa áp DB ứng dụng lỗi V17.
- [x] **P10.02 — BE/FE:** CRUD cấu hình/7 cột/4 thống kê/lọc/page giữ nguyên; V22 chi tiết 2 card, header metadata, lịch sử modal, sửa tại chỗ không đổi URL; tạo có hai ngày bắt buộc. Bỏ tính thử/chốt lịch/Settings. Phí readonly không có cột thao tác. Không kết thúc trước bắt đầu, không start giả; quyền ADMIN/STAFF và chặn RESIDENT giữ nguyên.
  - [x] **Backend:** Giữ API/route đợt thu, metadata PUT, DELETE khoản phí trong bản cấu hình và statistics; list bulk giá, ngày trực tiếp từ đợt, lọc 3 state, kiểm tra quyền/trạng thái/current reads. Boundary nội bộ MANDATORY đòi đủ 2 phí cho Phase 11, chưa có start/phát hành/thanh toán thật.
  - [x] **Frontend:** V22 giữ 4 thống kê/7 cột, đổi cột hạn thanh toán; chi tiết 2 card, ba modal sửa riêng và lịch sử modal. Bỏ Settings/tính thử; 59 kiểm tra Chrome/API, build/lint và 4 test utility giá qua.
- [x] **P10.03 — DB/BE/FE (thay Settings cũ):** Thời gian độc lập từng đợt, nhập tại tạo; pending sửa hạn/end, active chỉ end, CLOSED readonly; validation ngày thật, không end trước due/actual start. Không có cấu hình lịch chung hoặc ngày dự kiến/nhắc/chờ/đến thu.
- [x] **P10.04 — DB/BE:** Revision và audit hạn/kết thúc, khóa cùng dòng đợt cho edit/start/end; archive lịch cũ chỉ bảo toàn dữ liệu. Không chốt lịch mới hoặc tính lại theo Settings; không tự CLOSED.
- [x] **P10.05 — hợp đồng Phase 11:** Boundary MANDATORY dùng timing riêng + đủ hai giá, không còn yêu cầu chốt lịch hay DTO reminder/collection/wait. Chuẩn bị rollback bắt đầu/khóa giá cùng transaction; chưa có HTTP start, hóa đơn/nghĩa vụ hoặc thông báo thật.
- [x] **P10.06 — QA:** V22: 57 backend, migration riêng 1/1 trong nhóm 13 test, 59 UI/API thật; test cũ Settings/calendar đã loại, thay bằng độc lập ngày/retired endpoints/history/perms/concurrency. Build/lint qua; verify toàn dự án còn lỗi fixture cư trú cũ, không tuyên bố toàn dự án xanh.

Xong khi: mỗi đợt tự quản lý hạn/kết thúc, trạng thái và cấu hình theo quyền; sửa tại chỗ có audit, không phụ thuộc Settings/chốt lịch, không làm mất dữ liệu cũ. Bắt đầu/phát hành/nghĩa vụ/thông báo thật ở Phase 11.

### Phase 11 — Hóa đơn

- [x] **P11.01 — DB/BE:** V24/B24, invoices/invoice_items và entity/repository; UNIQUE căn hộ/đợt, mã hóa đơn và loại phí/hóa đơn; FK ghép hộ/căn, FK tài khoản chịu trách nhiệm/người phát hành/đợt/loại phí, RESTRICT. Snapshot cần cho P11.02 đã có cột; DECIMAL/BigDecimal, UNPAID/PAID, CHECK dương/công thức dòng, index tra cứu. Migration nâng V23 và baseline B24 mới, ràng buộc/JPA kiểm thử trên MySQL; chưa có logic tài chính/API/UI. Kết quả và giới hạn ở docs/TESTING.md, dừng tại Task 01.
- [x] **P11.02 — BE (Task 03):** Service nội bộ dựng snapshot trong bộ nhớ từ giá áp dụng của đợt, căn hộ và người chịu trách nhiệm P11.04. Dùng BigDecimal, làm tròn HALF_UP đến nguyên đồng từng dòng rồi cộng tổng. Kiểm tra giới hạn V24. Chưa phát hành hoặc lưu hóa đơn.
- [ ] **P11.03 — BE:** Bổ sung thao tác **Bắt đầu thu phí** thật: kiểm tra đủ SERVICE/MANAGEMENT, dùng boundary MANDATORY khóa cấu hình/giá, ghi collection_started_at một lần, phát hành từng căn/hàng loạt nguyên tử và gửi thông báo đến tài khoản chủ hộ chịu trách nhiệm. Rollback nếu thất bại, chống trùng khi retry/đồng thời, không phát hành vào CLOSED; vẫn cho sửa ngày kết thúc dự kiến khi OPEN. Phase 10 không có thao tác bắt đầu thật.
- [x] **P11.04 — BE (Task 02):** InvoiceResponsibilityService dùng mốc bắt đầu thu thực tế do caller truyền, lịch sử hộ và chuỗi snapshot tài khoản HEAD để trả DTO bất biến hoặc rỗng nếu căn trống. Hộ cũ/chủ hộ cũ vẫn chịu trách nhiệm khi chuyển đi/đổi chủ hộ/khóa tài khoản; không chỉnh invoice. Chặn chồng lấn, đứt chuỗi, thiếu tài khoản/snapshot, sai ngữ cảnh và giao ngày không có giờ hiệu lực. Không tự chọn hộ thay thế, không chia theo ngày, không phát hành bổ sung. Kiểm thử MySQL theo docs/TESTING.md; không coi là hoàn thành P11.02/P11.03.
- [ ] **P11.05 — BE/FE:** Danh sách/chi tiết, lọc kỳ/căn/hộ/trạng thái, hiển thị quá hạn suy ra từ UNPAID và hạn thanh toán; không thêm trạng thái hóa đơn ngoài UNPAID/PAID.
- [ ] **P11.06 — BE/FE:** RESIDENT chỉ xem hóa đơn gắn với mình; chủ hộ mới không xem hóa đơn chủ hộ cũ dù cùng ID hộ; bảo vệ cả chi tiết/chứng từ/API phụ.
- [ ] **P11.07 — BE:** Tích hợp thao tác bắt đầu/phát hành có kiểm soát theo đợt và chống trùng khi chạy lại. Không còn ngày kế hoạch hoặc scheduler phụ thuộc Settings; chưa triển khai trong Phase 10.
- [ ] **P11.08 — QA:** Ví dụ 80 m² với 5.000 + 7.000 cho tổng 960.000; snapshot không đổi; đồng thời; hộ/chủ hộ mới không thừa kế hóa đơn cũ.

- **P11.09 — thiết kế lịch nhắc/đến thu cũ đã bỏ ở V22:** không triển khai theo hợp đồng Settings/chờ sau hạn. Thông báo khi bắt đầu vẫn thuộc P11.03. Yêu cầu nhắc/gia hạn mới nếu phát sinh cần chốt riêng, không suy từ ngày kết thúc dự kiến.

Xong khi: hóa đơn đúng tiền, đúng người chịu trách nhiệm, bảo toàn lịch sử và phát hành/nhắc lại an toàn.

### Phase 12 — Thu tiền mặt, QR và đối soát

- [x] **P12.01 — DB/BE:** V26 receipts dùng chung và PaymentCompletionService MANDATORY; khóa invoice, unique invoice_id/request/source transaction, đúng đủ tiền và ghi receipt + PAID nguyên tử.
- [x] **P12.02 — BE/FE (Task 13–14):** Thu tiền mặt ngay chi tiết hóa đơn quản trị; xác nhận đã nhận đủ/đã trả lại tiền thừa, tạo phiếu thu INVOICE/CASH và PAID cùng transaction; không ghi thanh toán từng phần. Build và 5 ca backend thiết yếu PASS; chờ người dùng kiểm thử trình duyệt.
- [x] **P12.03 — DB/BE:** V28 payment_transactions/payment_events, request/reference idempotency, pending/expired/mismatch/failed/duplicate/review; callback events giữ từng khoản tiền kể cả invoice đã PAID.
- [x] **P12.04 — BE/FE:** Adapter QR mock dev-only, payload thành QR SVG có nhãn mô phỏng; tiền do backend lấy từ invoice, FE poll trạng thái backend.
- [x] **P12.05 — BE:** HMAC callback, currency/amount/reference validation, event replay idempotency và settlement dùng completion chung.
- [x] **P12.06 — BE/FE:** Trang đối soát cho mismatch/duplicate/unmatched/signature/review; không tạo receipt thứ hai, cộng thiếu hoặc hoàn tiền.
- [x] **P12.07 — BE/QA (mock only):** Mode cấu hình; chưa có provider/tài khoản nhận/secret thật nên chưa tích hợp tiền thật; mock bị giới hạn profile dev.
- [ ] **P12.08 — QA:** 3 unit signature/schema resource PASS; backend compile/frontend build PASS. Còn thiếu migration MySQL V27→V28 và e2e/race/rollback theo checklist. Chưa áp dụng V28 lên DB ứng dụng.

Xong khi: mỗi hóa đơn tối đa một phiếu thu hợp lệ, thu đủ một lần; mọi khoản tiền online bất thường vẫn có dấu vết đối soát. QR thật và mô phỏng phải được báo riêng.

### Phase 13 — Đóng góp tự nguyện

- [x] **P13.01 — DB/BE:** Đợt đóng góp: mã/tên/mục đích, thời gian và OPEN/CLOSED.
- [x] **P13.02 — BE/FE:** Tạo/sửa/tra cứu/đóng đợt, hiển thị cho cư dân theo quyền.
- [x] **P13.03 — BE/FE:** Ghi nhận tiền mặt theo đợt/hộ với số tiền dương, dùng phiếu DONATION; một hộ được đóng nhiều lần, không tạo công nợ.
- [x] **P13.04 — BE/FE:** Lịch sử đóng góp của hộ và danh sách thực thu cho quản trị; không lộ hộ khác.
- [x] **P13.05 — QA:** Số tiền sai, đợt đóng/hết hạn, ghi trùng và đóng nhiều lần hợp lệ; QR đóng góp chỉ làm khi có xác nhận mở rộng phạm vi.

Xong khi: đóng góp độc lập với hóa đơn, thống kê được tiền thực thu và không buộc hộ phải đóng.

### Phase 14 — Phiếu thu và chứng từ

- [x] **P14.01 — BE:** API danh sách/chi tiết phiếu, lọc ngày/phương thức/kỳ/đợt/hộ và phân trang.
- [x] **P14.02 — BE/FE:** Trang tra cứu phiếu INVOICE/DONATION, thể hiện người nộp, nhân viên/nguồn xác nhận và thời điểm thu.
- [x] **P14.03 — FE:** Bản xem/in chứng từ dễ đọc, giữ thông tin tại lúc thu; không ghi nhận khoản đang chờ thành phiếu thu.
- [x] **P14.04 — BE/QA:** Áp quyền theo hóa đơn/đóng góp nguồn; chủ hộ mới không đọc được chứng từ hóa đơn chủ hộ cũ; không xóa phiếu để thanh toán lại.

Xong khi: mọi khoản thu thành công có chứng từ tra cứu được và quyền không bị lọt qua API phụ.

### Phase 15 — Thống kê và dashboard

- [x] **P15.01 — FE:** Có trang dashboard nền tảng; chưa có số liệu nghiệp vụ đầy đủ.
- [x] **P15.02 — BE/FE:** Báo cáo kỳ hóa đơn phải thu/đã thu/chưa thu/quá hạn, số hóa đơn và tỷ lệ thu; API/UI riêng cho ADMIN/STAFF, tách bạch dòng tiền thực thu theo `paid_at` (`GET /api/invoice-statistics/cash-flow`) và đối chiếu Phase 12/14.
- [x] **P15.03 — BE/FE:** Đóng góp (`GET /api/reports/donations`, `/statistics/donations`): tổng thực thu, số hộ `DISTINCT`, số phiếu thu và chi tiết theo từng đợt/khoảng thời gian.
- [x] **P15.04 — BE/FE:** Cư trú (`GET /api/reports/residency`, `/statistics/residency`): căn trống/đang có hộ, hộ/người hiện tại, đăng ký còn hiệu lực theo `asOfDate` và biến động theo khoảng thời gian.
- [x] **P15.05 — FE:** Dashboard theo vai trò (`GET /api/dashboard`, `DashboardOverview` + `ResidentDashboard`); `RESIDENT` chỉ thấy thông tin thuộc phạm vi hộ/tài khoản mình, cách ly chủ hộ cũ và không thấy thống kê toàn chung cư.
- [x] **P15.06 — QA:** Đối chiếu dữ liệu nguồn bằng `ReportsAndDashboardIntegrationTest`, không JOIN nhân đôi số tiền từ `invoice_items`/`payment_transactions`, không tính ngoại lệ đối soát vào doanh thu đã thu.

Xong khi: số liệu truy vết được tới hóa đơn/phiếu/đăng ký nguồn, không tạo bảng tổng thống kê dư thừa.

### Phase 16 — Nghiệm thu và triển khai

- [x] **P16.01 — QA:** Backend verify 297/297 trên MySQL 8.4.13 (cộng `ReportsAndDashboardIntegrationTest` 4/4 và `EndToEndWorkflowIntegrationTest` 1/1 trên `bluemoon_test`), 11 migration test opt-in, race, quyền và cách ly hộ cũ/mới có test tích hợp.
- [x] **P16.02 — QA/FE:** Kiểm tra build/lint/test UI (`eslint --max-warnings 0`, `test:format` 6/6, `tsc -b && vite build` 2337 modules) và chuẩn hóa giao diện BlueMoon Modern (`NotificationsPage`, `ResidencyStatisticsPage`, `DashboardOverview`, `ResidentDashboard`); kiểm thử tay trình duyệt 3 role thực hiện khi demo/nộp bài.
- [x] **P16.03 — DB/BE:** MySQL test chạy cài mới + 11 migration nâng cấp fixture có dữ liệu; backup/restore `bluemoon_test` sang schema test mới, 28 bảng khớp và mysqlcheck tất cả OK.
- [x] **P16.04 — BE/FE:** Đã thêm `application-prod.yml`, `ProductionConfigurationGuard` (cookie Secure, tắt seed dev, tắt mock QR, yêu cầu callback secret riêng) và hướng dẫn proxy/TLS trong `README.md`; sẵn sàng nạp env khi triển khai host thật.
- [x] **P16.05 — QA:** Hoàn thành bài test luồng xuyên suốt `EndToEndWorkflowIntegrationTest` trên MySQL `bluemoon_test` (tiếp nhận hộ → yêu cầu/duyệt → mở kỳ/phát hành → thu tiền mặt/QR mock HMAC/đóng góp → phiếu thu → báo cáo & dashboard 3 vai trò); không gọi mock là thanh toán production.
- [x] **P16.06 — Cả nhóm:** Hợp nhất Phase 15 & Phase 16 vào nhánh `feat/phase15-reports`, cập nhật đầy đủ `TIEN_DO.md`, `docs/API.md`, `docs/TESTING.md` và `README.md`.

Xong khi: các chức năng trong phạm vi v1.0 đạt tiêu chí spec và có bằng chứng thực tế; không gọi mock/sandbox là thanh toán production.

## 4. Phân công đợt tiếp theo

Ưu tiên **chốt nền tảng dữ liệu/quyền trước khi viết module hóa đơn**. Bảng dưới là các gói có thể giao; chưa tự gán tên thành viên.

| Gói | Task | Phạm vi giao | Phụ thuộc / đầu ra | Người phụ trách | Trạng thái / PR |
|---|---|---|---|---|---|
| A — Thiết kế chuyển đổi | P07.01, chuẩn bị P05.03/P06.03/P07.02 | DB + BE | Danh sách dữ liệu lệch, mapping, DTO mới, kế hoạch migration có backup | Hoàn tất | Đã triển khai (`P07.01`–`P07.02`) |
| B — Quyền tài khoản | P05.03–P05.07 | BE + FE + QA | 3 role, STAFF chỉ quản lý cư dân, bảo vệ khóa hộ đang cư trú | Codex theo yêu cầu | Đã sửa/kiểm chứng; chờ chủ dự án test |
| C — Căn hộ | P06.02–P06.06 | BE + FE + QA | Căn hộ độc lập 6 cột, tầng 1–30, quyền ADMIN/STAFF/RESIDENT | Codex theo yêu cầu | Đã triển khai P06.02–P06.06; chờ chủ dự án nghiệm thu |
| D — Hộ và vòng đời | P07.02, P07.07–P07.13 | DB + BE + FE | Theo A và tích hợp B/C; service/events dùng lại cho yêu cầu | Đã hoàn tất triển khai | Đã triển khai V15 + BE + FE & kiểm thử tự động; chờ chủ dự án test tay |
| E — Khoản phí | P09.01–P09.04 | DB + BE + FE | Có thể song song B–D khi quyền/DTO đã chốt | Phase 9A/9B | Đã triển khai/kiểm chứng DB/BE/FE/QA danh mục phí; chờ nghiệm thu tổng thể, không chuyển Phase 10 |
| F — Kiểm thử hồi quy | P05.07, P06.06, P07.13, P16.02 phần liên quan | QA + FE | Chuẩn bị dữ liệu/ca kiểm thử ngay, nghiệm thu khi tích hợp | Chưa giao | Chưa bắt đầu |

Không cần đợi cả phase mới bắt đầu FE: sau khi chốt DTO/lỗi có thể dựng giao diện bằng dữ liệu mẫu. Chỉ đánh dấu hoàn thành khi đã nối API/MySQL và kiểm tra quyền. Người chưa được giao gói A/B không tự sửa chung enum role, schema hoặc DTO đang được chốt để tránh xung đột.

Sau đợt này: nhóm cư trú làm Phase 8; nhóm tài chính làm 9 → 10 → 11; sau hợp đồng phiếu thu ở P12.01 có thể chia nhóm thanh toán và nhóm đóng góp làm song song. Phase 14–15 triển khai từng phần khi có API/dữ liệu nguồn, không chờ tới cuối mới chuẩn bị UI/ca kiểm thử.

## 5. Điểm cần chốt trước task phụ thuộc

Các câu hỏi này kế thừa spec, chưa được coi là quyết định đã thống nhất:

| Điểm chưa chốt | Task bị ảnh hưởng | Việc vẫn có thể làm |
|---|---|---|
| Đã chốt: hộ/chủ hộ chịu phí tại thời điểm bắt đầu thu thực tế, không dùng issueDate kế hoạch. Lịch sử DATE cùng ngày chốt thiếu giờ phải đối chiếu. | P11.04 | Resolver chỉ trả định danh; snapshot tên/số tiền và transaction phát hành vẫn thuộc P11.02/P11.03 |
| Ai thu hóa đơn chủ hộ cũ còn UNPAID khi tài khoản cũ đã khóa? | P12.02/P12.06 | Quyền không cho chủ hộ mới xem hóa đơn cũ đã được chốt; service thu đủ tiền vẫn làm được |
| Thay thế 03/12/2026: thời gian độc lập; bỏ Settings/chờ/nhắc/đến thu, không tự suy ngày | P10.03/P10.05 | Quy tắc V22 tại NV10A/NV10B và hợp đồng API; thông báo khi bắt đầu thuộc Phase 11 |
| Provider QR, tài khoản nhận, thời hạn, secret và môi trường kiểm thử | P12.07 | Adapter + mock/sandbox có nhãn và test callback |
| Thu căn trống, chuyển đi còn nợ, điều chỉnh/hủy/hoàn tiền, QR đóng góp | Các ngoại lệ tại 7, 11–13 | Theo mặc định đề xuất trong mục 11 của spec nếu có thể đảo ngược; không tự mở rộng nghiệp vụ lớn |

## 6. Quy tắc cập nhật sau mỗi PR

1. Ghi mã task và phạm vi trong PR; cập nhật người phụ trách/trạng thái tại file này. Với task được chia tiếp, dùng hậu tố như P07.02a/P07.02b và ghi phụ thuộc rõ.
2. Chỉ chuyển `[ ]` thành `[x]` khi code, migration/API/UI liên quan và kiểm tra cần thiết đã xong; PR đang mở ghi “Đang làm”, chưa đánh dấu hoàn thành.
3. Đính kèm PR/commit hoặc đường dẫn bằng chứng vào task/bảng phân công. Kết quả chạy cụ thể ghi docs/TESTING.md, không nhân bản toàn bộ log tại đây.
4. Khi nghiệp vụ được chốt, sửa mục tương ứng trong spec và gỡ điểm chờ trong mục 5. Không tự đổi quy tắc nghiệp vụ chỉ để đóng task.
5. Giữ nguyên lịch sử migration đã áp dụng; thay đổi DB theo hướng dẫn database/README.md. Không tạo schema/checklist tiến độ thứ hai.

### Xử lý OWNER đã hoàn tất ở Phase 5

Tài khoản vietanhcho đã chuyển sang RESIDENT theo yêu cầu; chưa gắn hộ/căn hộ và không tự đoán liên kết. Database local không còn OWNER, không có liên kết owner_user_id hoặc hộ cũ cần chuyển đổi. V11 đã áp dụng, giữ nguyên bốn tài khoản; schema, enum và UI hiện chỉ có ADMIN/STAFF/RESIDENT. Xem mục Phase 5 để test.


### Cập nhật tiếp nhận toàn bộ hộ — 02/12/2026

Đã bổ sung wizard 4 bước, payload members và tạo nhân khẩu/events trong transaction; ràng buộc định danh toàn hệ thống qua V16. Đã bổ sung IntakeValidationTest. Frontend build thành công; cần kiểm thử trình duyệt, migration trên bản sao dữ liệu cũ và toàn bộ ma trận tích hợp MySQL trước nghiệm thu. Không đánh dấu hoàn tất các ca chưa chạy. Trường hợp tái tiếp nhận người đã có lịch sử hiện bị từ chối để tránh nhân bản nhân khẩu; phương án xử lý ghi trong spec/database README.


### Sửa lỗi chuyển bước tiếp nhận — 02/12/2026

Đã tách nút chuyển bước khỏi submit; kiểm tra frontend + API trước khi đi tiếp; hiển thị lỗi đúng trường/thành viên và tự mở vị trí sửa. PASS: 6 kiểm tra frontend, 6 backend (gồm test trước), 10 kiểm tra Chrome headless với API giả lập. Chi tiết và giới hạn tại docs/TESTING.md; chưa coi đây là nghiệm thu tích hợp MySQL.


### Layout/scroll frontend dùng chung — 02/12/2026

Đã sửa AppLayout, CSS chung, Modal/ModalForm, WorkspacePage và scrollLock: một vùng cuộn nội dung, header/sidebar cố định, scrollbar 6px, bảng cuộn ngang riêng, modal body cuộn với footer/heading đứng yên và khóa nền có đếm modal lồng nhau. Wizard không dùng lớp fixed có cuộn riêng. PASS: 735 kiểm tra layout Chrome (toàn bộ route/3 role/5 viewport), 80 kiểm tra bổ sung modal/wizard/menu, 32 kiểm tra route/viewport với backend thật ADMIN/STAFF; regression wizard 10, unit validation 6, build frontend. Chi tiết và giới hạn tại docs/TESTING.md.

### BlueMoon Modern — UI-0 — 02/12/2026

- **Trạng thái: READY_FOR_REVIEW**, chưa DONE vì chưa được chủ dự án chấp nhận. UI-1 và các đợt sau chưa bắt đầu. Mã UI-* là giai đoạn redesign, không thay thế Phase nghiệp vụ P01–P16.
- Phạm vi: đọc đặc tả gốc (gồm cập nhật cuối ngày 02/12), toàn bộ TIEN_DO hiện có, UI_DESIGN_SPEC, UI_IMPLEMENTATION_PLAN, CODEX_PROMPTS; xem trực tiếp cả 10 ảnh tham chiếu. Đối chiếu README, API/kiểm thử liên quan, route/layout/component/CSS, feature frontend và controller/DTO liên quan. Không tìm thấy AGENTS.md trong repository khi rà soát bằng rg.
- Đầu vào Git: các tài liệu UI, README_UI, CODEX_PROMPTS và ui-references đang untracked; giữ nguyên nội dung người dùng ngoài phần kế hoạch được yêu cầu. Không đổi nhánh, commit hoặc push.
- File sửa: `docs/UI_IMPLEMENTATION_PLAN.md` — bổ sung stack, route/quyền, API/DTO, file thật cho từng đợt, thứ tự/phụ thuộc và gate; `TIEN_DO.md` — tích hợp tiến độ, baseline và blocker tại đây. Không sửa đặc tả, mã ứng dụng, package/lockfile, backend, API, database hoặc Flyway. Build chỉ tạo artifact ignored trong dist/node_modules.
- Kết luận frontend: React/TS/Vite + CSS thuần; chưa có UI kit/icon/chart dependency. Đã có component nền tảng, wizard 4 bước, transaction members, phone sửa trực tiếp đúng endpoint và scroll chung. Dashboard còn là thông tin tài khoản; tài chính/đăng ký/báo cáo chưa có feature/controller thực thi (các thư mục module tương ứng tồn tại nhưng chưa có file triển khai). Enum sự kiện không phải bằng chứng đã có module đăng ký cư trú.
- Quyết định đề xuất để duyệt: tái sử dụng CSS/component/native dialog/portal; token tập trung, sidebar sáng, SVG outline nội bộ; font hệ thống trước khi có Be Vietnam Pro local hợp lệ. Chưa thêm dependency. Chia phần có API và phần chờ nghiệp vụ; không dựng menu, KPI hoặc dữ liệu giả cho đủ ảnh.

**Baseline chạy thực tế trong UI-0:**

| Lệnh / môi trường | Kết quả |
|---|---|
| `npm.cmd --prefix frontend run build` với Node mặc định 20.17.0 | Build qua nhưng Vite cảnh báo Node không đạt yêu cầu; không chọn làm môi trường chuẩn |
| `npm.cmd --prefix frontend run test:format` / `test:intake` với Node 20.17.0 | Không chạy được vì không hỗ trợ `--experimental-strip-types` |
| Thêm `.tools/node-v22.23.5-win-x64` vào PATH của tiến trình, `node --version` | v22.23.5; không đổi cấu hình hệ thống |
| `npm.cmd --prefix frontend run build` với Node portable | PASS TypeScript + Vite, 71 modules |
| `npm.cmd --prefix frontend run test:intake` với Node portable | PASS 6/6 |
| `npm.cmd --prefix frontend run test:format` với Node portable | Runner bị sandbox chặn tạo process: `spawn EPERM`; không phải kết luận test assertion thất bại |
| `.\.tools\node-v22.23.5-win-x64\node.exe --experimental-strip-types --test --experimental-test-isolation=none frontend/tests/format.test.ts` | PASS 6/6, chạy cùng file test trong tiến trình hiện tại, không sửa test/script |

Không có script lint/test tổng trong package.json. `scripts/frontend.ps1` chưa nhận Task test:intake, dùng npm trực tiếp khi cần. Chưa chạy lại Chrome/browser, backend test hoặc MySQL trong UI-0; chưa có ảnh chụp giao diện chạy mới. Các con số browser 735/80/32 và wizard 10 phía trên là bằng chứng đợt trước, không nhận là kết quả UI-0. Kế hoạch QA giữ harness `frontend/tests/layout-browser.mjs` và fixture intake, bổ sung viewport/zoom thật theo UI spec. Không cài package, không khởi động backend để tránh tự chạy migration.

**Sai lệch, phụ thuộc và blocker (nguồn theo dõi duy nhất):**

| Mã | Bằng chứng và ảnh hưởng | Đề xuất / đợt liên quan |
|---|---|---|
| UI-B01 | `frontend/src/app/App.tsx` chưa có route tài chính; các module fee/invoice/payment/contribution/report chưa có controller triển khai. `DashboardPage.tsx` chỉ đọc user. Chưa có nguồn KPI tài chính, biểu đồ 6 tháng, thay đổi %; list hộ chỉ có tổng theo truy vấn, chưa có bộ KPI như ảnh 03 | Phụ thuộc nghiệp vụ Phase 9–15, DTO/quyền/kiểm thử riêng; provider QR còn chưa chốt. Chặn đầy đủ UI-3/4B, UI-6A/B/C, UI-7B và phần tài chính UI-7A/7C; làm dashboard giới hạn bằng `/apartments/statistics` + route thật trước nếu được duyệt. Không tính KPI toàn hệ thống từ một trang dữ liệu, không mặc định thiếu dữ liệu là 0 |
| UI-B02 | Không có controller `residence_registrations`; frontend chỉ có nhân khẩu/events. Các yêu cầu mới REMOVE/CHANGE_REPRESENTATIVE/MOVE_OUT và đăng ký chưa có luồng resident tương ứng | Phụ thuộc Phase 8, chặn phần đăng ký UI-5A và loại yêu cầu tương ứng UI-5B/7A; redesign nhân khẩu/lịch sử và ADD/UPDATE đang có trước, không tự thêm thủ tục |
| UI-B03 | `ResidenceRequestController.list()` chỉ trả mảng 20 bản ghi với residentId/name, requestType, data, reason, status, reviewNote, createdAt; thiếu householdId/căn/chủ hộ/người gửi/ngày xử lý/snapshot trước và tổng/lọc trạng thái. `ResidenceRequestsPage.tsx` đang là các bài chi tiết nối nhau, chưa có list/detail như ảnh 04 | Mức chặn cao cho UI-5B đầy đủ. Đề xuất task API riêng khi được giao, trả ngữ cảnh có quyền và snapshot lúc gửi; UI chỉ trình bày trường sẵn có. Không lọc 20 dòng rồi tuyên bố đã lọc toàn hệ thống; không dùng hồ sơ hiện tại thay dữ liệu trước lúc gửi |
| UI-B04 | Spec NV02/8.2 và ghi nhận Phase 7 cũ cho CCCD tùy chọn/unique active/tái sử dụng; mục cập nhật 02/12 cuối spec và V16 đổi thành bắt buộc 12 số, unique toàn hệ thống, từ chối định danh đã có lịch sử | Ưu tiên cập nhật mới, không sửa spec trong UI-0. Không còn blocker thiếu members/transaction cho UI-4C. Giới hạn tái tiếp nhận cần task mô hình nghiệp vụ riêng; UI-4C/5A/7A phải hiển thị lỗi thật và không hứa tái sử dụng CCCD |
| UI-B05 | `ResidentsPage.tsx` đang hiển thị `identityNumber` nguyên văn ở bảng; UI spec yêu cầu che bớt. `OwnMemberModal.tsx` đã kiểm tra 12 số/phone tùy chọn, `savePhone()` dùng PUT household-contacts/members/id/phone; không thiếu chức năng sửa phone | Sai lệch trình bày cần sửa ở UI-5A; giữ xem đầy đủ trong detail theo quyền. UI-7A làm rõ tách phone trực tiếp với thay đổi gửi duyệt. Nhánh form RESIDENT cũ trong ResidenceRequestsPage không còn route vào trực tiếp, không coi validation cũ ở đó là luồng active |
| UI-B06 | Ảnh 01/05 có phí gửi xe, Excel/hạn thanh toán; 01–06 có search/notification; 07–10 sidebar tối và menu chưa có route; ảnh 03 tổng hộ không nhất quán; ảnh 06 lộ toàn bộ CCCD ở bảng | Xung đột ảnh được giải quyết bằng đặc tả nghiệp vụ/UI: bỏ phần ngoài phạm vi, không tạo chức năng giả, sidebar sáng thống nhất, số liệu theo phạm vi API và CCCD che bớt. Không chặn UI-1/2; không coi mockup là hợp đồng API |

**Điểm dừng và nội dung cần duyệt:** phạm vi/file thật và hướng thiết kế ở kế hoạch UI; lựa chọn tái sử dụng stack/component; dashboard đợt đầu chỉ có dữ liệu hỗ trợ; tách các phần chờ API/Phase nghiệp vụ khỏi redesign hiện có. Có thể bắt đầu UI-1 sau khi chủ dự án duyệt. Không tự chuyển đợt, không tự xử lý blocker backend/DB. Việc nghiệm thu UI không đồng nghĩa nghiệm thu rollback/concurrency/MySQL V16 còn thiếu trong các ghi nhận trước.

### BlueMoon Modern — UI-1 — 02/12/2026

- Người dùng đã đồng ý tiến trình sau UI-0; thực hiện duy nhất nền tảng UI. Trạng thái **IN_PROGRESS**, chờ hoàn tất kiểm tra focus và người dùng xem preview; chưa chuyển UI-2.
- Đầu vào đã có thay đổi chưa commit ở Button, UiPreviewPage, main.tsx và foundation.css; giữ lại và hoàn thiện trên bản nháp này.
- Phạm vi: token CSS tập trung và style component dùng chung; variant ghost, bảo toàn aria-busy của Button; dấu bắt buộc ở Input; thêm Select native với label/hint/error liên kết; preview palette, các trạng thái điều khiển, bảng và modal. Không đổi route/quyền/API/DB hoặc cài dependency.
- File liên quan: `frontend/src/styles/foundation.css`, `frontend/src/main.tsx`, `frontend/src/components/ui/{Button,Input,Select}.tsx`, `frontend/src/features/dev/UiPreviewPage.tsx`.
- PASS với Node portable 22.23.5: `npm.cmd --prefix frontend run build` (73 modules); `npm.cmd --prefix frontend run test:intake` (6/6); `node --experimental-strip-types --test --experimental-test-isolation=none frontend/tests/format.test.ts` (6/6).
- Kiểm tra trình duyệt tạm thời đã kiểm tra preview ở 1366×768, 1920×1080, 768×1024, 390×844: overflow, cuộn chính, modal body/footer, khóa/mở cuộn nền; bảng lỗi/retry/trống/loading, phân trang và reset khi lọc, liên kết thông báo lỗi. Ảnh local `.local/ui1-preview-{1366,1920,768,390}.png`.
- Chưa kết luận PASS toàn bộ browser: harness layout đầy đủ timeout khi mở `/apartments`; harness preview dừng ở assertion phục hồi focus sau Escape (helper dùng DOM click, cần kiểm tra lại với thao tác focus/chuột thực). Chưa kiểm tra zoom thật 125–150%, hồi quy đủ role/MySQL; không nhận kết quả cũ là kết quả mới. Không gọi API ghi nghiệp vụ trong fixture preview.
- Người dùng yêu cầu mở project và kiểm tra RAM trong lúc QA: tái sử dụng frontend 5173/backend 8080 đang chạy (health UP/MySQL); mở `/dev/ui`, dừng Vite kiểm thử 5175 để giảm tiến trình phụ. Không commit/push.
- Tiếp tục theo yêu cầu “làm từng phần nhỏ”: thêm `components/ui/PageHeader.tsx` (tiêu đề/mô tả/nhãn và vùng thao tác responsive), dùng tại preview cùng nút đặt lại bộ lọc/trạng thái/phân trang. Chưa áp dụng sang trang nghiệp vụ hoặc UI-2.
- Build sau phần PageHeader: PASS TypeScript + Vite, 74 modules. Sửa helper browser local để focus nút trước DOM click; chưa xác minh lại assertion vì Chrome debug 9337 không kết nối được (`ECONNREFUSED`), không kết luận đây là lỗi modal. Giữ IN_PROGRESS cho kiểm tra focus/zoom còn thiếu; phần component hiện tại sẵn để chủ dự án xem tại `/dev/ui` với ADMIN.

### BlueMoon Modern — UI-2A: Sidebar — 02/12/2026

- Người dùng đồng ý làm riêng sidebar sau khi được giải thích thứ tự UI-2. **READY_FOR_REVIEW** cho phần sidebar; chưa DONE/toàn bộ UI-2. Kiểm tra focus/zoom UI-1 còn thiếu vẫn giữ nguyên, không đánh dấu đã hoàn thành.
- Phạm vi: sidebar trắng, chữ/icon trung tính, menu active xanh nhạt và chữ xanh, viền phân cách nhẹ; logo trăng khuyết SVG nội bộ; nút thu gọn dùng SVG outline; style thu gọn và drawer mobile dùng token Modern.
- File sửa: `frontend/src/layouts/Sidebar.tsx`, `frontend/src/main.tsx`; thêm `frontend/src/styles/sidebar.css` để tách phạm vi style khỏi header/trang nghiệp vụ. Giữ nguyên điều kiện role, URL, NavLink, state/menu/scroll và cơ chế portal; chưa làm header.
- Kiểm tra: `npm.cmd --prefix frontend run build` với Node portable 22.23.5 PASS TypeScript + Vite (75 modules); `git diff --check` thực hiện trước bàn giao. Không thêm package, không đổi API/DB, không commit/push.
- Giới hạn QA: thử Chrome/Edge headless riêng để kiểm tra focus UI-1 và sidebar; cổng debug có lúc `ECONNREFUSED`, lần Edge kết nối được nhưng ngắt khi `Page.enable` (Node báo unsettled top-level await). Chưa có kết quả browser mới hợp lệ cho UI-2A; cần xem thu gọn/mobile/ba role và zoom 125–150% thực tế trước nghiệm thu. Không nhận ảnh UI-1 cũ là ảnh sidebar mới.
- Xem giao diện tại frontend đang chạy `http://127.0.0.1:5173`; dừng ở sidebar theo phạm vi nhỏ đã thống nhất. Header là phần tiếp theo sau khi người dùng xem.
- Người dùng đã xem và duyệt phần sidebar (“oke r đó”). Ghi nhận chấp nhận giao diện; giới hạn kiểm thử tự động phía trên còn nguyên, chưa coi là QA hoàn tất toàn bộ UI-2.

### BlueMoon Modern — UI-2B: Header — 02/12/2026

- Người dùng đồng ý làm tiếp riêng header. Trạng thái **READY_FOR_REVIEW**; chưa chuyển dashboard hoặc trang nghiệp vụ.
- File: `frontend/src/layouts/Header.tsx`, `frontend/src/main.tsx`; thêm `frontend/src/styles/header.css`.
- Header trắng dùng token Modern, chiều cao mục tiêu 64px desktop; tiêu đề có ellipsis, tài khoản có avatar/tên/vai trò và liên kết `/profile`. Mobile giữ tiêu đề, rút gọn tên/vai trò và nhãn nút đăng xuất khi thiếu chỗ; icon có accessible name. Thông báo lỗi đăng xuất giữ role alert, xuống dòng với nội dung dài.
- Giữ `logout()`, pending/ref chống gửi trùng, onToggleMenu/aria-expanded và pageTitle. Nút đăng xuất hiển thị spinner/aria-busy khi gửi, disabled trong lúc chờ. Không thêm search/thông báo/menu giả; không sửa route, quyền, session/API/DB hoặc dependency.
- PASS: `npm.cmd --prefix frontend run build` với Node portable 22.23.5 (TypeScript + Vite, 76 modules); `git diff --check`. Chưa kiểm tra browser mới cho header, bao gồm responsive thực tế, bàn phím và luồng đăng xuất thành công/thất bại. Giới hạn kết nối browser ở UI-2A vẫn còn; không dùng build để tuyên bố browser PASS.
- Dừng để người dùng xem header tại frontend 5173; phần tiếp theo là kiểm tra/cải thiện responsive và scroll chung của UI-2. Không commit/push.
- Người dùng đã xem và chấp nhận phần header (“oke r”), sau đó đồng ý làm tiếp responsive/menu mobile/scroll.

### BlueMoon Modern — UI-2C: Responsive, menu mobile và scroll — 02/12/2026

- **READY_FOR_REVIEW**; chưa tự chuyển UI-3. Header/sidebar đã được người dùng duyệt riêng, phần UI-2C chờ xem.
- `AppLayout.tsx`: mở drawer đưa focus vào liên kết đầu tiên; Tab/Shift+Tab giới hạn trong menu và nút toggle; Escape/bấm backdrop trả focus về toggle; giữ inert và khóa scroll nền, đóng khi điều hướng/đổi desktop như cũ.
- `styles/global.css`: thêm fallback `100vh` trước `100dvh`; bỏ giới hạn nội dung 1400px, padding desktop 24×32, tablet 24×20, mobile 24×16. Không đổi grid, portal wizard hay cơ chế modal.
- `styles/sidebar.css`: sửa cascade khiến `.brand` làm logo hiện lại trên mobile; ẩn rõ brand/nhóm/footer trong drawer như thiết kế hiện có, tránh phát sinh điểm focus ngoài menu dự kiến.
- `tests/layout-browser.mjs`: thêm endpoint debug tùy chọn qua BLUEMOON_BROWSER_DEBUG_URL, kiểm tra focus vòng Tab/Escape/backdrop, viewport 1366×768 và 1920×1080; helper focus trước click để mô phỏng thao tác người dùng khi kiểm tra trả focus.
- PASS mới: **876 assertions** layout/role/route trên Chrome headless với API fixture; **34 assertions** bổ sung preview UI-1 (lọc/phân trang/loading/empty/error, liên kết lỗi, modal và Escape trả focus). Ca focus còn thiếu của UI-1 đã được xác minh, không phải lỗi modal. Không có uncaught browser error; 3 lời gọi validate trong suite chính đều được fixture xử lý, không ghi database; preview không gọi API ghi.
- PASS build (TypeScript + Vite 76 modules), intake 6/6, format 6/6 và diff check. Bằng chứng/giới hạn tại `docs/TESTING.md`. Chrome trong sandbox bị lỗi IPC Access denied; chạy ngoài sandbox qua escalation được chấp nhận, trình duyệt riêng được đóng sau kiểm tra; không tạo thêm Vite/backend.
- Đã xem ảnh preview mới desktop 1366 và mobile 390; header/sidebar đúng khung, vùng nội dung cuộn riêng. Zoom menu trình duyệt thật 125–150%, Safari/Firefox và tích hợp MySQL/luồng đăng xuất thật vẫn chưa kiểm tra trong đợt này; viewport nhỏ không được ghi thành zoom thật.
- UI-1 hiện sẵn review với focus/browser đã qua, còn giới hạn zoom nêu trên. Không commit/push, không thay API/DB/quyền hoặc mở rộng trang nghiệp vụ.
- Người dùng đã xem/chấp nhận UI-2C và đồng ý bắt đầu phần đầu dashboard ADMIN/STAFF.

### BlueMoon Modern — UI-3A: Dashboard quản trị, phần đầu — 02/12/2026

- **READY_FOR_REVIEW** cho phạm vi có API; chưa DONE toàn bộ dashboard, chưa chuyển UI-4A. Người dùng yêu cầu tiếp tục theo từng phần nhỏ.
- Thêm `features/dashboard/ManagementDashboard.tsx`, `features/dashboard/dashboard.css`, `components/ui/StatCard.tsx`; cập nhật `features/dashboard/DashboardPage.tsx` và `tests/layout-browser.mjs`.
- ADMIN/STAFF: banner gọn với hình kiến trúc SVG nội bộ; PageHeader và ba KPI tổng/có hộ/trống từ GET `/apartments/statistics`; bốn lối tắt đến căn hộ/hộ/cư dân/yêu cầu đang tồn tại. Không dùng tổng một trang danh sách làm KPI; không thêm số thay đổi %, biểu đồ/tài chính hoặc dữ liệu mẫu vào ứng dụng.
- Có AbortController, loading riêng, lỗi có retry; không thay thiếu dữ liệu/lỗi bằng 0. Chỉ khi API trả tổng 0 mới hiện trạng thái chưa có căn hộ. RESIDENT giữ dashboard hiện có, không mount component quản trị và không gọi API thống kê toàn bộ.
- PASS `npm.cmd --prefix frontend run build` với Node portable 22.23.5 (TypeScript + Vite, 79 modules), `git diff --check`; **32 assertions** trình duyệt dashboard bằng fixture trên Chrome riêng ngoài sandbox. Kiểm tra ADMIN/STAFF loading/error/retry/empty và KPI, bốn route, RESIDENT không gọi API chung, scroll/overflow/khung cố định ở 1366×768, 1920×1080, 768×1024, 390×844. Không lỗi browser, không API ghi.
- Đã xem ảnh mới `.local/dashboard-modern-1366.png` và `.local/dashboard-modern-390.png`; ảnh còn lại 1920 và 768. Ảnh dùng fixture, không được coi là dữ liệu thật. Lúc sử dụng bình thường component luôn lấy API thật.
- Giữ UI-B01: thống kê tài chính, biểu đồ, biến động, KPI hộ/người/yêu cầu còn phụ thuộc API riêng. Không gọi UI-3A là hoàn tất toàn bộ UI-3. Chưa kiểm tra API dashboard với phiên đăng nhập/backend thật trong đợt này; zoom trình duyệt thật/Safari/Firefox còn giới hạn cũ.
- Dừng để người dùng xem `/dashboard` bằng ADMIN/STAFF. Không thêm dependency, đổi API/DB/role/session, commit hoặc push.
- Người dùng đã xem và duyệt phong cách dashboard (“oke r”), đồng ý làm tiếp danh sách căn hộ theo từng phần nhỏ.

### BlueMoon Modern — UI-4A.1: Danh sách căn hộ — 02/12/2026

- **READY_FOR_REVIEW** cho danh sách/bộ lọc/phân trang. Chi tiết căn hộ và redesign form thêm/sửa chưa nằm trong phần này; giữ form hiện có và kiểm tra vẫn mở/đóng được.
- `features/apartments/pages/ApartmentsPage.tsx`: PageHeader dùng chung, ba StatCard toàn tòa nhà, khối bộ lọc riêng, bảng có ngày chuyển vào từ household DTO, diện tích căn phải; mỗi dòng quản trị chỉ Chi tiết/Chỉnh sửa có chữ và icon. Select dùng chung cho tình trạng/sắp xếp/kích thước trang; ẩn phân trang khi loading/error/không có kết quả.
- Thêm `features/apartments/apartments-list.css` giới hạn style trong `.apartment-list-page`, không áp vào trang chi tiết. Chuyển style StatCard từ dashboard CSS sang `styles/foundation.css` vì đã có hai nơi dùng; giữ giao diện dashboard.
- Giữ API/query/validation tầng 1–30, định dạng ID/diện tích chuỗi, quyền RESIDENT chỉ đọc và hai thao tác dòng. KPI lấy `/apartments/statistics` độc lập bộ lọc; số kết quả bảng theo `totalElements` server, không lấy số dòng trang hiện tại làm tổng. Không đổi nghiệp vụ/API/DB hoặc cài dependency.
- Mở rộng `tests/layout-browser.mjs` với `APARTMENTS_ONLY=1`: fixture lọc/phân trang và chế độ loading/error để kiểm tra hành vi, không đưa fixture vào app.
- PASS mới trên bản cuối: build TypeScript + Vite (80 modules, Node portable 22.23.5), diff check; **56 assertions** trình duyệt gồm dashboard theo role, danh sách ADMIN/STAFF, hai thao tác mỗi dòng, tìm/lọc/sort/page size/page/query, tầng sai không gửi request, KPI không đổi theo một dòng lọc, loading/empty/error/retry, mở/đóng form cũ, layout ở bốn viewport, RESIDENT không có nút quản lý/KPI chung. Không lỗi browser, không API ghi.
- Ảnh mới `.local/apartments-modern-{1366,1920,768,390}.png`, đã xem 1366 và 390. Kết quả `.local/apartments-results.json`; Chrome riêng chạy ngoài sandbox và đóng sau kiểm tra, dùng Vite hiện có 5173.
- Chưa kiểm tra ghi form/backend MySQL thật, zoom trình duyệt thật hoặc Safari/Firefox; không nhận kiểm tra fixture thay nghiệm thu quyền server. Không commit/push, dừng để người dùng xem `/apartments`.

### UI-4A.1 — Sửa khung nút Chỉnh sửa — 02/12/2026

- Người dùng gửi ảnh chữ Chỉnh sửa tràn khung. Nguyên nhân: nút có chữ vẫn mang class icon-only `apartment-icon-action`, xung đột rule global rộng 42px theo thứ tự nạp CSS. Kiểm tra trước đó thiếu assertion nội dung nằm trong nút.
- Đổi riêng hai thao tác dòng sang `apartment-list-action`, dùng kích thước theo nội dung, không co flex và không co SVG. Không đổi hành vi hoặc trang chi tiết/form.
- Thêm assertion hình học cho nhãn/icon trong khung trên bốn viewport. PASS build 80 modules; **60 assertions trên dev 5173 và 60 trên bản production qua Vite preview 5176**. Đã xem ảnh 1920 mới, chữ/icon nằm trong nút. Trình duyệt và preview kiểm thử đã đóng; dev hiện có giữ nguyên. Không ghi DB/commit/push. READY_FOR_REVIEW cho bản sửa.
- Người dùng đã xác nhận bản sửa ổn và đồng ý làm tiếp riêng trang chi tiết căn hộ.

### BlueMoon Modern — UI-4A.2: Chi tiết căn hộ — 02/12/2026

- **READY_FOR_REVIEW**; chưa chuyển sang redesign form thêm/sửa hoặc hộ gia đình.
- Cập nhật `features/apartments/pages/ApartmentDetailPage.tsx`, thêm `features/apartments/apartment-detail.css` scoped theo `.apartment-detail-page`. PageHeader dùng chung, breadcrumb giữ query danh sách, trạng thái trung tính cho căn trống; đồng bộ thông tin căn, chủ hộ/liên hệ/nhân khẩu/ngày vào, trạng thái căn trống và bảng lịch sử. Grid tự xuống dòng trên tablet/mobile; không thay transport/API/DB hoặc nghiệp vụ.
- Giữ nút sửa, xem hộ, tiếp nhận căn trống, lịch sử và nhật ký theo canManage. RESIDENT không thấy thao tác quản trị, lịch sử hoặc liên kết trang quản trị hộ. Nội dung trợ giúp căn trống phân biệt theo quyền. Wizard/form cũ không redesign trong phần này, giữ initialApartmentId/code và cơ chế WorkspacePage.
- Mở rộng `tests/layout-browser.mjs` qua `APARTMENT_DETAIL_ONLY=1`: **PASS 79 assertions**, gồm các ca dashboard nền theo role, ADMIN/STAFF căn có hộ/căn trống, bảo toàn query, edit modal, tiếp nhận chọn sẵn/khóa căn và hủy trở lại detail, loading, 403 che dữ liệu, lịch sử rỗng/lỗi/retry độc lập; RESIDENT không gửi history/events và không có thao tác quản trị.
- Layout hai trạng thái căn tại 1366×768, 1920×1080, 768×1024, 390×844: không tràn ngang document/main, vùng cuộn đúng, header/sidebar cố định, cuộn đến cuối. Chrome riêng ngoài sandbox với fixture; không lỗi browser, không API ghi. Đóng Chrome sau test, giữ frontend 5173.
- Build PASS TypeScript + Vite (81 modules, Node portable 22.23.5), diff check PASS. Đã xem ảnh `.local/apartment-detail-modern-2-1366.png` và `.local/apartment-detail-modern-1-390.png`; kết quả `.local/apartment-detail-results.json`.
- Chưa kiểm tra ghi/sửa DB, tiếp nhận hoàn tất với backend thật, zoom thật hoặc Safari/Firefox; không nhận kiểm tra fixture là nghiệm thu quyền server. Dừng để người dùng xem, không commit/push.
- Người dùng đã xem/chấp nhận trang chi tiết và đồng ý làm tiếp form thêm/sửa căn hộ.

### BlueMoon Modern — UI-4A.3: Form thêm/sửa căn hộ — 02/12/2026

- **READY_FOR_REVIEW**. `features/apartments/components/ApartmentForm.tsx`: dùng ModalForm hiện có, phần giới thiệu ngắn, nhãn/hướng dẫn mã/tầng/diện tích, placeholder, note sửa thông tin và lỗi chung đồng bộ token. Thêm `features/apartments/apartment-form.css` scoped riêng cho form; modal 560px, hai cột desktop/một cột mobile, footer Hủy/Lưu rõ ràng. Giữ validation/payload/API/CSRF và ref chống submit trùng.
- Kiểm thử phát hiện Chrome gửi cancel không thể preventDefault trong một ca Escape khi busy; modal bị đóng dù pending. Sửa tối thiểu `components/ui/Modal.tsx`: `closedby=none` khi busy và chặn phím Escape khi đang gửi; khi rảnh dùng closerequest và cơ chế cancel/onClose hiện có. Không thay focus/scrollLock/modal native.
- `tests/layout-browser.mjs` thêm `APARTMENT_FORM_ONLY=1`, fixture POST/PUT chỉ bật rõ trong suite form, không chạm DB. Dùng phản hồi được giữ chủ động để kiểm tra pending, không dựa vào thời gian chờ ngẫu nhiên.
- PASS mới: **46 assertions form** (ba trường bắt buộc, lỗi/focus, validation tầng/diện tích, giữ draft khi lỗi field/lỗi chung, code trim/area chuỗi thập phân, CSRF, pending khóa nút/field và Escape, chống gửi trùng, thành công/PUT, ADMIN/STAFF, năm viewport). **98 assertions hồi quy dùng chung** với LAYOUT_DETAILS_ONLY=1: modal/form/nested dialog/wizard/menu/scroll/focus cùng dashboard nền. Không uncaught browser errors; mọi ghi đều fixture, không ghi dữ liệu thật.
- Build PASS TypeScript + Vite (82 modules, Node portable 22.23.5), diff check PASS. Đã xem ảnh mới `.local/apartment-form-modern-1366.png` và `.local/apartment-form-modern-390.png`; kết quả `.local/apartment-form-results.json`, `.local/layout-results-details.json`. Chrome riêng ngoài sandbox được đóng sau test, không thêm Vite/backend.
- Chưa kiểm tra submit với backend/MySQL thật, zoom thật hoặc Safari/Firefox. Không nhận các giới hạn này là đã nghiệm thu. Không commit/push; dừng để người dùng xem form trên `/apartments` hoặc trang chi tiết, chưa chuyển UI-4B.

### UI-4A.3 — Sửa khung form thay đổi khi di chuột — 02/12/2026

- Người dùng báo khung bên trong form sửa thay đổi khi chuột vào/ra modal. Đã tái hiện bằng di chuyển con trỏ thật qua CDP: chiều rộng input đổi từ 504 xuống 495px, trong khi dialog giữ nguyên 560px.
- Nguyên nhân chính: rule `*:hover` đặt scrollbar-color cụ thể, có specificity cao hơn reset `*` trong nhánh Chromium; khi hover kích hoạt scrollbar native thay cho webkit scrollbar 6px, gutter chiếm thêm 9px. Sửa reset thành `*, *:hover` trong `@supports selector(::-webkit-scrollbar)` để giữ một cơ chế scrollbar và độ rộng cố định.
- `apartment-form.css`: viền input không đổi theo hover; vẫn hiển thị focus và lỗi qua state riêng, không transition viền theo chuột. Không thay nút/API/validation.
- PASS mới: build 82 modules, diff check; **61 assertions form** gồm 15 ca di chuột qua các ô/heading và ra ngoài, so sánh màu/kích thước/outline/shadow trong form thêm, form lỗi và form sửa; **100 assertions hồi quy modal/menu/wizard/scroll** gồm kiểm tra width vùng cuộn không đổi theo hover. Chrome riêng với fixture không ghi DB, đã đóng sau test. READY_FOR_REVIEW cho bản sửa.

### UI-4A — Dropdown bộ lọc căn hộ — 02/12/2026

- Người dùng yêu cầu ô chọn đẹp/đồng bộ hơn dropdown hệ điều hành. **READY_FOR_REVIEW**; áp dụng trước cho Tình trạng ở, Sắp xếp và Mỗi trang trên danh sách căn hộ.
- Thêm `components/ui/DropdownSelect.tsx`, `components/ui/dropdown-select.css`; dùng combobox/listbox có nhãn, mục chọn xanh nhạt kèm tick, hover rõ, menu bo góc/shadow và mũi tên đổi hướng. Menu portal định vị theo trigger, tự mở trên/dưới và giới hạn chiều cao theo viewport; giữ vị trí khi scroll/resize.
- Giữ nguyên giá trị, query/filter/page size/API và quyền. Chưa thay select ở các trang khác hoặc modal/wizard, không thêm package. Hỗ trợ Arrow/Home/End, Enter/Space, Escape/Tab, gõ tìm mục tiếng Việt không dấu, bấm ngoài đóng và focus trigger sau chọn.
- PASS build TypeScript + Vite (84 modules, Node portable 22.23.5), diff check; **75 assertions** qua `APARTMENTS_ONLY=1`: hồi quy danh sách/role và chọn custom bằng click, End/Enter, Escape không đổi giá trị, Tab sang field sau, gõ nhiều ký tự, dấu tick, viewport bốn kích thước, bấm ngoài và menu page size mở lên khi sát đáy. Fixture không ghi DB, không browser errors.
- Đã xem ảnh desktop/mobile `.local/apartment-dropdown-modern-{1366,390}.png`; có thêm 1920/768. Kết quả `.local/apartments-results.json`. Chrome riêng ngoài sandbox được đóng sau test. Chưa test screen reader/touch thiết bị thật, Safari/Firefox hoặc zoom thật; không nhận viewport mobile là test thiết bị thật. Không commit/push.

### UI dùng chung — Đồng bộ dropdown toàn ứng dụng — 02/12/2026

- Người dùng yêu cầu áp dụng kiểu chọn mới trên tất cả trang, không giới hạn căn hộ. **READY_FOR_REVIEW** cho phần dropdown toàn app; không coi đây là đã redesign toàn bộ các trang nghiệp vụ còn lại.
- Chuyển các ô chọn ở UsersPage/UserEditor, HouseholdsPage/ChangeRepresentativeModal/HouseholdCreateModal, ResidentsPage/ResidentFormModal/OwnMemberModal/ResidenceRequestsPage và preview sang cùng DropdownSelect qua `components/ui/SelectControl.tsx`; cập nhật wrapper `Select.tsx`. Giữ option/value/onChange, ref focus, disabled, aria error/help và giá trị form. Chỉ select nội bộ ẩn còn tồn tại để giữ constraint validation required; mọi select hiển thị dùng component mới.
- `DropdownSelect.tsx` hỗ trợ nhãn ngoài/required/error/ref, option disabled và tên form; menu dùng Popover top layer, portal vào dialog hiện tại nếu có để không bị che/cắt hoặc inert. Không thêm package. Giữ Enter/Space/Arrow/Home/End/Escape/Tab/typeahead, pointer selection và đóng khi bấm ngoài.
- Hướng thống nhất: mũi tên đóng hướng xuống/mở hướng lên; menu mặc định mở xuống, chỉ mở lên khi chiều cao menu thực tế không đủ phía dưới và phía trên có chỗ hơn. Tính vị trí theo viewport, scroll và resize; chiều cao có giới hạn và cuộn riêng.
- Đổi ref đầu wizard sang HTMLButtonElement, cập nhật helper trong `tests/layout-browser.mjs` và `tests/intake-browser.tsx` theo control mới. Không sửa payload/validation nghiệp vụ/API/DB/route/quyền.
- PASS bản cuối: build 85 modules (TypeScript + Vite, Node portable 22.23.5), intake unit 6/6, format 6/6, **95 assertions dropdown toàn app**, **892 assertions layout/route đầy đủ**, **75 assertions danh sách căn hộ**. Suite dropdown chạy cả fixture intake với validation/draft/final submit, test native required validity, chọn bằng chuột trong dialog, Escape chỉ đóng menu, STAFF khóa vai trò, RESIDENT và viewport mobile. Không uncaught browser errors; mọi API qua fixture, không ghi DB thật.
- Bằng chứng `.local/selects-results.json`, `.local/layout-results.json`, `.local/apartments-results.json`; đã xem ảnh `.local/shared-dropdown-modal-{1366,390}.png`. Chrome riêng ngoài sandbox đã đóng sau test; tái sử dụng Vite 5173, không chạy thêm backend.
- Chưa kiểm tra screen reader, thiết bị touch thật, Safari/Firefox, zoom trình duyệt thật hoặc giao dịch backend/MySQL thật trong đợt dropdown. Không commit/push; dừng để người dùng xem các ô chọn trên các trang/modal/wizard.

### BlueMoon Modern — UI-4B.1: Danh sách hộ gia đình — 02/12/2026

- Người dùng yêu cầu làm tiếp sau khi thống nhất bước tiếp theo là danh sách hộ gia đình. **READY_FOR_REVIEW**; chưa làm trang chi tiết hoặc redesign các form vòng đời hộ.
- Sửa `frontend/src/features/households/pages/HouseholdsPage.tsx`, thêm `frontend/src/features/households/households-list.css`: PageHeader, nút tiếp nhận có icon, khối bộ lọc riêng, bố cục ba cột desktop/một cột mobile, bảng và thao tác dòng đồng bộ Modern. Giữ dropdown dùng chung.
- Hiển thị tổng `totalElements` theo bộ lọc từ server và ID hộ dạng hiển thị; không thêm KPI toàn hệ thống chưa có API (UI-B01 vẫn giữ). CCCD ở danh sách che hết trừ bốn số cuối. Thao tác sửa chỉ có ở hộ active; hộ đã đi vẫn có Chi tiết. Phân trang ẩn khi loading/error/rỗng; giữ query/API/validation/ownership/luồng tiếp nhận và sửa hiện có.
- Mở rộng `frontend/tests/layout-browser.mjs` với `HOUSEHOLDS_ONLY=1`, fixture 25 hộ để phân biệt tổng server và 20 dòng một trang, trạng thái active/lịch sử, query lọc/phân trang và các chế độ lỗi/loading.
- PASS build TypeScript + Vite cuối cùng (86 modules, Node portable 22.23.5), diff check; **58 assertions** trình duyệt: ADMIN/STAFF, tổng server, CCCD che, hộ lịch sử không có nút sửa, modal sửa cũ, tìm/lọc/sort/size/page, loading/error/retry/empty, createForApartmentId và hủy wizard, RESIDENT bị chặn; bốn viewport và nút không tràn chữ. Không uncaught browser errors, không API ghi.
- Đã xem `.local/households-modern-{1366,390}.png`, có thêm 1920/768; kết quả `.local/households-results.json`. Frontend 5173/backend 8080 lúc kiểm tra đã tắt nên dùng Vite tạm 5175 và Chrome riêng ngoài sandbox, fixture xử lý API; đã đóng cả hai sau chạy. Không khởi động backend hoặc migration.
- Chưa test API/MySQL thật, zoom thật, screen reader/touch thiết bị thật/Safari/Firefox trong đợt danh sách. Không commit/push. Dừng để người dùng xem; trang chi tiết hộ là phần tiếp theo.

### Tinh chỉnh danh sách hộ gia đình theo yêu cầu — 02/12/2026

- Thay thế bố cục UI-4B.1 phía trên: dùng ba StatCard chung, gộp tìm kiếm/lọc vào bảng, bỏ tiêu đề và mô tả trùng; giữ logo, tokens và phân quyền. Chỉ chỉnh trang danh sách, CSS riêng và kiểm thử liên quan.
- Thống kê lấy totalElements từ hai truy vấn API danh sách hiện có (active=true/false, size=1), bao gồm toàn bộ trang và lịch sử; theo từ khóa tìm kiếm, độc lập bộ lọc trạng thái của bảng. Không thay đổi backend/API/DB. Lỗi thống kê hiển thị thông báo và nút thử lại, không giả số 0.
- Bảng ưu tiên chủ hộ/avatar/điện thoại, căn hộ, số người, ngày vào/ra, trạng thái xanh lá/xám và Chi tiết. Bỏ ID, tài khoản, CCCD, tầng khỏi danh sách; tìm CCCD vẫn qua API. Chỉnh ngày vào/ghi chú vẫn có tại trang chi tiết với modal cũ, không đổi nghiệp vụ.
- PASS build TypeScript + Vite (86 modules, Node 22.23.5); PASS 79 assertions trình duyệt Chrome với fixture, không uncaught errors/không API ghi. Kiểm tra 1366, 1920, 768, 390px và viewport 1093x614, 911x512 tương đương không gian zoom 125–150%; chưa thử zoom trình duyệt thật. Đã xem ảnh desktop/mobile; sửa caption ẩn gây cuộn document trên mobile. Chỉ app-scroll cuộn nội dung, tiêu đề không bị header che khi ở đầu trang.
- Bằng chứng: frontend/.local/households-results.json và households-modern-{1366,1920,768,390,1093,911}.png. Chưa kiểm thử API/MySQL thật hoặc thiết bị touch/screen reader. READY_FOR_REVIEW; dừng phạm vi hộ gia đình, không triển khai giai đoạn kế tiếp.

### BlueMoon Modern — Chuẩn hóa danh sách A/B — 02/12/2026

- READY_FOR_REVIEW. Hoàn thành giai đoạn A và B theo yêu cầu đính kèm: chỉ áp dụng vào danh sách Căn hộ/Hộ gia đình, chưa chuyển các trang còn lại.
- Thêm components/ui/ListPageLayout.tsx xuất ListPageLayout, StatCardGroup, DataTableCard, FilterBar, SearchInput và RowActions; tái sử dụng PageHeader/StatCard/Table/Badge/PageState/Button/Input/DropdownSelect hiện có. Pagination thêm slot sizeControl tùy chọn, không đổi cách gọi của các trang cũ.
- components/ui/list-page.css tập trung token kích thước và CSS chỉ trong ui-list-page. Hai trang dùng toolbar trong DataTableCard, thống kê 100px, trường nhập 40px, action dòng 34px, bảng gọn, pagination một hàng. Bỏ CSS trùng; CSS feature chỉ giữ kích thước bảng/avatar/chi tiết nghiệp vụ. Không đổi logo/palette/shell toàn hệ thống, API/DB/quyền/quy tắc nghiệp vụ.
- Căn hộ vẫn ba số liệu API và hai thao tác Chi tiết/Chỉnh sửa; tiếp nhận chỉ ở chi tiết căn trống. Hộ vẫn ba thống kê totalElements qua toàn bộ trang và lịch sử, tìm CCCD nhưng không hiện thông tin nhạy cảm; sửa ngày vào/ghi chú giữ tại chi tiết.
- PASS build cuối Node 22.23.5, 88 modules; intake unit 6/6; format unit 6/6; diff check. Không có script lint trong package.json. Chrome: HOUSEHOLDS_ONLY 86, APARTMENTS_ONLY 83, APARTMENT_FORM_ONLY 64, APARTMENT_DETAIL_ONLY 87 assertions. Tất cả API trình duyệt được fixture chặn; không ghi DB thật. Đã kiểm tra form create/edit payload/CSRF/lỗi/submit trùng, điều hướng chi tiết và tiếp nhận căn trống.
- Kiểm tra 1920x1080, 1440x900, 1366x768, tablet/mobile và không gian zoom tương đương; title/toolbar/dòng đầu thấy ngay tại 1440x900, header cố định, chỉ app-scroll cuộn nội dung dọc, không overflow toàn trang. Đã xem ảnh 1440 của hai trang và mobile hộ. Bằng chứng frontend/.local/{apartments,households,apartment-form,apartment-detail}-results.json và ảnh *-modern-*.png. Chưa thử API/MySQL thật, zoom browser thật hoặc thiết bị/screen reader/Safari/Firefox.
- Cập nhật quy chuẩn vào docs/UI_DESIGN_SPEC.md. Không commit/push; dừng để người dùng nghiệm thu hai trang mẫu trước khi áp dụng rộng.

### Chuẩn hóa danh sách còn lại — Nhóm 1: Nhân khẩu — 02/12/2026

- Chuyển ResidentsPage sang ListPageLayout/PageHeader/DataTableCard/FilterBar/SearchInput/RowActions và Pagination.sizeControl. Giữ đầy đủ q/apartmentId/householdId/active/sort/page/size và modal thêm/sửa/rời hộ/lịch sử, khóa rời hộ riêng với HEAD. CCCD che bớt ở danh sách, giữ đầy đủ tại form theo quyền; không đổi API/DB/nghiệp vụ.
- Chỉ bổ sung grid toolbar nhiều bộ lọc và màu action nguy hiểm trong CSS chung, không tạo layout riêng. Không thêm KPI khi API không cung cấp.
- Build PASS 88 modules; LIST_GROUP=residents PASS 67 assertions Chrome fixture: query/phân trang/masking/HEAD/form/history/role, empty/error/retry/loading, viewport 1920/1440/1366/768/390, title và dòng đầu tại 1440, chỉ main cuộn. Kết quả frontend/.local/residents-list-results.json; ảnh residents-list-modern-*.png. Không ghi DB thật. Tiếp tục nhóm Tài khoản.

### Chuẩn hóa danh sách còn lại — Nhóm 2: Tài khoản — 02/12/2026

- UsersPage dùng chung PageHeader/ListPageLayout/DataTableCard/FilterBar/SearchInput/RowActions/Pagination.sizeControl; giữ các handler tìm/lọc/sort/page/size, thêm nút xóa bộ lọc cục bộ. Tài khoản khóa dùng Badge neutral; action khóa vẫn màu danger. Giữ nguyên editor và ConfirmDialog cho đổi vai trò/khóa/mở khóa, giới hạn STAFF và xử lý phiên riêng.
- Build PASS 88 modules; LIST_GROUP=users PASS 70 assertions Chrome fixture: total nhiều trang, tìm/lọc/clear/sort/phân trang, editor/confirm dialogs, STAFF không đổi role, trạng thái dữ liệu và năm viewport. Đã xem ảnh 1440; kết quả frontend/.local/users-list-results.json và ảnh users-list-modern-*.png. Không gọi API ghi hoặc thay đổi DB. Tiếp tục nhóm Yêu cầu.

### Chuẩn hóa danh sách còn lại — Nhóm 3: Xét duyệt yêu cầu — 02/12/2026

- ResidenceRequestsPage chuyển danh sách card lồng nhau sang DataTableCard/Table/Badge/RowActions; xem đầy đủ đề nghị và xét duyệt trong Modal có sẵn. Giữ dữ liệu đề nghị, lý do, ghi chú, Duyệt/Từ chối, yêu cầu lý do từ chối và chỉ xử lý PENDING; error giữ hộp thoại và nội dung. Không tạo tìm kiếm/lọc/KPI khi API quản trị chưa hỗ trợ.
- Pagination chung hỗ trợ thêm total không xác định với itemCount/hasNext, thể hiện khoảng dòng và số trang, không dựng tổng giả; giữ size=20 và điều kiện có trang sau của API cũ. Các nơi đã có total giữ hành vi hiện tại.
- Build PASS 88 modules; LIST_GROUP=requests PASS 61 assertions: 20+5 bản ghi, không lộ CCCD ở danh sách, chi tiết đủ dữ liệu, từ chối bắt buộc lý do, fixture lỗi giữ note, PUT review đúng payload, duyệt note tùy chọn, reload trạng thái, STAFF/RESIDENT, loading/error/retry/empty và năm viewport. API ghi được fixture xử lý hoàn toàn, không ghi DB. Bằng chứng frontend/.local/requests-list-results.json và requests-list-modern-*.png. Tiếp tục nhóm Yêu cầu của cư dân.

### Chuẩn hóa danh sách còn lại — Nhóm 4: Yêu cầu của cư dân — 02/12/2026

- MyRequestsPage dùng ListPageLayout/PageHeader/StatCardGroup/StatCard/DataTableCard/FilterBar/SelectControl/RowActions và Table/Badge/Pagination có sẵn. Số liệu tổng và từng trạng thái lấy statistics của API, không tính từ trang hiện tại; lọc trạng thái vẫn giữ query và reset trang. Chi tiết và ConfirmDialog hủy giữ nguyên, chỉ PENDING có thao tác hủy.
- StatCard chỉ bổ sung tone warning/danger bằng token hiện tại và grid dense dùng chung cho nhóm nhiều chỉ số. Không tạo hệ thống badge/table/modal mới; không đổi API, quyền hoặc nghiệp vụ.
- Build PASS 88 modules; LIST_GROUP=mine PASS 58 assertions Chrome fixture: tổng 25 qua nhiều trang, filter/reset, lý do từ chối/CCCD trong chi tiết, hủy lỗi giữ confirm, PUT cancel payload cũ, refresh count/status, quyền cư dân, shared state và năm viewport. Kết quả frontend/.local/mine-list-results.json, mine-list-modern-*.png. Đang chạy hồi quy chung sau bốn nhóm.

### Chuẩn hóa danh sách còn lại — Kết quả cuối — 02/12/2026

- READY_FOR_REVIEW cho bốn danh sách hiện có: Nhân khẩu, Quản lý tài khoản, Yêu cầu nhân khẩu quản trị, Yêu cầu của tôi. Đã triển khai theo từng nhóm, build/test và ghi nhận sau mỗi nhóm ở trên. Các trang tài chính/đăng ký cư trú độc lập chưa có module frontend nên không tạo mới; Dashboard/Hồ sơ/Chi tiết hộ vẫn giữ luồng hiện tại.
- Tận dụng bộ component đã hoàn thiện ở Căn hộ/Hộ gia đình, không tạo bản sao design system. Chỉ mở rộng Pagination cho API chưa có tổng, thêm hai tone StatCard và cấu hình grid/action CSS chung. Giữ nguyên schema, migration, API, routing, role guard, quyền và payload nghiệp vụ.
- Bản cuối: build TypeScript + Vite PASS (88 modules, Node portable 22.23.5), intake 6/6, format 6/6, diff check PASS. Không có script lint trong package.json.
- Kiểm thử nhóm bản cuối: Nhân khẩu 69, Tài khoản 72, Xét duyệt 62, Yêu cầu cư dân 60 assertions; hồi quy toàn ứng dụng PASS 892 assertions với layout-browser.mjs. Bao gồm 1920x1080/1440x900/1366x768/768x1024/390x844, toolbar 40px, action dòng 32–36px, nhìn thấy dòng đầu desktop, scroll/header, state loading/error/empty, filters/pages/role, modal và fixture write review/cancel. Không uncaught browser errors.
- Đã xem ảnh desktop/mobile; Nhân khẩu có hướng dẫn cuộn ngang chung khi bảng rộng để xem đầy đủ thao tác. Kết quả: frontend/.local/{residents,users,requests,mine}-list-results.json, layout-results.json và ảnh {residents,users,requests,mine}-list-modern-*.png. API ghi trong các bài kiểm thử đều được fixture xử lý, không ghi DB thật; chưa xác minh giao dịch MySQL thật, zoom browser thật hoặc touch/screen reader/Safari/Firefox.
- Đã cập nhật UI_DESIGN_SPEC.md và docs/TESTING.md. Không commit/push, không mở rộng sang module chưa triển khai.

### Cập nhật nghiệp vụ quản lý tài khoản v1.0 — 02/12/2026

- READY_FOR_REVIEW trong phạm vi quản lý tài khoản và kiểm thử liên quan. Người dùng xác nhận STAFF chỉ xem/quản lý cư dân như hiện tại; ADMIN xem/tìm/lọc đủ ba vai trò.
- Backend: POST /api/users chỉ ADMIN ở cả SecurityConfig và service (kiểm tra lại caller dưới khóa hiện có). DTO CreateUserRequest/ChangeUserRoleRequest dùng ManagementRoleOnly để chỉ nhận ADMIN/STAFF; service cũng kiểm tra độc lập khi gọi trực tiếp. Chặn chuyển đổi từ mọi RESIDENT (kể cả orphan/historical) sang quản trị/nhân viên và chặn mọi role đích RESIDENT. Giữ mặc định STAFF, bảo vệ ADMIN hoạt động cuối cùng, đồng bộ account_management_lock và auth_version/thu hồi phiên.
- Giữ guard HOUSEHOLD_STILL_RESIDING trước khóa. DTO quản lý tài khoản bổ sung residing suy ra từ hộ đang cư trú, không thêm cột DB. UI vô hiệu hóa Khóa khi residing; ẩn cấp tài khoản với STAFF, ẩn đổi vai trò với RESIDENT; form cấp/đổi vai trò chỉ Quản trị viên/Nhân viên, Việt hóa nhãn cả ba role và thêm chú thích cư dân được tạo qua tiếp nhận. Giữ editor liên hệ và ConfirmDialog hiện có.
- Rà soát chỉ đọc database ứng dụng: có 1 RESIDENT chưa liên kết household, đang active; 0 inactive. Báo cáo riêng tại .local/account-unlinked-residents.tsv (id/username/active). Không xóa, sửa hoặc tự gán hộ. Tài khoản chủ hộ cũ có thể không còn liên kết hiện tại nên cần đối chiếu lịch sử khi xử lý riêng.
- Không thay transaction tiếp nhận/đổi chủ hộ, schema/Flyway hoặc phần thanh toán. Thêm AccountHouseholdPolicyIntegrationTest dùng CCCD hợp lệ, kiểm tra ADMIN và STAFF tiếp nhận 3 người/3 MOVE_IN cùng tài khoản RESIDENT, không tạo pending requests; đổi chủ hộ vẫn tạo RESIDENT và thu hồi phiên cũ; chặn khóa hộ đang ở; lỗi sau khi lưu tài khoản/hộ rollback toàn bộ.
- PASS backend Maven verify và đóng gói jar với 42 tests: UserManagementIntegrationTest 20, AccountHouseholdPolicyIntegrationTest 3, AccountSessionFilterTest 1, AuthIntegrationTest 12, IntakeValidationTest 2, IntakeStepValidationTest 4. TestDatabaseGuard kiểm tra schema test tách DB ứng dụng. Có test payload RESIDENT giả mạo/API và service, STAFF cấp trực tiếp bị từ chối, orphan không bị chuyển role hoặc mất dữ liệu, last-admin và concurrent writes/session revoke. Log .local/account-policy-verify.log.
- PASS frontend build (89 modules), intake unit 6/6, format 6/6; Chrome LIST_GROUP=users PASS 79 và SELECTS_ONLY=1 PASS 96 assertions. Kiểm tra form chỉ có hai role, hint, disabled Khóa với hộ hiện tại, không có Đổi vai trò ở RESIDENT, STAFF không có Cấp tài khoản, POST/CSRF/validation và refresh danh sách. Browser mutations được fixture xử lý, không ghi DB thật. Đã xem ảnh form cấp tài khoản; ảnh/kết quả ở frontend/.local/account-policy-create-1440.png, users-list-results.json, selects-results.json. Không có script lint; diff check PASS.
- Phần chưa đạt được báo rõ: chạy lại HouseholdContactIntegrationTest (11) và HouseholdResidentIntegrationTest (9) vẫn có 20 failures do fixture tiếp nhận cũ thiếu/không đúng CCCD 12 chữ số theo validator đã có; log .local/account-legacy-regression.log. Chỉ cập nhật helper tạo tài khoản cư dân chưa liên kết trong test thành fixture legacy SQL, không mở lại API bị cấm. Không sửa validator/nghiệp vụ hộ để xử lý các fixture cũ; hồi quy tập trung hợp lệ phía trên đã PASS. Không tuyên bố toàn bộ backend suite PASS.
- Cập nhật BlueMoon_v1.0_Codex_Spec.md, docs/API.md, docs/TESTING.md. Không thêm migration/bảng/cột, không commit/push.

### BlueMoon Modern — Chuẩn hóa icon/nút thao tác — 02/12/2026

- READY_FOR_REVIEW. Rà soát frontend: trước đó chưa có thư viện icon, dùng SVG chức năng tự vẽ và ký tự mũi tên/dấu đóng/dấu hoàn thành. Thêm duy nhất lucide-react 1.86.0, tương thích React 19; chốt exact version ở package/lockfile và kiểm tra đủ 44 named export thực tế. Không thêm thư viện icon hoặc UI framework khác.
- Thêm AppIcon (registry ngữ nghĩa), ActionButton/IconButton và Tooltip/Popover dùng lại Button; kích thước và tone tập trung trong components/ui/icons.css. RowActions giữ component hiện có; không tạo DropdownMenu hoặc đặt lại mật khẩu mới. Tài khoản dùng nút icon 36x36, Pencil/ShieldCheck/LockKeyhole/LockKeyholeOpen, tooltip và aria-label; màu xanh/tím/đỏ/xanh lá đúng tác vụ. Điều kiện ADMIN/STAFF/RESIDENT và guard residing được giữ nguyên.
- Thống nhất sidebar 20px, button/table 18px, StatCard 24px, stroke 1.8, gap/radius 8px và hover 150ms. Tooltip có keyboard/focus/Escape, disabled reason, Popover top layer theo viewport và đúng dialog; giữ aria-describedby có sẵn. Logo Moon và minh họa kiến trúc dashboard giữ nguyên SVG, mọi icon chức năng khác dùng Lucide. Adapter ApartmentIcon chỉ export sang registry chung.
- Áp dụng icon đúng nghĩa cho sidebar/header, search/dropdown, modal/pagination, dashboard, căn hộ, hộ/thành viên, tài khoản, hồ sơ/mật khẩu, yêu cầu, wizard và history/compare. Ký tự arrow/check của wizard đã thay bằng Lucide; cập nhật selector test theo nhãn chữ còn lại. Không thay handler, URL, payload, validation, API, DB, role hoặc quy tắc nghiệp vụ.
- PASS build cuối TypeScript + Vite (2276 modules được transform vì package Lucide, bundle tree-shaken), intake unit 6/6, format 6/6 và diff check. Không có lint script. Chrome: 892 assertions hồi quy toàn app, 98 icon+tài khoản, 69 Nhân khẩu, 62 Xét duyệt, 60 Yêu cầu của tôi, 96 dropdown toàn app. Rà lại row action 36px qua suite riêng sau chỉnh line-height dùng chung; không uncaught browser errors.
- Kiểm tra 1920/1440/1366/768/390, responsive/scroll/header, focus và disabled/tooltip không bị bảng/dialog cắt. Đã xem ảnh desktop/mobile tài khoản và icons-account-tooltip-1440.png. Bằng chứng frontend/.local/{layout,users-list,residents-list,requests-list,mine-list,selects}-results.json và ảnh *-modern-*.png. API browser được fixture chặn, không ghi dữ liệu thật; không chạy backend/DB tests trong đợt chỉ đổi icon. Chưa kiểm tra thiết bị touch, screen reader, Safari/Firefox hoặc zoom browser thật.
- Quy chuẩn và bảng ánh xạ đầy đủ tại docs/UI_DESIGN_SPEC.md; danh sách file thay đổi theo nhóm và kết quả tại docs/TESTING.md. Không commit/push, không mở module nghiệp vụ mới.
## Cập nhật 11/12/2026 — Khoản phí khi tạo đợt thu

Đã thêm chỉnh sửa đơn giá mặc định cho khoản phí cố định trong danh mục (có thể xóa giá bằng ô trống). Backend lưu giá và kiểm tra giới hạn/số dương, không cập nhật đơn giá các đợt thu hiện có; Điện–Nước giữ biểu giá bậc thang.

Danh sách đợt thu: gộp xem/chỉnh sửa và chỉnh sửa thời gian thành một nút mở trang chi tiết, nơi có các thao tác chỉnh sửa. Bỏ bốn cột đơn giá khỏi bảng danh sách; xem giá tại trang chi tiết. Cố định cột thao tác bên phải, các nút trên cùng một dòng và tăng khoảng trống tên đợt để không bị khuất thao tác.

Đã bỏ danh sách phí khỏi form tạo. Backend tự thêm các khoản phí cố định đang sử dụng, lấy giá mặc định, cho sửa/xóa tại bảng chi tiết. Khoản thiếu giá hiện “Chưa nhập giá”, chặn bắt đầu thu đến khi nhập đủ hoặc xóa. Migration V40 cho phép giá NULL trong bản nháp; không đổi dữ liệu đợt cũ. Giữ luồng Điện–Nước bậc thang. Kiểm chứng chi tiết trong TESTING.md.
