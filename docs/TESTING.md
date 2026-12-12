# Kiểm thử BlueMoon

## Phase 16 — kiểm chứng và giới hạn (07/12/2026)

**Kết quả hiện tại: Phase 16 chưa thể nghiệm thu hoàn tất.** Mã có chốt cấu hình `prod` và hướng dẫn triển khai trong README; chưa có máy chủ, chứng thư TLS, reverse proxy, secret production hoặc provider thanh toán thật để triển khai/kiểm thử trên môi trường thật.

**Đã chạy trên MySQL 8.4.13 cục bộ, không dùng H2:** `scripts/backend.ps1 -Task build` hoàn tất Maven verify và đóng gói JAR: **297 test, 0 failure, 0 error, 0 skip**. Bật đủ 11 migration test opt-in bằng 21 schema `_test` riêng, gồm cài mới/baseline và nâng cấp fixture có dữ liệu; không dùng database ứng dụng. Đã sửa fixture phiếu thu để có invoice/campaign nguồn và cập nhật kiểm tra baseline B32, endpoint start thu thật cùng chốt profile production. Log `.local/phase16-backend-verify-final.log`; focused suite sau các sửa đổi **36/36 PASS** ở `.local/phase16-focused.log`.

**Frontend:** production build và ESLint qua; unit tests định dạng 6/6, tiếp nhận 6/6, giá kỳ thu 4/4. Build vẫn có cảnh báo bundle JavaScript chính khoảng 535 kB, trên ngưỡng 500 kB.

**Backup/restore:** tạo dump từ schema kiểm thử `bluemoon_test` tại `.local/phase16/bluemoon_test-backup.sql`, restore vào schema mới riêng; 28 bảng khớp tên, số dòng của Flyway history/users/apartments/households/invoices/receipts/donation campaigns khớp và `mysqlcheck` báo tất cả bảng OK. Đây là kiểm chứng trên dữ liệu thử, không thay thế diễn tập khôi phục production. Launcher `-CheckOnly` cũng xác nhận database ứng dụng `bluemoon_invoice_demo` đang ở V32 như code, không chạy migration trong Phase 16.

**Chưa chạy:** kiểm thử trình duyệt thực tế ba role/keyboard/responsive/loading-error-empty (không có Chrome cục bộ trong môi trường này và phiên browser không kết nối được); full kịch bản UI xuyên suốt; triển khai HTTPS/proxy; giao dịch SePay/VietQR thật. `QR_PAYMENT_MODE=mock` chỉ dành cho dev. Phase 15 còn P15.03–P15.05 chưa triển khai, và T27 trong spec yêu cầu tính/trả tiền thừa mặt mà luồng cashier hiện chỉ thu đúng tổng hóa đơn; đây là các điểm chặn nghiệm thu v1.0.

## Cấu hình tích hợp Admin (05/12/2026)

Đã chạy `scripts/backend.ps1 -Task test -TestClass IntegrationSettingsTest,IntegrationSettingsSecurityTest,CollectionPaymentEmailTest`: **9/9 PASS**, không bỏ qua. Kiểm tra lưu/đọc lại cấu hình mã hóa, response không chứa bí mật, để trống giữ secret cũ, từ chối dữ liệu sai, SMTP dùng credential mới, VietQR dùng tài khoản mới không restart; endpoint trả 401 với anonymous, 403 với STAFF/RESIDENT và ADMIN thiếu CSRF; ADMIN đọc/lưu được. Các kiểm tra email cũ về after-commit/rollback, nội dung và log vẫn qua. Không cần database trong nhóm test này.

Frontend TypeScript/Vite build và ESLint đã qua; Vite còn cảnh báo bundle chính >500 kB. Chưa kiểm thử trình duyệt, chưa gửi email Gmail hay gọi SePay thật, chưa chạy full suite/Maven verify. Không restart backend hoặc sửa database ứng dụng.

## Task 11 — thống kê hóa đơn P15.02 (04/12/2026)

**Đã chạy:** backend compile (không verify) và frontend TypeScript + Vite build qua; log `.local/task11-backend-build.log`, `.local/task11-frontend-build.log`. Frontend còn warning bundle chính >500 kB. Chỉ chạy `-Dtest=InvoiceStatisticsEssentialTest test`: **3/3 qua, 0 skip**, `.local/task11-essential.log`, schema riêng `bluemoon_issuance_20261204184306_test`, có TestDatabaseGuard và transaction rollback fixture.

Test thiết yếu kiểm tra: 3 invoice với 2 dòng phí/invoice vẫn tổng hợp đúng một lần, phải thu 1.920.000/PAID 400.000/UNPAID 1.520.000/quá hạn 960.000, counts 3/1/2/1, tỷ lệ tổng 20,83% (không trung bình tỷ lệ đợt); đợt được chọn có tổng 1.360.000, tỷ lệ 29,41%; đợt rỗng/mẫu số 0 trả 0 và 0,00%, tổng lớn giữ string chính xác; anonymous 401, RESIDENT 403 cả khi chọn đợt, ADMIN/STAFF 200, service cũng chặn resident. PAID trong test là fixture trạng thái invoice ở DB test, không phải bản ghi giao dịch/phiếu thu và không chứng minh tiền thật hoặc Phase 12 đã hoạt động.

**Không chạy:** full test, Maven verify, suite Task 01–10, browser automation, frontend tests hoặc nghiệm thu UI thật. Không start backend vào DB ứng dụng, không migrate/repair DB ứng dụng. Không tạo thanh toán mẫu trong ứng dụng. Phase 12 chưa có module thực nhận/callback/đối soát để kiểm chứng; thống kê hiện dựa trên total_amount và PAID/UNPAID của invoice, không paid_at hoặc giao dịch chờ.

**Màn hình:** `/invoice-statistics`, ADMIN/STAFF → Quản lý thu phí → Thống kê thu phí. Dùng môi trường API Task 11 đã được chuẩn bị riêng. Chức năng chưa nghiệm thu trên trình duyệt.

| Checklist thủ công | Kết quả mong đợi |
| --- | --- |
| ADMIN/STAFF mở tất cả đợt | 4 thẻ có tiền/count từ API, bảng đủ đợt kể cả CLOSED/đợt rỗng, cùng phạm vi với tổng quan; không dữ liệu giả hoặc số 0 khi API đang lỗi |
| Chọn một đợt và reload | URL feePeriodId được giữ; tổng quan/biểu đồ/bảng chỉ đợt đó; bỏ chọn tổng hợp tất cả |
| Dataset invoice hợp lệ đã biết tiền/trạng thái | Phải thu = đã thu + chưa thu; quá hạn nằm trong chưa thu. Ví dụ PAID=400000, UNPAID=560000+960000 và chỉ dòng 960000 quá hạn → tổng1920000, rate20,83%, counts3/1/2/1 |
| Chọn đợt chưa có invoice hoặc chưa có đợt nào | 0 tiền/count/rate0,00%, không NaN/Infinity, có thông báo chưa có phải thu, không vẽ thanh 100% giả |
| Hạn hôm qua/hôm nay/ngày mai/NULL, PAID hạn cũ | Chỉ UNPAID hạn trước ngày Việt Nam hiện tại là quá hạn; đúng ngày hạn, NULL và PAID không quá hạn |
| Invoice có nhiều dòng phí; đổi đơn giá/diện tích nguồn | Tổng không nhân theo số dòng, giữ total_amount đã phát hành; không đổi vì giá hiện tại |
| Bấm thẻ Phải thu/Đã thu/Chưa thu/Quá hạn và icon mắt từng đợt | Mở danh sách /invoices với feePeriodId/status/overdue tương ứng; số liệu hóa đơn phù hợp phạm vi và ngày asOfDate |
| So sánh tỷ lệ nhiều đợt quy mô khác nhau | Tỷ lệ chung = tổng PAID/tổng tất cả ×100, HALF_UP 2 chữ số; không trung bình phần trăm từng đợt; thanh biểu đồ tương ứng, tiền hiển thị chính xác từ chuỗi |
| RESIDENT/khách vào URL/API thống kê | Không menu quản lý; route/API bị chặn, không lộ tổng chung cư |
| API chậm/lỗi, bộ lọc lỗi, dữ liệu lớn, desktop/mobile | Loading/error/thử lại rõ ràng, không giữ KPI cũ khi đổi đợt; tiền lớn xuống dòng, bảng cuộn ngang trong vùng riêng; không sửa Dashboard |
| Khi Phase 12 có dữ liệu thực | Đối chiếu PAID với phiếu thu hợp lệ/tiền thực nhận: pending, thiếu/thừa hoặc ngoại lệ chưa xác nhận không làm tăng paidAmount; thanh toán ở ngày khác vẫn thuộc kỳ invoice, không lẫn dòng tiền theo ngày |

Chuẩn bị các ca PAID thực bằng Phase 12 khi thành viên 2 triển khai; trước đó chỉ kiểm tra UNPAID/rỗng thật và dùng fixture kiểm thử riêng cho công thức. Không đánh dấu đã kiểm chứng tiền thu thật từ fixture PAID. Không có migration/bảng tổng hợp, đóng góp/cư trú hoặc nghiệp vụ thu tiền mới. Dừng Task 11, không commit/push.

## Task 10 — rà soát/bàn giao Phase 11, chưa nghiệm thu (04/12/2026)

**Phạm vi rà soát mã:** migration/baseline V24/V25; entities/DTO/repos invoice/item; resolver lịch sử; calculator; issuance; BillingContext/pricing/timing/collection/notification; API và session/security scope; frontend đợt thu, danh sách/chi tiết quản trị/cư dân, filter/badge/format/icon/tooltip và route/sidebar; đặc tả NV11/NV12, tiến độ và bằng chứng Task 01–09. Đây là rà soát mã/hợp đồng, không phải chạy lại luồng nghiệp vụ thực tế.

**Lỗi đã sửa:** totalAmount của API bắt đầu thu từng là JSON number, có thể mất chính xác VND qua JSON.parse khi >Number.MAX_SAFE_INTEGER và formatter hiển thị “—”. Đã serialize chuỗi decimal bằng annotation DTO, đồng bộ type frontend và hai fixture/assertion cũ. Không thay tính tiền, phân quyền, transaction hoặc thứ tự khóa. Mã phát hành vẫn HALF_UP từng dòng, tổng bằng tổng dòng; UNIQUE căn/đợt, cutoff cố định, snapshot, rollback và scope SQL được giữ nguyên.

**Chỉ kiểm tra cần thiết trong Task 10:**

- Backend compile (`-DskipTests compile`): qua, `.local/task10-backend-build.log`.
- Chỉ `-Dtest=StartFeePeriodMoneyContractTest test`: **2/2 qua**, không Spring context/datasource/migration. Kiểm tra tổng 25 chữ số còn nguyên chuỗi và 0/960000 dùng cùng hợp đồng. Log `.local/task10-money-contract.log`.
- Frontend build TypeScript + Vite: qua, `.local/task10-frontend-build.log`; còn warning bundle chính >500 kB.
- SELECT metadata/history/aggregate của DB ứng dụng: V24, 0 migration thất bại, 24 checksum CRC32 khớp nguồn, thiếu V25 và hai bảng start result/notification. Có 1 đợt, 0 hóa đơn/0 dòng, nên các kiểm tra mismatch trả 0 không chứng minh luồng phát hành thật đã đúng. Artifact `.local/task10-db-audit.json`, `.local/task10-db-data-check.log`. Không chạy Flyway hoặc start backend; không ghi DB ứng dụng.

Không chạy full test, Maven verify, các suite cũ Task 01–09, MySQL transaction/concurrency suites, browser automation hoặc nghiệm thu UI thật. Số test 80/80, 6/6 và các ảnh ở phần Task cũ chỉ là bằng chứng lịch sử; các fixture/assertion cập nhật hợp đồng string không được chạy lại trong Task 10.

**Kết quả rà soát giao diện qua mã:** giữ layout hiện có; phí/giá sau bắt đầu khóa có tooltip, expectedEndDate còn chỉnh khi OPEN; không thấy thao tác tạo/sửa/xóa invoice hoặc nút thanh toán giả. Admin và cư dân dùng chung badge, tiền VND nguyên đồng và giá decimal string; overdue từ backend. Cư dân mặc định UNPAID, lọc đợt chỉ qua hóa đơn của mình; không gọi API quản trị. Mã không chứng minh layout thực tế ở mọi viewport: vẫn cần checklist dưới. Notification chỉ lưu IN_APP, không có màn hình hộp thư cư dân.

### Chuẩn bị dữ liệu thủ công trên DB thử V25

Không dùng DB ứng dụng chưa được nâng. Người phụ trách chuẩn bị môi trường riêng, backend/frontend cùng phiên bản và seed/nhập dữ liệu có kiểm soát; Task 10 không tự tạo/chỉnh dữ liệu để nghiệm thu. Dùng hai browser profile/ẩn danh riêng khi thử ADMIN và STAFF đồng thời để không chia sẻ cookie.

| Dữ liệu | Cách chuẩn bị/điều kiện |
| --- | --- |
| Tài khoản | ADMIN, STAFF; RESIDENT A chịu phí; RESIDENT B kế nhiệm; RESIDENT C không liên quan. Giữ A active cho ca xem lịch sử; ca khóa A thực hiện riêng và khôi phục theo quy trình thử |
| Căn A | 80.00 m², hộ A và HEAD/account/lịch sử tiếp nhận đầy đủ, chuyển vào trước ngày bắt đầu thật ít nhất 1 ngày, không đổi hộ/HEAD cùng ngày chốt trong ca thành công |
| Căn trống | Không có hộ hiệu lực tại cutoff; có thể thêm hộ đến sau trong fixture lịch sử riêng để thử không phát sinh bổ sung |
| Đợt chuẩn | OPEN, SERVICE 5000.00 và MANAGEMENT 7000.00 đều áp dụng/active; dueDate và expectedEndDate hợp lệ, đủ để bắt đầu ở ngày chạy thực tế |
| Đợt lỗi riêng | Thiếu MANAGEMENT hoặc đã CLOSED; căn có area=0.01 và giá 0.01 để amount làm tròn về 0; không sửa schema hoặc phá dữ liệu chính |
| Lịch sử khó | Fixture test có chuyển vào/ra/HEAD đúng ngày cutoff, hoặc lịch sử chồng lấn/thiếu snapshot; cần người chuẩn bị test riêng, không sửa ngày giả trên dữ liệu đang dùng |
| Tiền/quá hạn | Fixture 1 m² và giá 1.49/1.50/1.51; hóa đơn UNPAID hạn hôm qua/hôm nay/ngày mai, PAID hạn cũ. PAID là fixture riêng cho tra cứu, không tạo nút cập nhật trạng thái thủ công |

### Checklist nghiệm thu theo luồng — tất cả đang chờ thực hiện

| Luồng | Thao tác và kết quả mong đợi |
| --- | --- |
| 1. Tạo/cấu hình | ADMIN/STAFF tạo đợt, chọn hai phí/giá; thiếu khoản bắt buộc hoặc ngày thì không bắt đầu được. RESIDENT không thấy/truy cập API quản trị |
| 2. Bắt đầu chuẩn | Xác nhận trên /fee-periods hoặc chi tiết; response 1 invoice cho A, căn trống được bỏ qua, totalAmount="960000"; invoices có 400000/560000, UNPAID, người/thời điểm phát hành, hộ/tài khoản A, cutoff cố định |
| 3. Thông báo | Đối chiếu read-only trong DB thử payment_notifications: một dòng/invoice, recipient là responsible_user_id A, đúng mã/đợt/tiền/hạn. Không giả định đã có hộp thư hoặc email/push |
| 4. Retry/đồng thời | Double click, retry POST và hai profile gọi start cùng đợt; một batch/kết quả ban đầu, cutoff/issuedAt/snapshot không đổi, UNIQUE không tạo thêm invoice/items/notification. Mất response không hiện thành công giả; GET đối chiếu trước retry |
| 5. Race sửa giá | Hai profile sửa giá/bắt đầu: sửa thắng thì dùng giá mới đồng nhất; bắt đầu thắng thì chỉnh giá bị chặn. Không có invoice tổng từ hai phiên bản giá |
| 6. Khóa/thời gian/đóng | Sau start không thêm/xóa phí/sửa giá/hạn; vẫn lưu expectedEndDate khi OPEN và có audit. CLOSED không start/phát hành thêm, vẫn tra cứu invoice UNPAID cũ |
| 7. Rollback | Căn phía sau bị amount=0 hoặc snapshot không hợp lệ: không lưu một phần invoice/items/notification/start receipt/mốc start/khóa giá. Lỗi ghi notification chỉ giả lập trong môi trường test đã được chuẩn bị; lỗi phải rollback toàn bộ, sửa nguyên nhân rồi thử lại |
| 8. Số tiền/snapshot | 80 m² →960000; 1.49→1, 1.50→2, 1.51→2, cộng từng dòng đã làm tròn. Thay nguồn tên/mã/diện tích/phí sau phát hành không đổi invoice cũ. Tổng lớn trả chuỗi chính xác trên cả start và GET |
| 9. Ngày chốt mơ hồ | Fixture chuyển hộ/HEAD cùng ngày start trả INVOICE_CUTOFF_TIME_AMBIGUOUS, rollback toàn bộ, không tự chọn theo ID/recorded_at/00:00; không sửa ngày để ép qua lỗi |
| 10. Quyền hóa đơn | ADMIN/STAFF tra cứu; A thấy invoice của A, B cùng hộ/căn không thấy invoice cũ; C list/count rỗng và detail/items 404. Đổi q/filter/URL không mở scope. A bị khóa/hết phiên thì 401, không chuyển quyền sang B |
| 11. Tra cứu/quá hạn | /invoices và /my-invoices: tìm snapshot, filter đợt/status/quá hạn, phân trang không trùng với nhiều dòng; chỉ UNPAID/PAID. Chỉ UNPAID có dueDate trước ngày Việt Nam hiện tại là quá hạn, không quá hạn đúng ngày hạn; PAID không quá hạn |
| 12. UI/mobile | 1440/768/390 px: mã dài/giá lẻ/tổng lớn không đè nhau; icon mắt/quay lại/khóa có tooltip và dùng bàn phím; loading/trống/lỗi/thử lại rõ ràng. Cư dân không có menu/nút quản trị, không nút tiền mặt/QR/phiếu thu giả |
| 13. Bàn giao Phase 12 | Đối chiếu DTO/string ID/tiền, khóa/scoping và snapshot; xác nhận thành viên 2 nhận yêu cầu thu đủ 100% một lần, UNIQUE phiếu thu/invoice, amount bằng total, PAID cùng transaction; chưa gọi hay kiểm thử API thanh toán vì chưa triển khai |

**Tồn đọng cần chốt:** quy tắc DATE cùng ngày chốt; batch toàn căn trống hiện có thể start/khóa giá với 0 invoice (cần xác nhận so với câu “hóa đơn đầu tiên thành công”); đợt legacy thiếu cutoff/kết quả hoàn tất phải đối chiếu riêng; ai/kênh thu invoice cũ khi tài khoản chịu phí đã khóa; chưa UI/API hộp thư; lọc đợt cư dân cần nhiều GET nếu lịch sử lớn; chưa đo tải hoặc query count thực tế; bundle warning. Các mục này và thiếu nghiệm thu thực tế ngăn đánh dấu hoàn tất Phase 11. Dừng Task 10, không Task 11, không commit/push.

## Task 09 — hóa đơn cư dân, chỉ build (04/12/2026)

**Đã chạy:** frontend production build (`tsc -b`, `vite build`), exit 0; log `.local/task09-build.log`. Còn warning bundle chính >500 kB. **Không chạy** lint, test tự động, browser automation, full test, backend/MySQL/migration tests hoặc Maven verify. Không sửa backend hoặc migrate/repair DB ứng dụng. Chức năng chờ chủ dự án kiểm tra trực tiếp trên trình duyệt.

Màn hình **`/my-invoices`** và **`/my-invoices/{id}`**, sidebar Hóa đơn → Hóa đơn của tôi, chỉ RESIDENT. API vẫn GET /api/invoices và /api/invoices/{id}; backend Task 07 kiểm tra responsible_user_id, không chọn tài khoản/hộ/căn từ client. Bộ lọc đợt được gom từ các trang hóa đơn thuộc chính tài khoản (không lọc status/q), không gọi API quản trị /fee-periods và không dùng cache toàn cục. Với lịch sử lớn, tải bộ lọc cần nhiều GET phân trang; chưa bổ sung endpoint metadata hoặc sửa backend trong Task 09.

Mặc định status=UNPAID để ưu tiên nghĩa vụ chưa trả; lựa chọn Tất cả lưu `status=ALL` ở URL frontend nhưng không gửi status đó tới backend, PAID gửi status=PAID. Xóa bộ lọc trở về UNPAID. Danh sách sắp issuedAt,desc trong từng bộ lọc; không trộn/sắp xếp lại riêng các trang sau khi nhận API. Mọi số tiền lấy từ response, không tính lại trên frontend. Các trang hóa đơn cư dân được remount theo ID tài khoản để xóa dữ liệu/filter options của phiên trước khi chuyển tài khoản.

| Checklist thủ công | Kết quả mong đợi |
| --- | --- |
| Đăng nhập RESIDENT, mở menu Hóa đơn của tôi | Danh sách thẻ chỉ hóa đơn của tài khoản; không có nút/đường dẫn quản trị, thống kê hoặc thanh toán |
| Mở lần đầu, chọn Tất cả/Đã thanh toán, Xóa bộ lọc | Mặc định chỉ UNPAID; Tất cả gồm PAID/UNPAID của mình, PAID chỉ đã trả, Xóa trở về UNPAID; API không nhận status=ALL |
| Tìm mã hóa đơn/mã căn/tên chủ hộ, lọc đợt và đổi trang/size | Bộ lọc kết hợp phía backend, reset page khi đổi điều kiện; bộ lọc đợt chỉ có đợt trên hóa đơn của mình, đủ cả hóa đơn đã trả; không request /fee-periods |
| Hóa đơn quá hạn/chưa trả/đã trả | Badge đỏ Quá hạn, vàng Chưa thanh toán, xanh Đã thanh toán; dùng overdue từ backend, không tạo status OVERDUE |
| Mở chi tiết và quay lại, reload | Giữ query/phân trang; có mã/đợt/căn/chủ hộ/hạn và đầy đủ dòng snapshot, tổng tiền nổi bật; không thay bằng dữ liệu cư dân hiện tại |
| Đối chiếu căn 80 m², giá 5.000 và 7.000 | Số lượng 80 m², đơn giá 5.000/7.000 đ/m²/tháng, thành tiền 400.000/560.000 đ, tổng 960.000 đ; giá có lẻ và tiền lớn vẫn giữ định dạng Task 08 |
| Chủ hộ mới cùng hộ/căn nhập ID hóa đơn chủ hộ cũ ở URL | Backend trả 404, UI chỉ thông báo không tìm thấy/không có quyền; không hiển thị snapshot cũ hoặc dùng hóa đơn khác thay thế |
| Sửa query userId/householdId/apartmentId để tìm hóa đơn người khác | Trang không gửi các tham số xác định người chịu phí; quyền vẫn do backend giới hạn theo phiên; tổng/count không lộ dữ liệu ngoài quyền |
| Đăng xuất rồi đăng nhập chủ hộ khác | Không giữ hóa đơn hoặc danh sách đợt của tài khoản trước; request đang tải bị hủy/không cập nhật state cũ |
| Mất mạng, API chậm, chưa có hóa đơn hoặc chưa có UNPAID | Loading/empty/error rõ ràng, lỗi có Thử lại; empty UNPAID hướng dẫn chọn Tất cả, không hiện dữ liệu mẫu hoặc kết quả thành công giả |
| Điện thoại/desktop, mã hóa đơn dài | Thẻ co theo màn hình, thông tin xuống dòng; bảng chi tiết cuộn trong vùng riêng; icon mắt/quay lại có tooltip |
| RESIDENT mở /invoices hoặc ADMIN/STAFF mở /my-invoices | Route theo vai trò chặn trang không phù hợp; khách về đăng nhập |
| Kiểm tra vùng tổng tiền | Không có nút tiền mặt/QR/phiếu thu hoặc thanh toán giả; vị trí Phase 12 mới chỉ được chuẩn bị trong code |

Dừng Task 09; chưa triển khai Task 10 hoặc thanh toán Phase 12, không commit/push.

## Task 08 — giao diện hóa đơn quản lý, chỉ build (04/12/2026)

**Đã chạy:** frontend production build (`tsc -b` rồi `vite build`), exit 0; log `.local/task08-build.log`. Vite còn cảnh báo bundle chính >500 kB. **Không chạy** lint, test tự động, browser automation, backend/MySQL/migration tests, full test hoặc Maven verify. Không thay backend, không migrate/repair DB ứng dụng. Chức năng chưa được nghiệm thu trên trình duyệt; phần dưới là checklist để chủ dự án thực hiện trực tiếp.

Màn hình: **`/invoices`** (sidebar Quản lý thu phí → Hóa đơn), **`/invoices/{id}`**. Chỉ ADMIN/STAFF; cần backend có API Task 07 và dữ liệu hóa đơn hợp lệ trên môi trường đã được chuẩn bị. Không tự tạo dữ liệu mẫu hoặc tự nâng DB ứng dụng trong Task 08.

| Thao tác thủ công | Kết quả mong đợi |
| --- | --- |
| Đăng nhập ADMIN hoặc STAFF, mở Hóa đơn | Danh sách có mã hóa đơn, mã căn snapshot, chủ hộ chịu trách nhiệm snapshot, đợt, tổng tiền, hạn và badge; không có nút tạo/sửa/xóa/phát hành/thu tiền |
| Tìm bằng mã hóa đơn, căn hộ, tên chủ hộ lịch sử | GET /api/invoices có q đúng, kết quả theo snapshot; Enter và nút Tìm kiếm cùng hoạt động |
| Lọc đợt, UNPAID/PAID, quá hạn/không quá hạn; xóa bộ lọc | Query đúng feePeriodId/status/overdue, quay về trang đầu; dropdown đợt lấy đủ các trang API, không chỉ 100 đợt đầu; lỗi tải đợt có thử lại |
| Hóa đơn UNPAID chưa quá hạn, PAID, UNPAID quá hạn | Badge vàng Chưa thanh toán, xanh Đã thanh toán, đỏ Quá hạn; không gửi status=OVERDUE hoặc suy ngày trên frontend |
| Chuyển trang và đổi 10/20/50 bản ghi | GET phân trang tương ứng, tổng số lấy từ API; không hiển thị dữ liệu cũ khi đang tải/lỗi |
| Xem chi tiết bằng icon mắt, hover/Tab, quay lại | Tooltip đúng, route /invoices/{id}; quay lại giữ tìm kiếm/bộ lọc/trang, reload giữ query |
| Chi tiết hóa đơn 80 m², đơn giá 5.000 và 7.000 | Snapshot đúng; số lượng 80 m² mỗi dòng, giá 5.000 đ/m²/tháng và 7.000 đ/m²/tháng; thành tiền 400.000 đ/560.000 đ, tổng 960.000 đ nổi bật, không tính lại số tiền ở frontend |
| Đổi mã căn/tên chủ hộ/tên phí ở dữ liệu nguồn sau phát hành | Hóa đơn vẫn dùng snapshot cũ từ API; không tra cứu cư dân hiện tại để thay tên |
| Tiền lớn và giá có phần lẻ | Tiền VND định dạng từ chuỗi chính xác; giá ví dụ 5.000,25 đ/m²/tháng không bị làm tròn thành số nguyên |
| API chậm, danh sách trống, lỗi mạng/403/404 | Có loading/empty/error, không số liệu giả; lỗi có Thử lại. ID không hợp lệ không gọi API; hóa đơn ngoài quyền/không tồn tại hiển thị lỗi server |
| RESIDENT hoặc khách nhập trực tiếp /invoices và /invoices/{id} | Không truy cập được trang quản lý; RESIDENT không có menu Hóa đơn trong Task 08, khách về đăng nhập |
| Desktop/tablet/mobile, mã hóa đơn dài | Bộ lọc/nhóm thông tin xuống dòng hợp lý, bảng cuộn ngang trong vùng riêng; dữ liệu không đè nhau |

Dừng tại Task 08; giao diện cư dân Task 09 chưa triển khai, không commit/push.

## Task 07 — chỉ biên dịch và phân quyền thiết yếu (04/12/2026)

Đã chạy `mvnw.cmd -o -DskipTests compile`: qua, log `.local/task07-compile.log`. Chỉ chạy `-Dtest=InvoiceQueryAuthorizationTest test`: **6/6 qua, không skip**, log `.local/task07-authorization.log`. Test dùng Spring Security/session thật, MockMvc và MySQL schema riêng (tên schema trong log), seed hai hóa đơn cùng household/apartment nhưng khác responsible_user_id. Schema thử được khởi tạo từ migration hiện có; không chạy bộ migration test hoặc sửa DB ứng dụng.

Sáu ca: ADMIN/STAFF xem cả hai hóa đơn và dòng phí; người chịu trách nhiệm cũ thấy hóa đơn của mình dù không còn là tài khoản hộ hiện tại, không mở rộng được scope bằng q/đợt/căn/hộ; chủ hộ mới cùng hộ/căn không thấy chi tiết/dòng hóa đơn cũ (404 giống ID không tồn tại); cư dân không liên quan nhận list/count rỗng và detail/items 404; anonymous bị 401 ở cả ba API; gọi service với role giả hoặc session bị khóa/auth_version thay đổi bị chặn, HTTP session cũ nhận 401.

**Không chạy:** full test, Maven verify, các suite Task 01–06, migration tests, frontend hoặc test tự động chức năng thường. Không có migration mới, không migrate/repair DB ứng dụng. Hiệu năng N+1 và phân trang được thiết kế qua paged invoice + fetch to-one + batch items, chưa đo tải hoặc tự động kiểm tra query count trong Task 07.

**Checklist thủ công sau Task 08–09** (dùng DB thử đã được chuẩn bị, không tự nâng DB ứng dụng):

| Kiểm tra | Kết quả mong đợi |
| --- | --- |
| ADMIN/STAFF mở list/detail/items | Xem đúng mọi hóa đơn, đủ snapshot và các dòng phí; tổng khớp dữ liệu đã phát hành |
| q là mã hóa đơn, mã căn cũ, tên chủ hộ cũ; đổi tên nguồn sau phát hành | Tìm theo snapshot hóa đơn, không theo mã/tên nguồn mới; `%`, `_`, `!` được coi là ký tự thường |
| Kết hợp feePeriodId/apartmentId/householdId/status | Chỉ các hóa đơn thỏa mọi bộ lọc xuất hiện; không có status ngoài UNPAID/PAID |
| UNPAID hạn hôm qua/hôm nay/ngày mai; PAID hạn cũ | Chỉ UNPAID hạn hôm qua overdue=true; tới hết ngày hạn tại Việt Nam vẫn chưa quá hạn; PAID không quá hạn |
| overdue=false, thiếu hạn lịch sử | Gồm PAID và hóa đơn chưa quá hạn/thiếu hạn; không tự gán ngày hạn |
| page=0/1, size=1/20/100, nhiều dòng phí, cùng issuedAt | Không trùng/mất hóa đơn giữa các trang khi dữ liệu ổn định; totalElements đếm invoice; mỗi invoice có đủ items và thứ tự ổn định |
| RESIDENT cũ/mới cùng hộ/căn; sửa URL chi tiết và /items | Mỗi tài khoản chỉ thấy responsible_user_id của mình; hóa đơn người khác 404, bộ lọc/list count không tiết lộ dữ liệu |
| Đổi chủ hộ, chuyển đi hoặc khóa tài khoản | Không chuyển quyền hóa đơn sang người mới; tài khoản cũ còn active vẫn xem hóa đơn mình, bị khóa/hết phiên thì 401 |
| status=OVERDUE, ID<=0, size=0/101, page=-1, sort lạ | 400, không bỏ qua hoặc tự đổi điều kiện lọc |
| Snapshot số tiền/diện tích/giá rất lớn | Response giữ chuỗi decimal chính xác, không làm tròn do JSON number; UI Task 08–09 định dạng từ chuỗi |

Đã cập nhật docs/API.md và TIEN_DO.md; dừng Task 07, không commit/push.

## Task 06 — Bắt đầu thu phí frontend (04/12/2026)

Danh sách và chi tiết đợt thu đã tích hợp POST Task 05 với CSRF. Dùng ConfirmDialog/Modal hiện tại, pending ref chống gửi lặp. Kết quả lấy từ response, sau đó GET tải lại danh sách/thống kê/chi tiết/thời gian. Reload lấy trạng thái, thời điểm và quyền chỉnh sửa từ backend; không lưu trạng thái thành công vào localStorage. Tóm tắt số liệu chỉ hiển thị khi nhận được response POST, không tự POST khi reload hoặc thêm API backend để đọc kết quả.

**Đã chạy:** ESLint frontend/src không warning; TypeScript tsc -b; Vite build qua. Build còn cảnh báo bundle chính >500 kB. Log `.local/task06-lint.log`, `.local/task06-typecheck.log`, `.local/task06-build.log`.

- `period-pricing.test.ts` và `format.test.ts`: **10/10 qua**, `.local/task06-period-tests.log`. Lần đầu Node runner gặp spawn EPERM do sandbox; lần chạy lại được cấp quyền đã qua.
- `frontend/tests/period-start-browser.mjs`: **36/36 kiểm tra Chrome qua**, toàn bộ API được giả lập ở CDP, không chuyển request tới backend/DB. Kiểm tra danh sách/chi tiết, xác nhận/hủy, double click chỉ một POST có CSRF, pending khóa confirm/hủy/đóng, tóm tắt 1 hóa đơn/2 căn bỏ qua/960.000 đ, timestamp và giá giữ đúng sau reload, tooltip khóa bằng bàn phím, hạn chỉ đọc và vẫn lưu được expectedEndDate. Bao phủ thiếu phí, 403, CLOSED, INVOICE_CUTOFF_TIME_AMBIGUOUS, mất response sau commit không báo thành công giả và GET đối chiếu lại; STAFF được thao tác, RESIDENT/khách bị chặn. Không có lỗi runtime hoặc API ngoài fixture.
- Viewport **1440/768/390 px** không tràn trang. Artifact `.local/task06-browser-results.json`, `.local/task06-success-1440.png`, `.local/task06-locked-{1440,768,390}.png`. Đã xem ảnh kết quả và mobile để đối chiếu bố cục hiện có.

**Chưa chạy:** backend/MySQL/migration tests, full test dự án, E2E với API/DB thật. Task 06 không sửa backend hoặc migrate/repair DB ứng dụng; giữ bằng chứng backend Task 05 ở dưới. Fixture frontend không thay thế nghiệm thu end-to-end.

**Kiểm tra thủ công** trên môi trường đã được chuẩn bị backend Task 05/V25:

1. Đăng nhập ADMIN/STAFF → Đợt thu phí → chọn OPEN/chưa bắt đầu, đủ SERVICE/MANAGEMENT. Thử nút tại danh sách hoặc chi tiết; thiếu phí phải bị chặn và giải thích lý do.
2. Đọc cảnh báo phát hành hóa đơn/gửi thông báo/khóa khoản phí, đơn giá, hạn; Hủy không thay dữ liệu. Xác nhận và thử bấm lặp khi chờ: chỉ một yêu cầu.
3. Đối chiếu số hóa đơn/căn bỏ qua/tổng tiền/thời điểm với POST. Đóng kết quả, reload: Đang thu phí, timestamp đúng, phí và giá bị khóa; hover hoặc Tab tới khóa để đọc tooltip.
4. Chỉnh thời gian: hạn thanh toán chỉ đọc, expectedEndDate vẫn lưu được khi OPEN. Danh sách/thống kê phải cập nhật. Kiểm tra lại ở 1440/768/390px.
5. Thử CLOSED, hết quyền/phiên, lỗi dữ liệu ngày chốt và mất mạng: hiển thị lỗi, không thành công giả. Nếu mất phản hồi, đối chiếu trạng thái backend qua GET/reload trước khi thử lại. RESIDENT/khách không truy cập được trang quản lý.

Dừng Task 06, không thêm trang hóa đơn/thanh toán/thông báo cư dân, tính thử phí, Settings, scheduler hoặc lịch nhắc; không commit/push.

## Task 05 — Bắt đầu thu phí BE (04/12/2026)

**Đã xác minh điều kiện tích hợp Task 04:** chạy lại InvoiceIssuanceIntegrationTest trên MySQL riêng trước khi thay đổi, **8/8 qua**, log `.local/task05-task04-verification.log`. Xác nhận MANDATORY, khóa đợt/current reads, cutoff cố định, snapshot và batch rollback; tái sử dụng nguyên service phát hành trong Task 05, không viết lại công thức hoặc resolver.

**Kết quả cuối: 80/80 test qua, 0 lỗi, 0 skip** trên MySQL 8.4.13, REPEATABLE-READ. Log `.local/task05-final.log`, driver `.local/test-task05.ps1`. DB nghiệp vụ thử `bluemoon_start_main_20261204174233_test`; bốn schema thử riêng cho nâng cấp/baseline V24/V25 và hồi quy schema hóa đơn. Tất cả URL qua TestDatabaseGuard; không chạy migration/repair trên DB ứng dụng ở Task 05.

- FeePeriodCollectionIntegrationTest: **9 ca**, chạy API qua MockMvc với Spring Security, session/CSRF và MySQL thật. Thành công qua STAFF: 80 m², 2 dòng, 960.000 đ, 1 căn trống bị bỏ qua; thông báo IN_APP đúng tài khoản lịch sử, tên đợt, mã hóa đơn, tiền và hạn. Đổi chủ hộ thật ngay ngày chốt và thêm căn sau khi bắt đầu rồi retry vẫn trả đúng kết quả cũ, không thay snapshot/người nhận hoặc tạo thông báo trùng.
- Thiếu MANAGEMENT trả 422, CLOSED trả 409 kể cả retry sau hoàn tất; anonymous 401, RESIDENT 403, thiếu CSRF 403, body chứa cutoff bị từ chối 400. Gọi service thông báo ngoài transaction bị chặn MANDATORY.
- Bốn yêu cầu bắt đầu đồng thời từ ADMIN/STAFF trả cùng cutoff/count/tổng tiền, chỉ một hóa đơn và một thông báo. Sửa giá đồng thời với bắt đầu: nếu sửa thắng thì hóa đơn/thông báo dùng giá mới; nếu bắt đầu thắng thì chỉnh sửa bị chặn. Sau bắt đầu, thêm/xóa khoản phí và sửa giá đều lỗi; expectedEndDate vẫn sửa được khi OPEN và có audit.
- Căn phía sau trong batch có dữ liệu tiền không hợp lệ làm rollback mọi invoice/item, notification, receipt hoàn tất, pricing_locked_at và collection_started_at. Lỗi ghi thông báo được tạo bằng CHECK tạm tại MySQL, chặn thông báo thứ hai sau khi hóa đơn và thông báo đầu đã được ghi; rollback toàn bộ và retry thành công sau khi bỏ CHECK. Không cấp thêm quyền SUPER hoặc thay cấu hình MySQL toàn cục. INVOICE_CUTOFF_TIME_AMBIGUOUS vẫn truyền nguyên lỗi và rollback.
- FeePeriodStartMigrationTest: **1 ca** xác minh V24 → V25 giữ nguyên dữ liệu cũ, chạy lại không có migration mới; metadata/index/CHECK giống baseline B25. Kiểm tra UNIQUE notification/invoice, FK người nhận/hóa đơn, IN_APP, số lượng không âm và RESTRICT. Giữ nguyên B24, không sửa migration V1–V24.
- **70 ca còn lại:** FeePeriodIntegrationTest (14), FeePeriodCompletionIntegrationTest (5), FeePeriodConcurrencyTest (12), FeePeriodTimingIntegrationTest (4), FeePeriodTimingConcurrencyTest (4), InvoiceCalculationIntegrationTest (6), InvoiceIssuanceIntegrationTest (8), InvoiceResponsibilityIntegrationTest (13), InvoiceRepositoryIntegrationTest (2), InvoiceSchemaMigrationTest (1), SchemaResourceTest (1).

Transaction ngoài thuộc FeePeriodCollectionService.start; các bước chuẩn bị/phát hành/thông báo MANDATORY tham gia cùng transaction. Khóa dòng đợt dùng chung với cấu hình phí và đóng đợt. fee_period_start_results giữ kết quả đầu tiên, đọc FOR UPDATE; payment_notifications có UNIQUE invoice_id. Thông báo IN_APP là bản ghi DB đã commit, không có gửi mạng ngoài giao dịch. Timestamp JDBC quy đổi UTC tường minh để khớp JPA và giữ cutoff qua retry.

Giới hạn: Task 06 frontend chưa làm; chưa có API đọc thông báo/tra cứu hóa đơn, thanh toán, QR, Settings, scheduler hoặc lịch nhắc. Không thay quy tắc DATE cùng ngày chốt, không sửa module cư trú hoặc DB ứng dụng. Không commit/push; dừng tại Task 05.

## Task 04 — một phần P11.03/P11.07 (04/12/2026)

**50/50 test qua, không skip**, trên MySQL 8.4.13, isolation REPEATABLE-READ, schema mới riêng `bluemoon_issuance_20261204171950_test` (baseline B24). Không truy cập/nâng/repair schema ứng dụng. Log cuối `.local/invoice-issuance-final.log`; driver cục bộ `.local/test-invoice-issuance.ps1` tạo schema thử riêng, dùng TestDatabaseGuard và Maven offline.

- 8 ca `InvoiceIssuanceIntegrationTest`: từng căn lưu UNPAID, người/thời điểm phát hành, hai dòng phí và tổng 960.000 đ cho 80 m²; bắt đầu/khóa đợt lần đầu; căn trống và hộ đến sau cutoff; thiếu MANAGEMENT, CLOSED, gọi hai phương thức ngoài transaction; batch rollback cả invoices/items/start/pricing khi căn phía sau lỗi rồi retry thành công; bảo toàn lỗi ngày chốt mơ hồ; current pricing khi outer transaction đã có snapshot cũ; bốn yêu cầu từng căn/cả đợt đồng thời từ ADMIN và STAFF cùng trả một hóa đơn/căn/đợt.
- Retry từng căn sau đổi chủ hộ thật, chuyển đi và tiếp nhận hộ mới: giữ ID hóa đơn, hộ/tài khoản chịu phí ban đầu, snapshot mã/diện tích/tên chủ hộ, toàn bộ dòng phí, tổng tiền và issued_at. Thay nguồn diện tích/tên phí/giá không sửa snapshot cũ. Retry cả đợt giữ ID và collection_started_at.
- 42 ca hồi quy: InvoiceCalculationIntegrationTest (6), InvoiceResponsibilityIntegrationTest (13), InvoiceRepositoryIntegrationTest (2), FeePeriodConcurrencyTest (12), FeePeriodTimingConcurrencyTest (4), FeePeriodCompletionIntegrationTest (5).

Boundary production là MANDATORY, không tự mở transaction phát hành độc lập. Caller phải gọi Spring bean trong transaction ghi; exception truyền ra sẽ đánh dấu rollback toàn bộ, kể cả khi batch đã flush các căn trước. Khóa dòng đợt dùng chung với sửa giá/đóng đợt; current locking read tìm hóa đơn cũ và UNIQUE V24 chống trùng. Service tính toán chỉ thêm đường đọc giá có khóa cho phát hành, giữ nguyên logic tính/resolver Task 02–03.

Giới hạn: Task 05–06 chưa triển khai API Bắt đầu thu phí, thông báo, UI. Không có thanh toán/scheduler, không đổi schema hoặc quy tắc DATE cùng ngày chốt; `INVOICE_CUTOFF_TIME_AMBIGUOUS` vẫn yêu cầu đối chiếu dữ liệu/quy tắc sau. Chưa xử lý DB ứng dụng lệch migration. P11.03/P11.07 vẫn chưa đánh dấu hoàn thành toàn bộ; không commit/push, dừng tại Task 04.

## Task 03 — P11.02 (04/12/2026)

21/21 test MySQL trên schema thử riêng, gồm 6 ca tính tiền/snapshot, 13 ca xác định người chịu trách nhiệm và 2 ca repository. Kiểm tra 80 m² với hai khoản cho 960.000 đ, giá và diện tích thập phân, các mốc 1.49/1.50/1.51, tổng dòng sau làm tròn, snapshot độc lập với nguồn, dữ liệu thiếu, khoản đã ngừng sử dụng, kết quả làm tròn về 0 và phân quyền. Số dòng trong invoices/invoice_items giữ nguyên khi tính. Log `.local/invoice-calculation-final.log`.

Frontend ở cổng 5178 dùng backend 8096 và schema thử `bluemoon_completionui_20261203182330_test`. Đã kiểm tra health và đăng nhập qua frontend. P11.02 chỉ có service nội bộ nên kiểm tra công thức bằng test backend.

## Task 02 — P11.04, xác định trách nhiệm hóa đơn (03/12/2026)

- **13/13 test riêng qua, không skip:** InvoiceResponsibilityIntegrationTest, log `.local/invoice-responsibility-focused.log`; MySQL 8.4 trên schema riêng `bluemoon_responsibility_20261203233658_test`, giao dịch test rollback. Dùng HouseholdService thật để tiếp nhận hộ/thành viên, chuyển đi và đổi chủ hộ, không giả response cư trú. Resolver tái sử dụng HouseholdRepository.findHistoryByApartmentId, ResidenceEventService.listByHousehold, AdminWriteGuard và múi giờ Việt Nam hiện có.
- Kiểm tra căn trống/hộ đến sau cutoff, hai hộ trong cùng tháng, khoảng trống giữa hai hộ, chọn hộ lịch sử dù hiện đã chuyển đi, nhiều lần đổi chủ hộ qua tài khoản riêng, tài khoản cũ tự bị khóa nhưng vẫn chịu trách nhiệm. Kết quả bất biến giữ nguyên khi tra lại cùng cutoff sau các thay đổi; hóa đơn fixture có sẵn không bị sửa responsible_user_id hoặc số tiền. Không có tính tiền, chia ngày, phát hành hay cập nhật invoice trong production service.
- Chặn chồng lấn lịch sử, thiếu snapshot tiếp nhận HEAD hoặc tài khoản, chuỗi before/after đứt đoạn, tài khoản hiện tại khác chuỗi lịch sử, hai lần đổi chủ hộ cùng ngày không chứng minh thứ tự. Kiểm tra ADMIN/STAFF, RESIDENT bị cấm, không phiên, căn không tồn tại và input thiếu. Các MOVE_IN thành viên cùng hộ cũng chứa userId, nên resolver chỉ lấy snapshot của HEAD để xác lập tài khoản gốc.
- Cutoff là Instant do caller truyền, quy đổi Asia/Ho_Chi_Minh: trước 17:00 UTC ngày 09/01 vẫn là ngày 09 tại Việt Nam, từ 17:00 là ngày 10 và nếu có đổi chủ hộ ngày đó thì báo INVOICE_CUTOFF_TIME_AMBIGUOUS. Chuyển vào/ra hoặc đổi chủ hộ trùng ngày chốt, gồm hai hộ giao nhau đúng ngày, đều không tự chọn theo recorded_at/ID hoặc ngầm áp mốc 00:00. Cần dữ liệu giờ hiệu lực/quy tắc bổ sung trước khi có thể phân biệt trong ngày; không thay schema cư trú để tự giải quyết.
- **Full Maven verify/package qua: 209 test, 200 qua, 0 failure/error, 9 migration opt-in skip** như danh sách P11.01 bên dưới. Log `.local/invoice-responsibility-verify.log`, JAR `.local/invoice-responsibility-package/backend/target/bluemoon-api-0.1.0-SNAPSHOT.jar`; build bản sao nguồn sạch, không ghi đè JAR đang chạy. Mã resolver/DTO/test khớp bản nguồn đã build.
- Không tạo migration mới hoặc sửa V24/database.sql; giữ nguyên P11.01 và sidebar từ trước. Không truy cập/nâng/repair DB ứng dụng đang lệch history. Chỉ P11.04 được đánh dấu thêm; P11.02/P11.03 chưa làm, chưa có endpoint tài chính hoặc API phát hành. Chống race/transaction phát hành và lưu snapshot hóa đơn thuộc task sau; resolver chỉ đọc không thay thế khóa giao dịch. Không commit/push, dừng tại Task 02.

## P11.01 — cấu trúc hóa đơn, V24/B24 (03/12/2026)

- Rà soát trước commit: B23 khớp schema trước task (chuẩn hóa line ending), database.sql bằng schema cũ + V24 với header B24; B24 trong JAR bằng nguyên bytes database.sql. V1–V23 không đổi, version không trùng. Đọc history DB ứng dụng: checksum V1–V17 khớp, nhưng V17 fee_types thất bại và có sẵn bảng hóa đơn khác schema V24; **chưa an toàn nâng DB ứng dụng**. Không migrate/repair/reset hoặc sửa bảng; chi tiết database/README.md.
- 9 skip trong report verify cuối đều do `@EnabledIfEnvironmentVariable`: BillingScheduleMigrationTest (SCHEDULE_MIGRATION_TEST_DB_URL), ContactMigrationTest (CONTACT_MIGRATION_TEST_DB_URL), FeePeriodCompletionMigrationTest (COMPLETION_MIGRATION_TEST_DB_URL), FeePeriodIndependentDatesMigrationTest (INDEPENDENT_MIGRATION_TEST_DB_URL), FeePeriodMigrationTest (PERIOD_MIGRATION_TEST_DB_URL), FeePeriodTimingMigrationTest (TIMING_MIGRATION_TEST_DB_URL), FeeTypeMigrationTest (FEE_MIGRATION_TEST_DB_URL), InvoiceSchemaMigrationTest (INVOICE_MIGRATION_TEST_DB_URL), MergedSchemaMigrationTest (MERGE_UPGRADE_TEST_DB_URL). Các biến không có trong lượt cuối; test yêu cầu schema thử mới, không được tự dùng DB ứng dụng hoặc tái dùng schema đã có dữ liệu. InvoiceSchemaMigrationTest đã chạy riêng 1/1; ContactMigrationTest đã chạy 1/1 trong lượt trước. Không tuyên bố 7 migration lịch sử còn lại được chạy lại trong P11.01.
- Kiểm tra MySQL chỉ đọc: ROUND của DECIMAL 1.49/1.50/1.51 cho 1/2/2, số lớn cho 999999999899000000. CHECK dùng tích DECIMAL chính xác, tương đương HALF_UP cho đầu vào dương; entity dùng UNNECESSARY để từ chối mất scale, chưa tự tính/làm tròn tiền. Tổng tối đa 18 chữ số; tích vượt miền tiền không thể lưu bằng một amount hợp lệ. MySQL ép kiểu về scale cột trước CHECK, nên CHECK không thay thế validation đầu vào trong service các task sau. Không sửa code trong lần rà soát này.
- Diff dùng chung: pom.xml đổi tên baseline sinh ra thành B24; SchemaResourceTest kiểm tra B24 nguyên bytes; FeePeriodIntegrationTest bỏ giả định invoices chưa tồn tại, giữ kiểm tra đóng kỳ không phát sinh hóa đơn. database.sql/B23/schema docs đồng bộ lưu trữ, spec bổ sung responsible_user_id/FK, TIEN_DO chỉ đánh dấu P11.01, API ghi rõ chưa có endpoint hóa đơn, TESTING ghi bằng chứng/giới hạn. AppIcon/Sidebar/sidebar.css và UI_DESIGN_SPEC là thay đổi sidebar trước task, được giữ nguyên; không thuộc P11.01.
- **4/4 test riêng qua, không skip:** InvoiceRepositoryIntegrationTest 2, InvoiceSchemaMigrationTest 1, SchemaResourceTest 1. Log `.local/invoice-task01-focused.log`. Dùng các schema `bluemoon_invoice_20261203231923_test`, `bluemoon_invoiceup_20261203231923_test`, `bluemoon_invoicebase_20261203231923_test` trên MySQL 8.4/3307; không tác động DB ứng dụng.
- Migration: B23 có sẵn tài khoản/căn/hộ cũ và hộ đang ở/nhân khẩu/đăng ký/giá/đợt → V24; bảo toàn projection toàn bộ dữ liệu trước nâng, không seed hóa đơn; chạy lại không thay đổi. Đối chiếu toàn bộ cột/index/FK/CHECK của schema nâng với B24 mới. B23 đóng băng từ schema trước task; V1–V23 không sửa nội dung, không trùng version.
- Cả hai đường migration/baseline đều chạy SQL kiểm tra UNIQUE mã hóa đơn, căn/đợt kể cả thay hộ, hóa đơn/loại phí; cho căn khác cùng kỳ và cùng căn kỳ khác. FK hộ/căn ghép chặn sai căn, toàn bộ FK chặn đối tượng thiếu; RESTRICT không cascade xóa. NOT NULL, chuỗi trắng, số <=0, trạng thái ngoài UNPAID/PAID, đơn vị ngoài v1.0 và amount sai công thức đều bị từ chối. Kiểm tra giá có phần lẻ .50 theo CHECK, tiền 18 chữ số, không mất chính xác.
- JPA: Hibernate validate và repository query thật; lưu/đọc cả hai dòng phí, issuedAt microsecond, UNPAID mặc định, đúng liên kết hộ lịch sử/issuer/responsible. Thay tài khoản hiện tại của hộ, tên chủ hộ/căn/diện tích/danh mục không đổi snapshot hoặc responsible_user_id. Constructor từ chối input cần làm tròn ngầm, không tính tiền hoặc tự phát hành.
- Bộ verify đầu tiên phát hiện duy nhất assertion cũ trong FeePeriodIntegrationTest yêu cầu bảng invoices chưa tồn tại. Đã sửa thành đóng kỳ không làm thay đổi số hóa đơn; không sửa code nghiệp vụ Phase 10. ContactMigrationTest đã nâng thực chuỗi V1–V24 và đối chiếu với baseline chung, qua ở lần verify này; log `.local/invoice-task01-verify.log`.
- Full Maven **verify/package cuối qua: 196 test, 187 qua, 0 failure/error, 9 skip**. Các migration opt-in không bật trong lượt hồi quy cuối; migration hóa đơn đã chạy riêng trong nhóm 4/4 bên trên, ContactMigrationTest chạy thực ở lượt trước. Log `.local/invoice-task01-verify-final.log`, JAR `.local/invoice-task01-package/backend/target/bluemoon-api-0.1.0-SNAPSHOT.jar`; build từ cùng nguồn/schema trong bản sao sạch để không ghi đè JAR đang chạy. Không thay dependencies hoặc frontend trong task này; giữ các chỉnh sửa sidebar có từ trước.
- Giới hạn: CHECK dòng kiểm tra số tiền được cung cấp, không phải code tính tiền. Ít nhất một dòng, tổng bằng SUM dòng, chọn hộ/người chịu trách nhiệm, mã hóa đơn/định dạng và các điều kiện phát hành thuộc các task sau; chưa có service/endpoint/thanh toán/UI. Không tự chuyển DB Phase 8 cũ có V17/B17 khác lineage, không repair/reset history. Không commit/push.

## Tooltip sidebar (03/12/2026)

Điều chỉnh tiếp: nút chân sidebar dùng PanelLeftClose/PanelLeftOpen từ AppIcon, bỏ hoàn toàn tooltip chữ ở nút này, giữ aria-label/aria-expanded/focus. Build/lint qua (`.local/sidebar-panel-build.log`, `sidebar-panel-lint.log`); 11 kiểm tra Chrome thật qua, gồm icon theo trạng thái, hover/focus không có tooltip và thao tác thu gọn. Kết quả này thay thế quy tắc tooltip nút chân sidebar của mốc trước bên dưới.

Chân sidebar được rút gọn còn nút icon 36px, cao tổng 45px, bỏ thương hiệu lặp lại. Nút icon giữ tooltip/aria-label/focus; mobile vẫn ẩn footer. Build/lint qua (`.local/sidebar-footer-build.log`, `sidebar-footer-lint.log`); 8 kiểm tra Chrome thật qua, gồm 6 ca menu bên dưới và kích thước footer/thao tác thu gọn; đã xem ảnh `.local/sidebar-footer.png`.

Menu và nút thu gọn khi có chữ không bọc Tooltip; sidebar chỉ có icon vẫn dùng Tooltip chung và aria-label. Drawer mobile không hiện tooltip kể cả sau khi thu gọn desktop. Build/lint qua (`.local/sidebar-tooltip-build.log`, `sidebar-tooltip-lint.log`); 6 kiểm tra Chrome thật qua: hover/focus expanded không popup, hover/focus collapsed có đúng một tooltip, drawer mobile không popup, sidebar không có HTML title. Không thay đổi tooltip nút thao tác trong bảng.

## Hợp nhất Phase 8 và billing — V23/B23 (03/12/2026)

- Frontend build/lint qua, utility giá 4/4 qua; log `.local/merge-ui-build.log`, `merge-ui-lint.log`, `merge-price-tests.log`. Vite có cảnh báo chunk chính trên 500 kB; build vẫn thành công. Giữ các route đăng ký/biến động, menu bốn nhóm và liên kết đăng ký từ chi tiết nhân khẩu.
- Toàn bộ backend: **193 test, 186 qua, 0 failure/error, 7 skip** (migration opt-in chưa bật). Bao gồm 5 test Phase 8 và nhóm tài chính. Các fixture CCCD đã được nhánh Phase 8 sửa nên 24 lỗi cũ của báo cáo billing không còn trong bản hợp nhất. Log `.local/merge-backend-tests.log`.
- `MergedSchemaMigrationTest` chạy thật trong nhóm trên: nâng B22 billing có dữ liệu sang V23, bảo toàn người dùng/đợt/đơn giá; migrate lần hai không thay đổi; đối chiếu toàn bộ cột/index/FK với B23 mới. Bổ sung **2/2** ContactMigrationTest/SchemaResourceTest qua: chạy chuỗi V1–V23 trên fixture riêng và đối chiếu schema baseline chung; log `.local/merge-contact-migration.log`. Không dùng DB ứng dụng.
- Xử lý trùng V17: nội dung migration cư trú giữ nguyên bytes, đổi tên V23; billing V17–V22 và baseline lịch sử giữ nguyên, thêm snapshot B22. Database Phase 8 đã áp V17/B17 cư trú cần phương án chuyển lịch sử riêng trước nâng cấp; không tự sửa checksum, reset hoặc chuyển đổi DB đang chạy. Chi tiết database/README.md.
- Đóng gói executable JAR và SchemaResourceTest từ bản nguồn sạch `.local/merged-package/` qua; log `.local/merge-package.log`. Kiểm tra byte migration billing V17–V22 và nội dung cư trú sau đổi tên đều giữ nguyên; `git diff --check` qua. Không ghi đè JAR đang chạy.

## Phase 10 — thời gian độc lập, V22 (03/12/2026)

- **57/57 backend qua:** CompletionIntegration 5, FeePeriodConcurrency 12, IndependentApi 3, FeePeriodIntegration 14, TimingConcurrency 4, TimingIntegration 4, FeeTypeConcurrency 2, FeeTypeIntegration 12, SchemaResource 1. Log `.local/phase10-simplify-tests.log`. Kiểm tra quyền/CSRF, ngày bắt buộc và thứ tự, trước/trong/sau thu, sửa cùng lúc, stale revision, audit/no-op và rollback khóa giá/bắt đầu trong transaction. Các test Settings/calendar vận hành đã bỏ, thay bằng kiểm tra ngày độc lập; endpoint Settings/chốt lịch/start giả trả 404.
- **Migration mới 1/1 qua**, trong nhóm hồi quy **13/13**: `FeePeriodIndependentDatesMigrationTest` nâng V21 có dữ liệu sang V22 và so với B22 mới. Giữ archive, giá, marker, dữ liệu thiếu ngày/ngày lịch sử không nhất quán và audit cũ; chỉ copy hạn từ snapshot đã có, không đặt hạn hoặc thời điểm bắt đầu giả. Log `.local/phase10-independent-migration.log`. Dùng hai schema `_test` mới với INDEPENDENT_MIGRATION_TEST_DB_URL/INDEPENDENT_BASELINE_TEST_DB_URL, không repair/reset DB ứng dụng.
- **59/59 Chrome/API thật qua** trong `frontend/tests/independent-browser.mjs`: sidebar bốn nhóm/quyền/thu gọn; tạo với hai ngày, ngày qua tháng, sửa metadata/thời gian/giá tại chỗ; giữ query/filter/page, 13 đợt phân trang 10+3; chi tiết đúng hai card, header metadata, audit modal, readonly không có cột thao tác; đang thu không đổi hạn nhưng sửa end, CLOSED readonly; STAFF/RESIDENT và endpoint đã gỡ. Viewport 1440/1024/768/390px không tràn trang. Kết quả `.local/independent-ui-results.json`; đã xem trực tiếp ảnh detail/list desktop, detail/editor mobile trong `.local/independent-*.png`.
- Frontend **build/lint qua**, utility giá **4/4 qua** sau khi bỏ estimator. Log `.local/phase10-independent-final-build.log`, `-final-lint.log`, `-final-pricing.log`. Backend executable JAR **package qua** từ bản sao nguồn sạch `.local/phase10-independent-package/backend/target/`, log `.local/phase10-independent-package.log`; không ghi đè JAR phiên cũ. Không giữ class controller Settings đã xóa trong artifact.
- Full Maven verify: **187 test, 156 qua, 20 failure, 4 error, 7 skip**. Vẫn là fixture cư trú cũ: HouseholdContactIntegrationTest 11 failure, HouseholdResidentIntegrationTest 9 failure, ApartmentIntegrationTest 4 error do thiếu/không hợp lệ CCCD. Không có lỗi mới trong nhóm tài chính. Log `.local/phase10-independent-verify.log`; giới hạn context cache 2/pool 3 để tránh cạn connections. Không coi verify toàn dự án đã qua.
- Browser dùng DB riêng `bluemoon_independentui_20261203210519_test`, backend 8095/frontend **http://127.0.0.1:5179**, tài khoản fixture period_admin/period_staff/period_resident, mật khẩu `Period-UI-Test-2026`. Bảng Settings/snapshot archive rỗng; marker giá đã khóa của legacy được sao chép từ fixture thử trước, không mô phỏng phát hành hay tự tạo actual start. Chạy driver bằng Node 22 từ gốc repo với INDEPENDENT_UI_TEST_SCHEMA/INDEPENDENT_UI_URL và Chrome debug 9334; driver có tạo/sửa dữ liệu, chỉ dùng schema thử mới theo fixture.
- **Giới hạn:** DB ứng dụng đang lỗi Flyway V17/bảng ngoài migration chưa được nâng hoặc sửa. Bắt đầu thu thật, hóa đơn/nghĩa vụ/thông báo/thanh toán thuộc Phase 11; chưa triển khai trong lần này. Active legacy thiếu hạn cần đối chiếu, không tự suy hạn hoặc gia hạn. Bảng archive giữ lịch sử nhưng không còn entity/API/runtime Settings. Báo cáo V21 trở về trước bên dưới là bằng chứng lịch sử, không phải quy tắc hiện hành.
- Đối chiếu **21 migration V1–V21 không đổi** với bản nguồn package V21; **16 refs local/tracking không có V22** (không khẳng định remote chưa fetch). `git diff --check` qua. Bản chạy cũ **http://127.0.0.1:5178** đã nâng backend bằng JAR V22, Flyway V21 → V22 thành công trên DB completionui riêng; kiểm tra health UP, đăng nhập thật, giữ **28 đợt**, response có dueDate/timing độc lập, Settings 404. Không reset hoặc seed lại dữ liệu bản chạy này.

## Hoàn thiện Phase 10 — Đợt thu phí, V21 (03/12/2026)

- **72/72 backend qua**, không skip: BillingCalendarTest 4, BillingScheduleConcurrencyTest 10, BillingScheduleIntegrationTest 5, FeePeriodCompletionIntegrationTest 5, FeePeriodConcurrencyTest 12, FeePeriodIntegrationTest 14, FeePeriodTimingIntegrationTest 7, FeeTypeConcurrencyTest 2, FeeTypeIntegrationTest 12, SchemaResourceTest 1. Log `.local/phase10-finish-regression.log`. Các test cũ được cập nhật theo yêu cầu mới: tên bắt buộc, đủ hai khoản trước boundary, không kết thúc trước bắt đầu, end >= due. Không sửa module/fixture cư trú Phase 8.
- **Migration 1/1 qua, không skip:** FeePeriodCompletionMigrationTest trên hai schema rỗng `bluemoon_finishup_*_test`/`bluemoon_finishbase_*_test`: nâng V20 có dữ liệu lịch/giá và legacy CLOSED chưa bắt đầu; backfill tên đúng UTF-8; không thêm actual start/end/expected end giả; giữ projection dữ liệu cũ, so sánh cột/index/FK với B21 mới; CHECK tên/applicable, unique/FK cũ. Log `.local/phase10-finish-migration.log`. Hash của **20 migration V1–V20 không đổi**; 16 refs local/tracking không có V21 (không đại diện remote chưa fetch).
- List test có **12 đợt với đủ cả hai giá và snapshot lịch**, flush/clear persistence context, Hibernate prepare statements <=5 cho trang 12 dòng. API lấy giá/lịch theo tập ID, không N+1 hoặc request mỗi dòng. Thống kê toàn bộ có đủ 3 trạng thái và dữ liệu ngoài trang, không đếm bảng hiện tại.
- **94/94 Chrome/API thật qua** trong `frontend/tests/completion-browser.mjs`: thuật ngữ/icons/4 stat/7 cột, tự đề xuất tên và giữ tên riêng, tạo/đúp/thông tin thiếu/dài, sửa metadata, giá VN exact decimal, thêm trùng/0/âm, sửa/loại bỏ/thêm lại giữ catalog, phân biệt missing/not applicable, tính thử 80m²=960.000đ không gửi mutation, snapshot lịch, end >= due và audit, legacy locked thiếu actual start, legacy CLOSED chưa bắt đầu, state/filter/search/page, quyền ADMIN/STAFF/RESIDENT và readonly sau khóa/kết thúc. 27 bản ghi thật trong schema thử để kiểm tra 20+7 phân trang; 1440/1024/768/390px không tràn trang, form vừa viewport. Kết quả `.local/completion-ui-results.json`, ảnh `.local/completion-list-*.png`, detail/editor cùng tiền tố.
- **12/12 UI state chỉ đọc qua** trong `completion-states-browser.mjs`: màu collecting xanh dương/ended success/pending neutral, keyboard tooltip duy nhất không HTML title, empty search, loading, network error/retry cho bảng và thống kê; lỗi thống kê hiển thị “—” thay vì 0 giả; không có mutation nghiệp vụ. Artifact `.local/completion-states-results.json`. Các driver periods/schedule/timing-browser cũ được giữ làm bằng chứng lịch sử V18–V20, không dùng chúng để nghiệm thu V21; hiện dùng hai driver completion.
- Fixture browser là **database `_test` riêng**: tài khoản period_admin/staff/resident (`Period-UI-Test-2026`), catalog hai phí; trạng thái locked sao chép marker đã có từ fixture V18 riêng, không tạo start operation hoặc timestamp bắt đầu giả; legacy CLOSED không có start; các đợt mới được tạo và cấu hình qua API thật. Không sửa dữ liệu nghiệp vụ ứng dụng để mô phỏng Phase 11. Browser assertion không chứng minh phát hành/thu tiền/nhắc thật; chưa có các chức năng đó.
- Test utility tiền **5/5**: canonical decimal, input VN nhóm nghìn, độ chính xác tối đa, HALF_UP từng khoản rồi tổng integer VND bằng BigInt. Frontend TypeScript/Vite build và ESLint qua. Backend executable JAR package qua trong `.local/phase10-finish-package/backend/target/` từ cùng nguồn/schema để không ghi đè JAR phiên ứng dụng đang mở; log package/UI/lint theo tiền tố `.local/phase10-finish-*`.
- Kiểm tra bổ sung **19/19** (hai lớp đã thuộc nhóm 72, không cộng thành số test riêng) sau khi bảo đảm response PUT metadata/kết thúc trả đủ cấu hình giá/lịch đang có thay vì null giả; log `.local/phase10-response-regression.log`. Build cuối qua sau khi dừng hai môi trường thử cũ và giới hạn RAYON_NUM_THREADS=2 theo process để tránh Rolldown OOM; không thay dependencies hoặc cấu hình nghiệp vụ.
- File chính V21: `database/database.sql`, `V21__fee_period_metadata_and_applicability.sql`, snapshot `B20__database.sql`, `backend/pom.xml`; entity FeePeriod/PeriodFeeItem, DTO CreateFeePeriodRequest/UpdateFeePeriodRequest/FeePeriodResponse, repository FeePeriodRepository/PeriodFeeItemRepository, service FeePeriodService/FeePeriodPricingService/FeePeriodTimingService, FeePeriodController và thông báo module fee. Frontend FeePeriodsPage/FeePeriodDetailPage/BillingSettingsPage, FeePeriodEditor/PeriodPriceEditor/PeriodTimingDetails/PeriodSchedulePanel/FeeEstimator, types/pricing/fees.css; common AppIcon/ActionButton/Badge/Input adornment CSS, Sidebar/pageTitle/App display text. QA CompletionIntegration/Migration, các regression fee/schedule/timing đã cập nhật, pricing.test và hai completion browser drivers. Tài liệu spec/UI/TIEN_DO/API/TESTING/database README được cập nhật; không sửa module cư trú.
- Full Maven verify chạy lại: **201 test, 171 qua, 20 failure, 4 error, 6 skip**. Các failure/error vẫn là HouseholdContactIntegrationTest 11, HouseholdResidentIntegrationTest 9 và ApartmentIntegrationTest 4 do CCCD thiếu/không hợp lệ trong fixture cư trú cũ. Không có lỗi mới trong nhóm tài chính. Các migration opt-in skip trong full suite nhưng V21 đã chạy riêng 1/1. Log `.local/phase10-finish-verify.log`. Lần đầu chạm giới hạn MySQL connections khi giữ nhiều môi trường thử; chạy lại với `-Dspring.test.context.cache.maxSize=2 -Dspring.datasource.hikari.maximum-pool-size=3` khắc phục phần tài nguyên, không đổi code hoặc cấu hình DB để làm test qua. Không tuyên bố verify toàn dự án xanh.
- Chạy lại migration: tạo hai schema `_test` rỗng được cấp cho TEST_DB_USERNAME, đặt COMPLETION_MIGRATION_TEST_DB_URL/COMPLETION_BASELINE_TEST_DB_URL, chạy `scripts/backend.ps1 -Task test -TestClass FeePeriodCompletionMigrationTest`. Browser completion yêu cầu schema `bluemoon_completionui_<timestamp>_test` mới với hai fixture legacy id9001/9002, phí id1001/1002, version lịch id1001 hiệu lực trước các đợt thử; đặt COMPLETION_UI_TEST_SCHEMA và COMPLETION_UI_URL (mặc định 127.0.0.1:5178), Chrome debug 9334. Chạy Node 22 `frontend/tests/completion-browser.mjs` rồi `completion-states-browser.mjs` từ gốc repo. Không reset, clean hoặc repair database ứng dụng.
- **Còn tồn tại:** database ứng dụng đang lỗi Flyway V17/bảng tạo ngoài migration; chưa áp V21 lên database đó. Cần xử lý/đối chiếu riêng, không được skip history hoặc bỏ bảng. Phase 10 nghiệm thu phạm vi mã/migration/UI trên DB thử. Phase 11 mới triển khai thao tác bắt đầu, phát hành, snapshot hóa đơn/người chịu phí, thông báo/scheduler/nhắc/danh sách đến thu/thanh toán. Gia hạn thanh toán vẫn cần xác nhận trước khi mở rộng.

## Bổ sung Phase 10 — thời gian đợt thu, V20 (03/12/2026)

- **45/45 test qua** (không skip): FeePeriodTimingIntegrationTest 7, BillingScheduleConcurrencyTest 10, FeePeriodIntegrationTest 14, FeePeriodConcurrencyTest 12, FeePeriodTimingMigrationTest 1, SchemaResourceTest 1. Log `.local/period-timing-regression.log`. Hai schema rỗng `bluemoon_timingup_*_test` và `bluemoon_timingbase_*_test` dùng cho migration V19 → V20 và B20 mới.
- Kiểm tra sửa trước/khi đang thu, bắt đầu thực tế ghi một lần, vẫn sửa thời gian sau khóa giá, không sửa giá sau bắt đầu, chặn sau CLOSED; ngày thiếu/sai/trước dự kiến hoặc trước thực tế theo Việt Nam; ngày kết thúc độc lập hạn thanh toán và không tự CLOSED kể cả mốc trong quá khứ; giữ snapshot giá/lịch, không đụng kỳ khác/Settings. Lịch sử giữ ngày cũ/mới/người/thời điểm, same-date no-op; stale revision, đồng thời sửa/sửa và sửa/kết thúc, rollback audit cùng dữ liệu. Quyền ADMIN/STAFF/RESIDENT, CSRF, trường deadline không được hỗ trợ và phân trang sai đều kiểm tra qua API.
- Migration giữ nguyên projection kỳ cũ, snapshot lịch và đơn giá có dữ liệu; mốc mới null, revision 0, audit rỗng. So sánh B20 với schema nâng cấp, kiểm tra CHECK/FK/unique, không sửa migration V1–V19 hoặc backfill mốc bắt đầu/kết thúc.
- **37/37 Chrome/API thật qua** trong `frontend/tests/timing-browser.mjs`: form chỉ ngày kết thúc/lý do, focus bàn phím, validation không ghi dữ liệu, sửa trước/trong thu, lịch sử, giá khóa, deadline extension bị từ chối, STAFF được sửa, kỳ khác/Settings không đổi, CLOSED mở WarningDialog và chặn form đã mở trước khi người khác đóng, RESIDENT không truy cập UI/API/history. 1440/768/390px không tràn trang, form vừa viewport. Kết quả `.local/timing-ui-results.json`; ảnh `.local/timing-detail-*.png`, `.local/timing-editor-*.png`.
- **Giới hạn bằng chứng:** trạng thái bắt đầu ở browser là fixture seed trên schema riêng, chưa phát hành hóa đơn thật. Boundary phát hành được kiểm tra tại backend trong transaction (bao gồm rollback), không coi là đã nghiệm thu Phase 11. Hóa đơn, người chịu phí, thông báo và lịch nhắc thật chưa được tạo/đồng bộ. Không triển khai gia hạn thanh toán.
- TypeScript/Vite build và ESLint qua. Backend executable JAR đóng gói thành công từ cùng nguồn/schema trong `.local/period-timing-package/backend/target/`, không ghi đè JAR phiên chạy thử cũ. Log `.local/period-timing-ui-build.log`, `.local/period-timing-lint.log`, `.local/period-timing-package.log`. Không chạy lại full verify vì lỗi fixture cư trú cũ đã xác định riêng ở mốc trước; không tuyên bố toàn dự án xanh.
- Chạy migration test: hai schema `_test` rỗng, đặt TIMING_MIGRATION_TEST_DB_URL và TIMING_BASELINE_TEST_DB_URL, dùng TEST_DB_USERNAME/PASSWORD rồi `scripts/backend.ps1 -Task test -TestClass FeePeriodTimingMigrationTest`. Browser suite yêu cầu schema `bluemoon_timingui_<timestamp>_test`, ba tài khoản fixture period_admin/staff/resident với password `Period-UI-Test-2026`, ba kỳ id1001 chưa thu/id1002 đang thu/id1003 CLOSED, lịch/giá phù hợp và chưa có lịch sử chỉnh sửa. Đặt TIMING_UI_TEST_SCHEMA và TIMING_UI_URL (mặc định localhost:5177), Chrome debug 9334; chạy Node 22 `frontend/tests/timing-browser.mjs` từ gốc repo. Chỉ chạy trên fixture riêng, không reset DB ứng dụng.

## Phase 10 — Settings, snapshot lịch và hợp đồng tích hợp, 03/12/2026

- Hồi quy tài chính: **57/57** test qua trong BillingCalendarTest (4), BillingScheduleIntegrationTest (5), BillingScheduleConcurrencyTest (7), FeePeriodIntegrationTest (14), FeePeriodConcurrencyTest (12), FeeTypeIntegrationTest (12), FeeTypeConcurrencyTest (2), SchemaResourceTest (1). Log `.local/phase10-final-regression.log`.
- Bao phủ ngày 29–31, tháng nhuận/không nhuận, qua năm, ranh giới nửa đêm Việt Nam, chờ 0 ngày, quan hệ ngày sai, quyền sửa Settings tại service, revision cũ, snapshot bất biến, đóng kỳ, chốt hai lần, race sửa/chốt/đóng, snapshot MySQL cũ, rollback Settings và rollback khóa giá trong boundary phát hành. Không tạo hóa đơn giả để tuyên bố Phase 11 đã kiểm thử.
- Migration **1/1 qua**, không skip: BillingScheduleMigrationTest dùng hai schema mới `bluemoon_scheduleup_*_test`, `bluemoon_schedulebase_*_test`. V18 → V19 giữ nguyên kỳ cũ; B19 mới tương đương cột/index/FK; kiểm tra CHECK ngày/tháng/chờ/kênh, FK RESTRICT và singleton. Không có lịch seed/backfill. Log `.local/phase10-schedule-migration.log`.
- Chrome/API thật: **43/43** assertions trong `frontend/tests/schedule-browser.mjs`; ADMIN lưu, validation FE/BE, stale revision, xác nhận chốt, giữ nguyên lịch, kỳ đóng mở WarningDialog, STAFF chỉ đọc, RESIDENT bị chặn trang/menu/API; loading/error và phục hồi, không uncaught errors. Kiểm tra overflow và ảnh ở 1440/1024/768/390px. Kết quả `.local/schedule-ui-results.json`, ảnh `.local/schedule-settings-*.png` và `.local/schedule-period-*.png` đã kiểm tra trực quan.
- Frontend TypeScript/Vite build, ESLint và test đơn giá **3/3 qua**. Backend executable JAR package qua tại `.local/phase10-package/backend/target/` từ bản sao nguồn và schema hiện tại, dùng cùng Maven cache; tránh ghi đè JAR đang được phiên chạy thử trước giữ mở. Log `.local/phase10-package.log`.
- Chạy lại migration test: tạo hai schema rỗng được cấp cho TEST_DB_USERNAME, đặt `SCHEDULE_MIGRATION_TEST_DB_URL` và `SCHEDULE_BASELINE_TEST_DB_URL` trỏ chúng, chạy `scripts/backend.ps1 -Task test -TestClass BillingScheduleMigrationTest`. TestDatabaseGuard bắt buộc tên `_test`, khác DB ứng dụng/test chính; không dùng Flyway clean. Browser suite yêu cầu schema riêng `bluemoon_scheduleui_<timestamp>_test`, ba tài khoản `period_admin/staff/resident` với mật khẩu fixture `Period-UI-Test-2026`, frontend proxy đúng backend và Chrome debug 9334. Đặt SCHEDULE_UI_TEST_SCHEMA, SCHEDULE_UI_URL rồi chạy Node 22 `frontend/tests/schedule-browser.mjs` từ gốc repo; chỉ chạy lần đầu trên schema Settings/kỳ rỗng.
- Database ứng dụng hiện có lỗi Flyway V17 và bảng ngoài migration đã báo ở lần chạy trước; không sửa history, xóa bảng hoặc áp V19 lên database đó. Các kết quả trên dùng database thử nghiệm riêng; không coi là đã nâng database ứng dụng.
- Full Maven verify được chạy lại trên bản sao cùng nguồn/schema: **184 test, 156 qua, 20 failure, 4 error, 4 skip**. Toàn bộ lỗi vẫn thuộc fixture cư trú cũ: HouseholdContactIntegrationTest 11 failure, HouseholdResidentIntegrationTest 9 failure (CCCD thiếu/không hợp lệ), ApartmentIntegrationTest 4 error (`identity_number` bắt buộc). Bốn migration test opt-in skip trong full suite; migration lịch đã chạy riêng 1/1 với hai schema rỗng. Không sửa module Phase 8 trong phạm vi này và không tuyên bố verify toàn dự án qua. Log `.local/phase10-full-verify.log`.

## Phase 10B — frontend kỳ thu, 03/12/2026

- Production build và ESLint toàn bộ src: **đạt**. Route danh sách/chi tiết kỳ thu tải theo nhu cầu bằng React lazy/Suspense, giảm bundle chính từ khoảng 501kB xuống 486kB; không đổi cảnh báo Vite. `scripts/frontend.ps1 -Task test:periods`: **3/3 qua**, kiểm tra DECIMAL(15,2) tối đa chính xác, dấu chấm/phẩy, input không hợp lệ/zero/âm/vượt scale/overflow và hiển thị chuỗi không qua float.
- `frontend/tests/periods-browser.mjs`: **92/92 E2E qua**, Chrome và Spring Boot/MySQL thật, không mock response bản ghi. Tạo kỳ qua UI, bắt buộc và trùng năm/tháng, thêm/sửa hai loại giá, giá tối đa 9999999999999.99 không mất số lẻ; input sai không gửi request, không cho thêm trùng qua UI, hủy/đóng kỳ và giữ dữ liệu cũ. Giá khóa OPEN và kỳ CLOSED có thông báo chặn click, không có API/nút khóa hoặc mở khóa giá thủ công. Form còn mở sau khi request khác đóng kỳ bị backend từ chối và giữ draft/giá cũ.
- Tạo 24 kỳ hợp lệ qua API thật để kiểm tra trang thứ hai, bộ lọc năm/tháng/trạng thái, tìm kiếm tháng/năm, giữ filter/page khi đi-về chi tiết; empty/loading/error/retry và tooltip đơn. Kiểm tra STAFF cấu hình giá qua UI; phí ngừng dùng vẫn hiện giá cũ và bị chặn sửa. RESIDENT không có menu/trang/chi tiết và bị 403 ở GET/POST/PUT/đóng kỳ. Mọi payload đơn giá đều là string; 0 uncaught browser exception.
- Đã chụp/xem giao diện danh sách, chi tiết và form ở 1920×1080, 1440×900, 1366×768, 768×1024 và 390×844; không tràn ngang toàn trang, bảng cuộn trong vùng riêng, form trong viewport. Ảnh `.local/periods-list-*.png`, `periods-detail-*.png`, `periods-editor-*.png`; kết quả `.local/period-ui-results.json`.
- E2E chỉ dùng schema mới riêng `bluemoon_periodui_<timestamp>_test` trên backend fixture 8098, Vite 5176 proxy đúng backend này và browser context riêng. Chuẩn bị hai fee_types bằng API, một kỳ OPEN có dòng giá bằng API; **chỉ fixture pricing_locked_at** đặt bằng SQL trong schema test để mô phỏng trạng thái đã khóa (không tạo endpoint khóa phục vụ test). Bản ghi fixture ID lưu `.local/period-ui-fixture.json`; không sửa database ứng dụng hoặc nghiệp vụ Phase 8.
- Chạy lại: backend JAR V18 trên schema test mới với tài khoản dev `period_admin`/`period_staff`, mật khẩu test `Period-UI-Test-2026`; chuẩn bị fixture JSON `{schema,lockedPeriodId,serviceId,managementId}` và chỉ một kỳ khóa ban đầu. Vite chạy 5176/API_PROXY_TARGET=http://127.0.0.1:8098, Chrome debug 9334. Đặt PERIOD_UI_TEST_SCHEMA khớp schema fixture và PERIOD_UI_URL=http://127.0.0.1:5176 rồi dùng Node portable chạy `node frontend/tests/periods-browser.mjs` từ gốc repo. Script ghi dữ liệu quản trị thật vào schema test, bao gồm tiếp nhận một hộ test để tạo tài khoản RESIDENT theo đúng API hiện có; không chạy trên database ứng dụng.
- Không sửa backend/schema trong 10B; 66 test backend/migration liên quan đã qua ở 10A tiếp tục là bằng chứng backend. Không chạy lại toàn bộ verify cư trú không đổi; 24 lỗi fixture cũ đã báo ở 10A vẫn chưa xử lý. Không triển khai Settings lịch thu, hóa đơn/thanh toán hoặc Phase 11. Trạng thái nghiệm thu theo TIEN_DO.md, không coi đã kiểm thử thu tiền trên kỳ CLOSED khi chưa có hóa đơn.

## Phase 10A — 03/12/2026

- **66/66 test liên quan qua**, không failure/error/skip: FeePeriodIntegrationTest (14), FeePeriodConcurrencyTest (12), FeePeriodMigrationTest (1), FeeTypeIntegrationTest (12), FeeTypeConcurrencyTest (2), FeeTypeMigrationTest (1), SchemaResourceTest (1), AccountSessionFilterTest (1), TestDatabaseGuardTest (22). MySQL 8.4 thật, Hibernate validate thành công; dữ liệu test được guard khỏi database ứng dụng.
- API: tạo kỳ duy nhất năm/tháng, biên năm 1/9999 và tháng 1/12, lỗi dữ liệu thiếu/sai/dư, quyền ADMIN/STAFF/RESIDENT, CSRF/session, tìm theo năm và MM/yyyy/yyyy-MM, lọc/sort/phân trang. Đơn giá tối đa 9999999999999.99 và tối thiểu 0.01 giữ chính xác BigDecimal; input vượt scale không bị làm tròn. Chỉ sửa giá trong kỳ và loại phí được chọn, không upsert/delete; phí ngừng dùng không được thêm/sửa nhưng vẫn đọc đầy đủ giá cũ. Tên phí đọc qua liên kết, không tạo snapshot tên trong bảng giá.
- Trạng thái: đóng kỳ idempotent giữ closed_at, không yêu cầu có giá/hóa đơn đã thu đủ và không tự đặt pricing_locked_at. OPEN đã khóa không cho thêm/sửa giá; CLOSED chặn cả cấu hình lẫn integration guard phát hành, vẫn tra cứu được. Không tạo bảng Settings/hóa đơn/thanh toán và không tuyên bố kiểm thử thanh toán chưa tồn tại.
- Transaction/concurrency: hai actor khác nhau tạo trùng kỳ/trùng loại phí chỉ có một bản ghi; thêm hai loại phí đồng thời không mất dòng; sửa giá ↔ đóng kỳ, sửa giá ↔ khóa giá, đóng kỳ ↔ khóa giá, ngừng dùng phí ↔ cấu hình giá đều có kết quả tuần tự hợp lệ. Kiểm tra transaction đã có MySQL REPEATABLE READ snapshot/entity cache cũ: guard phải trả giá hiện tại, không vượt khóa giá hoặc trạng thái phí vừa ngừng dùng, không biến sửa về giá cũ thành no-op sai. Dùng refresh với khóa để tránh đọc trạng thái/giá cũ trong persistence context.
- Integration guard: FeePeriodPricingService.lockForIssuance yêu cầu transaction có sẵn (MANDATORY), không có HTTP endpoint. Khóa giá một lần trong OPEN, giữ timestamp qua các lần gọi/transaction tiếp theo; khi giả lập lỗi sau khóa thì rollback timestamp và giá tiếp tục chỉnh được. Trả giá bất biến cho caller tương lai; không triển khai phát hành hóa đơn trong test hoặc production code.
- Migration: FeePeriodMigrationTest chạy trên **hai schema mới riêng biệt**; dựng B17, thêm sentinel users/apartments/fee_types, nâng V18 và đối chiếu dữ liệu/cấu trúc cũ không đổi, validate/migrate lại không thêm migration. So sánh B18 mới với đường nâng cấp về cột, index, FK, CHECK; thử trực tiếp SQL với tháng/năm sai, kỳ/loại phí trùng, giá 0/âm, đơn vị sai, FK sai và xóa cha có tham chiếu đều bị chặn. Không có cột tên snapshot hoặc float/double, không seed kỳ/giá.
- Baseline B18 đóng gói giống byte-for-byte database/database.sql; giữ B17 lịch sử. FeeTypeMigrationTest được cô lập đúng snapshot B17 để test Phase 9 không vô tình dùng baseline mới hơn (Flyway có thể chọn baseline cao nhất kể cả khi đặt target thấp). Hai migration test đã qua khi chạy cùng nhóm 66, không chỉ được skip trong lượt verify mặc định.
- Lệnh: `scripts/backend.ps1 -Task test -TestClass FeePeriodIntegrationTest,FeePeriodConcurrencyTest,FeePeriodMigrationTest,FeeTypeIntegrationTest,FeeTypeConcurrencyTest,FeeTypeMigrationTest,SchemaResourceTest,AccountSessionFilterTest,TestDatabaseGuardTest`. Để chạy đủ migration, đặt PERIOD_MIGRATION_TEST_DB_URL/PERIOD_BASELINE_TEST_DB_URL cho hai schema mới/rỗng, khác nhau và khác DB_URL/TEST_DB_URL; tên kết thúc `_test`, TEST_DB_USERNAME/PASSWORD có quyền tương ứng. FEE_MIGRATION_TEST_DB_URL/FEE_BASELINE_TEST_DB_URL dùng hai schema khác rỗng cho hồi quy migration Phase 9. Không reset/drop schema đã dùng để chạy lại test.
- Build toàn bộ `scripts/backend.ps1 -Task build` (Maven verify): **167 test, 140 qua, 20 failure, 4 error, 3 skip**. Lỗi vẫn là 11 HouseholdContactIntegrationTest + 9 HouseholdResidentIntegrationTest (fixture thiếu/sai CCCD) và 4 ApartmentIntegrationTest (identity_number thiếu default, fixture không truyền) đã ghi ở 9A; không sửa test/module Phase 8. ContactMigrationTest/FeeTypeMigrationTest/FeePeriodMigrationTest skip do thiếu URL opt-in ở lượt toàn bộ. Các test phí/kỳ thu không có lỗi mới; kết quả toàn bộ verify vẫn không đạt.
- Đóng gói `mvnw.cmd -DskipTests package`: **BUILD SUCCESS** sau khi dừng riêng backend fixture 9B đang giữ file JAR trên Windows. Không coi đóng gói bỏ test là verify toàn bộ qua. Đã kiểm tra JAR chứa class kỳ thu và B17/B18/V18. Không chạy migration hoặc khởi động lại backend trên database ứng dụng.
- Bằng chứng cục bộ (không commit log): `.local/fee10a-targeted-tests.log`, `.local/fee10a-build.log`, `.local/fee10a-package.log`, báo cáo surefire ở backend/target/surefire-reports. P10.01/Backend P10.02 theo TIEN_DO.md; không có FE kỳ thu, Settings hoặc Phase 11 trong đợt này.

## Phase 9B — 03/12/2026

- Production frontend build và `npm run lint` (ESLint toàn bộ `src`, 0 warning): **đạt** bằng Node portable 22.23.5. `test:format`: **6/6**, `test:intake`: **6/6**. Lượt format đầu bị sandbox chặn spawn tiến trình con (EPERM); chạy lại ngoài sandbox qua đủ 6 test, không thay test để bỏ kiểm tra.
- Backend liên quan: **38/38 qua**, không skip/failure/error: FeeTypeIntegrationTest (12), FeeTypeConcurrencyTest (2), SchemaResourceTest (1), AccountSessionFilterTest (1), TestDatabaseGuardTest (22). Log `.local/fee9b-backend-tests.log`. Migration V17/B17 không thay trong 9B; bằng chứng migration ở mục 9A bên dưới vẫn áp dụng.
- `frontend/tests/fees-browser.mjs`: **70/70 kiểm tra qua** trên Chrome và API Spring Boot/MySQL thật, không mock response danh mục. Xác minh thêm/sửa, trùng mã/tên, thiếu bắt buộc, đơn vị, không có trường đơn giá, mã chỉ SERVICE/MANAGEMENT, xác nhận/hủy ngừng dùng, kích hoạt lại, dữ liệu không đổi khi lỗi, tìm kiếm/lọc trạng thái/phân trang và sửa trang vượt phạm vi. Danh mục tối đa hai loại nên Next phải disabled; kiểm tra thêm API size=1/page=1, không tạo phí ngoài v1.0 để giả nhiều trang.
- Kiểm tra ADMIN và STAFF trên trang/API thật; RESIDENT được tạo qua luồng tiếp nhận có sẵn trong schema test, không có trang/menu quản trị và cả GET danh sách/chi tiết, POST, PUT, PATCH phí đều bị 403. Không dùng endpoint cấp tài khoản trực tiếp để tạo RESIDENT.
- Loading và error/retry được kiểm tra bằng giữ chậm request thật và làm rớt mạng qua Chrome DevTools; không thay dữ liệu API bằng fixture. Lỗi ghi giữ nguyên active, hộp thoại cho phép hủy; validation backend hiển thị tại trường tương ứng. Tooltip hover/focus chỉ tên chức năng, không title trùng; đúng nền #0F172A. Row actions 36×36px, keyboard focus và modal ở trong viewport.
- Đã chụp và xem giao diện thực tế tại 1920×1080, 1440×900, 1366×768, 768×1024 và 390×844, không tràn ngang toàn trang. Dữ liệu chi tiết đọc GET theo ID; bảng/form dùng tên/mô tả/trạng thái do API trả. Giá trị static chỉ là hai lựa chọn mã theo spec và đơn vị VNĐ/m²/tháng, không có dữ liệu phí hoặc đơn giá seed trong frontend.
- Bằng chứng cục bộ: `.local/fee9b-ui-results.json`, `.local/fees-modern-*.png`, `.local/fees-editor-*.png`. Database E2E riêng `bluemoon_fee9b_*_test`, API 8097, Vite 5175 với API_PROXY_TARGET trỏ đúng API test, browser context riêng. Không dùng hay chạy migration vào database ứng dụng.

Chạy lại frontend checks bằng `scripts/frontend.ps1 -Task build`, `-Task lint`, `-Task test:format`, `-Task test:intake`. Backend: `scripts/backend.ps1 -Task test -TestClass FeeTypeIntegrationTest,FeeTypeConcurrencyTest,SchemaResourceTest,AccountSessionFilterTest,TestDatabaseGuardTest`.

Để chạy E2E: chuẩn bị một schema test mới/rỗng có tên `bluemoon_fee9b_<timestamp>_test` và quyền truy cập riêng; backend mới nhất chạy dev profile trên 8097 với DB_URL trỏ schema đó, seed hai tài khoản dev `fee_admin`/`fee_staff` với mật khẩu test `Fee-UI-Test-2026`. Giữ DB_URL môi trường ứng dụng nguyên trạng trong file cấu hình; override chỉ ở process backend test. Vite chạy cổng 5175 với API_PROXY_TARGET=http://127.0.0.1:8097; Chrome headless dùng profile test và cổng debug 9334. Đặt FEE_UI_TEST_SCHEMA đúng schema riêng và FEE_UI_URL=http://127.0.0.1:5175 rồi chạy `node frontend/tests/fees-browser.mjs` từ gốc repo bằng Node portable. Script bắt đầu bằng kiểm tra danh mục rỗng, ghi phí và tạo fixture phân quyền qua API thật; không chạy trên schema đã có dữ liệu ứng dụng. Không dùng tài khoản/mật khẩu thật trong fixture.

Verify toàn bộ backend ở lượt 9A vẫn còn 20 failure/4 error của fixture cư trú V16 như báo bên dưới; 9B không chạy lại hoặc sửa bộ cư trú đó và không khẳng định toàn bộ verify đã xanh. Tiến độ/nghiệm thu Phase 9 chỉ theo TIEN_DO.md; không triển khai Phase 10.

## Phase 9A — 03/12/2026

- `FeeTypeIntegrationTest`: **12/12 qua**, MySQL 8.4 thật và MockMvc/session thật; thêm/sửa/tra cứu/tìm kiếm/lọc/phân trang, ngừng dùng/kích hoạt lại, giới hạn SERVICE/MANAGEMENT/BY_AREA, tên/mã trùng, validation và JSON dư, không nhận đơn giá, 401/403/CSRF, service chặn actor có auth_version cũ, DELETE 405. Dữ liệu mỗi test rollback trong schema test được TestDatabaseGuard bảo vệ.
- `FeeTypeConcurrencyTest`: **2/2 qua**, hai transaction ADMIN/STAFF đồng thời tạo cùng mã hoặc cùng tên; chỉ một transaction commit, transaction còn lại xung đột, không tạo bản ghi trùng. Chỉ dọn fixture có prefix riêng trong schema test.
- `SchemaResourceTest`: **1/1 qua**, baseline B17 đóng gói giống byte-for-byte database/database.sql. B16 lưu snapshot lịch sử trước Phase 9A, không thay checksum cũ.
- `FeeTypeMigrationTest`: **1/1 qua** khi cấu hình hai schema mới/rỗng; tạo V16 từ snapshot B16, thêm sentinel user/apartment, nâng V17 và xác minh giữ nguyên dữ liệu/cột cũ, validate và migrate lại không có thay đổi. Database mới dùng B17; metadata cột/index danh mục khớp đường nâng cấp, unique/CHECK/default bảo vệ cả thao tác SQL trực tiếp. Không reset/drop schema, không chạm database ứng dụng.
- Lệnh API/đồng thời/schema: `scripts/backend.ps1 -Task test -TestClass FeeTypeIntegrationTest,FeeTypeConcurrencyTest,SchemaResourceTest`. Migration: thêm `FEE_MIGRATION_TEST_DB_URL` và `FEE_BASELINE_TEST_DB_URL` rồi chạy `-TestClass FeeTypeMigrationTest`; dùng TEST_DB_USERNAME/PASSWORD có quyền trên hai schema. Cả hai URL phải có tên schema kết thúc `_test`, khác nhau, khác DB_URL và TEST_DB_URL, và chưa có bảng. Thiếu biến thì migration test được skip; không coi skip là đã kiểm tra migration.
- Toàn bộ `scripts/backend.ps1 -Task build` / Maven verify: **140 test, 114 qua, 20 failure, 4 error, 2 skip**. Failure ở 11 HouseholdContactIntegrationTest và 9 HouseholdResidentIntegrationTest; error ở 4 ApartmentIntegrationTest. Fixture cư trú cũ thiếu/sai identity_number so với validation/NOT NULL 12 chữ số của V16 (ví dụ ApartmentIntegrationTest dòng 96 không truyền identity_number). Không sửa test/module cư trú trong Phase 9A. ContactMigrationTest và FeeTypeMigrationTest skip ở lượt chạy toàn bộ do thiếu URL schema mới; migration phí đã chạy riêng và qua.
- Maven `-DskipTests package`: **BUILD SUCCESS**, tạo `backend/target/bluemoon-api-0.1.0-SNAPSHOT.jar`; không được diễn giải là toàn bộ test đã qua. Log cục bộ `.local/fee9a-targeted-tests.log`, `.local/fee9a-migration-tests.log`, `.local/fee9a-backend-build.log`, `.local/fee9a-package.log` không commit. Lượt targeted đầu có một assertion sai thứ tự information_schema; đã thêm ORDER BY ordinal_position và migration test chạy lại qua trên hai schema mới.
- Chưa kiểm tra UI vì Phase 9A không triển khai giao diện; chưa chạy V17 trên database ứng dụng. Không thực hiện tác vụ Phase 10 hoặc sửa dữ liệu cư trú để làm test qua.

## Cách chạy

Khởi động MySQL, cấu hình DB_URL và TEST_DB_URL/TEST_DB_USERNAME/TEST_DB_PASSWORD trong môi trường backend. Tên schema test bắt buộc kết thúc `_test` và khác schema của DB_URL, kể cả khi chỉ đổi hoa/thường, host hoặc tham số kết nối. TestDatabaseGuard kiểm tra trước khi Spring tạo datasource/Flyway; yêu cầu profile test, datasource dùng đúng TEST_DB_URL và Flyway không trỏ sang kết nối khác. Không dùng database ứng dụng làm database test.

Từ gốc dự án:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task build
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task test:format
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task build
```

Backend build chạy Maven verify. Báo cáo chi tiết sinh tự động tại backend/target/surefire-reports, không commit. ContactMigrationTest chỉ chạy khi CONTACT_MIGRATION_TEST_DB_URL trỏ tới một schema test mới, rỗng, khác cả DB_URL và TEST_DB_URL; test dùng chung bộ chặn trước khi mở JDBC, dựng V1–V8 rồi nâng cấp, không reset/xóa schema đang dùng.

Chạy riêng một hoặc nhiều lớp test từ gốc dự án:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task test -TestClass TestDatabaseGuardTest
```

`-TestClass` chỉ dùng với `-Task test`; nhiều lớp ngăn bằng dấu phẩy. Lớp TestDatabaseGuardTest kiểm tra cấu hình trong bộ nhớ, không mở kết nối database và không yêu cầu MySQL đang chạy.

## Các nhóm cần giữ

- Authentication/session/CSRF, thu hồi phiên khi đổi mật khẩu, khóa hoặc đổi quyền; cách ly endpoint dev.
- Hồ sơ và quản trị tài khoản, validation, bảo vệ ADMIN cuối cùng và thao tác đồng thời.
- Căn hộ/hộ/nhân khẩu: lọc, phân trang, phạm vi OWNER cũ, HEAD, chống tạo trùng, rollback khi lỗi giữa transaction.
- Tiếp nhận: email ở users, phone chỉ ở residents; không có residents.email hoặc bản sao phone tài khoản RESIDENT.
- Liên hệ: sửa phone bản thân/thành viên đúng hộ; chặn hộ khác, thành viên chuyển đi, dữ liệu JSON dư và điện thoại sai.
- Yêu cầu chính thức: chưa duyệt không đổi dữ liệu; cư dân không tự duyệt; STAFF duyệt được; từ chối/hủy; không duyệt lại; không ghi đè số điện thoại mới; tên HEAD đã duyệt hiển thị ở auth/me.
- Database mới: dùng baseline duy nhất, đủ các bản ghi khóa/bộ đếm, Hibernate validate thành công. Database cũ vẫn nâng cấp và kiểm tra checksum bình thường.
- Migration liên hệ: giữ giá trị cũ trong archive, không ghi đè email tài khoản khi xung đột; chặn phone trùng ở users và HEAD thứ hai.

## Kết quả đợt hợp nhất schema/tài liệu — 01/12/2026

- Sau khi gộp schema/tài liệu, Maven verify: **78 test, 0 failure, 0 error, 0 skip**, build JAR thành công trên MySQL 8.4. Test dùng schema riêng; không chạy trên database ứng dụng.
- Database mới tạo thành công bằng đúng một baseline B10. Cấu trúc cột và khóa/index khớp với database dựng từ V1–V8 rồi nâng lên V10; dữ liệu liên hệ cũ được giữ đúng quy tắc. Bộ kiểm thử chức năng chạy trên database tạo bằng baseline đều qua.
- File B10 đóng gói trong JAR giống byte-for-byte file schema nguồn ở thư mục database; không có bản schema nguồn thứ hai.
- Frontend build và 6/6 test định dạng đã qua trong đợt chức năng liền trước; lần hợp nhất này không sửa frontend. Chưa kiểm thử thao tác UI bằng trình duyệt trong đợt liên hệ/xét duyệt.
- Các liên kết tài liệu nội bộ đã kiểm tra, không còn trỏ tới hướng dẫn/schema cũ bị xóa. Tài liệu và seed cũ đã sao lưu ra ngoài dự án trước khi bỏ; không giữ một thư mục tài liệu cũ song song trong source.
- Database local đã được sao lưu trước V9/V10. Đợt hợp nhất không reset hoặc sửa dữ liệu ứng dụng.

## Kiểm tra thủ công

1. ADMIN tạo căn hộ, tiếp nhận chủ hộ với username/password/email và phone riêng.
2. Đăng nhập RESIDENT, mở /profile, đổi email và điện thoại bản thân/thành viên; reload kiểm tra dữ liệu.
3. Mở /residence-requests, gửi đề nghị sửa họ tên/CCCD/thông tin cư trú; dữ liệu chính thức phải giữ nguyên trước khi duyệt.
4. Đăng nhập STAFF, kiểm tra và duyệt hoặc từ chối; quay lại RESIDENT kiểm tra kết quả.
5. Thử truy cập ID hộ khác, payload dư, phone sai, hủy/duyệt lại yêu cầu và thu hồi phiên tài khoản cũ khi đổi HEAD.

## Rà soát P01.01 — nền tảng và API health (01/12/2026)

Phát hiện trang gốc dùng dev/overview để kiểm tra kết nối, trong khi endpoint này không tồn tại ngoài profile dev. Trang đã chuyển sang /api/health, không còn yêu cầu thống kê tài khoản/vai trò để xác định kết nối thành công. Khi thử lại, dữ liệu cũ được xóa và request đã hủy không cập nhật kết quả.

Kiểm chứng trong phạm vi P01.01:

- Frontend build: PASS.
- Maven `-Dtest=PhaseOneIntegrationTest,NonDevIsolationTest,HealthFailureTest test`: **7 test, 0 failure/error/skip**, trên schema MySQL test riêng. Health trả UP cả khi không bật dev; lỗi truy cập database trả 503 DATABASE_UNAVAILABLE và không lộ chuỗi kết nối/thông tin bí mật.
- Chrome headless trên ứng dụng local: **5 kiểm tra PASS** — React hiển thị health/MySQL qua Vite proxy; gọi health và không gọi dev/overview; chặn request health thì hiện lỗi + nút thử lại; bỏ chặn và thử lại thì phục hồi; liên kết đăng nhập mở đúng form.
- Lỗi mạng trên trình duyệt được mô phỏng bằng chặn request health, không dừng MySQL hoặc thay đổi dữ liệu ứng dụng. HealthFailureTest mô phỏng lỗi database ở mức test; không tuyên bố đã thử dừng database thật trong đợt này.
- Log local: .local/p01-01-tests.log; kịch bản trình duyệt: .local/check-p01-01.mjs; ảnh: .local/p01-01-health.png. Các artifact này bị Git bỏ qua.

Chủ dự án có thể mở http://127.0.0.1:5173/ để xem trạng thái kết nối, kiểm tra http://127.0.0.1:8080/api/health và bấm Đăng nhập. Trạng thái chờ kiểm tra và bước tiếp theo chỉ theo dõi trong TIEN_DO.md.

## Rà soát P01.02 — cách ly database kiểm thử (01/12/2026)

Mục đích: chạy test trên schema kiểm thử, không dùng nhầm schema ứng dụng. Phát hiện bộ chặn cũ chỉ yêu cầu hậu tố _test, nên không phát hiện khi DB_URL và TEST_DB_URL cùng trỏ tới schema có hậu tố này; test migration mở JDBC riêng cũng chưa dùng chung guard.

Đã bổ sung:

- TestDatabaseGuard yêu cầu profile test, datasource khớp TEST_DB_URL, tên schema kết thúc _test và khác schema DB_URL. So tên không phân biệt hoa/thường; cùng tên ở host khác vẫn bị chặn để tránh alias. Hỗ trợ URL jdbc:mysql một host với tên schema tường minh; từ chối đường dẫn mơ hồ/tham số đổi schema.
- Nếu spring.flyway.url được cấu hình riêng thì phải giống datasource test. DB_URL cần có để đối chiếu, không chỉ cấu hình TEST_DB_URL.
- ContactMigrationTest kiểm tra schema migration khác cả schema ứng dụng và schema test tích hợp trước khi mở JDBC, đồng thời vẫn yêu cầu schema migration rỗng.
- scripts/backend.ps1 có -TestClass để chạy riêng bộ kiểm tra mà không phải chạy các test ghi dữ liệu.

Kết quả:

- `scripts/backend.ps1 -Task test -TestClass TestDatabaseGuardTest`: **22/22 qua**. Các ca gồm tên sai, cùng schema dù khác host/hoa thường/query, datasource/Flyway bị ghi đè, thiếu profile hoặc cấu hình cần thiết và schema migration trùng schema test.
- Thử khởi động Spring test thật với DB_URL/TEST_DB_URL cùng tên guard_collision_test: bị từ chối đúng lỗi `Test database schema must differ from DB_URL`, trước khi tạo lịch sử/chạy migration. Đây là lỗi được mong đợi trong phép thử, không phải kết nối tới database ứng dụng để thử phá dữ liệu.
- Maven verify trên hai schema tích hợp/migration mới, riêng biệt: **101 test, 0 failure/error/skip**, build thành công.
- CHECKSUM TABLE của 9 bảng schema ứng dụng trước/sau toàn bộ suite giống nhau. Cấu hình .env.local không bị sửa. Đây là kết quả quan sát của lần chạy này, không thay thế việc phân quyền database nếu triển khai môi trường khác.
- Artifact local: .local/p01-02-guard-tests.log, .local/p01-02-rejected-startup.log, .local/p01-02-tests.log, .local/p01-02-app-before.txt và .local/p01-02-app-after.txt; không commit.

Tự kiểm tra từ gốc repo bằng lệnh -TestClass TestDatabaseGuardTest ở mục Cách chạy. Kết quả mong đợi: 22 test qua và BUILD SUCCESS; không cần MySQL đang chạy vì bộ test này không mở JDBC. Trường hợp thiếu file backend/.env.local vẫn cần hoàn thành setup theo README trước khi dùng script. Không sửa .env.local để thử trỏ test vào dữ liệu thật. Bước này không thay đổi giao diện; trạng thái chờ chủ dự án kiểm tra theo TIEN_DO.md.

## Rà soát toàn bộ Phase 1 — P01.01 đến P01.05 (01/12/2026)

Theo yêu cầu mới, kiểm tra/sửa toàn bộ Phase 1 trong một lượt, dừng trước Phase 2. Nội dung dưới đây là bằng chứng kiểm chứng, trạng thái chờ chủ dự án theo TIEN_DO.md.

Thay đổi:

- File nguồn schema đổi thành **database/database.sql**. Maven AntRun copy nguyên bytes vào tên kỹ thuật db/migration/B10__database.sql trong target/JAR, không sửa định danh/checksum lịch sử và không duy trì file B10 nguồn thứ hai.
- Script MySQL chờ truy vấn SELECT 1 thành công thay vì chỉ chờ cổng mở. Cảnh báo native client trên stderr không bị coi là truy vấn thất bại khi exit code bằng 0. Stop chờ cổng đóng và không cưỡng bức dừng process khác.
- Setup tôn trọng tên schema test local đã cấu hình và kiểm tra tài khoản kết nối theo quy tắc portable. Trên máy hiện tại, TEST_DB_URL chuyển sang bluemoon_v1_test để tránh lịch sử nhánh cũ; giữ nguyên schema bluemoon_test và cấu hình khác.
- Launcher kiểm tra Node/dependency frontend trước khi khởi động, và báo rõ file stdout/stderr cần đọc nếu backend/frontend thoát.

Kết quả kiểm chứng:

| Kiểm tra | Kết quả |
|---|---|
| Parse toàn bộ script PowerShell | PASS |
| Setup trên cấu hình hiện hữu hai lần | PASS; hash .env.local giữ nguyên sau khi đã chọn schema test mới |
| Dừng/khởi động lại MySQL của dự án | PASS; sau khởi động nhận được SELECT 1 |
| Cài mới với thư mục dữ liệu MySQL rỗng, cấu hình/root/app account/schema mới trong workspace tạm | PASS; setup lần hai giữ nguyên credentials; server gốc được khôi phục và dữ liệu tạm đã dọn |
| Maven verify qua scripts/backend.ps1 -Task build | **102 test, 0 failure/error/skip**, đóng gói JAR thành công |
| Tạo schema mới và nâng cấp V1–V10 | PASS; cột/index khớp và kiểm tra dữ liệu migration qua |
| SchemaResourceTest | PASS; database.sql được đóng gói nguyên bytes dưới tên B10 và không có bản nguồn B10 song song |
| Build frontend | PASS |
| Test định dạng frontend | **6/6 PASS**; chạy ngoài sandbox do Node cần tạo process con |
| Cố tình chiếm 8080/5173 | PASS; chọn 8081/5174 và health qua proxy frontend trả UP/MySQL |
| Khởi động mặc định sau khi giải phóng cổng | PASS; frontend 5173, backend 8080, health qua proxy UP |
| Chrome headless: health thật, không dùng dev overview, lỗi mạng, thử lại và mở đăng nhập | **5/5 PASS** |
| CHECKSUM TABLE của 9 bảng ứng dụng trước/sau toàn bộ đợt | Không đổi |

Phép thử cài mới tái sử dụng binary Node/MySQL portable đã có (`-SkipDownloads`), nhưng dùng datadir và credentials được tạo mới hoàn toàn; không kiểm thử lại tải archive từ Internet. Không cài lại JDK trên máy. Các workspace dữ liệu tạm được dọn sau khi chắc chắn server tạm đã dừng và server gốc dùng đúng .local/mysql/data. Không reset database ứng dụng hoặc database test cũ.

Artifact bị Git bỏ qua: .local/phase1-schema-resource.log, .local/phase1-backend-verify.log, .local/phase1-clean-setup.log, .local/phase1-port-fallback.log, .local/phase1-app-before.txt và .local/phase1-app-after.txt. Phép thử trình duyệt dùng .local/check-p01-01.mjs.

Cách chủ dự án kiểm tra: mở http://127.0.0.1:5173/, xem Đã kết nối/MySQL, mở /api/health trên cùng URL frontend để kiểm tra proxy và bấm Đăng nhập. Schema nguồn phải là database/database.sql. Cách chạy setup/build/bộ chặn theo README và mục Cách chạy ở đầu tài liệu. Nếu chạy build không cung cấp CONTACT_MIGRATION_TEST_DB_URL tới một schema rỗng riêng thì ContactMigrationTest được skip theo thiết kế; đợt kiểm chứng ở trên đã cung cấp biến này để chạy đủ 102 test.

## Rà soát toàn bộ Phase 2 — P02.01 đến P02.04 (01/12/2026)

Phạm vi: form đăng nhập/đăng xuất, cookie/CSRF, giữ/thu hồi phiên và điều hướng frontend. Dừng sau Phase 2, không chuyển sang các thay đổi role/schema của Phase 5.

Đã sửa:

- LoginRequest từ chối trường dư như role/userId/active. Password được giữ nguyên; form chặn trường chỉ có khoảng trắng và giới hạn kích thước theo DTO.
- AccountSessionFilter hủy phiên/cookie khi tài khoản bị khóa/thu hồi và trả 401 UNAUTHENTICATED trước khi CSRF che mất nguyên nhân trên yêu cầu ghi. Public CSRF/login vẫn cho phục hồi token/đăng nhập theo security policy.
- Lỗi truy cập database trong bước xác thực phiên trả JSON 503, không hủy session hợp lệ; lỗi không lộ chi tiết kết nối. Ca này được mô phỏng bằng lỗi repository trong unit test, không dừng database thật để thử.
- AuthProvider/API bỏ qua refresh/401 thuộc ngữ cảnh đăng nhập cũ; refresh trong cùng phiên không che mất 401 thu hồi phiên thật. Dùng thứ tự riêng cho các refresh đồng thời. Lỗi mạng khi kiểm tra phiên cho phép thử lại.
- Login không có request CSRF phụ sau khi đã thành công; các form ghi tự lấy token mới. Logout chỉ xóa trạng thái sau khi server xác nhận; không gọi thêm request lấy token ẩn danh không cần thiết. Phiên mất khi đang dùng có thông báo, khách mở lần đầu không bị báo nhầm hết phiên.

Kết quả:

- Maven verify: **107 test, 0 failure/error/skip** trên schema test tích hợp và migration mới; JAR thành công. AuthIntegrationTest có 12 test, AccountSessionFilterTest có 1 test. Bổ sung RESIDENT login, khoảng trắng password, trường dư, stale write/cookie và phục hồi CSRF. Test stale password write được đổi kỳ vọng từ 403 sang 401 theo hợp đồng mới.
- Frontend build: PASS.
- Chrome headless: **27/27 kiểm tra PASS**, gồm 9 ca dùng React AuthProvider/API thật với fetch giả lập để điều khiển thứ tự phản hồi và 18 ca UI/API thật trên dịch vụ riêng trỏ tới database test. Không dùng tài khoản/dữ liệu ứng dụng để khóa hoặc đổi quyền trong các ca browser.
- Các ca race: login thành công không cần post-login CSRF fetch; anonymous refresh tới muộn không xóa login mới; refresh cũ không phục hồi user sau logout; 401 của ngữ cảnh cũ không thu hồi login mới; 401 thật của cùng phiên vẫn có hiệu lực dù vừa refresh; mạng lỗi/thử lại; sai password không thành thông báo hết phiên. Fixture dùng StrictMode và cùng module API với provider để không tạo sai lệch do module cache/HMR.
- UI thật: khách vào dashboard về login; khách mới không có cảnh báo hết phiên; form trống/sai password; khóa form/chặn gửi trùng; ADMIN login; cookie HttpOnly; reload giữ phiên; login khi đã có phiên về dashboard; logout lỗi mạng và thử lại; logout + Back; STAFF/RESIDENT login, bị chặn /users và được thông báo khi server session đã mất.
- Tài khoản RESIDENT UI tạm chỉ tạo trong schema test và được dọn sau kiểm tra. Trang probe React tạm được xóa; dịch vụ test riêng được dừng. Ứng dụng chính được khởi động lại để nhận filter mới.

Artifact local: .local/phase2-backend-tests.log, .local/phase2-browser.log, .local/check-phase2.mjs; không commit. Các trang probe không nằm trong source/bản build giao cho người dùng. Không thay đổi SQL/schema trong Phase 2.

Cách chủ dự án kiểm tra thực tế nằm trong TIEN_DO.md. Không suy ra đã hoàn thành bỏ OWNER, tài khoản STAFF quản lý cư dân hoặc mọi nghiệp vụ cư trú từ kết quả Phase 2 này.
# Rà soát Phase 3 — 01/12/2026

Đã sửa header và tiêu đề tab dùng chung `pageTitle`, bổ sung icon/tên truy cập cho mục yêu cầu nhân khẩu trong navigation, cho sidebar desktop cuộn và phân trang xuống dòng khi hẹp. Không thay đổi backend hoặc database.

- Production build frontend thành công.
- 6 test định dạng qua. Node test runner bị sandbox chặn tạo tiến trình con (`spawn EPERM`); chạy lại cùng các test với `--experimental-test-isolation=none` thì 6/6 qua.
- 25 kiểm tra Chrome headless qua: tiêu đề 10 route, menu thu gọn, phân trang, bảng tải/rỗng/lỗi/thử lại, focus Hủy khi mở modal, Escape và trả focus, xác nhận, menu mobile và đóng khi chuyển trang, không tràn ngang trang mẫu ở 360px, sidebar có cuộn.
- Browser dùng React/router/CSS/component thật và API đọc giả lập, không truy cập tài khoản hoặc ghi dữ liệu thật. Trang chi tiết hộ/căn hộ nhận 404 giả lập để kiểm tra layout; không thay cho kiểm thử nghiệp vụ các phase sau. Script local: `.local/check-phase3.mjs` (ignored).
- Hướng dẫn nghiệm thu thủ công và trạng thái phase chỉ theo `TIEN_DO.md`. Dừng ở Phase 3 chờ chủ dự án kiểm tra.

# Rà soát Phase 4 — 01/12/2026

Sửa frontend hồ sơ/liên hệ: lưu phone HEAD không tải lại toàn trang và không làm mất bản nháp phone thành viên khác; thêm Hủy cho từng thành viên; chống submit trùng bằng ref; trạng thái rỗng và ẩn liên hệ khi hồ sơ đang tải/lỗi. Không sửa backend, API hoặc schema.

- Frontend production build qua.
- 24 test backend liên quan qua: ProfileIntegrationTest (10), PasswordIntegrationTest (9), HouseholdContactIntegrationTest (5), 0 lỗi/thất bại. Kiểm tra nguồn email/phone, NULL, validation, CSRF, chống chèn trường, khác hộ, họ tên cư dân cần duyệt, đổi mật khẩu thu hồi phiên, giới hạn UTF-8 và cập nhật mật khẩu đồng thời. Không chạy lại toàn bộ suite trong đợt này.
- 22 kiểm tra Chrome UI/API thật qua trên backend port 18084 và Vite port 18174 nối schema test riêng: ADMIN/STAFF sửa hồ sơ, Hủy, validate email, reload, cập nhật tên header; RESIDENT tên chỉ đọc, email sửa trực tiếp, phone HEAD/thành viên, giữ draft khác khi lưu HEAD, Hủy, lỗi phone, chống submit trùng; mật khẩu xác nhận sai/current sai/Hủy/đổi thành công/đăng nhập lại bằng mật khẩu mới.
- Ca submit trùng cố ý làm chậm request phone; backend và nội dung phản hồi vẫn thật. Các ca khác không giả lập phản hồi API. Dữ liệu hộ/thành viên/tài khoản cư dân chỉ tạo trong schema test, đã dọn; dịch vụ test do đợt này khởi chạy đã dừng. App chính vẫn hoạt động tại port 5173.
- Bằng chứng local (ignored): `.local/phase4-backend-tests.log`, `.local/phase4-browser.log`, `.local/check-phase4.mjs`. Quy trình tiến độ và test thủ công xem TIEN_DO.md; dừng ở Phase 4 chờ kiểm tra.

# Điều chỉnh mật khẩu tối thiểu 6 ký tự — 01/12/2026

Đồng bộ backend/frontend cho đổi mật khẩu, tạo tài khoản, tiếp nhận/đổi chủ hộ và seed dev: tối thiểu 6 ký tự, tối đa 72 byte UTF-8. Bổ sung ca đổi sang `abc123` và đăng nhập lại; test liên hệ/đổi chủ hộ cũng dùng mật khẩu 6 ký tự, mật khẩu 5 ký tự vẫn bị từ chối.

Toàn bộ 108 test backend qua, 0 thất bại/lỗi/bỏ qua, gồm migration trên schema mới riêng. Frontend production build qua. App chính đã khởi động lại backend và health qua proxy port 5173 trả UP. Maven verify hoàn tất test nhưng bước repackage JAR bị khóa file JAR đang dùng trên Windows; không tuyên bố build JAR thành công. Lần chạy kiểm chứng dùng pool Hikari 2 kết nối/context để tránh chạm giới hạn MySQL khi nhiều app local cùng chạy. Log: `.local/password-min6-build.log`.



Chặn cấp OWNER: UserManagementIntegrationTest 17/17 qua; frontend build qua. Ca mới xác nhận POST tạo OWNER và PATCH gán OWNER trả 400, không tạo/sửa user. Log .local/owner-rejection-tests.log. Đây là chặn cấp mới, chưa phải migration dữ liệu/schema 3 role.
# Rà soát Phase 5 — 01/12/2026

Kết quả cuối: **108 test backend qua, 0 thất bại/lỗi/bỏ qua**, frontend production build qua, **17 kiểm tra Chrome UI/API thật qua** trên database test riêng. Log ignored: `.local/phase5-backend-final.log`, `.local/phase5-migration-tests.log`, `.local/phase5-browser.log`; browser harness `.local/check-phase5.mjs`.

- Chỉ còn ADMIN/STAFF/RESIDENT trong schema hiện tại, Java enum, TypeScript, security và lựa chọn giao diện. Test SQL xác nhận không ghi được OWNER, test DTO chặn payload role cũ. API gán OWNER vào căn hộ đã ngừng, trả 410, không ghi dữ liệu.
- STAFF chỉ đọc danh sách RESIDENT, cấp RESIDENT với mật khẩu 6 ký tự, sửa email, khóa/mở trong phạm vi cư dân; bị chặn thao tác ADMIN/STAFF hoặc đổi quyền. Test request giả mạo role/ID, bảo vệ ADMIN cuối cùng và thao tác đồng thời. Cư dân không đổi trực tiếp họ tên qua quản lý tài khoản; phone đọc từ HEAD, không tạo bản sao trong users.
- Theo quyết định mới của chủ dự án, hộ đang ACTIVE không được khóa tài khoản: cả ADMIN/STAFF nhận 409 HOUSEHOLD_STILL_RESIDING, active/auth_version không đổi, phiên vẫn hợp lệ. Backend fixture chuyển hộ sang INACTIVE rồi xác nhận khóa được và phiên cũ bị thu hồi. Đây không phải nghiệm thu luồng chuyển đi UI (Phase 7). Tài khoản chưa gắn hộ không có hộ ACTIVE để bảo vệ.
- Migration: database mới dùng B11 từ database/database.sql nguyên bytes; B10 cũ chuyển vào lịch sử với nguyên nội dung để giữ checksum. ContactMigrationTest dựng V1–V8, nâng V10, tạo fixture OWNER để xác nhận V11 dừng và không tự chuyển/xóa; sau xử lý fixture rõ ràng mới nâng V11 và so cột/index với B11. Fixture dựng legacy loại B10 khỏi thư mục tạm để không vô tình dùng baseline thay vì V1–V8.
- Database local đã backup vào `database/backups/phase5-before-role-migration.sql` trước nâng cấp. Đã xác nhận V11 success, cột role là enum('ADMIN','STAFF','RESIDENT'), bốn user được giữ nguyên (1 ADMIN, 2 STAFF, 1 RESIDENT), không còn OWNER hoặc liên kết owner_user_id. Không đoán/gán hộ cho vietanhcho.
- Browser dùng backend thật port 18085 và frontend port 18175, schema test riêng; gồm 3 lựa chọn role, STAFF không thấy quản trị, cấp với 6 ký tự/loại 5 ký tự, email, khóa/mở tài khoản không gắn hộ, chặn khóa hộ đang cư trú, lỗi ADMIN cuối, chống payload nâng quyền và route 403 cho RESIDENT. Đã dọn các user/hộ/cư dân/căn hộ thử và dừng các dịch vụ do đợt này tạo; không dừng dịch vụ khác.
- Full test cuối giới hạn Hikari pool 2 và Spring test context cache 2 để cùng tồn tại với app local trên MySQL max_connections=30. Không sửa giới hạn kết nối server. Các lượt lỗi fixture baseline và thiếu kết nối trước đó đã được xử lý, kết quả cuối ở log phase5-backend-final.
- App chính đã khởi động lại và health qua proxy 5173 trả UP. Dừng ở Phase 5; title/portal RESIDENT, tầng/mã căn hộ, bỏ cột owner/payer/status và vòng đời hộ tiếp tục theo Phase 6–7. Tiến độ và hướng dẫn test thủ công chỉ ở TIEN_DO.md.

# Phase 6, phần P06.01a — tra cứu căn hộ, 01/12/2026

**Dọn workspace theo yêu cầu 01/12/2026:** đã xóa script kiểm tra tạm, profile Chrome, ảnh chụp và log cũ trong `.local`, cùng frontend/dist và output test Maven. Các đường dẫn `.local` nêu bên dưới là dấu vết lịch sử, không còn được lưu; kết quả kiểm thử vẫn ghi tại đây, các test chính thức vẫn trong source. Giữ log đang được tiến trình sử dụng, dữ liệu MySQL, cấu hình local và công cụ/dependency. Backup trước V11 hiện ở `database/backups/phase5-before-role-migration.sql` (ignored).

Cập nhật bố cục bộ lọc theo góp ý: frontend build qua; 26 ca Chrome qua, gồm 16 ca tra cứu và 10 ca responsive/căn hàng/chiều cao/không tràn tại 1440, 1024 và 390px. Đã kiểm tra ảnh desktop/mobile. Log/harness: `.local/phase6-filters-browser.log`, `.local/check-phase6-filters.mjs`; ảnh `.local/phase6-filters-{desktop,tablet,mobile}.png`. Dùng API đọc giả lập; không đổi backend hoặc dữ liệu.

Chỉ sửa frontend đọc/điều hướng: giữ query bộ lọc/trang/sắp xếp từ danh sách qua chi tiết và quay lại; hiển thị chủ hộ từ hộ đang cư trú theo DTO hiện tại, không từ owner cũ; không hiện đại diện hộ INACTIVE như chủ hộ hiện tại; bỏ hướng dẫn gán OWNER và xóa lỗi lọc tầng khi URL đổi. Không thay đổi API, database, quyền hoặc nghiệp vụ thêm/sửa.

- Frontend production build qua.
- ApartmentIntegrationTest 14/14 qua trên MySQL test: backend tra cứu, validation, quyền và các hồi quy căn hộ hiện có. Không chạy lại toàn bộ backend trong đợt nhỏ này.
- 16 kiểm tra Chrome qua với React/router/component thật, API đọc giả lập: bộ lọc/trang từ URL, nguồn chủ hộ, link quay lại giữ ngữ cảnh, reload, tầng lỗi, đổi lọc về trang đầu, mạng lỗi/thử lại, tải, căn trống/hộ inactive, chi tiết không tồn tại, kết quả rỗng và trang vượt giới hạn.
- Browser không ghi dữ liệu, không tạo user/hộ/căn hộ thật; không dùng để nghiệm thu dữ liệu cư trú hoặc form thêm/sửa mới. Log/harness ignored: `.local/phase6-01-backend.log`, `.local/phase6-01-browser.log`, `.local/check-phase6-01.mjs`.
- Dừng ở P06.01a để chủ dự án test; hướng dẫn và phần tiếp theo chỉ theo TIEN_DO.md.

# Phase 6, phần P06.02 → P06.06 và khảo sát chỉ đọc P07.01 — 01/12/2026

Phạm vi: chuẩn hóa căn hộ độc lập 6 cột (`V12__independent_apartments.sql` + `database/database.sql`/`B12`), bỏ hoàn toàn `owner`/`payer`/`status`/`apartment_code_sequence`, hỗ trợ nhập tay `code` + tầng `1..30` + diện tích `DECIMAL(10,2)`, quyền `ADMIN`/`STAFF` thêm/sửa/tra cứu, `RESIDENT` chỉ đọc căn hộ thuộc hộ ACTIVE mình, khảo sát chỉ đọc `P07.01` và giữ nguyên cấu trúc bảng `households`/`residents`/`residence_requests`.

- **Sao lưu & dọn dữ liệu lệch trước migration:** sao lưu database local `bluemoon` tại `database/backups/bluemoon-before-phase6-independent-apartments.sql` (ignored), xác nhận `apartments.id = 2` (`CH-000002`, tầng 32) có 0 hộ tham chiếu rồi xóa đúng bản ghi test này, giữ nguyên `id = 1` (`CH-000001`).
- **Backend (`scripts/backend.ps1 -Task build` / Maven `verify`):** **105 test chạy: 104 pass, 0 fail, 0 error, 1 skip** (`ContactMigrationTest` skip khi không truyền `CONTACT_MIGRATION_TEST_DB_URL`); gồm **11 test `ApartmentIntegrationTest`** (tìm/lọc `VACANT`/`OCCUPIED`/tầng `1..30`/sort, thêm/sửa mã phòng tay bởi `ADMIN` & `STAFF`, chặn trùng mã 409, chặn trường cũ `400 INVALID_REQUEST`, boundary `DECIMAL(10,2)` tới `99999999.99`, hộ `INACTIVE` trả `VACANT`/`household: null`, ma trận quyền `RESIDENT` chỉ xem căn ACTIVE của mình & trả 403 cho căn khác/không tồn tại/hộ cũ, chặn xóa 405, constraint DB và thu hồi phiên trước khi ghi) và đóng gói `backend/target/bluemoon-api-0.1.0-SNAPSHOT.jar` thành công.
- **Kiểm chứng đường nâng cấp schema (`ContactMigrationTest` với `CONTACT_MIGRATION_TEST_DB_URL` trỏ schema rỗng `bluemoon_mig_test`):** **1/1 PASS** (dựng V1→V8, nâng V9→V10→V11→V12 và đối chiếu `information_schema.columns`/`statistics` khớp 100% `B12`/`database/database.sql`, sau đó xóa schema tạm `bluemoon_mig_test`).
- **Frontend:** chạy trực tiếp bằng Node portable trong `.tools/node-v22.23.5-win-x64/node.exe`: `node.exe --experimental-strip-types --test tests/format.test.ts` (**6/6 PASS**), `tsc -b --pretty false` (**0 lỗi**) và `vite build` (**58 modules, built in 3.41s**). Ghi chú kỹ thuật: `scripts/frontend.ps1` gọi `npm.cmd` bị treo không xuất output trong subshell tự động hóa trên Windows nên đã chạy trực tiếp các lệnh tương ứng của `frontend/package.json`.
- **Áp dụng thực tế trên database `bluemoon`:** chạy kiểm tra JAR vừa build (`GET /api/health` trả `{"status":"UP","application":"BlueMoon API","database":"MySQL"}`) và dừng tiến trình kiểm tra; xác nhận `bluemoon.flyway_schema_history` ghi nhận `V12__independent_apartments.sql` (`success = 1`), `bluemoon.apartments` còn đúng 6 cột và 1 bản ghi `id = 1` (`CH-000001`), không còn bảng `apartment_code_sequence`.
- **Hạn chế:** chưa chạy bộ Chrome tự động trong đợt này; phần kiểm thử tay giao diện 3 role thực hiện theo hướng dẫn tại `TIEN_DO.md` trước khi chuyển tiếp `P07.02`.

## Phase 7 — kiểm chứng P07.02a, 01/12/2026

- `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/backend.ps1 -Task test -TestClass HouseholdResidentIntegrationTest`: 7/7 PASS trên MySQL `bluemoon_v1_test`, BUILD SUCCESS. Test mới kiểm tra thiếu/null ngày chuyển vào ở cả hai API tạo hộ, không tạo dở tài khoản/hộ; tiếp nhận hợp lệ bằng STAFF; cập nhật thiếu/null ngày bị chặn và giữ nguyên ngày/ghi chú cũ. Các ca hợp lệ tạo/sửa, quyền, đồng thời và rollback hiện có trong lớp này vẫn qua.
- `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/frontend.ps1 -Task build`: TypeScript và production build PASS, 58 modules.
- Chưa kiểm thử trình duyệt và chưa chạy toàn bộ backend suite trong đợt này. Chưa thêm migration hoặc thay đổi dữ liệu database ứng dụng. Hướng dẫn kiểm tra thủ công và điểm dừng theo TIEN_DO.md.

## Giao diện quản lý căn hộ theo tham khảo — 01/12/2026

- Backend `scripts/backend.ps1 -Task test -TestClass ApartmentIntegrationTest`: 12/12 PASS, BUILD SUCCESS trên MySQL test. Bổ sung kiểm tra thống kê tổng/đang ở/trống theo dữ liệu ACTIVE/INACTIVE; API lịch sử giữ ID hộ, ngày đến, không suy ra ngày đi; ADMIN/STAFF đọc được, RESIDENT không xem thống kê hoặc lịch sử kể cả căn của mình; căn không tồn tại trả 404. Các ca căn hộ hiện có tiếp tục qua.
- Frontend production build PASS. Không sửa schema, migration hoặc dữ liệu ứng dụng.
- Chrome headless chạy React/router/component thật với API đọc giả lập: 12 kiểm tra PASS, gồm đúng hai thao tác mỗi dòng, bỏ nút thêm hộ ở danh sách, icon/nhãn tooltip, modal đúng ba trường, ba phần chi tiết, link hộ cũ/hiện tại, tiếp nhận gán cố định căn, không tràn trang desktop/mobile 390px, RESIDENT không có quản lý/lịch sử và không phát sinh API ghi. Harness ignored `.local/check-apartment-ui.mjs`; ảnh `.local/apartment-list-desktop.png`, `.local/apartment-detail-desktop.png`, `.local/apartment-list-mobile.png`. Đã xem ảnh desktop để rà bố cục; dữ liệu trong ảnh là giả lập, không phải số liệu thực tế.
- Giới hạn: chưa kiểm tra thao tác ghi qua trình duyệt với API thật. Lịch sử chỉ đọc các hộ còn liên kết theo V12; ngày đi và nhiều đợt cư trú đầy đủ vẫn phụ thuộc phần migration Phase 7 tiếp theo.

## Cập nhật thành viên từ hồ sơ cư dân — 01/12/2026

- Frontend production build PASS. Tái sử dụng API liên hệ và yêu cầu UPDATE_RESIDENT hiện có; không thay đổi backend/schema/quyền.
- Chrome headless với React/router thật và API giả lập: 9 kiểm tra PASS (mỗi thành viên có nút cập nhật, hiển thị người khác trong hộ, modal điện thoại đúng người, Hủy đóng không ghi, link mở đúng thành viên, điền sẵn CCCD/ngày sinh, giữ luồng xét duyệt, mobile không tràn trang, không phát sinh API ghi). Harness ignored `.local/check-member-profile.mjs`.
- Chưa gửi/duyệt yêu cầu hoặc cập nhật điện thoại trên dữ liệu thật trong đợt này. Cần chủ dự án kiểm tra bằng RESIDENT có hộ ACTIVE và tài khoản BQT xét duyệt; không xem kiểm thử API giả lập là nghiệm thu luồng ghi thực tế.

## Thêm thành viên qua yêu cầu P08.02a — 01/12/2026

- Toàn bộ backend `scripts/backend.ps1 -Task test`: 109 test chạy, 108 PASS, 0 fail/error, 1 skip (ContactMigrationTest không bật biến môi trường trong suite). HouseholdContactIntegrationTest 8/8, gồm thêm yêu cầu chưa tạo thành viên, STAFF duyệt tạo đúng một thành viên/điện thoại và không thêm users, cư dân không được duyệt, chặn duyệt lặp/HEAD/householdId giả, hủy/từ chối không tạo thành viên, không hủy hộ khác, duyệt hộ ngừng cư trú rollback giữ PENDING. Fixture tiếp nhận đã bổ sung ngày đến bắt buộc theo P07.02a.
- ContactMigrationTest chạy riêng với schema mới `bluemoon_addmember_20261201222609_test`: 1/1 PASS, nâng V1–V13 giữ yêu cầu UPDATE_RESIDENT/PENDING cũ, đối chiếu từng cột/index với database test hiện tại ở V13. B12 lịch sử giữ nguyên bytes trước thay đổi; SchemaResourceTest kiểm tra canonical schema đóng gói B13.
- Frontend production build PASS. Chrome headless/React thật với API giả lập: 7 kiểm tra PASS (nút Thêm thành viên tại hồ sơ, form mới trống/không chọn hộ khác, không tài khoản, đúng một POST add-member và payload đúng, mobile, Hủy không gửi). Harness ignored `.local/check-add-member.mjs`; log backend `.local/add-member-backend.log`, migration `.local/add-member-migration.log`.
- Chưa áp V13 lên database ứng dụng hoặc thêm dữ liệu hộ thật. Kiểm tra thủ công theo TIEN_DO.md sau khi khởi động lại backend. REMOVE_RESIDENT và nền tảng residence_events chưa thuộc phần này.

## Tách Hộ gia đình / Yêu cầu của tôi cho RESIDENT — 01/12/2026

- Frontend production build PASS (63 modules), kiểm tra diff không có lỗi whitespace. Hai route mới `/my-household`, `/my-requests`, link cũ chuyển đến trang tương ứng; trang hồ sơ không còn bản sao form quản lý thành viên.
- Toàn suite backend: 111 test chạy, 110 PASS, 0 fail/error, 1 skip ContactMigrationTest khi không bật biến môi trường. Sau đó bổ sung ca duyệt đồng thời và chạy riêng HouseholdContactIntegrationTest: 11/11 PASS, hai người duyệt nhận 200/409, chỉ một nhân khẩu và một event. Log `.local/resident-redesign-backend.log`, `.local/resident-final-contact-tests.log` (ignored).
- Kiểm thử API bao gồm: chỉ lấy hộ của phiên; số nhân khẩu không tính yêu cầu PENDING; ADD chỉ tạo event khi duyệt, startDate vào effective_date, note vào residents.note; không tạo tài khoản; chặn HEAD/hộ giả; ngày thiếu/tương lai/trước ngày sinh hoặc ngày hộ đến; thống kê 25 yêu cầu trên hai trang vẫn đúng toàn bộ, lọc CANCELLED và không lộ yêu cầu hộ khác; sửa hồ sơ không được đổi status đăng ký cư trú. Sửa điện thoại vẫn trực tiếp và không bị duyệt hồ sơ ghi đè.
- Cài mới dùng B14 trên `bluemoon_resident_baseline_20261201224627_test`: HouseholdContactIntegrationTest + SchemaResourceTest 11/11 PASS tại thời điểm đó. ContactMigrationTest riêng trên schema mới `bluemoon_resident_upgrade_20261201224627_test`: 1/1 PASS, nâng V1–V14 và đối chiếu cột/index với baseline B14 thật; yêu cầu UPDATE_RESIDENT/PENDING cũ được giữ nguyên. Log `.local/resident-baseline-test.log`, `.local/resident-migration-test.log`.
- Chrome headless với React/router thật, API giả lập: 15 kiểm tra PASS cho sidebar hai menu, danh sách không dropdown, nhân khẩu chính thức, pending riêng, modal đủ ngày/ghi chú/không HEAD, payload tự xác định hộ, lưu phone, thống kê đủ năm ô, lý do từ chối, hủy chuyển CANCELLED và không hủy lại, desktop/mobile không tràn trang. Harness `.local/check-resident-redesign.mjs`, ảnh `.local/resident-household-desktop.png`, `.local/resident-requests-desktop.png`, `.local/resident-add-mobile.png` (ignored). Đã xem ảnh desktop và modal mobile; số liệu trong ảnh là giả lập.
- Database ứng dụng: sao lưu trước nâng cấp tại `database/backups/bluemoon-before-v14-resident-ui.sql` (ignored). Phát hiện bảng residence_events cũ không thuộc lịch sử Flyway, 0 dòng, FK trỏ phase7_legacy_households/phase7_legacy_residents. V14 lần đầu dừng vì bảng trùng. Giữ nguyên bảng cũ bằng RENAME sang phase7_legacy_residence_events, dùng Flyway repair sau khi kiểm tra chỉ có V14 failed; không thay checksum migration đã áp dụng. Khởi động lại đúng backend BlueMoon; V13/V14 success, không còn failed migration, health UP. Đối chiếu trước/sau giữ nguyên users=5, households=1, residents=1, residence_requests=0; cả bảng event mới/cũ 0 dòng. Không thêm người hay yêu cầu thử vào dữ liệu thật.
- Giới hạn: kiểm thử ghi qua API thật chạy trên database test; browser dùng API giả lập. Cần chủ dự án kiểm tra thủ công bằng tài khoản RESIDENT có hộ. Nền tảng sự kiện mới chỉ nối luồng duyệt ADD/UPDATE; các nghiệp vụ đời hộ, đổi chủ hộ, đăng ký cư trú và REMOVE_RESIDENT còn theo tiến độ riêng.

## Phase 7 — Vòng đời cư trú V15 (DB/BE/FE) — 02/12/2026

- Frontend `scripts/frontend.ps1 -Task test:format`: **6/6 PASS** (`tests/format.test.ts`).
- Frontend `scripts/frontend.ps1 -Task build`: **`tsc -b && vite build` PASS** (67 modules transformed, tạo bundle tại `frontend/dist/`).
- Backend `scripts/backend.ps1 -Task build` (chạy trên MySQL test `127.0.0.1:3307/bluemoon_test`, giữ lịch sử Flyway tới `V15`): **BUILD SUCCESS**, **114 test chạy, 113 PASS, 0 fail/error, 1 skipped** (`ContactMigrationTest` bỏ qua khi không bật biến `CONTACT_MIGRATION_TEST_DB_URL`):
  - `AccountSessionFilterTest`: 1/1
  - `ApartmentIntegrationTest`: 12/12
  - `AuthIntegrationTest`: 12/12
  - `HealthFailureTest`: 1/1
  - `HouseholdContactIntegrationTest`: 11/11
  - `HouseholdResidentIntegrationTest`: 9/9 (tiếp nhận đợt cư trú mới, chặn `move_in_date` thiếu/tương lai, đổi chủ hộ nguyên tử + khóa/thu hồi phiên cũ, thành viên rời hộ `active = false`, chuyển đi cả hộ giải phóng căn hộ + giữ lịch sử + cho phép tiếp nhận đợt mới và tái sử dụng CCCD, chặn trường V14 cũ `code`/`status`/`dateOfBirth`/`nationalId`)
  - `NonDevIsolationTest`: 1/1
  - `PasswordIntegrationTest`: 10/10
  - `PhaseOneIntegrationTest`: 5/5
  - `ProfileIntegrationTest`: 10/10
  - `SchemaResourceTest`: 1/1 (kiểm tra canonical schema đóng gói `B15__database.sql`)
  - `TestDatabaseGuardTest`: 22/22
  - `UserManagementIntegrationTest`: 18/18
- Lưu ý: database ứng dụng local (`127.0.0.1:3307/bluemoon`) đang ở `V14` với dữ liệu `households.id = 1` đã có `move_in_date = 2026-11-30`; cần khởi động lại backend để Flyway áp dụng `V15` và chủ dự án kiểm thử tay trên trình duyệt cho 3 vai trò (`ADMIN`, `STAFF`, `RESIDENT`).




## Tiếp nhận toàn bộ hộ — 02/12/2026

- `npm --prefix frontend run build`: PASS (TypeScript và Vite).
- Maven với repository `.cache/m2`, `-Dtest=IntakeValidationTest test`: PASS, 2 tests (định danh thiếu/ngắn/chứa chữ, phone null, định danh đã tồn tại và HEAD thứ hai).
- `git diff --check`: PASS.
- Chưa chạy tích hợp MySQL hoặc áp V16 lên database hiện có; chưa xác nhận rollback/concurrency bằng thử nghiệm thực tế. Chưa kiểm thử trình duyệt hoặc đầy đủ ma trận yêu cầu. Test tích hợp cũ dùng định danh 8–20 ký tự cần chuyển fixture sang 12 chữ số trước khi chạy toàn bộ.
- Schema chuẩn được đóng gói thành B16; build sạch khi chuyển từ B15 để bỏ artifact B15 cũ trong target.

Lệnh Maven `clean test` offline chưa chạy được vì cache thiếu maven-clean-plugin 3.4.1. Lệnh `test` riêng chạy thành công; không coi đây là xác nhận build sạch.


## Sửa validation từng bước tiếp nhận — 02/12/2026

- Nút chuyển bước luôn type=button, preventDefault và key riêng với nút xác nhận để tránh submit khi React cập nhật bước. Chỉ bước xác nhận gửi API tạo hộ.
- Mỗi bước kiểm tra dữ liệu frontend và `POST /api/household-intake/validate?step=0|1|2` trước khi chuyển. API chỉ kiểm tra, không tạo tài khoản/hộ/nhân khẩu. Tên đăng nhập/định danh đã tồn tại và căn hộ có người ở chặn chuyển bước; API tạo vẫn kiểm tra lại trong transaction.
- Lỗi có tên trường và thành viên trong phần tổng hợp; lỗi hiện ngay dưới input, tự chuyển về bước có lỗi, mở trình sửa thành viên và focus đúng input. Payload sai kiểu/định dạng trả đường dẫn trường khi Jackson cung cấp được; không phản hồi lại giá trị cá nhân.
- `npm --prefix frontend run test:intake`: PASS, 6 ca validation (thiếu dữ liệu, định dạng, ngày sai/tương lai, trùng định danh, HEAD thứ hai, dữ liệu bước trước và ánh xạ lỗi).
- Maven offline với `.cache/m2`, `-Dtest=IntakeValidationTest,IntakeStepValidationTest test`: PASS, 6 ca tổng; kiểm tra payload JSON thực qua MockMvc, đường dẫn lỗi member, và kiểm tra dữ liệu đã tồn tại bằng mock repository; không dùng database thật.
- Chrome headless tại `http://127.0.0.1:5174/tests/intake-browser.html`: PASS, 10 kiểm tra với API giả lập. Đã tái hiện thao tác từ bước 1 đến xác nhận; thiếu dữ liệu/trùng username bị chặn; member thiếu trường có lỗi dưới input; phần sửa chưa lưu chặn đi tiếp; bấm Tiếp tục ở bước 3 không gửi API tạo; lỗi member ở lần gửi cuối mở đúng editor/ô; sửa và gửi lại thành công.
- Fixture trình duyệt: `frontend/tests/intake-browser.html`, `frontend/tests/intake-browser.tsx`. Chạy Vite rồi mở đường dẫn `/tests/intake-browser.html`; kết quả PASS/FAIL ở cuối trang. Bằng chứng lần chạy headless nằm `.local/intake-browser-result.html` (không commit).
- Frontend build PASS. Chưa chạy lại tích hợp trên MySQL thật cho thay đổi này. Cần khởi động lại backend đang chạy để nhận endpoint validation mới.


## Xử lý 404 validation trên backend đang chạy — 02/12/2026

Nguyên nhân đã xác nhận thực tế: frontend qua proxy `http://127.0.0.1:5173` gọi `POST /api/household-intake/validate?step=0` trả 404; backend là tiến trình cũ khởi động trước khi thêm endpoint. Đã sao lưu database `bluemoon` bằng mysqldump trong `.local/intake-before-v16-*.sql`, rà soát định danh (0 sai/thiếu, 0 nhóm trùng), xác minh tiến trình thuộc dự án rồi khởi động lại bằng `scripts/backend.ps1 -Task dev`. Backend mới đã áp V16 thành công và phục vụ cùng cổng 8080 qua proxy frontend hiện có.

Kiểm tra trên backend/MySQL thật, có đăng nhập ADMIN và CSRF, qua chính frontend proxy 5173:

- Validation step=0, step=1, step=2: đều HTTP 204 với dữ liệu hợp lệ.
- Định danh thành viên không hợp lệ: HTTP 400, fieldErrors có chính xác `members[0].identityNumber`.
- Chỉ gọi validation, không gọi API tạo hộ trong lần kiểm tra này.

Giới hạn trước đó về chưa áp V16 trên dữ liệu local đã được giải quyết. Chưa xác nhận đầy đủ ma trận tiếp nhận/rollback/concurrency. Khởi động lại xóa phiên đăng nhập trong bộ nhớ; người dùng cần tải lại trang và đăng nhập lại. Log khởi động: `.local/intake-fixed-backend.log`.


## Layout và cơ chế cuộn chung — 02/12/2026

Đã chuyển AppLayout sang grid cao đúng viewport động (`100dvh`), hàng nội dung `minmax(0, 1fr)` và một scrollport `.app-scroll`. Header/sidebar nằm ngoài scrollport; `.app-content` chỉ giữ chiều rộng/padding. Các grid dùng `minmax(0, ...)` và `min-width: 0` để bảng không kéo giãn cột. Không khóa overflow toàn trang để che lỗi. Trang công khai và đăng nhập tiếp tục dùng một vùng cuộn document tự nhiên. Navigation trong sidebar chỉ cuộn riêng khi cửa sổ quá thấp để truy cập đủ liên kết, nằm ngoài nội dung chính và không lồng trong scrollport của trang.

Scrollbar chung: Chromium/WebKit 6px, thumb bo tròn #b8c8d6 và hover #8ca4b8; Firefox dùng scrollbar-width thin. Overflow auto chỉ hiện scrollbar khi cần. Bảng giữ cuộn ngang cục bộ, không áp giới hạn chiều cao gây cuộn dọc bảng.

Wizard tiếp nhận dùng WorkspacePage/portal vào vùng nội dung của layout; trang chi tiết phía dưới được thay thế trong thời gian nhập, không tạo lớp fixed/scrollport mới. Đóng wizard khôi phục vị trí cuộn trang trước; chuyển route thì trở về đầu trang. Menu di động nằm trong vùng dưới header, khóa nội dung phía sau, đóng bằng backdrop/Escape và khi chuyển sang desktop.

Modal chung tách heading/body/footer; chỉ `.ui-modal-body` cuộn. ModalForm giữ footer trong form để bảo toàn submit/validation. Đổi mật khẩu dùng cùng ModalForm. Lock đếm số modal đang mở, khóa cả body modal cha khi mở đối chiếu lịch sử; đóng modal con không mở khóa trang chính. Overflow hidden chỉ dùng có chủ đích trong scrollLock, được phục hồi khi đóng; overflow clip ở khung dialog không cắt nội dung vì body có scrollport riêng.

Kiểm tra thực tế trên Chrome headless với React/Vite đang chạy:

- `frontend/tests/layout-browser.mjs`: PASS 735 assertions cho toàn bộ trang hiện có theo quyền ADMIN/STAFF/RESIDENT. 165 tổ hợp role/route/viewport đăng nhập + 8 tổ hợp trang công khai/đăng nhập. Viewport: 1440×900, 768×700, 390×844, 320×568, 720×450 (tương đương không gian CSS khi zoom 200% trên 1440×900; chưa coi đây là kiểm tra zoom menu trình duyệt riêng).
- Các route: dashboard, profile, users, apartments, apartment detail trống/có hộ, households, household detail, residents, residence-requests, dev/ui (ADMIN), my-household và my-requests (RESIDENT), 403/404, trang nền tảng và login. Mỗi route kiểm tra không tràn ngang document/main, document không cuộn trong app, không có scrollport dọc lồng trong nội dung, header/sidebar không đổi vị trí và cuộn tới cuối nội dung được.
- Chạy tập bổ sung `LAYOUT_DETAILS_ONLY=1`: PASS 80 assertions; đủ bốn bước tiếp nhận, sidebar thu gọn, bảng rộng, menu mobile, modal sửa hồ sơ/đổi mật khẩu/tài khoản/căn hộ/hộ/đổi chủ hộ/thêm nhân khẩu/chuyển đi, chi tiết yêu cầu, xác nhận, lịch sử và đối chiếu lồng nhau. Kiểm tra heading/footer đứng yên khi body dài, background lock/unlock, Escape/focus, route reset scroll, scrollbar 6px. Modal được kiểm tra thêm ở viewport thấp 720×450.
- `frontend/tests/intake-browser.html`: PASS 10 assertions nghiệp vụ UI sau thay đổi layout; chuyển bước/validation/submit vẫn đúng.
- `npm --prefix frontend run test:intake`: PASS 6 tests. `npm --prefix frontend run build`: PASS TypeScript + Vite. `git diff --check`: PASS.
- Backend/MySQL thật qua frontend 5173: PASS thêm 32 tổ hợp route/viewport với đăng nhập ADMIN/STAFF trên 1440×900 và 390×844. Chỉ đăng nhập và đọc dữ liệu; không gửi thao tác thay đổi nghiệp vụ. RESIDENT được kiểm tra bằng fixture API có role tương ứng; không tạo tài khoản mới để kiểm tra.

Chạy lại kiểm tra: mở Chrome riêng bằng `--headless --remote-debugging-port=9334 --user-data-dir=<thư mục test>`, giữ Vite ở 5173 rồi chạy `node frontend/tests/layout-browser.mjs` từ root. Script chặn toàn bộ API bằng fixture, chỉ cho phép validation giả lập, không gửi thay đổi tới database. Kết quả `.local/layout-results.json` và `.local/layout-results-details.json`; kiểm tra live `.local/layout-live-results.json`. Ảnh đã xem: `.local/layout-intake-mobile.png`, `.local/layout-intake-desktop.png`, `.local/layout-modal-short-viewport.png`.

Phạm vi thay đổi chỉ frontend dùng chung và tích hợp wizard/form mật khẩu; không sửa API, schema, phân quyền hoặc nghiệp vụ ở đợt layout này. Chưa kiểm tra Safari/Firefox bằng trình duyệt thật.

### BlueMoon Modern UI-2C — 02/12/2026

Kết quả mới sau sidebar/header Modern và phần responsive/menu mobile:

- Node portable 22.23.5: `npm.cmd --prefix frontend run build` PASS (TypeScript + Vite, 76 modules); `npm.cmd --prefix frontend run test:intake` PASS 6/6; `node --experimental-strip-types --test --experimental-test-isolation=none frontend/tests/format.test.ts` PASS 6/6; `git diff --check` PASS.
- `frontend/tests/layout-browser.mjs`: **PASS 876 assertions**. Viewport đăng nhập: 1366×768, 1920×1080, 768×700, 390×844, 320×568, 720×450; toàn bộ route theo ADMIN/STAFF/RESIDENT như harness hiện có. Kiểm tra overflow, vùng cuộn, header/sidebar cố định, modal lồng, wizard, menu mobile, Tab/Shift+Tab, Escape và trả focus sau bấm nền. Kết quả `.local/layout-results.json`, errors rỗng; ba lời gọi validate được fixture xử lý, không gửi đến database.
- Chạy Chrome headless riêng ngoài sandbox sau khi sandbox gây lỗi IPC Access denied; profile `.local/ui2c-chrome`, debug 9340. Dùng `BLUEMOON_BROWSER_DEBUG_URL=http://127.0.0.1:9340`, `BLUEMOON_UI_URL=http://127.0.0.1:5173` rồi chạy harness. Đóng Chrome riêng khi hoàn tất, tái sử dụng Vite 5173 đang chạy.
- Preview bổ sung `.local/ui2c-preview.mjs`: **PASS 34 assertions**, 4 viewport 1366×768/1920×1080/768×1024/390×844, lọc/phân trang/reset, loading/empty/error/retry, thông báo lỗi theo trường, scroll modal và phục hồi focus sau Escape. Kết quả `.local/ui1-preview-results.json`; errors/writes rỗng. Script kiểm tra tạm và ảnh nằm ở `.local/`, không thêm route/mock production. Helper đã focus nút trước DOM click; lỗi assertion focus trước đó không tái hiện.
- Đã xem ảnh mới `.local/ui1-preview-1366.png`, `.local/ui1-preview-390.png`; có thêm ảnh 1920 và 768. Các ảnh chứa dữ liệu fixture minh họa.

Giới hạn: chưa kiểm tra zoom thật từ menu trình duyệt 125–150%, Safari/Firefox, logout với backend thật hoặc hồi quy MySQL trong đợt này. Không coi viewport nhỏ là zoom thật; không dùng kết quả fixture thay nghiệm thu tích hợp dữ liệu/quyền backend.

### BlueMoon Modern UI-3A — dashboard quản trị — 02/12/2026

- `npm.cmd --prefix frontend run build` với Node portable 22.23.5: PASS TypeScript + Vite (79 modules); `git diff --check`: PASS.
- `frontend/tests/layout-browser.mjs` với `DASHBOARD_ONLY=1`, `BLUEMOON_BROWSER_DEBUG_URL=http://127.0.0.1:9340`, frontend 5173: **PASS 32 assertions**. Chrome headless riêng ngoài sandbox, profile `.local/ui3-chrome`, đóng sau khi chạy.
- API fixture kiểm tra ADMIN/STAFF tải KPI đúng endpoint, loading không hiện số 0, lỗi có retry phục hồi, tổng 0 có empty state; bốn shortcut đúng URL. RESIDENT giữ màn riêng và không gửi GET thống kê chung. Không uncaught browser errors hoặc API ghi.
- Kiểm tra không tràn ngang, vùng cuộn chính, header/sidebar cố định và cuộn tới cuối ở 1366×768, 1920×1080, 768×1024, 390×844. Kết quả `.local/dashboard-results.json`. Ảnh `.local/dashboard-modern-{1366,1920,768,390}.png`; đã xem trực tiếp 1366 và 390.
- Chỉ chạy tập dashboard phù hợp phạm vi thay đổi; không nhận lại 876 assertions của UI-2C là kiểm tra mới cho UI-3A. Không test lại nghiệp vụ backend/DB không đổi. Fixture không thay kiểm tra API với phiên/backend thật; zoom trình duyệt thật và Safari/Firefox vẫn chưa kiểm tra.

### BlueMoon Modern UI-4A.1 — danh sách căn hộ — 02/12/2026

- Node portable 22.23.5, `npm.cmd --prefix frontend run build`: PASS TypeScript + Vite, 80 modules; `git diff --check`: PASS.
- `frontend/tests/layout-browser.mjs` với `APARTMENTS_ONLY=1`, `BLUEMOON_BROWSER_DEBUG_URL=http://127.0.0.1:9340`, frontend 5173: **PASS 56 assertions**, chạy lại trên bản cuối sau khi chuyển CSS StatCard sang nền tảng dùng chung. Chrome headless riêng ngoài sandbox, đóng sau kiểm tra.
- Dashboard theo role/loading/error/retry/empty vẫn được kiểm tra trước tập căn hộ. Căn hộ: ADMIN/STAFF có bảng/bộ lọc và đúng hai thao tác dòng; kích thước trang và trang thứ hai dùng kết quả server; chi tiết giữ query; tìm kiếm reset trang; tầng 31 báo lỗi không gửi request; occupancy/sort được gửi lên API; số KPI toàn tòa nhà không bị thay bởi số dòng đang lọc. Loading/empty/error ẩn phân trang; retry phục hồi; form thêm/sửa cũ mở/đóng, modal body cuộn và khóa/mở nền.
- Viewport 1366×768, 1920×1080, 768×1024, 390×844: không tràn ngang document/main, vùng cuộn chính, header/sidebar cố định, cuộn tới cuối được. RESIDENT không thấy bộ lọc/quản lý/KPI, chỉ có liên kết chi tiết và không gọi API thống kê chung.
- Bằng chứng `.local/apartments-results.json`: errors/writes rỗng. Ảnh `.local/apartments-modern-{1366,1920,768,390}.png`; đã xem 1366 và 390. Tất cả là fixture, không thay dữ liệu production hoặc DB.
- Giới hạn: không thử submit form/backend MySQL thật trong đợt danh sách; chưa kiểm tra zoom trình duyệt thật, Safari/Firefox. Không chạy lại toàn bộ hồi quy 876 ca vì phạm vi lần này là danh sách và style StatCard dùng chung.

### Sửa tràn chữ nút Chỉnh sửa — 02/12/2026

- Tách class cho thao tác có chữ khỏi rule icon-only rộng 42px. Bổ sung assertion từng nhãn và SVG nằm trong khung nút, SVG không bị co, ở 1366×768, 1920×1080, 768×1024, 390×844.
- `APARTMENTS_ONLY=1`: PASS **60 assertions dev 5173**, PASS **60 assertions bản build trên Vite preview 5176**, cùng fixture API không ghi DB. Build TypeScript + Vite PASS, 80 modules; diff check PASS. Đã xem ảnh mới `.local/apartments-modern-1920.png`; kết quả cuối production tại `.local/apartments-results.json`. Đóng Chrome riêng và preview 5176 sau chạy.

### BlueMoon Modern UI-4A.2 — chi tiết căn hộ — 02/12/2026

- Build TypeScript + Vite với Node portable 22.23.5 PASS (81 modules); `git diff --check` PASS.
- `frontend/tests/layout-browser.mjs` với `APARTMENT_DETAIL_ONLY=1`, `BLUEMOON_BROWSER_DEBUG_URL=http://127.0.0.1:9340`, frontend 5173: **PASS 79 assertions** bằng fixture. Chrome headless riêng ngoài sandbox, đóng sau kiểm tra.
- ADMIN/STAFF: căn có hộ hiện đúng chủ hộ và URL xem hộ; căn trống mở wizard đúng căn được chọn sẵn và khóa; hủy khôi phục detail; edit modal mở/đóng và scroll đúng; breadcrumb giữ nguyên query danh sách. Loading không hiện dữ liệu cũ; 403 không hiện thông tin căn; lịch sử empty/error/retry riêng không làm mất hộ hiện tại. RESIDENT chỉ đọc thông tin và không gọi history/events.
- Hai trạng thái căn trống/có hộ ở 1366×768, 1920×1080, 768×1024, 390×844: kiểm tra overflow/scroll/khung cố định và cuộn tới cuối. File `.local/apartment-detail-results.json`, errors/writes rỗng; ảnh `.local/apartment-detail-modern-{1,2}-{1366,1920,768,390}.png`, đã xem căn có hộ 1366 và căn trống 390.
- Không gửi submit sửa căn/tiếp nhận, không test DB hoặc backend thật trong đợt trình bày detail. Chưa kiểm tra zoom trình duyệt thật hoặc Safari/Firefox; fixture không thay nghiệm thu quyền server.

### BlueMoon Modern UI-4A.3 — form căn hộ — 02/12/2026

- Build TypeScript + Vite PASS, 82 modules với Node portable 22.23.5; `git diff --check` PASS.
- `frontend/tests/layout-browser.mjs` với `APARTMENT_FORM_ONLY=1`: **PASS 46 assertions**. CSRF/POST/PUT đều bị fixture chặn; không ghi DB. Kiểm tra required, focus lỗi đầu, tầng/diện tích sai, code trim/diện tích chuỗi đổi dấu phẩy, lỗi server theo trường/lỗi chung giữ draft, pending disable/khóa Escape/chống submit trùng, thành công đóng modal và thông báo, edit preload và PUT đúng ID, quyền STAFF.
- Phát hiện lỗi Escape đóng dialog khi đang busy với cancel event không cancelable. Sửa Modal dùng closedby none khi busy kèm keydown guard. Fixture giữ phản hồi chủ động đến khi kiểm tra xong trạng thái pending để tránh assertion phụ thuộc tốc độ máy.
- Sau sửa modal dùng chung, chạy `LAYOUT_DETAILS_ONLY=1`: **PASS 98 assertions** modal/form/wizard/nested dialog/menu/scroll/focus và dashboard nền. Không chạy lại toàn bộ ma trận route vì thay đổi giới hạn form/modal; kiểm tra dùng chung phủ các modal liên quan.
- Form được kiểm tra tại 1366×768, 1920×1080, 768×1024, 390×844, 720×450; không tràn ngang, body cuộn khi dài, heading/footer đứng yên và nền khóa/mở đúng. Ảnh `.local/apartment-form-modern-{1366,1920,768,390,720}.png`; đã xem 1366 và 390. Kết quả `.local/apartment-form-results.json`, `.local/layout-results-details.json`, errors rỗng.
- Chrome headless riêng ngoài sandbox debug 9340, dùng Vite 5173 hiện có và đóng Chrome sau chạy. Chưa thử ghi backend/MySQL thật, zoom thật hay Safari/Firefox; fixture không thay nghiệm thu tích hợp.

### Sửa khung form co giãn khi hover — 02/12/2026

- Tái hiện bằng `Input.dispatchMouseEvent`: input mã căn hộ từ 504px khi con trỏ ngoài modal xuống 495px khi hover; hộp thoại vẫn rộng 560px. Sửa specificity reset scrollbar-color cho cả hover trong nhánh webkit để không chuyển giữa gutter custom/native. Viền ô nhập của apartment-editor cũng giữ theo focus/error, không thay đổi theo hover.
- Build PASS 82 modules; diff check PASS. `APARTMENT_FORM_ONLY=1`: **PASS 61 assertions**, bổ sung 15 ca di chuột qua các ô/heading rồi ra ngoài với form focus/form lỗi/form sửa; so sánh border/outline/shadow/width/height của dialog và trường nhập (cùng note khi có).
- `LAYOUT_DETAILS_ONLY=1`: **PASS 100 assertions**, gồm hồi quy modal/form lồng/wizard/menu, width workspace ổn định khi chuột vào và scrollbar custom giữ 6px. Kết quả mới `.local/apartment-form-results.json`, `.local/layout-results-details.json`. API fixture xử lý toàn bộ thao tác ghi, không chạm DB. Chrome riêng ngoài sandbox được đóng sau test; giới hạn Safari/Firefox và zoom thật vẫn còn.

### Dropdown căn hộ — 02/12/2026

- Build TypeScript + Vite PASS, 84 modules, Node portable 22.23.5; diff check PASS. `APARTMENTS_ONLY=1` chạy qua `frontend/tests/layout-browser.mjs`: **PASS 75 assertions** bằng fixture không ghi DB, không uncaught browser errors.
- Ngoài hồi quy danh sách/role/bộ lọc/phân trang, kiểm tra tick mục được chọn, End/Enter chọn, Escape giữ giá trị, Tab đóng và sang field kế, click thật bằng CDP chọn đúng option/giữ focus, gõ `ta` tìm Tầng không dấu. Helper chờ field sau khi bảng tải và nhãn sau khi React render, không dùng setter của native select cho combobox custom.
- Menu nằm trong viewport 1366×768, 1920×1080, 768×1024, 390×844; bấm ngoài đóng; page size mở lên trên khi trigger sát đáy. Ảnh `.local/apartment-dropdown-modern-{1366,1920,768,390}.png`, đã xem desktop/mobile; kết quả `.local/apartments-results.json`. Chrome riêng ngoài sandbox được đóng sau chạy.
- Phạm vi chỉ ba dropdown danh sách căn hộ; select native khác giữ nguyên. Chưa kiểm tra screen reader, touch thiết bị thật, Safari/Firefox hoặc zoom trình duyệt thật.

### Dropdown dùng chung toàn ứng dụng — 02/12/2026

- Theo yêu cầu mở rộng của người dùng, chuyển mọi select hiển thị trong các trang tài khoản/hộ/cư dân/yêu cầu, modal, wizard và preview sang DropdownSelect/SelectControl. Chỉ có select ẩn nội bộ hỗ trợ native required validity; không thay đổi API/option/quyền hoặc payload.
- Build TypeScript + Vite PASS 85 modules với Node portable 22.23.5; unit intake PASS 6/6; format PASS 6/6 (runner `--experimental-test-isolation=none`); diff check PASS.
- `SELECTS_ONLY=1`: **PASS 95 assertions**, kiểm tra các bộ lọc/page size theo trang, handler giữ đúng giá trị, popup luôn trong viewport; modal menu nằm trong dialog nhưng ở Popover top layer và hit-test không bị che, click thật chọn vai trò, Escape đóng popup giữ modal. Required giữ invalid/valid khi chưa/chọn giá trị. STAFF không đổi role, RESIDENT chọn giới tính/quan hệ đúng. Suite chạy fixture intake validation/draft/submit đến PASS, không gửi dữ liệu thật.
- Chạy toàn bộ `layout-browser.mjs` không giới hạn suite: **PASS 892 assertions** cho ma trận role/route/viewport và hồi quy modal/menu/wizard/scroll/focus. `APARTMENTS_ONLY=1`: **PASS 75 assertions** kiểm tra custom dropdown/bộ lọc/phân trang và hướng mở lên khi sát đáy. Tất cả chạy lại trên bản cuối sau khi thêm portal Popover và tính hướng theo chiều cao menu thực tế.
- Chrome headless riêng ngoài sandbox với debug 9340, dùng Vite 5173 hiện có; đóng Chrome sau ba suite. Kết quả `.local/selects-results.json`, `.local/layout-results.json`, `.local/apartments-results.json`; không uncaught browser errors, API ghi chỉ được fixture xử lý. Đã xem `.local/shared-dropdown-modal-1366.png` và `...-390.png`, menu hiển thị trên modal, không bị cắt.
- Giới hạn: chưa kiểm thử screen reader, touch thiết bị thật, Safari/Firefox, zoom thật hoặc backend/MySQL thật; viewport mobile và fixture không thay các kiểm tra này. Không tuyên bố các trang đã hoàn tất redesign chỉ vì dropdown đã đồng bộ.

### BlueMoon Modern UI-4B.1 — danh sách hộ gia đình — 02/12/2026

- Build cuối cùng TypeScript + Vite PASS, 86 modules, Node portable 22.23.5; `git diff --check` PASS.
- `frontend/tests/layout-browser.mjs` với `HOUSEHOLDS_ONLY=1`: **PASS 58 assertions**. Fixture 25 hộ, đang ở/đã đi; API lọc/phân trang phản hồi theo query, không ghi DB. Kiểm tra tổng 25 khác 20 dòng hiện tại, size 10/trang hai, tìm kiếm reset trang, trạng thái/sort, lịch sử chỉ đọc, CCCD che bớt, lỗi/retry/loading/rỗng ẩn phân trang, modal sửa cũ, mở/hủy wizard theo createForApartmentId và route RESIDENT bị chặn.
- 1366×768, 1920×1080, 768×1024, 390×844: không tràn ngang document/main, scroll chính và khung cố định, cuộn đến cuối được, nội dung nút vừa khung. Ảnh `.local/households-modern-{1366,1920,768,390}.png`; đã xem 1366/390. Kết quả `.local/households-results.json`, errors/writes rỗng. Sau xem ảnh chỉnh khoảng cách hint bảng, build lại PASS.
- Lần đầu không chạy được vì frontend 5173 đã tắt, không phải assertion ứng dụng thất bại. Chạy thành công với Vite tạm 5175 và Chrome riêng debug 9340 ngoài sandbox; cả hai đã đóng sau chạy, không khởi động backend/migration.
- Chưa kiểm thử API/MySQL thật, zoom trình duyệt thật, screen reader/touch thiết bị thật hoặc Safari/Firefox. Không nhận lại kết quả hồi quy các đợt trước là kiểm tra mới của đợt này.

### Tinh chỉnh danh sách hộ gia đình — 02/12/2026

- Build cuối bằng Node portable 22.23.5: PASS TypeScript + Vite, 86 modules. HOUSEHOLDS_ONLY=1: PASS 79 assertions; fixture không ghi dữ liệu thật, không uncaught browser errors.
- Kiểm tra thống kê toàn bộ 25 hộ (16 đang ở, 9 lịch sử) qua nhiều trang; tìm CCCD khi không hiển thị CCCD; toolbar nằm cùng panel bảng; sửa vẫn truy cập từ chi tiết; tìm/lọc/sort/page size/phân trang/loading/error/retry/empty, ADMIN/STAFF và RESIDENT bị chặn.
- Responsive 1366x768, 1920x1080, 768x1024, 390x844; thêm 1093x614 và 911x512 kiểm tra không gian tương đương zoom, không phải zoom browser thật. Không cuộn ngang toàn trang, chỉ một vùng cuộn dọc nội dung; header cố định, đến được cuối trang; tiêu đề ở đầu trang nằm dưới header. Đã xem ảnh 1366/390.
- Kết quả và ảnh lưu tại frontend/.local/households-results.json, frontend/.local/households-modern-*.png. Chưa chạy API/MySQL thật, touch/screen reader hoặc Safari/Firefox.

### Chuẩn hóa danh sách A/B — 02/12/2026

- Build cuối PASS với Node 22.23.5 (88 modules); test:intake 6/6, test:format 6/6; diff check PASS. Không có lint script.
- Chrome fixture: HOUSEHOLDS_ONLY=1 PASS 86 assertions; APARTMENTS_ONLY=1 PASS 83; APARTMENT_FORM_ONLY=1 PASS 64; APARTMENT_DETAIL_ONLY=1 PASS 87. Không uncaught errors; form fixture chặn toàn bộ API ghi, không ghi database thật.
- Ma trận 1920x1080/1440x900/1366x768/tablet/mobile: tìm/lọc/sort/size/page, stats toàn bộ trang và lịch sử, trạng thái loading/empty/error/retry, nút vô hiệu hóa, modal create/edit, payload/CSRF/submit trùng, role ADMIN/STAFF/RESIDENT, chi tiết và tiếp nhận từ căn trống. Tại 1440x900 kiểm tra dòng đầu nhìn thấy ngay, header không che tiêu đề và chỉ main cuộn dọc.
- Ảnh/kết quả: frontend/.local/*-results.json, apartments-modern-*.png, households-modern-*.png. Đã xem ảnh 1440 của hai trang và 390 của hộ; không thay đổi nghiệp vụ/API. Chưa thử API/MySQL thật hoặc zoom browser thật; các viewport thu hẹp chỉ mô phỏng không gian tương đương zoom.

### Chuẩn hóa các danh sách còn lại — 02/12/2026

- Phạm vi: ResidentsPage, UsersPage, ResidenceRequestsPage, MyRequestsPage; dùng chung ListPageLayout/DataTableCard/FilterBar/SearchInput/RowActions và PageHeader/StatCard/Table/Badge/Pagination hiện có. Không đổi schema/API/role hoặc payload.
- Node portable 22.23.5: build TypeScript + Vite PASS 88 modules; test:intake 6/6; format 6/6 với --experimental-test-isolation=none; git diff --check PASS. Repository không có lint script.
- LIST_GROUP=residents: PASS 69; users: PASS 72; requests: PASS 62; mine: PASS 60 assertions trên Chrome. Chạy riêng từng nhóm tuần tự. Hồi quy đầy đủ không đặt LIST_GROUP: PASS 892 layout assertions, gồm route/role/scroll/modal/dropdown/wizard và chỉ gọi fixture intake validation.
- Bộ fixture mở rộng tại frontend/tests/list-rollout.mjs được layout-browser.mjs dùng khi có LIST_GROUP; xử lý tìm/lọc/phân trang nhiều trang, mixed status, loading/empty/error; chỉ handler review/cancel thử nghiệm nhận mutation để kiểm tra payload/success/failure. Tất cả API được chặn tại browser; không ghi dữ liệu thật. Chi tiết CCCD vẫn chỉ hiển thị trong form/hộp chi tiết, danh sách che hoặc bỏ.
- Viewport 1920x1080, 1440x900, 1366x768, 768x1024, 390x844; kiểm tra 40px toolbar/32–36px row action, không scroll document hoặc cuộn ngang toàn trang, chỉ app-scroll cuộn dọc nội dung, header cố định và title/dòng đầu nhìn thấy trên desktop. Đã xem ảnh 1440 của cả bốn trang, ảnh mobile Tài khoản/Yêu cầu cư dân; bảng Nhân khẩu có hướng dẫn cuộn ngang để truy cập đủ thao tác.
- Bằng chứng frontend/.local/{residents,users,requests,mine}-list-results.json, layout-results.json, *-list-modern-*.png. Chưa kiểm thử API/MySQL thật, zoom browser thật, touch/screen reader/Safari/Firefox. Không triển khai trang tài chính/đăng ký cư trú chưa có module.

### Chính sách cấp/quản lý tài khoản v1.0 — 02/12/2026

- Backend verify (Java 17, Maven wrapper, MySQL 8.4, schema test có TestDatabaseGuard): PASS 42 tests và tạo backend/target/bluemoon-api-0.1.0-SNAPSHOT.jar. Chọn các class UserManagementIntegrationTest, AccountHouseholdPolicyIntegrationTest, AccountSessionFilterTest, AuthIntegrationTest, IntakeValidationTest, IntakeStepValidationTest với -Dtest=... verify. Log .local/account-policy-verify.log; không phải chạy toàn bộ suite.
- Phủ ADMIN-only direct create, role ADMIN/STAFF hợp lệ/default STAFF, DTO và service từ chối RESIDENT, STAFF bị 403, không role conversion với cư dân cũ không gắn hộ, giữ dữ liệu/phiên khi thao tác bị từ chối, last ADMIN/concurrency và thu hồi phiên. Hồi quy hộ dùng fixture mới hợp lệ: tiếp nhận đa thành viên với ADMIN/STAFF, tạo tài khoản RESIDENT, guard khóa hộ hiện tại, đổi chủ hộ/tài khoản/phiên, rollback lỗi giữa transaction.
- Frontend build PASS 89 modules, test:intake 6/6, format 6/6, diff check PASS. Không có lint script. Chrome fixture LIST_GROUP=users PASS 79; SELECTS_ONLY=1 PASS 96 (form chỉ ADMIN/STAFF, nhãn Việt, không role change cư dân, STAFF không cấp, resident residing không khóa, giữ filters/pages, submit tạo ADMIN đúng POST/CSRF, native dropdown keyboard/modal và responsive). Helper dropdown chờ control/query hoàn tất thay cho timeout ngắn khi pagination tạm ẩn.
- Browser API mutations được fixture chặn; backend integration tests ghi riêng TEST_DB_URL. Database ứng dụng chỉ được SELECT để rà soát orphan: 1 RESIDENT active chưa liên kết household, 0 inactive, báo cáo .local/account-unlinked-residents.tsv. Không sửa/xóa/gán dữ liệu cũ.
- Rerun bộ cũ HouseholdContactIntegrationTest: 11/11 failures; HouseholdResidentIntegrationTest: 9/9 failures. Fixture tiếp nhận thiếu CCCD hoặc dùng chữ/số không tương thích validator 12 chữ số đã có, thất bại trước luồng cần kiểm chứng; AccountHouseholdPolicyIntegrationTest dùng dữ liệu hợp lệ PASS 3/3. Log .local/account-legacy-regression.log. Bộ test cũ cần cập nhật fixture/ngữ cảnh CCCD theo đặc tả hiện hành ở phạm vi riêng; không tuyên bố full suite PASS.
- Đã xem frontend/.local/account-policy-create-1440.png; có ảnh users-list-modern-{1920,1440,1366,768,390}.png và kết quả users-list-results.json/selects-results.json. Không thay đổi schema, transaction tiếp nhận/đổi chủ hộ hoặc mã thanh toán.

### Chuẩn hóa icon và nút thao tác — Danh sách file — 02/12/2026

- Dependency: frontend/package.json, frontend/package-lock.json — thêm duy nhất lucide-react 1.86.0, exact version; kiểm tra 44 named exports bằng package đã cài và TypeScript build.
- Component/CSS mới: frontend/src/components/ui/AppIcon.tsx, ActionButton.tsx (có IconButton), Tooltip.tsx, icons.css. Tận dụng Button/RowActions hiện có; không thêm DropdownMenu khi bảng tài khoản tối đa ba thao tác.
- Component dùng chung cập nhật: frontend/src/components/ui/ListPageLayout.tsx (Search), DropdownSelect.tsx (ChevronDown/Check), Modal.tsx (X/tooltip), PageState.tsx (RefreshCw), Pagination.tsx (chevrons), list-page.css (không ghi đè tone ActionButton).
- Layout/public: frontend/src/layouts/Sidebar.tsx, Header.tsx, frontend/src/app/App.tsx. Giữ nguyên SVG logo trong Sidebar; SVG minh họa kiến trúc tại dashboard cũng giữ nguyên.
- Căn hộ: frontend/src/features/apartments/components/ApartmentIcon.tsx (compatibility export, không còn SVG riêng), ApartmentForm.tsx; pages/ApartmentsPage.tsx, ApartmentDetailPage.tsx.
- Hộ gia đình: frontend/src/features/households/components/HouseholdCreateModal.tsx, HouseholdEditModal.tsx, ResidenceEventsSection.tsx; pages/HouseholdsPage.tsx, HouseholdDetailPage.tsx, OwnHouseholdPage.tsx. Chỉ đổi biểu diễn icon/nút, giữ handler/payload/step/validation.
- Nhân khẩu/yêu cầu: frontend/src/features/residents/pages/ResidentsPage.tsx, ResidenceRequestsPage.tsx, MyRequestsPage.tsx. Lịch sử History, chỉnh sửa Pencil, chuyển đi UserRoundMinus, chi tiết Eye, phê duyệt CircleCheck, từ chối/hủy CircleX (tone khác nhau).
- Tài khoản/hồ sơ/xác thực: frontend/src/features/users/pages/UsersPage.tsx, components/UserEditor.tsx; frontend/src/features/profile/pages/ProfilePage.tsx, components/ChangePasswordForm.tsx; frontend/src/features/auth/components/LoginForm.tsx. Icon tài khoản gọn 36px, role ShieldCheck, lock/unlock LockKeyhole/LockKeyholeOpen; KeyRound chỉ dùng đổi mật khẩu hiện có, không thêm reset password.
- Tổng quan: frontend/src/features/dashboard/ManagementDashboard.tsx — icon StatCard/shortcut/ngã điều hướng, giữ minh họa.
- Kiểm thử: frontend/tests/icon-system.mjs (mới), frontend/tests/list-rollout.mjs (ghép với fixture/harness layout hiện có). Tài liệu: docs/UI_DESIGN_SPEC.md, TIEN_DO.md và mục TESTING này.
- Cập nhật selector kiểm thử ở frontend/tests/layout-browser.mjs và frontend/tests/intake-browser.tsx: dùng nhãn “Tiếp tục” sau khi ký tự mũi tên được thay bằng icon ArrowRight; không đổi thao tác wizard.

Kết quả kiểm thử icon:

- Build cuối TypeScript + Vite PASS, 2276 modules transformed, chỉ giữ icon được import trong bundle; test:intake 6/6, format 6/6, diff check PASS; không có lint script.
- ICON_CHECKS=1 + LIST_GROUP=users PASS 98 assertions: Lucide glyph thật, RGB theo tone, target 36px/icon 18px/stroke 1.8/radius 8px/aria/title, keyboard tooltip viewport, Escape/focus, Enter mở editor, X đóng dialog, tooltip ở dialog top layer, disabled lock reason và không kích hoạt, sidebar 20px đúng mapping/logo nguyên bản, StatCard 24px, toàn bộ hành vi tài khoản/role/phân trang/form trước đó.
- Hồi quy toàn layout-browser.mjs PASS 892 assertions. Sau chốt line-height nút dùng chung, chạy riêng Nhân khẩu PASS 69, Xét duyệt PASS 62, Yêu cầu cư dân PASS 60, SELECTS_ONLY PASS 96. Kiểm tra route/role/responsive/scroll/modal/wizard/dropdown và payload qua fixture; không có uncaught browser errors, không ghi database thật.
- Ảnh đã xem: users-list-modern-1440.png, users-list-modern-390.png, icons-account-tooltip-1440.png tại frontend/.local. Kết quả layout-results.json, users-list-results.json, residents-list-results.json, requests-list-results.json, mine-list-results.json, selects-results.json. Trình duyệt headless riêng; focus emulation/Enter text event được bật ở bài keyboard icon để kiểm tra giống thao tác thực tế.
- Source audit: không còn emoji/ký tự mũi tên/check làm icon chức năng; chỉ còn SVG logo ở Sidebar và SVG minh họa dashboard. Không sửa backend, DB, API hoặc quyền trong đợt icon. Chưa kiểm thử screen reader/touch thiết bị thật, Safari/Firefox hoặc zoom browser thật.

### Phase 8 — Yêu cầu cư trú 8 loại, Đăng ký thường trú/tạm trú/tạm vắng & Nhật ký biến động (03/12/2026)

- Frontend (`scripts/frontend.ps1 -Task test:format` & `scripts/frontend.ps1 -Task build`): **6/6** `format.test.ts` PASS và `tsc -b && vite build` PASS (2279 modules transformed, 0 lỗi). Kiểm tra không có `<select>` HTML thô trong mã trang nghiệp vụ (chỉ `Select` / `SelectControl`).
- Backend (`scripts/backend.ps1 -Task build` -> `mvn verify` trên MySQL 8.4 portable schema `bluemoon_test`): **130 tests run, 0 failure, 0 error, 1 skipped** (`ContactMigrationTest` có điều kiện biến môi trường), đóng gói JAR `B17__database.sql` thành công. Bao gồm **5 ca mới** trong `ResidenceLifecyclePhase8IntegrationTest`: đồng tồn tại `PERMANENT_RESIDENCE` + `TEMPORARY_ABSENCE`, cách ly dữ liệu hộ `RESIDENT` (403 khi truy vấn hộ khác hoặc tạo đăng ký), chặn ngày sai & trùng lặp thời gian, tiếp nhận khách tạm trú mới nguyên tử + kết thúc đăng ký (`END_REGISTRATION`), duyệt `REMOVE_RESIDENT` + `CHANGE_REPRESENTATIVE` (thu hồi phiên chủ hộ cũ, cấp tài khoản mới), duyệt `MOVE_OUT_HOUSEHOLD` (chặn ngày dự kiến tương lai cho đến ngày thực tế `T14`), `GET /api/residence-events`, và đua đồng thời 2 luồng `CyclicBarrier` (`201` + `409`).
- Migration parity (`ContactMigrationTest` chạy độc lập trên hai schema tạm rỗng `bluemoon_mig_base_test` dựng từ `B17__database.sql` và `bluemoon_mig_up_test` nâng cấp từ `V1–V17`, sau đó đã dọn drop sạch): **1/1 PASS** — cấu trúc cột, ràng buộc và index khớp nhau hoàn toàn.
- Dữ liệu ứng dụng `bluemoon` local đã sao lưu trước migration sang `database/backups/bluemoon-before-v17-20261202.sql` (không commit). Chưa chạy kiểm thử trình duyệt end-to-end mới trên các route `/residence-registrations`, `/residence-events` và modal Phase 8 của 3 role trong lượt này.
## Task 12 — receipts/payment completion — 04/12/2026

Chỉ backend compile và kiểm tra thiết yếu. MySQL 8.4.13, lần cuối dùng schema riêng `task12_receipts_final_service_test`, `task12_receipts_final_upgrade_test`, `task12_receipts_final_baseline_test`, có TestDatabaseGuard đối chiếu DB_URL. Không migrate/repair/ghi DB ứng dụng, không full test/verify/frontend hay chạy lại suite Task 01–11; SchemaResourceTest được cập nhật/chạy vì baseline mới.

- `./mvnw.cmd -Dmaven.repo.local=../.cache/m2 -DskipTests compile`: PASS.
- `-Dtest=PaymentCompletionEssentialTest,ReceiptMigrationTest,SchemaResourceTest test`: **lần cuối 9/9 PASS, 0 failure/error/skip** (7 service, 1 migration, 1 packaging). Lần đầu một ca lỗi fixture trigger thiếu SUPER khi bật binlog; thay bằng CHECK chỉ trên DB thử, không tăng quyền/đổi server. Sau bổ sung snapshot tên người xác nhận, chạy lại đúng ba lớp Task 12 trên schema mới và đều qua. Báo cáo tại backend/target/surefire-reports.
- Migration: B25→V26 giữ nguyên invoice; retry migration không thay đổi; metadata cột/index/CHECK khớp tạo mới B26. FK số tiền, UNIQUE invoice/request/source transaction, hai DONATION cùng hộ/campaign khác identity, từ chối thiếu campaign, bảo vệ xóa invoice: PASS.
- Service: CASH 960.000 và retry; giữ snapshot/người cũ dù inactive/chuyển đi/đợt CLOSED, giữ đơn giá lẻ 5.000,25 và tên người xác nhận sau đổi tên tài khoản; từ chối thiếu/thừa/lẻ VND; MANDATORY và quyền; rollback lỗi caller sau service và lỗi INSERT receipt: PASS.
- QR fixture: cùng bank transaction khác delivery key replay; bank transaction thứ hai dùng cả requestId cũ vẫn lỗi. Hai transaction cùng đọc UNPAID trước tranh khóa: cùng giao dịch một receipt+một replay, khác giao dịch một thành công+một INVOICE_ALREADY_PAID: PASS. Không phải kiểm chứng callback/tiền thật.

Chạy lại bằng ba schema mới riêng biệt kết thúc `_test`; hai schema migration/baseline phải rỗng. Gán TEST_DB_URL/TEST_DB_USERNAME/TEST_DB_PASSWORD, RECEIPT_MIGRATION_TEST_DB_URL, RECEIPT_BASELINE_TEST_DB_URL; DB_URL vẫn là địa chỉ ứng dụng để guard đối chiếu. Không clean/repair/reset DB ứng dụng.

Checklist cho task tích hợp sau (Task 12 chưa có endpoint/UI):

| Chuẩn bị/thao tác | Kết quả mong đợi |
|---|---|
| Invoice UNPAID 960.000, hai dòng tổng 960.000; thu đúng tiền | Một receipt và PAID cùng commit. |
| Thu 959.999/960.001 hoặc VND lẻ | Lỗi, không receipt, vẫn UNPAID. |
| Gửi lại cùng lần thu cash hoặc cùng bank transaction | Cùng receipt, replay=true, không đổi paidAt/snapshot. |
| Đổi payerName/paidAt với cùng identity | PAYMENT_RETRY_CONFLICT, không ghi đè. |
| Hai luồng thu khác nhau cho cùng invoice | Một thắng; luồng còn lại lỗi, tiền thực nhận thứ hai đối soát riêng. |
| Lỗi sau ghi receipt hoặc sau service trước commit | Không receipt, invoice UNPAID. |
| Chủ hộ đã đổi, tài khoản cũ inactive, đợt CLOSED | Vẫn thu invoice cũ; payer_user_id không chuyển sang người mới. |
| QR pending/sai tiền/giao dịch thứ hai | Không tạo receipt thành công; lưu giao dịch/ngoại lệ riêng ở adapter. |
| Hai đóng góp thật cùng hộ/campaign | Hai receipt DONATION khác identity (chờ Phase 13 kiểm tra nghiệp vụ). |

Chưa kiểm chứng cash API/CSRF, QR provider/callback/đối soát, UI, campaign Phase 13 hay API/quyền/in Phase 14. Còn warning Flyway chưa công bố hỗ trợ MySQL 8.4 và JVM CDS; không làm thất bại các ca trên.

## Task 13–14 — P12.02 thu tiền mặt — 04/12/2026

- Backend `./mvnw.cmd -Dmaven.repo.local=../.cache/m2 -DskipTests compile`: PASS. Frontend `scripts/frontend.ps1 -Task build`: PASS TypeScript + Vite, 2309 modules; còn cảnh báo bundle lớn hơn 500 kB. Lần build đầu phát hiện hai lỗi TypeScript (nullable payment và userId number/string); đã sửa và build lại PASS.
- Chỉ chạy `-Dtest=CashPaymentEssentialTest test`: **5 tests, 0 failures/errors/skipped** trên MySQL 8.4.13, schema mới riêng `task13_cash_20261204_test`. TestDatabaseGuard đối chiếu DB_URL ứng dụng, Flyway chỉ chạy trên schema test. Không dùng backend.ps1 -Task build vì lệnh đó chạy verify. Lần gọi test đầu bị PowerShell xử lý JVM warning stderr thành lỗi, dừng trước khi có kết quả; chạy lại với xử lý native stderr phù hợp, kết quả cuối PASS. Log `.local/task13-cash-essential.log`, báo cáo `backend/target/surefire-reports/TEST-com.bluemoon.CashPaymentEssentialTest.xml`.
- Quyền/API: anonymous 401; RESIDENT 403; thiếu CSRF 403; thiếu xác nhận 400; hóa đơn không tồn tại 404; STAFF thu thành công và số tiền/tên giả trong payload không ghi đè dữ liệu server. Service cũng chặn RESIDENT và confirmed=false.
- Hóa đơn fixture quá hạn (20/01/2026), đợt CLOSED, hộ cũ đã chuyển đi và người chịu trách nhiệm inactive: thu được, giữ responsible_user_id/payer_user_id cũ, lưu tên snapshot, confirmed_by và paidAt. Cùng key/cùng nhân viên trả cùng receipt/thời điểm; khác nhân viên cùng key bị PAYMENT_RETRY_CONFLICT, key mới bị INVOICE_ALREADY_PAID.
- Rollback khi caller lỗi sau completion và khi INSERT receipt bị CHECK từ chối: không phiếu thu, invoice vẫn UNPAID. Hai transaction cùng load trạng thái cũ trước tranh khóa: cùng key có một lần thu+một replay; hai key/nhân viên khác nhau chỉ một thành công, một INVOICE_ALREADY_PAID, luôn đúng một receipt.
- Không chạy full suite, Maven verify, browser test, migration/repair DB ứng dụng; không commit/push. Schema test được giữ để kiểm tra lại, không dùng làm dữ liệu ứng dụng. Task 12 đã có kiểm tra số tiền thiếu/thừa/lẻ; không chạy lại bộ QR/migration trong lượt này.

Người dùng tự kiểm thử trình duyệt:

| Thao tác | Mong đợi |
|---|---|
| ADMIN/STAFF mở chi tiết UNPAID thường hoặc quá hạn | Có nút Thu tiền mặt, phong cách BlueMoon Modern. |
| Mở dialog | Chỉ bốn thông tin: mã hóa đơn, căn hộ, chủ hộ lịch sử, số tiền; không nhập số tiền/người nộp. |
| Chưa tích checkbox / đã tích checkbox | Xác nhận bị khóa / được bật. Nội dung: “Tôi xác nhận đã nhận đủ số tiền trên và đã trả lại tiền thừa (nếu có)”. |
| Bấm xác nhận nhiều lần khi mạng chậm | Một request đang xử lý; không đóng dialog trong khi gửi. |
| API thành công | Trạng thái PAID, bỏ quá hạn, ẩn nút thu và hiển thị mã phiếu thu. |
| API lỗi hoặc mất mạng, thử lại/reload cùng tab | Lỗi rõ ràng, không báo thành công giả; dùng lại requestId, không tạo phiếu thu thứ hai. |
| Mở PAID hoặc truy cập bằng RESIDENT | Không có nút thu tiền mặt. |
| Thu công nợ chủ hộ cũ | Vẫn hiện tên snapshot cũ, không chuyển trách nhiệm sang chủ hộ mới. |

Dừng sau Task 14. Chưa nghiệm thu giao diện trên trình duyệt; tra cứu/in phiếu thu thuộc Phase 14 của thành viên khác.

## P12.03–P12.08 — QR mock và đối soát — 04/12/2026

- Backend compile toàn bộ 158 source qua `mvnw compiler:compile`. Frontend TypeScript + Vite build PASS; Node 20.18 cảnh báo Vite cần 20.19+ hoặc 22.12+, bundle chính vẫn >500 kB.
- `-Dtest=QrPaymentSignatureTest,SchemaResourceTest test`: **3 tests, 0 failures/errors/skipped**. Bao gồm chữ ký HMAC đúng/sai secret/sửa nội dung và baseline resource B28. Chưa chạy test service tích hợp callback/settlement.
- Chưa chạy migration MySQL V27→V28, E2E/UI, concurrency hoặc rollback; V28 chưa áp vào DB ứng dụng. Không chạy full suite/Maven verify. `mvn clean` không chạy được vì máy không tải được Maven clean plugin qua mạng bị chặn; sau đó gọi trực tiếp `compiler:compile` thành công.
- Demo QR chỉ tạo chuỗi tham chiếu BlueMoon mock và QR SVG để xem UI; không phải QR ngân hàng, không thu tiền thật. Chỉ bật khi profile `dev` và `QR_PAYMENT_MODE=mock`; callback HMAC kiểm tra qua pipeline và sự kiện ngoại lệ xuất hiện ở trang Đối soát thanh toán.

P12.08 còn mở cho tới khi có schema MySQL test riêng để thử V27→V28, callback/settlement, hai giao dịch tranh cùng hóa đơn, ngoại lệ và rollback. Không dùng hoặc migration DB ứng dụng.

## Bổ sung tạm dừng / tiếp tục đợt thu — 04/12/2026

- Backend compile PASS; frontend TypeScript + Vite build PASS, 2310 modules, còn cảnh báo chunk >500 kB. Không chạy kiểm thử trình duyệt theo yêu cầu người dùng tự kiểm thử.
- Chỉ chạy `-Dtest=CashPaymentEssentialTest,SchemaResourceTest test`: **9/9 PASS, 0 failures/errors/skipped** (8 ca cash/pause, 1 packaging baseline B27). Log `.local/period-pause-essential.log`. Schema riêng `task13_cash_20261204_test` được nâng V26→V27 bằng Flyway; TestDatabaseGuard kiểm tra khác DB_URL ứng dụng. Không full suite/Maven verify.
- Kiểm tra ADMIN/STAFF + CSRF cho pause/resume, service chặn RESIDENT/anonymous, chưa bắt đầu không pause, CLOSED không resume. Pause/resume lặp lại an toàn, không đổi thời điểm bắt đầu; PAUSED lọc/thống kê đúng. Lỗi caller rollback cờ pause.
- Pause chặn cash mới và không tạo receipt/PAID. Resume cho phép thu; pause sau khi thu vẫn replay cùng receipt. Hai transaction: pause giữ khóa period, cash phải chờ; sau pause commit, cash bị FEE_PERIOD_PAUSED và không ghi dữ liệu. Bộ cash cũ tiếp tục phủ rollback, công nợ cũ, hai retry/cùng invoice đồng thời chỉ một receipt.
- Lần test đầu một lỗi ở fixture dùng NOW(6) của phiên SQL khác múi giờ với Instant của JVM, gây vi phạm CHECK thời điểm kết thúc; đổi fixture sang mốc UTC cố định 01/12/2026 rồi chạy lại đúng hai lớp trên PASS. Không thay CHECK hay cấu hình giờ của ứng dụng/server.
- UI: icon pause/resume trực tiếp tại cột Thao tác; dùng icon chung CirclePause/CirclePlay, tooltip tiếng Việt và dialog xác nhận chống gửi nhiều lần. Thêm thẻ thống kê/bộ lọc PAUSED. Giữ nút chỉnh thời gian khi PAUSED và cho phép kết thúc từ PAUSED (xóa cờ pause khi CLOSED để công nợ vẫn thu theo chính sách cũ).
- Migration V27 và baseline B27 đã chuẩn bị; B26 giữ nguyên. **Chưa áp V27 lên database ứng dụng hoặc restart backend** vì yêu cầu không tự migrate/repair trước đó. Không commit/push. Khi được phép áp migration và khởi động lại, người dùng kiểm tra pause → badge Tạm dừng → thu cash bị chặn → resume → thu được, không sinh thêm hóa đơn/thông báo.

## Phase 15 — Thống kê & Dashboard theo 3 vai trò (`P15.01` → `P15.06`)

- Bộ kiểm thử tích hợp mới `ReportsAndDashboardIntegrationTest` (`bluemoon_test`, V32): **4/4 PASS, 0 failures/errors/skipped**:
  - `feeStatisticsAndCashFlowSeparatePeriodDebtFromPaidAtAndExcludeExceptions`: đối chiếu `GET /api/invoice-statistics` theo kỳ và `GET /api/invoice-statistics/cash-flow` theo `paid_at` (giờ `Asia/Ho_Chi_Minh`), xác nhận hóa đơn nhiều hạng mục (`SERVICE` + `MANAGEMENT`) không bị nhân đôi, `MISMATCH`/`DUPLICATE` trên `payment_transactions`/`payment_events` không cộng vào doanh thu đã thu, lọc `fromDate > toDate` trả `400`, và `RESIDENT` bị chặn `403`.
  - `donationReportCountsDistinctHouseholdsAndFiltersByDateAndStatus`: xác nhận `GET /api/reports/donations` tính đúng `COUNT(DISTINCT household_id)` khi cùng 1 hộ đóng nhiều lần, tổng hợp đúng theo khoảng ngày và trạng thái `OPEN`/`CLOSED`, trả `403` cho `RESIDENT`.
  - `residencyReportCountsOccupancyActiveRegistrationsAndEvents`: xác nhận `GET /api/reports/residency` tính đúng căn hộ đang ở/trống, hộ đang cư trú (`move_out_date IS NULL`), nhân khẩu đang hoạt động, chỉ đếm đăng ký còn hiệu lực tại `asOfDate` (loại trừ bản ghi hết hạn `end_date < asOfDate`), và biến động trong kỳ.
  - `dashboardRoleIsolationProtectsResidentAndPriorHead`: xác nhận `GET /api/dashboard` trả đúng phạm vi `MANAGEMENT` cho `ADMIN`/`STAFF` và `RESIDENT` cho cư dân, không rò rỉ dữ liệu toàn chung cư, hộ khác hoặc dữ liệu chủ hộ cũ sau khi chuyển chủ hộ (`responsible_user_id` / `payer_user_id`).
- Chạy toàn bộ `scripts/backend.ps1 -Task build` (`mvnw verify` trên `bluemoon_test`): **304 tests run, 0 failures, 0 errors, 11 skipped** (11 ca skipped sẵn có thuộc nhóm test migration/fixture chuyên biệt).
- Frontend `scripts/frontend.ps1 -Task lint` (`eslint src --max-warnings 0`) và `scripts/frontend.ps1 -Task build` (`tsc -b && vite build`): **PASS** (2336 modules; còn cảnh báo chunk >500 kB của Vite). Chưa chạy kiểm thử trình duyệt E2E (thuộc phạm vi Phase 16).
## Task 02 — Quản lý phương tiện (10/12/2026)

- Backend: `scripts/backend.ps1 -Task test -TestClass 'VehicleTest,VehicleRepositoryIntegrationTest,VehicleManagementIntegrationTest,SchemaResourceTest'`: 11 tests PASS trên MySQL test riêng, gồm đăng ký/sửa/ngừng/đăng ký lại, tìm biển số/căn hộ/chủ hộ, lọc trạng thái/loại và householdId, giữ snapshot lịch sử, trùng biển số chuẩn hóa, dữ liệu ngày không hợp lệ, hộ chuyển đi, CSRF và quyền ADMIN/STAFF/RESIDENT/anonymous, tài khoản bị thu hồi phiên, không có DELETE, ràng buộc DB và baseline B34.
- Frontend: build TypeScript/Vite và lint PASS. Chrome headless với API fixture (không ghi DB ứng dụng): danh sách, chi tiết/lịch sử, đăng ký/sửa/ngừng/đăng ký lại, lọc/tìm, empty/error/retry, danh sách trong chi tiết hộ, chặn route RESIDENT. Desktop 1440 và mobile 390 không tràn ngang toàn trang; bảng cuộn trong vùng riêng. Không có Runtime exception.
- Bằng chứng cục bộ: .local/check-vehicles.mjs, .local/vehicle-browser-results.json, .local/vehicles-desktop.png, .local/vehicles-mobile.png. Kiểm thử API dùng MockMvc thực với DB MySQL; kiểm thử trình duyệt dùng dữ liệu giả lập, chưa kiểm tra tương tác trên thiết bị touch thật.
## Task 03/04 — Chủ hộ và xét duyệt phương tiện (10/12/2026)

- Backend: 25 kiểm thử PASS trong VehicleRequestIntegrationTest (8), VehicleManagementIntegrationTest (5), VehicleRepositoryIntegrationTest (3), VehicleTest (2), ResidenceRequestExportSearchTest (1), ResidenceLifecyclePhase8IntegrationTest (5), SchemaResourceTest (1).
- Kiểm thử MySQL/MockMvc: gửi yêu cầu không thay đổi xe; duyệt đăng ký/ngừng; từ chối/hủy không đổi xe; lý do bắt buộc; không duyệt hai lần/thông báo hai lần; cô lập xe/yêu cầu/thông báo giữa hộ; không cho chủ hộ ghi API quản trị; chống payload giả householdId; chặn yêu cầu PENDING trùng; kiểm tra lại biển số đang gửi, hộ chuyển đi/đổi chủ, lần gửi xe đã thay; tìm biển số có định dạng; hồi quy xét duyệt cư trú cũ. V35 nâng từ V34 trên DB test, baseline B35 đóng gói nguyên bytes.
- Frontend: build TypeScript/Vite và lint PASS. Chrome headless với API fixture: chủ hộ đọc danh sách/chi tiết, gửi/hủy yêu cầu, theo dõi kết quả, ADMIN/STAFF duyệt/từ chối, dữ liệu chính thức chỉ đổi khi duyệt, chuông kết quả, chặn route sai vai trò, retry. Desktop 1440/mobile 390 không tràn ngang toàn trang; không có Runtime exception.
- Bằng chứng cục bộ: .local/check-vehicle-workflow.mjs, .local/vehicle-workflow-browser-results.json, .local/my-vehicles-desktop.png, .local/my-vehicles-mobile.png, .local/vehicle-review-desktop.png. Browser dùng dữ liệu giả lập; kiểm thử API dùng DB MySQL test thật.
## Thống nhất địa chỉ, dữ liệu hộ và bỏ tiêu đề lặp — 10/12/2026

- Launcher cố định frontend 5173/backend 8080, có mutex chống mở đồng thời, lưu PID/executable/thời điểm tạo để chỉ quản lý tiến trình của phiên này. Fingerprint mã backend và cấu hình giúp khởi động lại khi có thay đổi; lần gọi BAT bình thường tái sử dụng phiên khỏe mạnh. Không tự chọn cổng khác.
- Đã dừng các phiên BlueMoon cũ trên 5173–5175/8080–8082 và chạy lại đúng một cặp 5173/8080. Kiểm tra khởi động mới, Restart và gọi BAT/launcher nhiều lần: cùng PID khi tái sử dụng; chỉ 5173 và 8080 lắng nghe; API health qua proxy trả UP/MySQL.
- Đọc phương tiện chỉ dựa vào tài khoản hiện tại và hộ sở hữu, không phụ thuộc bản ghi liên hệ/thành viên/chủ hộ; không có xe trả trang rỗng. Gửi/xét duyệt vẫn kiểm tra điều kiện chủ hộ. 26 kiểm thử backend PASS, có thêm trường hợp đọc xe khi hồ sơ thành viên không có HEAD active.
- Smoke HTTP trên DB local thật trong Spring context riêng, dùng security session của tài khoản chủ hộ hiện có: /api/my-vehicles, /api/households/me, /api/residence-requests/mine?scope=VEHICLE đều 200; hai danh sách phương tiện/yêu cầu xe trả totalElements=0 đúng dữ liệu. Không sửa tài khoản, mật khẩu hoặc dữ liệu nghiệp vụ. Bằng chứng: .local/LiveVehicleHttpCheck.java, .local/live-vehicle-http.log.
- PageHeader dùng chung chỉ giữ nút thao tác; bỏ các intro tĩnh còn lại ở dashboard, hồ sơ, cấu hình, hóa đơn, tin tức và phiếu đóng góp. Tên trang nằm trên thanh đầu trang; giữ tiêu đề nội dung/bản ghi, thông báo lỗi và biểu mẫu có ý nghĩa. Frontend build/lint PASS. Browser fixture kiểm tra một h1 trên header, không còn h1/khối mô tả trang lặp trong nội dung; toàn bộ luồng phương tiện desktop/mobile vẫn PASS. Bằng chứng: .local/check-vehicle-workflow.mjs và ảnh my-vehicles-*.png.
## Task 05/06 — Hộ gia đình và phí gửi xe (10/12/2026)

- Toàn bộ backend: 343 trường hợp, 332 PASS, 0 failure/error, 11 migration test tùy chọn bỏ qua do chưa cấu hình schema riêng. Log .local/task56-all-tests-final.log. V36 đã nâng schema test từ V35; SchemaResourceTest kiểm tra baseline B36 đóng gói nguyên bytes.
- VehicleHouseholdFeeIntegrationTest: chuyển đi kết thúc đồng thời nhiều xe, giữ nguyên đăng ký đã kết thúc và hóa đơn cũ; ngày chuyển đi sai rollback hộ/tài khoản/xe; đổi chủ hộ không đổi xe/hóa đơn; hộ mới cùng căn hộ không nhận xe cũ. VehicleManagementIntegrationTest kiểm tra chặn chuyển household_id, cho đăng ký lại trong cùng hộ.
- Kiểm thử phí: đúng phương thức/đơn vị/đơn giá mặc định; gửi một ngày tính đủ tháng; nhiều lần đăng ký một biển số không tính lặp; khoảng gửi giao đầu/cuối tháng; loại xe/hộ khác không lẫn; không có xe không sinh dòng xe; phí diện tích vẫn đúng; snapshot số xe/giá/tiền và phiếu thu giữ đúng số lượng; khóa giá sau phát hành; tháng sử dụng khác tháng thu/hạn thanh toán.
- Test dọn dữ liệu thanh toán giữ hai khoản phí mặc định mới; test danh mục cũ cô lập dữ liệu trong transaction rollback. Không thay đổi dữ liệu ứng dụng để phục vụ fixture.
- Frontend build/lint PASS. Chrome headless fixture trên desktop 1440/mobile 390: danh mục bốn loại phí, tự điền 70.000/1.200.000, sửa giá trước thu, khóa sau thu, đơn vị đầy đủ, tháng sử dụng độc lập hạn thanh toán, hóa đơn hiện số xe. Không Runtime exception. Bằng chứng .local/check-vehicle-fees.mjs, .local/vehicle-fees-browser-results.json, vehicle-fees-catalogue.png, vehicle-period-pricing.png, vehicle-invoice-mobile.png.

## Phí tháng trước và hóa đơn riêng theo hộ — V37 (10/12/2026)

- MonthlyVehicleInvoiceIntegrationTest: 5 trường hợp cho lịch sử xe đã kết thúc/đăng ký lại, snapshot biển số bất biến, hộ cũ/mới cùng căn hộ nhận nợ riêng, chỉ một hộ chịu phí diện tích, bắt buộc xác nhận hộ chịu phí chung, quyền truy cập và hạn thanh toán sau tháng sử dụng.
- FeePeriodCollectionIntegrationTest bổ sung 3 trường hợp: ba lần bắt đầu đồng thời trả cùng hóa đơn/snapshot; lỗi thông báo sau phát hành rollback hóa đơn, dòng phí, thông báo, khóa giá và kết quả; chưa hết tháng sử dụng không được bắt đầu thu.
- Fixture ngày thu đổi sang tháng tiếp theo; kiểm thử thời gian legacy ghi rõ billing_version=1 để giữ coverage hợp đồng cũ. E2E dùng tháng sử dụng trước tháng hiện tại và lịch sử cư trú thực tế.
- Browser fixture Chrome headless: mặc định tháng 11/2026 khi thu tháng 12, min hạn 01/12, chặn bắt đầu khi chưa xác nhận hộ chịu phí chung, payload chọn hộ chính xác, kết quả hai hóa đơn, biển số snapshot hiển thị và mobile không tràn. Không Runtime exception. Bằng chứng .local/check-monthly-billing.mjs, .local/monthly-browser-results.json, .local/monthly-invoice-mobile.png. Đây là kiểm tra UI với API fixture; API/transaction được kiểm tra riêng trên MySQL test.
- Migration V36 lên V37 đã chạy trên bluemoon_v1_test; SchemaResourceTest kiểm tra B37 đóng gói nguyên bytes. DDL giữ index căn hộ cho khóa ngoại trước khi thay unique constraint. Không reset/repair database ứng dụng.

- Hồi quy hoàn tất: 351 trường hợp, 340 PASS, 0 failure/error, 11 kiểm thử migration tùy chọn bỏ qua vì chưa cấu hình schema riêng. Log .local/monthly-verified-tests.log. Kiểm tra lại hợp đồng phản hồi sau bổ sung cờ phân biệt đợt cũ/mới: .local/monthly-final-contract.log. Frontend build/lint: .local/monthly-frontend-build-final.log và .local/monthly-frontend-lint-final.log.

- Local đã nâng từ V36 lên V37 sau backup .local/mysql/backups/bluemoon-20261210-224015-699.sql. Đối chiếu COUNT và SUM của invoices, invoice_items, receipts trước/sau trùng khớp (.local/monthly-financial-before.txt, monthly-financial-after.txt). API health UP/MySQL, đọc đợt thu có cờ householdMonthlyBilling và payer-check 200. Kiểm tra lại UI fixture sau khởi động cũng PASS. URL duy nhất http://127.0.0.1:5173.
## Tạo đợt thu kèm khoản phí — 11/12/2026

Chỉnh đơn giá mặc định: frontend build/lint qua; `FeeTypeIntegrationTest` (13) và `FeePeriodIntegrationTest` (18) tổng 31 test, 0 failure/error/skip. Kiểm tra lưu/đọc giá thập phân, xóa giá bằng NULL, từ chối giá 0/âm/quá giới hạn/quá 2 số lẻ và giá mặc định mới chỉ ảnh hưởng đợt tạo sau. Log `.local/default-fee-price-tests.log`. Không cần migration thêm cho chức năng sửa giá mặc định.

Frontend production build và lint qua. Bổ sung test tự thêm khoản phí, lưu giá chưa nhập và chặn khóa/phát hành khi thiếu giá; giữ test lưu giá thập phân, sửa/xóa và từ chối giá không hợp lệ. `FeePeriodIntegrationTest`: 17 test, 0 failure/error/skip; log `.local/fee-create-tests.log`, chạy trên schema test riêng với migration V40. Chưa kiểm tra UI bằng trình duyệt.

Đã khởi động lại backend/frontend và áp V40 vào database ứng dụng sau backup `.local/mysql/backups/bluemoon-20261211-105545-080.sql`. Bổ sung đúng đợt nháp id=6 (03/2026) đang hoàn toàn trống: 6 khoản phí cố định đang hoạt động, giá xe máy 70.000, ô tô 1.200.000; 4 khoản còn lại NULL theo danh mục. Đã đăng nhập và xác nhận `GET /api/fee-periods/6` qua proxy 5173 trả đủ 6 khoản; health UP/MySQL. Không sửa các đợt cũ khác.
