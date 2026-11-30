# BlueMoon — Các phase lập trình website theo từng trang

> **Checklist triển khai theo phase được sử dụng theo yêu cầu người dùng.** Cập nhật các đầu việc đã hoàn thành ngay trong file này. Quy tắc nghiệp vụ và kiến trúc tham khảo [Hướng dẫn dự án](./BlueMoon_Huong_dan_du_an.md).
> Phase 5 đã triển khai và kiểm thử, các mục 5.1–5.3 đã cập nhật bên dưới. Checkbox ở các phase khác cần được đối chiếu riêng với mã nguồn/báo cáo trước khi cập nhật.

> Dùng như danh sách công việc để code lần lượt từng màn hình.
> Công nghệ: ReactJS + Spring Boot + MySQL. Ngày tạo: 14/11/2026.
> Quy tắc đã chốt: mỗi hóa đơn được thanh toán đủ 100% trong một lần; chỉ có “Chưa thanh toán” và “Đã thanh toán”; không xây dựng module công nợ.

## Cách làm

- Làm lần lượt theo các phase bên dưới. Trong mỗi phase: dựng giao diện → làm API → kết nối dữ liệu → chạy thử → đánh dấu hoàn thành.
- Có thể dùng dữ liệu mẫu để dựng giao diện trước; một phase chỉ hoàn thành khi dữ liệu đã đi qua backend và được lưu/đọc từ MySQL.
- Tên route, component và API là đề xuất để bắt đầu. Các tên component dùng đuôi `.tsx` theo lựa chọn React + TypeScript; có thể đổi sang `.jsx` nếu dùng JavaScript.
- Hai vai trò mặc định: `ADMIN` quản lý dữ liệu/cấu hình/tài khoản; `STAFF` xem dữ liệu, thu tiền và xem thống kê. Backend phải kiểm tra quyền tương ứng với giao diện.
- Tài khoản được ADMIN cấp tại trang quản lý tài khoản. Đây là phương án triển khai nội bộ cho luồng đăng ký/cấp tài khoản.
- Mỗi checkbox là một đầu việc nhỏ. Ghi lại lỗi phát hiện khi chạy thử và sửa trước khi đánh dấu xong.

## Danh sách phase

| Phase | Phần sẽ xây dựng | Đường dẫn giao diện đề xuất |
| --- | --- | --- |
| 1 | Tạo dự án, kết nối database và API | Nền tảng dùng chung |
| 2 | Trang đăng nhập | `/login` |
| 3 | Khung quản trị, sidebar, header và điều hướng | `/dashboard` và các trang nội bộ |
| 4 | Trang hồ sơ cá nhân, đổi mật khẩu | `/profile` |
| 5 | Trang quản lý/cấp tài khoản | `/users` |
| 6 | Trang quản lý căn hộ | `/apartments`, `/apartments/:id` |
| 7 | Trang hộ gia đình và cư dân | `/households`, `/households/:id`, `/residents` |
| 8 | Trang tạm trú/tạm vắng và biến động | `/temporary-registrations`, `/residence-events` |
| 9 | Trang danh mục khoản thu | `/fee-types` |
| 10 | Trang kỳ thu và cấu hình đơn giá | `/fee-periods`, `/fee-periods/:id` |
| 11 | Trang phát hành, danh sách và chi tiết hóa đơn | `/invoices`, `/invoices/:id` |
| 12 | Trang thu đủ tiền hóa đơn | `/invoices/:id/pay` |
| 13 | Trang đóng góp tự nguyện | `/contribution-campaigns`, `/contribution-campaigns/:id` |
| 14 | Trang lịch sử và chi tiết phiếu thu | `/receipts`, `/receipts/:id` |
| 15 | Trang thống kê và hoàn thiện dashboard | `/reports`, `/dashboard` |
| 16 | Kiểm thử toàn bộ, hoàn thiện và triển khai | Toàn website |

## Phase 1 — Tạo dự án và kết nối các thành phần

**Kết quả cần có:** React chạy được, Spring Boot chạy được và một API đọc được dữ liệu từ MySQL.

### 1.1. Tạo mã nguồn

- [ ] Tạo thư mục dự án và khởi tạo Git.
- [ ] Tạo `frontend/` cho React, `backend/` cho Spring Boot, `database/` cho script và `docs/` cho ghi chú.
- [ ] Khởi tạo React bằng Vite và chạy được trang mặc định.
- [ ] Khởi tạo Spring Boot với dependency web, truy cập dữ liệu, validation và xác thực cần dùng.
- [ ] Ghi phiên bản Java, Node.js và MySQL đã chọn vào README.

### 1.2. Kết nối database và API

- [ ] Tạo database MySQL cho BlueMoon.
- [ ] Tạo migration/script đầu tiên cho bảng tài khoản và dữ liệu ADMIN mẫu.
- [ ] Cấu hình kết nối backend bằng cấu hình môi trường; chuẩn bị file cấu hình mẫu để người khác điền.
- [ ] Tạo một API kiểm tra hoạt động và một API đọc dữ liệu mẫu từ database.
- [ ] Tạo lớp gọi API dùng chung trong React và cấu hình địa chỉ backend.
- [ ] Gọi API từ React, kiểm tra dữ liệu trả về và thông báo khi backend chưa chạy.
- [ ] Chuẩn bị cách thêm migration cho các bảng của từng module ở phase sau.

**Xong phase khi:** mở frontend thấy dữ liệu do backend đọc từ MySQL; làm lại được bằng hướng dẫn README.

## Phase 2 — Xây dựng trang đăng nhập

**Trang:** `/login`. **Component đề xuất:** `LoginPage.tsx`.

### 2.1. Dựng giao diện đăng nhập

- [ ] Tạo route `/login` và component `LoginPage`.
- [ ] Tạo route `/dashboard` tạm hiển thị lời chào để kiểm tra chuyển trang sau đăng nhập; hoàn thiện layout ở Phase 3.
- [ ] Dựng khung trang: tên BlueMoon, mô tả ngắn và hộp đăng nhập.
- [ ] Thêm ô tên đăng nhập.
- [ ] Thêm ô mật khẩu với nút hiện/ẩn.
- [ ] Thêm nút “Đăng nhập”.
- [ ] Thêm vùng hiển thị lỗi ngay gần form.
- [ ] Cho phép nhấn Enter để gửi form.
- [ ] Tạo trạng thái đang xử lý và khóa nút khi đã gửi.
- [ ] Kiểm tra form hiển thị được trên màn hình nhỏ.

### 2.2. Làm backend đăng nhập

- [ ] Tạo đối tượng nhận tên đăng nhập và mật khẩu; kiểm tra trường trống.
- [ ] Tạo `POST /api/auth/login`.
- [ ] Kiểm tra tài khoản tồn tại, còn hoạt động và mật khẩu phù hợp.
- [ ] Dùng cơ chế xác thực đã chọn nhất quán cho backend và frontend.
- [ ] Tạo `GET /api/auth/me` trả về hồ sơ và vai trò của phiên hiện tại.
- [ ] Tạo `POST /api/auth/logout` kết thúc phiên theo cơ chế đã dùng.
- [ ] Trả về thông báo lỗi thống nhất, không trả mật khẩu trong dữ liệu người dùng.

### 2.3. Nối frontend với backend

- [ ] Gắn sự kiện gửi form với API đăng nhập.
- [ ] Sau thành công, tải hồ sơ hiện tại và chuyển đến `/dashboard`.
- [ ] Khi tải lại trình duyệt, kiểm tra phiên qua `/api/auth/me`.
- [ ] Nếu đã đăng nhập mà mở `/login`, chuyển về trang nội bộ.
- [ ] Nếu đăng nhập thất bại, giữ tên đăng nhập và hiển thị lỗi để người dùng thử lại.

### 2.4. Chạy thử trang đăng nhập

- [ ] Thử bỏ trống từng ô.
- [ ] Thử tài khoản đúng/mật khẩu sai và tài khoản không hoạt động.
- [ ] Thử đăng nhập đúng bằng ADMIN và STAFF.
- [ ] Thử bấm nút liên tục; chỉ có một yêu cầu đang xử lý từ form.
- [ ] Thử tải lại trang sau khi đăng nhập và sau khi đăng xuất.

**Xong phase khi:** đăng nhập được bằng dữ liệu thật, tải lại trang vẫn xác định đúng phiên và có thể đăng xuất.

## Phase 3 — Xây dựng khung trang quản trị

**Component đề xuất:** `AppLayout.tsx`, `Sidebar.tsx`, `Header.tsx`, `ProtectedRoute.tsx`.

### 3.1. Dựng bố cục

- [ ] Tạo layout có sidebar bên trái, header bên trên và vùng nội dung.
- [ ] Hiển thị tên người dùng, vai trò và menu hồ sơ ở header.
- [ ] Thêm nút đăng xuất và gọi API đã tạo ở Phase 2.
- [ ] Tạo các mục menu theo bảng danh sách phase.
- [ ] Đánh dấu mục menu đang mở và thêm khả năng thu gọn sidebar.
- [ ] Dựng trang tổng quan tạm thời với lời chào; số liệu thật sẽ hoàn thiện ở Phase 15.

### 3.2. Làm điều hướng và component dùng chung

- [ ] Tạo route cho các trang nội bộ và màn hình không tìm thấy đường dẫn.
- [ ] Bảo vệ route: chưa đăng nhập thì chuyển về `/login`.
- [ ] Kiểm tra vai trò trước khi mở trang chỉ dành cho ADMIN.
- [ ] Khi không có quyền, hiển thị thông báo phù hợp và đường quay lại.
- [ ] Tạo bảng dữ liệu, ô nhập, hộp xác nhận, badge trạng thái và phân trang dùng chung.
- [ ] Tạo component đang tải, chưa có dữ liệu và báo lỗi.
- [ ] Thống nhất cách hiển thị ngày, diện tích và tiền Việt Nam.

**Xong phase khi:** đăng nhập → điều hướng giữa các trang → mở hồ sơ → đăng xuất chạy đúng; người chưa đăng nhập không vào được trang nội bộ.

## Phase 4 — Xây dựng trang hồ sơ và đổi mật khẩu

**Trang:** `/profile`. **Component đề xuất:** `ProfilePage.tsx`, `ChangePasswordForm.tsx`.

### 4.1. Làm phần hồ sơ cá nhân

- [ ] Hiển thị tên đăng nhập, họ tên, thông tin liên hệ đã chọn sử dụng và vai trò.
- [ ] Khóa chỉnh sửa tên đăng nhập và vai trò ở trang cá nhân.
- [ ] Thêm nút “Chỉnh sửa”, “Lưu” và “Hủy”.
- [ ] Tạo API cập nhật các trường hồ sơ được phép thay đổi.
- [ ] Kết nối form và cập nhật lại họ tên ở header sau khi lưu.

### 4.2. Làm phần đổi mật khẩu

- [ ] Thêm ô mật khẩu hiện tại, mật khẩu mới và xác nhận mật khẩu mới.
- [ ] Kiểm tra xác nhận mật khẩu trùng khớp trước khi gửi.
- [ ] Tạo `POST /api/auth/change-password` và kiểm tra mật khẩu hiện tại ở backend.
- [ ] Hiển thị lỗi tại form hoặc thông báo thành công.
- [ ] Sau khi đổi thành công, yêu cầu đăng nhập lại và xử lý phiên cũ theo cơ chế xác thực đã chọn.
- [ ] Thử mật khẩu hiện tại sai, hai ô mới không khớp và đổi thành công.

**Xong phase khi:** sửa hồ sơ và đổi mật khẩu bằng tài khoản đang đăng nhập được; không thể tự đổi vai trò qua trang này.

## Phase 5 — Xây dựng trang quản lý và cấp tài khoản

**Trang:** `/users`. **Component đề xuất:** `UsersPage.tsx`, `UserForm.tsx`. **Quyền chỉnh sửa:** ADMIN.

### 5.1. Làm danh sách tài khoản

- [x] Tạo bảng gồm tên đăng nhập, họ tên, vai trò, trạng thái và thao tác.
- [x] Thêm tìm theo tên/tên đăng nhập và lọc vai trò/trạng thái.
- [x] Thêm nút “Cấp tài khoản” mở form.
- [x] Thêm thao tác sửa thông tin, đổi vai trò và khóa/mở tài khoản theo quyền.
- [x] Tạo API danh sách có phân trang và nối với bộ lọc.

### 5.2. Làm form cấp tài khoản

- [x] Thêm tên đăng nhập, họ tên, mật khẩu khởi tạo và vai trò.
- [x] Mặc định vai trò mới là STAFF, để ADMIN chọn rõ nếu cần quyền cao hơn.
- [x] Kiểm tra trường bắt buộc và tên đăng nhập đã tồn tại.
- [x] Tạo API cấp tài khoản; lưu mật khẩu qua thành phần xử lý mật khẩu của backend.
- [x] Lưu thành công thì đóng form và cập nhật danh sách.
- [x] Khi khóa/mở hoặc đổi vai trò, hiển thị hộp xác nhận trước khi gửi.
- [x] Ngăn ADMIN tự khóa hoặc tự hạ quyền khiến không còn tài khoản quản trị sử dụng được.

### 5.3. Chạy thử phân quyền

- [x] Tạo STAFF mới rồi dùng tài khoản đó đăng nhập.
- [x] Kiểm tra trùng tên đăng nhập và dữ liệu thiếu.
- [x] Kiểm tra STAFF không mở được trang này và backend từ chối API quản lý tài khoản.
- [x] Khóa một tài khoản rồi kiểm tra tài khoản đó không tiếp tục sử dụng chức năng được bảo vệ.

**Xong phase khi:** ADMIN cấp và quản lý được tài khoản; tài khoản mới sử dụng đúng quyền được cấp.

**Kết quả ngày 14/11/2026:** hoàn thành các mục 5.1–5.3 trên nhánh `feat/phase5-user-management`. Backend có `UserManagementController`/`UserManagementService`; frontend dùng `UsersPage.tsx` và `UserEditor.tsx` cho form tài khoản. Maven verify/JAR: 49 test PASS (16 test quản lý tài khoản mới); frontend TypeScript/Vite build và Chrome PASS. Kiểm thử đã bao gồm ADMIN cuối cùng và thao tác đồng thời. Chưa commit/push. Xem [báo cáo Phase 5](./docs/testing/phase-5.md), [API Phase 5](./docs/api/phase-5.md). Web kiểm tra: http://127.0.0.1:5173/users.

## Phase 6 — Xây dựng trang quản lý căn hộ

**Yêu cầu bổ sung của người dùng:** sau khi nhập/lưu thông tin căn hộ phải có bước thêm chủ hộ; chủ hộ phải gắn với tài khoản đăng nhập. Đã triển khai: ADMIN cấp tài khoản OWNER trước ở Quản lý tài khoản; sau khi lưu căn hộ, tìm và chọn tài khoản đang hoạt động. Chủ hộ xem hồ sơ và các căn hộ được gắn với mình. Backend verify: 68 tests thành công; frontend build thành công. Chưa kiểm thử trình duyệt cho phần bổ sung này.

- [x] Thêm bước gắn chủ hộ sau khi lưu căn hộ, hiển thị chủ hộ ở trang chi tiết.
- [x] Bắt buộc chủ hộ có tài khoản; kiểm tra liên kết ở backend.
- [x] Triển khai quyền OWNER; kiểm thử API ngăn truy cập căn hộ ngoài quyền, quản lý tài khoản và sửa căn hộ.

**Trang:** `/apartments`, `/apartments/:id`. **Component đề xuất:** `ApartmentsPage.tsx`, `ApartmentForm.tsx`, `ApartmentDetailPage.tsx`.

### 6.1. Làm danh sách và form căn hộ

- [x] Tạo bảng `apartments` và các lớp backend tương ứng bằng migration.
- [x] Dựng bảng gồm mã căn hộ, tầng, diện tích, tình trạng sử dụng và thao tác.
- [x] Thêm tìm kiếm mã căn hộ, lọc tầng, lọc tình trạng và phân trang.
- [x] Tạo nút “Thêm căn hộ” và form gồm mã căn hộ, tầng, diện tích, tình trạng sử dụng.
- [x] Kiểm tra mã không trống, diện tích dương và tầng phù hợp dữ liệu tòa nhà.
- [x] Tạo form sửa, điền sẵn dữ liệu căn hộ đã chọn.
- [x] Tạo trang chi tiết hiển thị thông tin căn hộ; khu vực hộ/cư dân sẽ nối ở Phase 7.

### 6.2. Làm API và kết nối

- [x] Làm `GET /api/apartments` với tìm kiếm, lọc và phân trang ở backend.
- [x] Làm `POST /api/apartments`, `GET /api/apartments/{id}` và `PUT /api/apartments/{id}`.
- [x] Chặn mã căn hộ trùng bằng kiểm tra nghiệp vụ và ràng buộc database.
- [x] Nối form thêm/sửa; thành công thì cập nhật bảng và trang chi tiết.
- [x] ADMIN được thêm/sửa; STAFF chỉ có thao tác xem và tra cứu.
- [x] Dùng trạng thái ngừng sử dụng để giữ lịch sử khi dữ liệu đã được tham chiếu; không xóa các chứng từ liên quan.

### 6.3. Chạy thử

- [x] Tạo căn hộ 70 m² và kiểm tra lưu/đọc lại đúng.
- [x] Thử tạo trùng mã, nhập diện tích âm và sửa thông tin.
- [x] Kiểm tra bộ lọc khi có nhiều trang dữ liệu.
- [x] Xác nhận quyền STAFF ở cả giao diện và API.

**Xong phase khi:** thêm/sửa/tìm căn hộ bằng dữ liệu thật; mã và diện tích được kiểm tra đúng.

**Kết quả ngày 14/11/2026:** hoàn thành 6.1–6.3; Maven verify/JAR PASS 64 test (15 test căn hộ mới), frontend build và Chrome ADMIN/STAFF PASS trên database test riêng. Nhánh feat/phase6-apartments giữ nguyên thay đổi Phase 5 chưa commit; chưa commit/push. Xem [kiểm thử Phase 6](./docs/testing/phase-6.md) và [API Phase 6](./docs/api/phase-6.md).

## Phase 7 — Xây dựng trang hộ gia đình và cư dân

**Trang:** `/households`, `/households/:id`, `/residents`.
**Component đề xuất:** `HouseholdsPage.tsx`, `HouseholdForm.tsx`, `HouseholdDetailPage.tsx`, `ResidentsPage.tsx`, `ResidentForm.tsx`.

### 7.1. Làm trang danh sách hộ gia đình

- [x] Tạo bảng hộ, cư dân và quan hệ với căn hộ theo mô hình đã chọn.
- [x] Dựng bảng gồm mã hộ, căn hộ, người đại diện, số liên hệ, số thành viên hiện tại và trạng thái.
- [x] Thêm tìm theo người đại diện/mã hộ/căn hộ, bộ lọc và phân trang.
- [x] Thêm nút “Tạo hộ gia đình”.
- [x] Trong form tạo hộ, cho chọn căn hộ và nhập thông tin người đại diện.
- [x] Kiểm tra căn hộ/hộ hiện tại theo quy tắc đã chọn, tránh gán trùng hai hộ đang hoạt động vào cùng căn hộ.
- [x] Lưu hộ, người đại diện và liên kết bằng một nghiệp vụ thống nhất; nếu lỗi thì không lưu dở dang.

### 7.2. Làm trang chi tiết hộ và quản lý thành viên

- [x] Hiển thị thông tin hộ, căn hộ, người đại diện và danh sách thành viên.
- [x] Thêm nút “Thêm thành viên”.
- [x] Tạo form gồm họ tên, ngày sinh, giới tính, quan hệ với người đại diện và các trường liên hệ/định danh cần dùng.
- [x] Kiểm tra trường bắt buộc; không ép cư dân nhỏ tuổi phải có số điện thoại riêng.
- [x] Tạo thao tác sửa thành viên và đổi người đại diện theo quyền ADMIN.
- [x] Tính số thành viên hiện tại từ dữ liệu cư trú phù hợp, không cộng người đã chuyển đi.
- [x] Nối khu vực hộ/cư dân trong trang chi tiết căn hộ của Phase 6.

### 7.3. Làm trang danh sách cư dân

- [x] Dựng bảng gồm họ tên, căn hộ, hộ, quan hệ và trạng thái cư trú.
- [x] Tạo tìm theo tên, lọc căn hộ/hộ/trạng thái và phân trang.
- [x] Làm API `/api/households` và `/api/residents` cho các thao tác đã thiết kế.
- [x] Nối các form với API và cập nhật dữ liệu liên quan sau khi lưu.
- [x] STAFF được xem/tra cứu; các thao tác thay đổi dữ liệu yêu cầu ADMIN.

### 7.4. Chạy thử

- [x] Tạo một hộ cùng người đại diện, sau đó thêm hai thành viên.
- [x] Kiểm tra danh sách hộ, chi tiết căn hộ và danh sách cư dân khớp nhau.
- [x] Thử đổi người đại diện và sửa thông tin thành viên.
- [x] Thử dữ liệu thiếu, căn hộ không hợp lệ và các thao tác không có quyền.

**Xong phase khi:** từ một căn hộ xem được hộ và thành viên; thêm/sửa/tra cứu chạy được qua database.

**Kết quả ngày 30/11/2026:** hoàn thành 7.1–7.4. Migration `V7__create_households_and_residents.sql` tạo bảng `household_code_sequence`, `households`, `residents` với unique `apartment_id`, unique `national_id` và composite FK bảo vệ người đại diện thuộc chính hộ. Backend bổ sung module `household` (`HouseholdController`/`HouseholdService`), module `resident` (`ResidentController`/`ResidentService`), nối hộ/cư dân vào `GET /api/apartments` & `GET /api/apartments/{id}` và phân quyền `ADMIN`/`STAFF`/`OWNER`. Frontend bổ sung `/households`, `/households/:id`, `/residents`, gợi ý thông tin từ tài khoản `OWNER` khi lập hộ và cập nhật `ApartmentDetailPage.tsx`. Kiểm thử backend `mvn verify` PASS 72 test (gồm 6 test mới trong `HouseholdResidentIntegrationTest` trên `bluemoon_test`); frontend `typecheck`, `vite build` và 6 `test:format` PASS. Chưa chạy kiểm thử trình duyệt tự động; chưa commit/push. Xem [API Phase 7](./docs/api/phase-7.md) và [kiểm thử Phase 7](./docs/testing/phase-7.md).

## Phase 8 — Xây dựng trang tạm trú/tạm vắng và lịch sử biến động

**Trang:** `/temporary-registrations`, `/residence-events`.
**Component đề xuất:** `TemporaryRegistrationsPage.tsx`, `TemporaryRegistrationForm.tsx`, `ResidenceEventsPage.tsx`.

### 8.1. Làm danh sách và form tạm trú/tạm vắng

- [ ] Tạo dữ liệu đăng ký cư trú và lịch sử biến động, liên kết đúng cư dân/hộ/căn hộ.
- [ ] Dựng bảng người liên quan, loại đăng ký, thời gian, địa chỉ liên quan, lý do và trạng thái.
- [ ] Thêm bộ lọc tạm trú/tạm vắng, thời gian và ô tìm người/căn hộ.
- [ ] Tạo form chọn người, loại, ngày bắt đầu, ngày kết thúc nếu có, địa chỉ và lý do.
- [ ] Kiểm tra ngày kết thúc không trước ngày bắt đầu.
- [ ] Tạo API lưu, xem, cập nhật và kết thúc đăng ký theo quy tắc nội bộ đã chọn.
- [ ] Kết nối form và hiển thị lại dữ liệu sau khi lưu.

### 8.2. Làm lịch sử chuyển đến/chuyển đi

- [ ] Thêm thao tác ghi nhận chuyển đến/chuyển đi trong trang hộ hoặc cư dân.
- [ ] Yêu cầu nhập ngày và lý do; ghi nhận hộ/căn hộ trước và sau nếu có thay đổi.
- [ ] Cập nhật trạng thái hiện tại và thêm bản ghi lịch sử trong cùng nghiệp vụ.
- [ ] Làm bảng lịch sử với người thực hiện, thời gian, đối tượng và nội dung thay đổi.
- [ ] Cho lọc lịch sử theo cư dân, hộ, căn hộ và loại biến động.
- [ ] Giữ hồ sơ và lịch sử cũ thay vì xóa người đã chuyển đi.

### 8.3. Chạy thử

- [ ] Tạo tạm vắng cho một người và tra lại đúng bản ghi.
- [ ] Thử nhập khoảng ngày sai.
- [ ] Ghi nhận một thành viên chuyển đi và kiểm tra số thành viên hiện tại.
- [ ] Kiểm tra vẫn xem lại được người và lịch sử sau khi chuyển đi.

**Xong phase khi:** ghi nhận được tạm trú/tạm vắng và biến động; số liệu hiện tại không làm mất lịch sử.

## Phase 9 — Xây dựng trang danh mục khoản thu

**Trang:** `/fee-types`. **Component đề xuất:** `FeeTypesPage.tsx`, `FeeTypeForm.tsx`.

### 9.1. Làm giao diện khoản thu bắt buộc

- [ ] Tạo bảng `fee_types` và chuẩn bị hai khoản: phí dịch vụ, phí quản lý.
- [ ] Dựng bảng gồm mã khoản thu, tên, cách tính, mô tả và trạng thái sử dụng.
- [ ] Thêm tìm kiếm và lọc trạng thái.
- [ ] Tạo form thêm/sửa tên, mã, mô tả và trạng thái.
- [ ] Hiển thị cách tính theo diện tích cho hai loại phí của v1.0.
- [ ] Để đơn giá áp dụng ở trang kỳ thu của Phase 10.

### 9.2. Làm API và chạy thử

- [ ] Tạo API `/api/fee-types` cho danh sách, thêm và cập nhật theo quyền.
- [ ] Kiểm tra mã trùng, tên trống và dữ liệu không hợp lệ.
- [ ] Nối form với API và cập nhật danh sách sau khi lưu.
- [ ] Khoản đã xuất hiện trên chứng từ được ngừng dùng cho kỳ mới thay vì xóa lịch sử.
- [ ] STAFF xem được danh mục nhưng không sửa cấu hình.
- [ ] Thử thêm/sửa và ngừng sử dụng một khoản mẫu.

**Xong phase khi:** có danh mục phí bắt buộc để chọn cho kỳ thu; đóng góp tự nguyện được xây dựng riêng ở Phase 13.

## Phase 10 — Xây dựng trang kỳ thu và cấu hình đơn giá

**Trang:** `/fee-periods`, `/fee-periods/:id`. **Component đề xuất:** `FeePeriodsPage.tsx`, `FeePeriodForm.tsx`, `FeePeriodDetailPage.tsx`.

### 10.1. Làm danh sách và tạo kỳ thu

- [ ] Tạo bảng `fee_periods` và `period_fee_items`.
- [ ] Dựng bảng tên kỳ, tháng/năm, ngày tạo, trạng thái mở/đóng và thao tác.
- [ ] Thêm lọc năm/trạng thái và nút “Tạo kỳ thu”.
- [ ] Tạo form nhập tháng/năm và tên hiển thị.
- [ ] Kiểm tra không tạo trùng một kỳ tháng theo quy ước của dự án.
- [ ] Làm API tạo kỳ và danh sách có phân trang; lưu thành công thì mở chi tiết kỳ.

### 10.2. Làm cấu hình khoản thu của kỳ

- [ ] Trong chi tiết kỳ, cho chọn các loại phí bắt buộc cần áp dụng.
- [ ] Với mỗi khoản, thêm ô đơn giá đồng/m²/tháng.
- [ ] Hiển thị đơn vị tính ngay cạnh ô nhập để tránh nhập nhầm.
- [ ] Làm API lưu các khoản và đơn giá của riêng kỳ đó.
- [ ] Chặn đơn giá không hợp lệ, khoản trùng và chỉnh sửa kỳ đã đóng.
- [ ] Khi đã phát hành hóa đơn, giữ đơn giá kỳ đã chốt và không làm thay đổi chứng từ cũ.
- [ ] Tạo nút “Xem trước hóa đơn”, nối sang nghiệp vụ Phase 11.
- [ ] Tạo nút đóng kỳ và hộp xác nhận; đóng kỳ không tự đánh dấu hóa đơn là đã thanh toán.

### 10.3. Chạy thử

- [ ] Tạo một kỳ với dịch vụ 5.000 và quản lý 7.000 đồng/m²/tháng để làm dữ liệu demo.
- [ ] Tạo kỳ khác với đơn giá khác và kiểm tra hai bộ giá độc lập.
- [ ] Thử tạo kỳ trùng, nhập sai đơn giá và sửa kỳ đã đóng.

**Xong phase khi:** mỗi kỳ có bộ đơn giá riêng và có thể chuyển sang bước xem trước hóa đơn.

## Phase 11 — Xây dựng trang phát hành và quản lý hóa đơn

**Trang:** `/invoices`, `/invoices/:id`. **Component đề xuất:** `InvoicePreviewPage.tsx`, `InvoicesPage.tsx`, `InvoiceDetailPage.tsx`.

### 11.1. Làm màn xem trước hóa đơn

- [ ] Tạo bảng `invoices`, `invoice_items` và ràng buộc duy nhất căn hộ–kỳ thu.
- [ ] Cho ADMIN chọn kỳ và danh sách căn hộ/hộ chịu trách nhiệm.
- [ ] Đọc diện tích căn hộ và đơn giá đã cấu hình cho kỳ từ backend.
- [ ] Tính từng dòng: diện tích × đơn giá; tổng hóa đơn bằng tổng các dòng.
- [ ] Hiển thị mã căn hộ, người chịu trách nhiệm, diện tích, hai khoản phí và tổng tiền.
- [ ] Nếu thiếu diện tích, người chịu trách nhiệm hoặc đơn giá, chỉ rõ đối tượng cần bổ sung.
- [ ] Không tự miễn phí căn hộ trống; yêu cầu xác định người chịu trách nhiệm trước khi phát hành.
- [ ] Tạo `POST /api/fee-periods/{id}/preview-invoices`; bước này chưa tạo hóa đơn thật.
- [ ] Kiểm tra lại dữ liệu ở backend khi phát hành, không tin số tiền gửi từ bảng xem trước.

### 11.2. Làm chức năng phát hành

- [ ] Thêm nút “Phát hành hóa đơn” và hộp xác nhận số căn hộ/phạm vi đã chọn.
- [ ] Tạo `POST /api/fee-periods/{id}/issue-invoices`.
- [ ] Lưu mỗi hóa đơn và các dòng chi tiết trong một transaction.
- [ ] Lưu thông tin diện tích, đơn giá, tên khoản và người chịu trách nhiệm tại thời điểm phát hành.
- [ ] Gán trạng thái ban đầu `UNPAID`.
- [ ] Chặn hóa đơn trùng bằng kiểm tra backend và ràng buộc database, kể cả khi hai yêu cầu đến cùng lúc.
- [ ] Trả kết quả số hóa đơn đã tạo, đã tồn tại và đối tượng thiếu dữ liệu để người dùng xử lý.
- [ ] Khóa chỉnh sửa trực tiếp số tiền của hóa đơn đã phát hành; sửa dữ liệu trước bước xác nhận phát hành.

### 11.3. Làm danh sách và chi tiết hóa đơn

- [ ] Dựng bảng mã hóa đơn, căn hộ, kỳ, tổng tiền, trạng thái và thao tác.
- [ ] Thêm tìm căn hộ, lọc kỳ, lọc `UNPAID`/`PAID` và phân trang.
- [ ] Làm `GET /api/invoices` và `GET /api/invoices/{id}`.
- [ ] Trang chi tiết hiển thị từng dòng phí, diện tích, đơn giá và tổng tiền.
- [ ] Hóa đơn `UNPAID` có nút “Thu đủ tiền”; hóa đơn `PAID` có nút xem phiếu thu khi Phase 12–14 được nối.

### 11.4. Chạy thử

- [ ] Căn hộ 70 m² với hai đơn giá mẫu cho kết quả 350.000 + 490.000 = 840.000 đồng.
- [ ] Phát hành cùng căn hộ/kỳ lần nữa và kiểm tra không sinh hóa đơn thứ hai.
- [ ] Đổi diện tích hoặc cấu hình của kỳ mới, kiểm tra hóa đơn cũ giữ nguyên.
- [ ] Thử một căn hộ chưa đủ thông tin và kiểm tra thông báo cụ thể.

**Xong phase khi:** có hóa đơn thật với số tiền đúng, xem được chi tiết và không phát hành trùng.

## Phase 12 — Xây dựng trang thu đủ tiền hóa đơn

**Trang:** `/invoices/:id/pay`. **Component đề xuất:** `InvoicePaymentPage.tsx`, `PaymentConfirmDialog.tsx`, `ReceiptPreview.tsx`.

### 12.1. Làm giao diện thu tiền

- [ ] Mở trang từ nút “Thu đủ tiền” của hóa đơn `UNPAID`.
- [ ] Hiển thị mã hóa đơn, căn hộ, người chịu trách nhiệm và kỳ thu.
- [ ] Hiển thị các dòng phí và tổng tiền bằng dữ liệu backend.
- [ ] Tổng tiền chỉ được xem; không có ô nhập số tiền tùy ý hoặc phần còn thiếu.
- [ ] Thêm lựa chọn phương thức thu: tiền mặt hoặc chuyển khoản đã được nhân viên đối chiếu.
- [ ] Thêm ô ghi chú và nút “Xác nhận đã nhận đủ tiền”.
- [ ] Khi bấm nút, mở hộp xác nhận nhắc lại căn hộ và toàn bộ số tiền.
- [ ] Khóa nút khi đang gửi, hiển thị trạng thái xử lý và giữ dữ liệu form nếu có lỗi.

### 12.2. Làm backend ghi nhận thanh toán

- [ ] Tạo bảng `receipts` dùng được cho thu phí và đóng góp tự nguyện.
- [ ] Đặt ràng buộc mỗi `invoice_id` chỉ có tối đa một phiếu thu hợp lệ.
- [ ] Tạo `POST /api/invoices/{id}/pay` nhận mã hóa đơn từ đường dẫn, phương thức và ghi chú.
- [ ] Kiểm tra ADMIN/STAFF, hóa đơn tồn tại và trạng thái đang là `UNPAID`.
- [ ] Lấy toàn bộ số tiền phải thu từ hóa đơn trong database; không lấy giá trị tùy ý từ client.
- [ ] Dùng transaction và kiểm soát cập nhật đồng thời cho thao tác thu.
- [ ] Tạo phiếu thu với mã duy nhất, số tiền, người nộp, người thu và thời điểm.
- [ ] Chuyển hóa đơn sang `PAID` trong cùng transaction.
- [ ] Nếu có lỗi, rollback để không tồn tại hóa đơn đã thanh toán mà thiếu phiếu thu hoặc ngược lại.
- [ ] Khi yêu cầu đến trùng, trả kết quả phù hợp và giữ đúng một phiếu thu.
- [ ] Giữ hai trạng thái hóa đơn `UNPAID` và `PAID`; không thêm trạng thái thanh toán một phần.

### 12.3. Kết nối và chạy thử

- [ ] Gắn nút xác nhận với API; không gửi trường số tiền do người dùng chỉnh sửa.
- [ ] Sau thành công, hiển thị `ReceiptPreview` từ dữ liệu vừa trả về; trang phiếu thu riêng làm ở Phase 14.
- [ ] Tải lại chi tiết hóa đơn và kiểm tra trạng thái `PAID`.
- [ ] Thay nút thu bằng thao tác xem phiếu thu đối với hóa đơn đã thanh toán.
- [ ] Kiểm tra thu hóa đơn 840.000 đồng tạo đúng một phiếu thu 840.000 đồng.
- [ ] Thử bấm lặp, gửi lại request và hai nhân viên thu cùng hóa đơn.
- [ ] Thử lỗi khi ghi database; kiểm tra không lưu dở dang.
- [ ] Kiểm tra API không thể ghi nhận số tiền ít hơn hoặc nhiều hơn tổng hóa đơn.

**Xong phase khi:** thu đủ một lần, sinh đúng một phiếu thu và hóa đơn chuyển `PAID`; không thể thu trùng hoặc ghi số tiền khác tổng hóa đơn.

## Phase 13 — Xây dựng trang đóng góp tự nguyện

**Trang:** `/contribution-campaigns`, `/contribution-campaigns/:id`.
**Component đề xuất:** `ContributionCampaignsPage.tsx`, `CampaignForm.tsx`, `CampaignDetailPage.tsx`, `DonationForm.tsx`.

### 13.1. Làm danh sách và form tạo đợt

- [ ] Tạo bảng `contribution_campaigns` và liên kết phiếu thu tự nguyện với đợt.
- [ ] Dựng bảng tên đợt, mục đích, thời gian, trạng thái và tổng tiền đã nhận.
- [ ] Thêm tìm kiếm, lọc trạng thái và nút “Tạo đợt đóng góp”.
- [ ] Tạo form tên đợt, mô tả, ngày bắt đầu, ngày kết thúc nếu có và trạng thái mở/đóng.
- [ ] Làm API `/api/contribution-campaigns` cho xem, tạo và cập nhật theo quyền.
- [ ] Kiểm tra dữ liệu thời gian và lưu form bằng API.

### 13.2. Làm trang chi tiết đợt và form nhận tiền

- [ ] Hiển thị thông tin đợt, tổng đã nhận và danh sách phiếu thu.
- [ ] Thêm nút “Ghi nhận đóng góp”.
- [ ] Tạo form chọn hộ tham gia, nhập số tiền hộ đồng ý đóng, phương thức và ghi chú.
- [ ] Kiểm tra số tiền lớn hơn 0; nhắc lại hộ và số tiền trước khi xác nhận.
- [ ] Tạo `POST /api/contribution-campaigns/{id}/donations`.
- [ ] Backend kiểm tra đợt đang được nhận tiền, hộ hợp lệ và quyền người thu.
- [ ] Sau xác nhận đã nhận đủ số tiền tự nguyện, tạo phiếu thu loại đóng góp và liên kết đợt/hộ.
- [ ] Chặn cùng một yêu cầu gửi lại tạo phiếu thu lặp, chẳng hạn dùng mã yêu cầu duy nhất cho lần xác nhận đó.
- [ ] Sau thành công, hiển thị phiếu thu, tải lại danh sách và tổng của đợt.
- [ ] Khi đóng đợt, chặn nhận thêm tiền; vẫn xem được lịch sử.

### 13.3. Chạy thử

- [ ] Ghi nhận một hộ đóng 100.000 đồng và kiểm tra tổng đợt tăng đúng.
- [ ] Thử số tiền bằng 0, âm và thao tác khi đợt đã đóng.
- [ ] Gửi lại yêu cầu vừa thành công; kiểm tra không tạo phiếu thu thứ hai cho cùng yêu cầu.
- [ ] Kiểm tra hộ không tham gia không xuất hiện hóa đơn hoặc khoản phải trả.
- [ ] Kiểm tra phần này không yêu cầu toàn bộ hộ đóng cùng một số tiền.

**Xong phase khi:** quản lý được đợt và ghi nhận số tiền tự nguyện đã nhận đủ; dữ liệu được tách khỏi hóa đơn bắt buộc.

## Phase 14 — Xây dựng trang lịch sử và chi tiết phiếu thu

**Trang:** `/receipts`, `/receipts/:id`. **Component đề xuất:** `ReceiptsPage.tsx`, `ReceiptDetailPage.tsx`.

### 14.1. Làm danh sách phiếu thu

- [ ] Dựng bảng mã phiếu, ngày thu, hộ/căn hộ, loại giao dịch, số tiền, người thu và phương thức.
- [ ] Thêm tìm mã phiếu hoặc hộ/căn hộ.
- [ ] Thêm bộ lọc thời gian, loại thu phí/đóng góp, phương thức và người thu.
- [ ] Thêm phân trang và nút xem chi tiết.
- [ ] Tạo `GET /api/receipts` với các bộ lọc tương ứng ở backend.
- [ ] Khi thay bộ lọc, tải lại dữ liệu đúng và xử lý trạng thái không có kết quả.

### 14.2. Làm chi tiết phiếu thu

- [ ] Tạo `GET /api/receipts/{id}`.
- [ ] Hiển thị mã phiếu, người nộp, căn hộ, số tiền, thời điểm, phương thức, người thu và ghi chú.
- [ ] Với phí bắt buộc, thêm liên kết đến hóa đơn và các dòng phí đã thanh toán.
- [ ] Với đóng góp, thêm liên kết đến đợt vận động.
- [ ] Nối nút xem phiếu từ hóa đơn và màn nhận đóng góp đến trang này.
- [ ] Không có nút sửa/xóa trực tiếp phiếu đã ghi nhận.
- [ ] Nếu có thời gian, làm bản in gọn và kiểm tra tiếng Việt, tiền, ngày tháng.

### 14.3. Chạy thử

- [ ] Mở phiếu phí bắt buộc và phiếu đóng góp; kiểm tra đúng loại và liên kết.
- [ ] Kiểm tra số tiền trên hóa đơn/đợt và phiếu thu khớp nhau.
- [ ] Sửa thông tin hồ sơ hiện tại và kiểm tra chứng từ vẫn giữ ý nghĩa tại thời điểm thu.
- [ ] Thử bộ lọc kết hợp và dữ liệu nhiều trang.

**Xong phase khi:** tra được từng lần thu và xem lại chứng từ; không thể thay đổi giao dịch đã ghi nhận qua thao tác sửa/xóa thông thường.

## Phase 15 — Xây dựng trang thống kê và hoàn thiện dashboard

**Trang:** `/reports`, `/dashboard`. **Component đề xuất:** `ReportsPage.tsx`, `DashboardPage.tsx`, `SummaryCard.tsx`.

### 15.1. Làm thống kê thu tiền

- [ ] Thêm bộ lọc từ ngày–đến ngày, kỳ thu và loại giao dịch phù hợp.
- [ ] Tạo API báo cáo tổng tiền phí bắt buộc đã thực thu.
- [ ] Tạo API báo cáo đóng góp tự nguyện theo đợt và thời gian.
- [ ] Tổng hợp số tiền từ phiếu thu hợp lệ ở backend, không chỉ cộng các dòng của trang dữ liệu đang xem.
- [ ] Với thống kê phí theo loại, phân bổ theo các dòng hóa đơn của phiếu thu, tránh cộng tổng hóa đơn lặp nhiều lần.
- [ ] Hiển thị bảng chi tiết đi kèm tổng tiền để đối chiếu.
- [ ] Thêm thống kê số hóa đơn `UNPAID` và `PAID` theo kỳ.
- [ ] Phân biệt lọc theo ngày thực thu với lọc kỳ của hóa đơn, ghi nhãn rõ trên giao diện.
- [ ] Nối bộ lọc và API; hiển thị đang tải, không có dữ liệu hoặc lỗi.

### 15.2. Hoàn thiện trang tổng quan

- [ ] Thay trang chào tạm bằng dashboard có dữ liệu thật.
- [ ] Thêm thẻ số căn hộ, số hộ và số cư dân hiện tại.
- [ ] Thêm thẻ tiền đã thực thu trong khoảng thời gian đang chọn.
- [ ] Thêm số hóa đơn đã/chưa thanh toán của kỳ đang chọn.
- [ ] Hiển thị phiếu thu gần nhất và liên kết mở chi tiết.
- [ ] Thêm biểu đồ tiền thu theo tháng hoặc phân bố đã/chưa thanh toán nếu hữu ích.
- [ ] Thêm nút nhanh đến căn hộ, kỳ thu, hóa đơn và đóng góp.
- [ ] Chỉ hiện nút thao tác phù hợp vai trò ADMIN/STAFF.

### 15.3. Chạy thử số liệu

- [ ] Dùng dữ liệu chỉ gồm phiếu phí 840.000 đồng và đóng góp 100.000 đồng: hai nhóm lần lượt là 840.000 và 100.000, tổng thực thu là 940.000 đồng.
- [ ] Tạo thêm hóa đơn `UNPAID` và kiểm tra tổng tiền thực thu không tăng.
- [ ] Tạo dữ liệu nhiều trang, đối chiếu thống kê vẫn tính đủ theo bộ lọc.
- [ ] Đổi thời gian/kỳ, kiểm tra bảng và thẻ số liệu thay đổi cùng nhau.
- [ ] Kiểm tra không xuất hiện số tiền còn nợ, thanh toán một phần hay module công nợ.

**Xong phase khi:** dashboard và báo cáo dùng dữ liệu thật; tổng tiền đối chiếu được với phiếu thu và không bị đếm lặp.

## Phase 16 — Hoàn thiện toàn website và triển khai

**Kết quả cần có:** một bản chạy thử ổn định, có hướng dẫn khởi động và kịch bản demo.

### 16.1. Hoàn thiện trải nghiệm

- [ ] Kiểm tra mọi mục menu đều dẫn đến trang sử dụng được.
- [ ] Thống nhất nút bấm, form, bảng, thông báo và cách hiển thị tiền/ngày.
- [ ] Kiểm tra nút quay lại, tải lại trình duyệt và mở trực tiếp đường dẫn chi tiết.
- [ ] Kiểm tra các trang trên kích thước màn hình nhỏ hơn.
- [ ] Kiểm tra trường hợp API lỗi, mất kết nối và dữ liệu chưa có.
- [ ] Thêm xác nhận cho các thao tác thay đổi trạng thái/cấu hình quan trọng.

### 16.2. Kiểm thử toàn bộ luồng

- [ ] Đăng nhập ADMIN, cấp STAFF và kiểm tra hai nhóm quyền.
- [ ] Tạo căn hộ, hộ, cư dân và một đăng ký tạm trú/tạm vắng.
- [ ] Tạo danh mục phí, kỳ thu và phát hành hóa đơn.
- [ ] Đăng nhập STAFF, thu đủ tiền và xem phiếu thu.
- [ ] Thử thu trùng, phát hành trùng và gọi API với quyền không phù hợp.
- [ ] Ghi nhận đóng góp tự nguyện rồi đối chiếu tổng tiền ở dashboard.
- [ ] Kiểm tra đổi người ở/đơn giá không làm thay đổi chứng từ cũ.
- [ ] Chạy kiểm thử tự động cho tính tiền, ghi nhận thu đủ và chặn giao dịch lặp.
- [ ] Ghi kết quả thực tế và sửa các lỗi ảnh hưởng đến nghiệp vụ chính.

### 16.3. Đưa lên môi trường demo

- [ ] Chọn môi trường chạy được React, Java backend và MySQL.
- [ ] Cấu hình địa chỉ frontend/API, kết nối database và cơ chế phiên đăng nhập cho môi trường đó.
- [ ] Chạy migration, nạp dữ liệu mẫu và kiểm tra lại các trang trên bản demo.
- [ ] Kiểm tra frontend tải lại được các route như `/invoices/1` và `/receipts/1`.
- [ ] Thử sao lưu/khôi phục database mẫu và chuẩn bị cách chạy tại máy.
- [ ] Viết README với phiên bản môi trường, cấu hình mẫu, lệnh chạy và cách tạo ADMIN.
- [ ] Chuẩn bị source, dữ liệu mẫu, tài liệu API và ảnh giao diện thực tế cho báo cáo.

**Xong phase khi:** một người khác có thể chạy lại bằng README và thực hiện luồng tạo hóa đơn → thu đủ → xem phiếu thu → thống kê.

## Mốc demo để theo dõi tiến độ

| Mốc | Sau phase | Chạy thử được |
| --- | --- | --- |
| Demo 1 | 3 | Đăng nhập, tải lại phiên, dùng sidebar và đăng xuất |
| Demo 2 | 7 | Cấp tài khoản, tạo căn hộ, hộ và cư dân |
| Demo 3 | 11 | Chọn kỳ/đơn giá, xem trước và phát hành hóa đơn đúng tiền |
| Demo 4 | 12 | Thu đủ một hóa đơn, xem kết quả và chứng minh chặn thu trùng |
| Demo 5 | 15 | Quản lý cư trú, đóng góp, phiếu thu, dashboard và thống kê đầy đủ |
| Demo cuối | 16 | Website chạy lại được trên môi trường demo và bằng hướng dẫn cài đặt |

## Quy tắc kiểm tra trước khi đánh dấu xong một trang

- [ ] Trang có route, giao diện và trạng thái đang tải/không có dữ liệu/lỗi phù hợp.
- [ ] Các nút chính đã nối API thật; form kiểm tra dữ liệu ở cả frontend và backend.
- [ ] Thêm/sửa/xác nhận xong, tải lại trình duyệt vẫn thấy dữ liệu đúng.
- [ ] Quyền ADMIN/STAFF được kiểm tra ở backend, không chỉ bằng ẩn nút.
- [ ] Danh sách có tìm kiếm/bộ lọc/phân trang phù hợp với nhu cầu sử dụng.
- [ ] Luồng thành công và những lỗi quan trọng đã được chạy thử.
- [ ] Thao tác liên quan tiền tuân thủ thu đủ và chặn ghi nhận lặp.

## Phần mở rộng sau khi hoàn thành v1.0

- Phí gửi xe và quản lý phương tiện: phần mở rộng v2.0 trong đề.
- Thu hộ điện, nước, internet theo thông báo nhà cung cấp: phần mở rộng v2.0 trong đề.
- Cổng cư dân, thanh toán online, nhập chỉ số công tơ, email tự động: chỉ thêm khi lựa chọn mở rộng phạm vi.
- Xuất Excel/PDF và sơ đồ căn hộ: bổ sung sau các trang nghiệp vụ chính nếu còn thời gian.

## Căn cứ để triển khai

Chi tiết nghiệp vụ được kế thừa từ [kế hoạch BlueMoon đã thống nhất](https://chatgpt.com/library?file_id=libfile_ab3882128610819192dcdb63a421bfd3&account_id=personal), đề gốc và các tài liệu tham khảo trong kế hoạch đó. Các đường dẫn giao diện, tên component và API trong file này là phương án triển khai đề xuất.

Yêu cầu xuyên suốt: **thu đủ một hóa đơn trong một lần; không thanh toán một phần, không trả góp, không có module công nợ.** Khoản tự nguyện được xác định số tiền riêng trước khi xác nhận đã nhận đủ và tạo phiếu thu.

Bổ sung Phase 6: mã căn hộ tự sinh CH-000001, giữ nguyên khi sửa; form không nhập mã.

Điều chỉnh Phase 6: bỏ nhóm người chịu trách nhiệm thanh toán khỏi form; tìm/chọn tài khoản chủ hộ ngay trong form thêm căn hộ, lưu cùng transaction.

Tiến độ Phase 7: đã có migration hộ/cư dân, API tạo hộ cùng đại diện theo transaction; thêm/sửa thành viên, đổi đại diện; danh sách hộ/cư dân có tìm kiếm và phân trang; route ADMIN/STAFF. Chưa hoàn tất bộ lọc UI, liên kết chi tiết căn hộ và browser test; chưa đánh dấu hoàn thành Phase 7.

Cập nhật Phase 7: đã thêm bộ lọc ID căn hộ/hộ và trạng thái cư trú; liên kết từ chi tiết căn hộ sang hộ của căn. Backend 67 tests pass; frontend build pass. Chưa chạy kiểm thử trình duyệt Phase 7, checklist chưa đánh dấu hoàn tất.

Điều chỉnh theo yêu cầu: tạo hộ nhập tên hộ và chọn tài khoản chủ hộ có sẵn, không nhập hồ sơ người đại diện khi tạo hộ. Thành viên bổ sung sau.

Bổ sung quyền Phase 7: thêm vai trò RESIDENT cho cư dân thông thường. OWNER được tạo hộ cho căn hộ đã gắn với mình và quản lý thành viên trong hộ mình; dữ liệu hộ của OWNER khác không hiển thị và trả 404 khi truy cập trực tiếp.
