# Tiến độ và phân chia công việc BlueMoon v1.0

Cập nhật: **01/12/2026**. Đây là **file duy nhất theo dõi tiến độ, phase và phân công**. Nghiệp vụ theo [spec](BlueMoon_v1.0_Codex_Spec.md); API theo [docs/API.md](docs/API.md); bằng chứng kiểm thử theo [docs/TESTING.md](docs/TESTING.md). Không tạo lại checklist phase trong các file đó.

## 1. Hiện đang ở đâu?

**Đang rà soát Phase 6 theo từng phần nhỏ: đã sửa P06.01a (tra cứu căn hộ), dừng chờ chủ dự án kiểm tra.** Nền chức năng đã có đến một phần Phase 7–8, nhưng mô hình căn hộ và vòng đời cư trú vẫn cần hoàn thiện theo spec mới.

Đánh giá dựa trên mã nguồn và schema hiện tại, không dựa vào số thứ tự migration hoặc số test:

- Đã có: đăng nhập/session/CSRF, hồ sơ/đổi mật khẩu, quản trị tài khoản, căn hộ, hộ/nhân khẩu, tiếp nhận RESIDENT–hộ–HEAD, liên hệ thành viên và xét duyệt sửa hồ sơ.
- Còn lệch spec: căn hộ còn owner/payer/status và tầng 1–100; hộ còn code/status/representative_resident_id, chưa có move_out_date và chưa lưu nhiều đợt cư trú đúng mô hình mục tiêu.
- Schema hiện có 9 bảng, trong đó residence_requests chỉ hỗ trợ UPDATE_RESIDENT. Chưa có bảng nghiệp vụ đăng ký/lịch sử cư trú riêng, phí, kỳ thu, hóa đơn, thanh toán hoặc đóng góp.
- Kiểm chứng gần nhất: 108 test backend qua sau Phase 5, không lỗi/bỏ qua; frontend build qua và 17 kiểm tra UI/API thật Phase 5 qua trên database test riêng. Phase 4 đã kiểm tra UI liên hệ/đổi mật khẩu. Đây là bằng chứng cho phần đã có, không phải nghiệm thu toàn bộ v1.0.

### Đợt rà soát lại theo nghiệp vụ mới

Mỗi phần phải nói rõ làm gì, kết quả cần đạt và cách chủ dự án kiểm tra. Đã gộp và rà soát toàn bộ Phase 1; theo yêu cầu tiếp theo, đã rà soát toàn bộ **Phase 2 — P02.01 đến P02.04**. Theo yêu cầu tiếp theo, đã rà soát/sửa toàn bộ **Phase 3 — P03.01 đến P03.04**; Phase 3 đã được chủ dự án cho chuyển tiếp. Đã rà soát/sửa **Phase 4 — P04.01 đến P04.05**; Phase 4 đã được chủ dự án cho chuyển tiếp. Đã rà soát/sửa **Phase 5 — P05.01 đến P05.07**, chủ dự án đã cho chuyển tiếp Phase 6 từng phần nhỏ. **Đã sửa P06.01a, dừng chờ kiểm tra trước phần kế tiếp.** Checkbox triển khai không đồng nghĩa chủ dự án đã nghiệm thu.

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
| 6 | Căn hộ độc lập | Đã sửa P06.01a; chờ kiểm tra, còn các phần tiếp theo | Hợp đồng quyền của 5 |
| 7 | Tiếp nhận, hộ, nhân khẩu và vòng đời cư trú | **Đang hoàn thiện** | Chốt thiết kế P07.01; tích hợp 5–6 |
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

**Đang rà soát từng phần nhỏ. Đã sửa P06.01a — tra cứu căn hộ; dừng chờ chủ dự án test. Chưa rà soát phần thêm/sửa theo nghiệp vụ mới hoặc P06.02–P06.06.** Checkbox P06.01 bên dưới ghi nhận chức năng nền đã có, không phải đã nghiệm thu toàn bộ phần thêm/sửa.

**P06.01a làm gì:** ADMIN/STAFF xem danh sách và chi tiết, tìm mã/lọc tầng/sắp xếp/phân trang; chuyển qua lại không mất ngữ cảnh. Chưa mở quyền RESIDENT xem căn hộ trong đợt này.

Điều chỉnh theo góp ý: ô tra cứu ghi “Tìm theo số phòng”, cột danh sách ghi “Số phòng”. Tìm trên apartments.code hiện tại, cho phép nhập đầy đủ hoặc một phần (ví dụ phòng 36ABCD tìm bằng 36 hoặc 36ABCD); vẫn kết hợp được lọc tầng. Không thêm cột số phòng trùng dữ liệu. Luồng nhập số phòng thực tế khi thêm căn hộ sẽ hoàn thiện ở P06.02.

Chỉnh giao diện bộ lọc: bốn ô đều hàng/cao 48px ở desktop; hướng dẫn nằm dưới cả nhóm, hai nút thao tác gom bên phải với Tìm kiếm là nút chính. Tablet chia hai cột, điện thoại một cột và hai nút đều chiều rộng. Đã xem ảnh chụp desktop/mobile; frontend build qua và 26 kiểm tra trình duyệt qua (16 ca tra cứu cũ + 10 ca bố cục tại 1440/1024/390px, không tràn ngang trang). Không thay đổi API hay nghiệp vụ.

- Sửa link mở chi tiết và quay lại danh sách để giữ q/floor/status/page/size/sort, kể cả tải lại trang chi tiết.
- Chủ hộ trên danh sách/chi tiết lấy từ người đại diện của hộ đang cư trú theo API hiện tại, không lấy apartments.owner_user_id cũ. Căn trống hoặc hộ INACTIVE không hiển thị người đại diện cũ thành chủ hộ hiện tại.
- Bỏ hướng dẫn tạo/gán OWNER đã ngừng; dẫn người dùng tiếp nhận tại phần Hộ gia đình. Xóa lỗi lọc tầng cũ khi chuyển URL/bộ lọc.
- Không sửa backend, schema hoặc dữ liệu. Mã CH tự sinh, tầng 1–100, owner/payer/status còn là mô hình cũ, sẽ xử lý ở các phần kế tiếp. Thêm/sửa sẽ kiểm tra cùng P06.02 để áp dụng mã phòng thực tế và tầng 1–30.

**Cách test tại http://127.0.0.1:5173/apartments:**

1. Dùng ADMIN/STAFF tìm mã căn, lọc tầng, chọn sắp xếp và số bản ghi/trang. Nếu đủ dữ liệu, chuyển sang trang 2; bấm mã căn hoặc Chi tiết rồi bấm “Danh sách căn hộ”: phải giữ nguyên bộ lọc, thứ tự và trang. F5 trang chi tiết rồi quay lại vẫn phải giữ.
2. Căn đã có hộ ACTIVE: tên/số chủ hộ phải khớp người đại diện trong chi tiết hộ. Căn trống không hiện chủ hộ cũ hoặc hướng dẫn gán OWNER.
3. Tìm mã không tồn tại phải hiện danh sách rỗng. Nhập tầng 0 phải báo lỗi. Xóa bộ lọc phải đưa về danh sách mặc định.
4. Mở `/apartments/999999999` khi ID không tồn tại: phải hiện “Không tìm thấy căn hộ”, vẫn có link quay lại.

**Kiểm chứng:** 14 test ApartmentIntegrationTest qua; frontend production build qua; 16 kiểm tra Chrome qua trên React/router/component thật với API đọc giả lập (bao gồm lỗi mạng, thử lại, tải, rỗng, URL trang vượt giới hạn). Chưa kiểm tra lại ghi dữ liệu/thêm/sửa trong đợt nhỏ này. Bằng chứng ở docs/TESTING.md.

- [x] **P06.01 — BE/FE:** Danh sách/chi tiết, tìm kiếm/lọc/phân trang và thêm/sửa căn hộ theo mô hình hiện tại.
- [ ] **P06.02 — BE/FE:** Tạo căn hộ với mã phòng thực tế, tầng 1–30 và diện tích dương; thống nhất quy tắc sửa mã và bảo vệ lịch sử liên quan.
- [ ] **P06.03 — DB/BE:** Bỏ mô hình owner/payer/status trên căn hộ theo spec; sao lưu và đối chiếu dữ liệu trước khi bỏ cột/API cũ.
- [ ] **P06.04 — DB/BE:** Tính VACANT/OCCUPIED từ hộ chưa có move_out_date; không lưu thêm cột trạng thái trùng lặp. Tích hợp sau P07.02.
- [ ] **P06.05 — BE/FE:** ADMIN/STAFF thêm/sửa/tra cứu; RESIDENT chỉ xem căn của hộ mình; bỏ giao diện gắn OWNER/ngừng quản lý căn hộ.
- [ ] **P06.06 — QA:** Mã trùng, tầng sai, diện tích sai, dữ liệu cũ ngoài giới hạn, truy cập căn khác và chống xóa căn có lịch sử.

Xong khi: căn hộ tồn tại độc lập, không cần người chịu phí/tài khoản lúc tạo và dùng đúng giới hạn 30 tầng.

### Phase 7 — Hộ, nhân khẩu và vòng đời cư trú

- [ ] **P07.01 — DB/BE:** Chốt thiết kế chuyển đổi households/residents theo spec; khảo sát dữ liệu cũ, liên kết tài khoản, HEAD, ngày đến/đi và CCCD. Xuất các dòng cần xác nhận. Đây là task mở đầu, có thể làm trước khi đóng Phase 5–6.
- [ ] **P07.02 — DB/BE:** Migration mô hình mỗi đợt cư trú: move_in_date/move_out_date, unique hộ hiện tại/căn hộ, tài khoản hộ và các constraint; bỏ liên kết/cột đại diện/mã hộ dư sau chuyển đổi an toàn.
- [x] **P07.03 — BE/FE:** Tiếp nhận tạo RESIDENT–hộ–HEAD trong cùng transaction; chống hai người tiếp nhận cùng căn hộ.
- [x] **P07.04 — BE/FE:** Danh sách/chi tiết hộ, thành viên, tìm kiếm và chỉnh sửa bởi quản trị theo mô hình hiện tại.
- [x] **P07.05 — DB/BE:** Chuẩn hóa HEAD, chặn HEAD thứ hai và giữ đúng nguồn email/điện thoại.
- [x] **P07.06 — BE/FE:** Đổi HEAD với tài khoản riêng cho người mới và khóa/thu hồi phiên người cũ trong mô hình hiện tại.
- [ ] **P07.07 — DB/BE:** Tạo nền tảng residence_events dùng chung: actor, ngày hiệu lực, lý do, trước/sau; không ghi bí mật. Ghi sự kiện cho tiếp nhận và thay đổi thành viên/chủ hộ.
- [ ] **P07.08 — BE/FE:** Nâng luồng đổi chủ hộ theo mô hình mới: quan hệ các thành viên, lịch sử tài khoản cũ/mới và HEAD chuyển đi/qua đời có người thay thế trong cùng nghiệp vụ.
- [ ] **P07.09 — BE/FE:** Chuyển thành viên đi/qua đời: kết thúc cư trú và ghi lý do/lịch sử; không xóa hồ sơ; xử lý CCCD khi quay lại/chuyển hộ theo mô hình đã chốt.
- [ ] **P07.10 — BE/FE:** Xác nhận cả hộ chuyển đi, thu hồi phiên và giải phóng căn hộ đúng thời điểm; ngày dự kiến tương lai không giải phóng căn ngay.
- [ ] **P07.11 — BE/FE:** Tiếp nhận hộ mới hoặc hộ quay lại/chuyển căn bằng một đợt cư trú mới; giữ lịch sử, không chuyển dữ liệu riêng tư hộ cũ sang hộ mới.
- [ ] **P07.12 — BE/FE:** Cổng RESIDENT xem hộ/căn hộ/thành viên của mình qua liên kết hộ hiện tại; không dựa vào quyền OWNER hoặc ID client gửi.
- [ ] **P07.13 — QA:** Hồi quy Phase 5–7 sau migration; kiểm thử đồng thời, rollback, nhiều đợt ở cùng căn, HEAD và cách ly dữ liệu hộ cũ/mới; chạy UI ba role.

Xong khi: vòng đời cư trú hoạt động đúng spec, có lịch sử và không phải ghi đè hộ cũ khi đổi người ở. Phase này đang có nhiều chức năng nhưng **chưa thể đánh dấu hoàn tất**.

### Phase 8 — Yêu cầu, đăng ký và lịch sử cư trú

- [x] **P08.01 — DB/BE/FE:** UPDATE_RESIDENT: gửi/xem/hủy, duyệt/từ chối, khóa yêu cầu, kiểm tra snapshot và quyền, không ghi đè phone mới.
- [ ] **P08.02 — BE/FE:** ADD_RESIDENT/REMOVE_RESIDENT: thành viên chính thức chỉ thay đổi sau duyệt, không tạo tài khoản cho thành viên thường.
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
| A — Thiết kế chuyển đổi | P07.01, chuẩn bị P05.03/P06.03/P07.02 | DB + BE | Danh sách dữ liệu lệch, mapping, DTO mới, kế hoạch migration có backup | Chưa giao | Chưa bắt đầu |
| B — Quyền tài khoản | P05.03–P05.07 | BE + FE + QA | 3 role, STAFF chỉ quản lý cư dân, bảo vệ khóa hộ đang cư trú | Codex theo yêu cầu | Đã sửa/kiểm chứng; chờ chủ dự án test |
| C — Căn hộ | P06.02–P06.06 | BE + FE + QA | Theo hợp đồng A/B; OCCUPIED tích hợp sau P07.02 | Chưa giao | Có thể chuẩn bị form/ca kiểm thử |
| D — Hộ và vòng đời | P07.02, P07.07–P07.13 | DB + BE + FE | Theo A và tích hợp B/C; service/events dùng lại cho yêu cầu | Chưa giao | Chưa bắt đầu |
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
