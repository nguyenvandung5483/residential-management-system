# Kiểm thử BlueMoon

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
