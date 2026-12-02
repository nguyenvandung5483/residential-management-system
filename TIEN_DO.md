# Tiến độ và phân chia công việc BlueMoon v1.0

Cập nhật: **02/12/2026**. Đây là **file duy nhất theo dõi tiến độ, phase và phân công**. Nghiệp vụ theo [spec](BlueMoon_v1.0_Codex_Spec.md); API theo [docs/API.md](docs/API.md); bằng chứng kiểm thử theo [docs/TESTING.md](docs/TESTING.md). Không tạo lại checklist phase trong các file đó.

## 1. Hiện đang ở đâu?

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
| 9 | Danh mục khoản phí | Chưa triển khai | Hợp đồng quyền của 5; có thể song song 7–8 |
| 10 | Kỳ thu, giá và Settings lịch thu | Chưa triển khai | 9 |
| 11 | Phát hành và tra cứu hóa đơn | Chưa triển khai | 6–7, 9–10 |
| 12 | Thu tiền mặt, QR và đối soát | Chưa triển khai | 11; thiết kế phiếu thu dùng chung |
| 13 | Đóng góp tự nguyện | Chưa triển khai | 7; hợp đồng phiếu thu của 12 |
| 14 | Lịch sử và chứng từ phiếu thu | Chưa triển khai | 12–13 |
| 15 | Thống kê và dashboard | Dashboard hiện chỉ là nền tảng; chưa có báo cáo nghiệp vụ | 8, 11–14 |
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

- [x] **P08.01 — DB/BE/FE:** UPDATE_RESIDENT: gửi/xem/hủy, duyệt/từ chối, khóa yêu cầu, kiểm tra snapshot và quyền, không ghi đè phone mới.
- [ ] **P08.02 — BE/FE:** ADD_RESIDENT/REMOVE_RESIDENT: thành viên chính thức chỉ thay đổi sau duyệt, không tạo tài khoản cho thành viên thường.
  - [x] **P08.02a:** ADD_RESIDENT từ hồ sơ cư dân, danh sách yêu cầu, duyệt/từ chối/hủy và V13; đã kiểm chứng kỹ thuật, chờ chủ dự án kiểm tra.
  - [ ] **P08.02b:** REMOVE_RESIDENT; lịch sử sự kiện theo nền tảng P07.07 khi triển khai, không coi cả P08.02 đã xong.
- [ ] **P08.03 — BE/FE:** CHANGE_REPRESENTATIVE/MOVE_OUT_HOUSEHOLD: nối yêu cầu với các service Phase 7, kiểm tra lại dữ liệu khi duyệt.
- [ ] **P08.04 — DB/BE:** residence_registrations cho thường trú/tạm trú/tạm vắng, khoảng ngày, actor và ngữ cảnh hộ/căn hộ tại thời điểm ghi nhận.
- [ ] **P08.05 — BE/QA:** Chống chồng chéo không hợp lệ cùng loại; cho phép thường trú và tạm vắng đồng thời; tính hiệu lực theo ngày, không chỉ theo status.
- [ ] **P08.06 — BE/FE:** Gửi/duyệt và ghi nhận/kết thúc đăng ký; người tạm trú mới được tạo nhân khẩu và đăng ký nguyên tử khi duyệt.
- [ ] **P08.07 — BE/FE:** Trang đăng ký và lịch sử biến động, tìm/lọc/phân trang; nối mọi thay đổi đã duyệt vào residence_events.
- [ ] **P08.08 — QA:** Hai nhân viên duyệt cùng lúc, yêu cầu cũ sau đổi chủ hộ/chuyển đi, từ chối/hủy, quyền đọc CCCD/ngày sinh/lịch sử.

Xong khi: các luồng cư trú trong NV06–NV08 hoạt động, không gộp thường trú/tạm vắng thành một trạng thái nhân khẩu.

### Phase 9 — Danh mục khoản phí

- [ ] **P09.01 — DB/BE:** fee_types với SERVICE/MANAGEMENT, tên/mô tả và trạng thái sử dụng.
- [ ] **P09.02 — BE:** API thêm/sửa/tra cứu/ngừng dùng theo quyền; không xóa loại phí có chứng từ.
- [ ] **P09.03 — FE:** Trang danh mục, tìm/lọc, form và trạng thái tải/lỗi/rỗng.
- [ ] **P09.04 — QA:** Mã/tên trùng, quyền ADMIN/STAFF/RESIDENT; không hardcode đơn giá thực tế hoặc thêm phí ngoài v1.0.

Xong khi: quản lý được hai khoản phí tính theo m²/tháng và dùng được cho kỳ thu.

### Phase 10 — Kỳ thu, đơn giá và Settings lịch thu

- [ ] **P10.01 — DB/BE:** Kỳ duy nhất theo năm/tháng; một đơn giá dương cho mỗi loại phí trong kỳ, OPEN/CLOSED và pricing_locked_at.
- [ ] **P10.02 — BE/FE:** Tạo/tra cứu/chi tiết kỳ, cấu hình giá, đóng kỳ; kỳ CLOSED vẫn cho thu hóa đơn đã phát hành.
- [ ] **P10.03 — DB/BE/FE:** Settings chung: ngày phát hành, hạn thanh toán, số ngày chờ trước khi đến thu; validation quan hệ ngày và xử lý tháng ngắn sau khi chốt quy tắc.
- [ ] **P10.04 — DB/BE:** Chốt/lưu lịch theo từng kỳ; sửa Settings chỉ có hiệu lực từ kỳ tiếp theo, không đổi hạn/lịch kỳ đang chạy.
- [ ] **P10.05 — BE/FE:** Chốt hợp đồng dữ liệu nhắc phí/danh sách đến thu và kênh thông báo với nhóm hóa đơn; tác vụ chạy thực tế được làm ở P11.09 sau khi có hóa đơn.
- [ ] **P10.06 — QA:** Giá sai/trùng, đổi Settings giữa kỳ và ranh giới ngày/tháng; kiểm tra khóa giá khi tích hợp phát hành ở Phase 11.

Xong khi: lịch và đơn giá dùng chung được quản lý linh hoạt nhưng không làm thay đổi lịch/giá đã chốt của kỳ cũ. Chốt lịch ở đây, tích hợp phát hành hóa đơn ở Phase 11.

### Phase 11 — Hóa đơn

- [ ] **P11.01 — DB/BE:** invoices/invoice_items, unique căn hộ/kỳ, liên kết hộ lịch sử và tài khoản chủ hộ chịu trách nhiệm.
- [ ] **P11.02 — BE:** Snapshot mã/diện tích căn hộ, tên chủ hộ, tên phí/đơn giá; BigDecimal và làm tròn VND nguyên đồng thống nhất.
- [ ] **P11.03 — BE:** Phát hành từng căn/hàng loạt; khóa giá và phát hành nguyên tử; chống tạo trùng khi retry/đồng thời, không phát hành vào kỳ CLOSED.
- [ ] **P11.04 — BE:** Chọn hộ chịu trách nhiệm theo thời điểm chốt được xác nhận; xử lý hai hộ cùng tháng theo một hóa đơn/căn/kỳ, không tự chia theo ngày.
- [ ] **P11.05 — BE/FE:** Danh sách/chi tiết, lọc kỳ/căn/hộ/trạng thái, hiển thị quá hạn suy ra từ UNPAID và hạn thanh toán; không thêm trạng thái hóa đơn ngoài UNPAID/PAID.
- [ ] **P11.06 — BE/FE:** RESIDENT chỉ xem hóa đơn gắn với mình; chủ hộ mới không xem hóa đơn chủ hộ cũ dù cùng ID hộ; bảo vệ cả chi tiết/chứng từ/API phụ.
- [ ] **P11.07 — BE:** Nối ngày phát hành từ lịch kỳ với phát hành tự động có kiểm soát; chạy lại không nhân đôi hóa đơn.
- [ ] **P11.08 — QA:** Ví dụ 80 m² với 5.000 + 7.000 cho tổng 960.000; snapshot không đổi; đồng thời; hộ/chủ hộ mới không thừa kế hóa đơn cũ.

- [ ] **P11.09 — BE/FE/QA:** Theo hợp đồng P10.05, chạy nhắc hóa đơn UNPAID sau hạn và tạo danh sách cần đến thu khi hết thời gian chờ; chống nhắc trùng, loại hóa đơn đã trả, lưu kết quả gửi và kiểm tra chạy lại.

Xong khi: hóa đơn đúng tiền, đúng người chịu trách nhiệm, bảo toàn lịch sử và phát hành/nhắc lại an toàn.

### Phase 12 — Thu tiền mặt, QR và đối soát

- [ ] **P12.01 — DB/BE:** Thiết kế receipts và service hoàn tất thanh toán dùng chung; khóa hóa đơn, unique invoice_id, số tiền đúng tổng và cập nhật PAID nguyên tử.
- [ ] **P12.02 — BE/FE:** Thu tiền mặt: tìm hóa đơn, xác nhận đã nhận đủ/đã trả lại tiền thừa, tạo phiếu thu; không ghi thanh toán từng phần.
- [ ] **P12.03 — DB/BE:** payment_transactions và payment_events khi cần; mã đối soát/idempotency, trạng thái chờ/hết hạn/sai tiền và bảo toàn từng khoản tiền thực nhận.
- [ ] **P12.04 — BE/FE:** Adapter QR mock/sandbox có nhãn mô phỏng; backend lấy tiền từ hóa đơn, tạo QR và frontend hỏi trạng thái backend.
- [ ] **P12.05 — BE:** Xác minh callback/chữ ký/tiền tệ/mã giao dịch/số tiền; chống replay, callback trùng và online/offline đồng thời.
- [ ] **P12.06 — BE/FE:** Danh sách ngoại lệ đối soát: thiếu/thừa/trùng/mã sai/đến sau đã trả hoặc hết hạn; không cộng dồn tiền thiếu, không tự hoàn tiền.
- [ ] **P12.07 — BE/QA:** Tích hợp provider thật khi được cung cấp và cho phép cấu hình; quản lý secret ngoài source. Chưa đủ điều kiện thì ghi rõ chỉ đạt mock/sandbox.
- [ ] **P12.08 — QA:** Chữ ký giả, tiền sai, nhiều khoản thiếu, retry, hai khoản tiền thật cho cùng QR, rollback và đồng thời; kiểm tra bằng MySQL.

Xong khi: mỗi hóa đơn tối đa một phiếu thu hợp lệ, thu đủ một lần; mọi khoản tiền online bất thường vẫn có dấu vết đối soát. QR thật và mô phỏng phải được báo riêng.

### Phase 13 — Đóng góp tự nguyện

- [ ] **P13.01 — DB/BE:** Đợt đóng góp: mã/tên/mục đích, thời gian và OPEN/CLOSED.
- [ ] **P13.02 — BE/FE:** Tạo/sửa/tra cứu/đóng đợt, hiển thị cho cư dân theo quyền.
- [ ] **P13.03 — BE/FE:** Ghi nhận tiền mặt theo đợt/hộ với số tiền dương, dùng phiếu DONATION; một hộ được đóng nhiều lần, không tạo công nợ.
- [ ] **P13.04 — BE/FE:** Lịch sử đóng góp của hộ và danh sách thực thu cho quản trị; không lộ hộ khác.
- [ ] **P13.05 — QA:** Số tiền sai, đợt đóng/hết hạn, ghi trùng và đóng nhiều lần hợp lệ; QR đóng góp chỉ làm khi có xác nhận mở rộng phạm vi.

Xong khi: đóng góp độc lập với hóa đơn, thống kê được tiền thực thu và không buộc hộ phải đóng.

### Phase 14 — Phiếu thu và chứng từ

- [ ] **P14.01 — BE:** API danh sách/chi tiết phiếu, lọc ngày/phương thức/kỳ/đợt/hộ và phân trang.
- [ ] **P14.02 — BE/FE:** Trang tra cứu phiếu INVOICE/DONATION, thể hiện người nộp, nhân viên/nguồn xác nhận và thời điểm thu.
- [ ] **P14.03 — FE:** Bản xem/in chứng từ dễ đọc, giữ thông tin tại lúc thu; không ghi nhận khoản đang chờ thành phiếu thu.
- [ ] **P14.04 — BE/QA:** Áp quyền theo hóa đơn/đóng góp nguồn; chủ hộ mới không đọc được chứng từ hóa đơn chủ hộ cũ; không xóa phiếu để thanh toán lại.

Xong khi: mọi khoản thu thành công có chứng từ tra cứu được và quyền không bị lọt qua API phụ.

### Phase 15 — Thống kê và dashboard

- [x] **P15.01 — FE:** Có trang dashboard nền tảng; chưa có số liệu nghiệp vụ đầy đủ.
- [ ] **P15.02 — BE/FE:** Báo cáo kỳ hóa đơn: phải thu/đã thu/chưa thu, số hóa đơn và tỷ lệ thu; phân biệt với dòng tiền theo ngày thu.
- [ ] **P15.03 — BE/FE:** Đóng góp: tổng thực thu, số hộ DISTINCT, số giao dịch và theo đợt/thời gian.
- [ ] **P15.04 — BE/FE:** Cư trú: căn trống/đang có hộ, hộ/người hiện tại, đăng ký hiệu lực và biến động theo thời gian.
- [ ] **P15.05 — FE:** Dashboard theo vai trò; RESIDENT chỉ thấy thông tin thuộc phạm vi mình, không thấy thống kê toàn chung cư.
- [ ] **P15.06 — QA:** Đối chiếu dữ liệu nguồn, tránh JOIN nhân đôi số tiền, không tính khoản đối soát chưa thành công thành đã thu.

Xong khi: số liệu truy vết được tới hóa đơn/phiếu/đăng ký nguồn, không tạo bảng tổng thống kê dư thừa.

### Phase 16 — Nghiệm thu và triển khai

- [ ] **P16.01 — QA:** Chạy ma trận T01–T32 trong spec và ca bổ sung; kiểm tra đồng thời, quyền và cách ly hộ cũ/mới trên MySQL thật.
- [ ] **P16.02 — QA/FE:** Kiểm thử trình duyệt ba role, desktop/mobile, bàn phím, loading/error/empty và các thao tác form thực tế.
- [ ] **P16.03 — DB/BE:** Kiểm thử cài mới, nâng cấp có dữ liệu, backup/khôi phục và kiểm tra toàn vẹn; không reset dữ liệu để che lỗi.
- [ ] **P16.04 — BE/FE:** Cấu hình môi trường triển khai, HTTPS/session cookie, proxy và tắt dev/mock không phù hợp; secret không vào Git.
- [ ] **P16.05 — QA:** Chạy kịch bản xuyên suốt tiếp nhận → yêu cầu/duyệt → phát hành → thu/phiếu → thống kê; lập dữ liệu demo an toàn qua cơ chế hiện hành.
- [ ] **P16.06 — Cả nhóm:** Cập nhật đúng các tài liệu nguồn, hướng dẫn bàn giao/demo, kết quả và giới hạn còn lại; chốt nghiệm thu v1.0.

Xong khi: các chức năng trong phạm vi v1.0 đạt tiêu chí spec và có bằng chứng thực tế; không gọi mock/sandbox là thanh toán production.

## 4. Phân công đợt tiếp theo

Ưu tiên **chốt nền tảng dữ liệu/quyền trước khi viết module hóa đơn**. Bảng dưới là các gói có thể giao; chưa tự gán tên thành viên.

| Gói | Task | Phạm vi giao | Phụ thuộc / đầu ra | Người phụ trách | Trạng thái / PR |
|---|---|---|---|---|---|
| A — Thiết kế chuyển đổi | P07.01, chuẩn bị P05.03/P06.03/P07.02 | DB + BE | Danh sách dữ liệu lệch, mapping, DTO mới, kế hoạch migration có backup | Hoàn tất | Đã triển khai (`P07.01`–`P07.02`) |
| B — Quyền tài khoản | P05.03–P05.07 | BE + FE + QA | 3 role, STAFF chỉ quản lý cư dân, bảo vệ khóa hộ đang cư trú | Codex theo yêu cầu | Đã sửa/kiểm chứng; chờ chủ dự án test |
| C — Căn hộ | P06.02–P06.06 | BE + FE + QA | Căn hộ độc lập 6 cột, tầng 1–30, quyền ADMIN/STAFF/RESIDENT | Codex theo yêu cầu | Đã triển khai P06.02–P06.06; chờ chủ dự án nghiệm thu |
| D — Hộ và vòng đời | P07.02, P07.07–P07.13 | DB + BE + FE | Theo A và tích hợp B/C; service/events dùng lại cho yêu cầu | Đã hoàn tất triển khai | Đã triển khai V15 + BE + FE & kiểm thử tự động; chờ chủ dự án test tay |
| E — Khoản phí | P09.01–P09.04 | DB + BE + FE | Có thể song song B–D khi quyền/DTO đã chốt | Chưa giao | Chưa bắt đầu |
| F — Kiểm thử hồi quy | P05.07, P06.06, P07.13, P16.02 phần liên quan | QA + FE | Chuẩn bị dữ liệu/ca kiểm thử ngay, nghiệm thu khi tích hợp | Chưa giao | Chưa bắt đầu |

Không cần đợi cả phase mới bắt đầu FE: sau khi chốt DTO/lỗi có thể dựng giao diện bằng dữ liệu mẫu. Chỉ đánh dấu hoàn thành khi đã nối API/MySQL và kiểm tra quyền. Người chưa được giao gói A/B không tự sửa chung enum role, schema hoặc DTO đang được chốt để tránh xung đột.

Sau đợt này: nhóm cư trú làm Phase 8; nhóm tài chính làm 9 → 10 → 11; sau hợp đồng phiếu thu ở P12.01 có thể chia nhóm thanh toán và nhóm đóng góp làm song song. Phase 14–15 triển khai từng phần khi có API/dữ liệu nguồn, không chờ tới cuối mới chuẩn bị UI/ca kiểm thử.

## 5. Điểm cần chốt trước task phụ thuộc

Các câu hỏi này kế thừa spec, chưa được coi là quyết định đã thống nhất:

| Điểm chưa chốt | Task bị ảnh hưởng | Việc vẫn có thể làm |
|---|---|---|
| Ngày chốt hộ chịu phí có trùng ngày phát hành? Lấy tên chủ hộ tại mốc nào? | P11.04 | Danh mục phí, kỳ/giá và thiết kế snapshot có mốc rõ ràng |
| Ai thu hóa đơn chủ hộ cũ còn UNPAID khi tài khoản cũ đã khóa? | P12.02/P12.06 | Quyền không cho chủ hộ mới xem hóa đơn cũ đã được chốt; service thu đủ tiền vẫn làm được |
| Quyền sửa Settings, kênh nhắc, ngày 29–31 trong tháng ngắn | P10.03/P10.05 | Thiết kế Settings và snapshot lịch; hiệu lực từ kỳ tiếp theo đã chốt |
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
