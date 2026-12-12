# BlueMoon v1.0 — Đặc tả nghiệp vụ và yêu cầu triển khai cho Codex

> **Đặc tả nghiệp vụ duy nhất của dự án, cập nhật 02/12/2026.** Các quyết định đã chốt được ghi ngay tại mục liên quan; tiến độ, phase và phân công chỉ theo dõi tại [TIEN_DO.md](TIEN_DO.md). Schema hiện tại: `database/database.sql`; cách cài/chạy: `README.md`.

> Tài liệu bàn giao cho Codex để rà soát và cập nhật dự án BlueMoon. Đây là đặc tả thiết kế, không phải kết quả triển khai hay kiểm thử. Ưu tiên nghiệp vụ đã chốt trong tài liệu này hơn các quyết định cũ trong schema hoặc mã nguồn. Không mở rộng sang v2.0 khi chưa được yêu cầu.

## 0. Hướng dẫn thực hiện dành cho Codex

- Đọc README, cấu trúc repository, schema/migrations, entities, repositories, services, controllers, security, frontend, cấu hình và tests hiện có trước khi sửa. Nếu có `AGENTS.md`, tuân thủ hướng dẫn của repository.
- Đối chiếu với đặc tả này; lập danh sách phần đã có, phần sai hoặc thiếu, phần cần migration và API/UI bị ảnh hưởng. Tận dụng code hiện có, không viết lại toàn dự án nếu không cần.
- Công nghệ theo đề bài: Java Spring Boot, ReactJS, MySQL Server 8.4 (InnoDB, utf8mb4). Giữ cấu hình build, thư viện và convention hiện có nếu phù hợp.
- Ưu tiên tính đúng nghiệp vụ, phân quyền, toàn vẹn dữ liệu, sau đó mới tối ưu và hoàn thiện giao diện.
- Quyết định đã chốt là bắt buộc. Các mục ghi **Đề xuất triển khai** là mặc định kỹ thuật có thể áp dụng nếu không xung đột với dự án; các mục ghi **Chưa chốt** phải được nêu trong báo cáo thay đổi, không tự ý xây tính năng lớn hoặc đưa ra quyết định khó đảo ngược.
- Không xóa dữ liệu thật, không reset database, không chạy `DROP` hoặc migration phá hủy dữ liệu nếu chưa được cho phép. Nếu schema cũ đang được dùng, chuẩn bị migration có kiểm tra dữ liệu và phương án backup. Không dùng `CREATE TABLE IF NOT EXISTS` như một cơ chế cập nhật schema.
- Cập nhật đồng bộ SQL/migration, ORM, API, UI, ERD và tests. Không hardcode thông tin ngân hàng, API key, webhook secret hoặc mật khẩu thật vào source code.
- Chạy các test/build khả dụng; báo rõ kết quả thật, lệnh đã chạy, phần không thể kiểm thử và cấu hình còn thiếu. Không tuyên bố đã tích hợp thanh toán thật nếu chưa có nhà cung cấp và môi trường kiểm thử.

## 1. Phạm vi và căn cứ

Theo `De tai bai tap lon.pdf` (trang in 6–8), BlueMoon là chung cư 30 tầng. V1.0 cần quản lý thông tin khoản thu, thu phí hộ gia đình, đóng góp tự nguyện, tra cứu/thống kê, thông tin căn hộ, nhân khẩu, biến động nhân khẩu, tạm trú/tạm vắng; Ban quản trị đăng nhập, quản lý thông tin cá nhân và đổi mật khẩu. Bốn luồng đề bài liệt kê: đăng ký tài khoản, tạo khoản thu, thu phí, thống kê đóng góp.

Phí bắt buộc v1.0 gồm phí dịch vụ và phí quản lý, tính theo diện tích căn hộ theo tháng. Đóng góp từ thiện, quỹ vì người nghèo, biển đảo... là tự nguyện theo từng đợt.

**Mở rộng v1.0 đã thống nhất:** một tài khoản cư dân đại diện mỗi hộ; chủ hộ khai báo gia đình, yêu cầu thay đổi được Ban quản trị kiểm soát; lịch sử các hộ ở căn hộ; ghi nhận thường trú; thanh toán online bằng QR và offline bằng tiền mặt, chỉ thanh toán toàn bộ hóa đơn một lần.

**Ngoài phạm vi:** phương tiện, phí gửi xe, phí điện/nước/internet (v2.0); tài khoản riêng cho từng thành viên; thanh toán từng phần/trả góp; phân quyền động nhiều cấp; hệ thống đăng ký cư trú chính thức thay cho cơ quan nhà nước.

## 2. Vai trò và phân quyền

Quyết định khóa tài khoản cư dân: ADMIN/STAFF không được khóa RESIDENT khi hộ tương ứng vẫn đang cư trú. Chỉ cho khóa sau khi hộ đã chuyển đi; thao tác khóa không tự thay đổi trạng thái cư trú. Tài khoản chưa gắn hộ không có hộ đang cư trú để bảo vệ. Khóa/đổi quyền phải thu hồi phiên cũ.

Mật khẩu khi cấp tài khoản hoặc đổi mật khẩu có tối thiểu **6 ký tự**, tối đa **72 byte UTF-8**. Không cắt khoảng trắng trong mật khẩu. Áp dụng thống nhất cho ADMIN, STAFF và RESIDENT.

Chỉ sử dụng `ADMIN`, `STAFF`, `RESIDENT`. Không có role `OWNER`, `HOUSEHOLD`, `HOUSEHOLD_HEAD`. Chủ hộ là vai trò trong gia đình, không phải role bảo mật riêng.

**Quản lý tài khoản — quyết định cập nhật 02/12/2026:**

- Chỉ ADMIN được cấp tài khoản trực tiếp tại Quản lý tài khoản (`POST /api/users`), chỉ chọn ADMIN hoặc STAFF. Backend kiểm tra cả quyền người gọi và vai trò được cấp, từ chối RESIDENT kể cả payload gửi thủ công. Giữ mặc định STAFF khi không truyền role cho API hiện có.
- RESIDENT chỉ được tạo trong nghiệp vụ tiếp nhận hộ gia đình hoặc thay đổi chủ hộ. Không tạo cư dân độc lập với hộ; không dùng API cấp tài khoản trực tiếp để tách bước tạo tài khoản khỏi transaction tiếp nhận tài khoản–hộ–toàn bộ thành viên.
- ADMIN xem, tìm kiếm và lọc danh sách đủ ba vai trò. Theo xác nhận riêng của người dùng, STAFF tiếp tục chỉ xem/quản lý cư dân; không mở quyền xem tài khoản ADMIN/STAFF, không cấp tài khoản trực tiếp và không đổi vai trò.
- Chỉ chuyển vai trò ADMIN ↔ STAFF; không chuyển từ ADMIN/STAFF sang RESIDENT hoặc từ RESIDENT sang ADMIN/STAFF, kể cả cư dân cũ chưa liên kết hộ hoặc hộ đã chuyển đi. Ẩn Đổi vai trò trên dòng RESIDENT, chỉ hai lựa chọn quản trị/nhân viên trong form đổi vai trò.
- Giữ bảo vệ ADMIN hoạt động cuối cùng, khóa đồng bộ khi thao tác đồng thời, kiểm tra lại người gọi và cơ chế `auth_version` thu hồi phiên. Khóa/mở khóa và đổi quyền thực sự phải thu hồi phiên cũ; thao tác giữ nguyên giá trị không tự tăng phiên bản.
- Không cho khóa chủ hộ khi hộ vẫn đang cư trú; không suy ra tình trạng cư trú từ trạng thái hoạt động tài khoản. Có thể trả `residing` suy ra từ liên kết hộ hiện tại trong DTO quản lý tài khoản để giao diện vô hiệu hóa nút Khóa; không thêm thuộc tính database.
- Không tự xóa hoặc tự liên kết các RESIDENT chưa có hộ trong dữ liệu cũ. Chỉ rà soát, báo cáo để xử lý riêng; trường hợp chủ hộ cũ sau thay đổi đại diện cần được đối chiếu lịch sử, không kết luận sai dữ liệu chỉ từ việc không còn liên kết hộ hiện tại.
- Giao diện giữ BlueMoon Modern, Việt hóa vai trò: Quản trị viên, Nhân viên, Cư dân. Form cấp tài khoản chỉ có hai vai trò quản lý và chú thích: “Tài khoản cư dân được tạo tự động khi tiếp nhận hộ gia đình.”

| Chức năng | ADMIN | STAFF | RESIDENT |
|---|---|---|---|
| Đăng nhập, đăng xuất, đổi mật khẩu, hồ sơ cá nhân | Có | Có | Có |
| Quản lý tài khoản quản trị/nhân viên | Có | Không | Không |
| Cấp tài khoản trực tiếp (chỉ ADMIN/STAFF) | Có | Không | Không |
| Tạo tài khoản cư dân khi tiếp nhận hộ/đổi chủ hộ | Có, cùng transaction nghiệp vụ | Có, cùng transaction nghiệp vụ | Không |
| Khóa/mở tài khoản cư dân theo quy tắc cư trú | Có | Có, trong phạm vi cư dân | Không |
| Thêm/sửa/tra cứu căn hộ | Có | Có | Chỉ xem căn hộ của mình |
| Tiếp nhận chủ hộ, tạo hộ gia đình | Có | Có | Không tự tạo hộ |
| Xem thông tin hộ, nhân khẩu | Toàn bộ | Toàn bộ | Chỉ hộ của mình |
| Cập nhật dữ liệu nhân khẩu chính thức | Có | Có | Chỉ thông tin liên hệ được phép; thay đổi khác gửi yêu cầu |
| Xét duyệt yêu cầu cư trú | Có | Có | Gửi/xem/hủy yêu cầu đang chờ của mình |
| Thay đổi chủ hộ, xác nhận chuyển đi | Có | Có | Gửi yêu cầu |
| Quản lý phí, đợt thu phí, hóa đơn | Có | Có | Chỉ xem hóa đơn thuộc hộ mình và gắn với mình là chủ hộ chịu trách nhiệm; không xem hóa đơn của chủ hộ cũ |
| Tạo QR thanh toán | Có thể hỗ trợ | Có thể hỗ trợ | Hóa đơn chưa trả của hộ mình |
| Xác nhận thu tiền mặt, đối soát | Có | Có | Không |
| Tạo đợt đóng góp, xác nhận thu | Có | Có | Xem và đóng góp |
| Tra cứu, thống kê toàn chung cư | Có | Có | Không; chỉ lịch sử của hộ mình |

Backend là nơi bắt buộc kiểm tra quyền; không dựa vào việc ẩn nút trên React. Lấy danh tính từ phiên xác thực, không tin `user_id`, `household_id`, `role` tùy ý do client gửi. Không cho cư dân tự đăng ký công khai hoặc tự chọn role/quyền căn hộ. Đăng ký/cấp tài khoản do người có quyền thực hiện. Mật khẩu băm bằng cơ chế phù hợp của Spring Security; không trả hash trong DTO. Khóa tài khoản/đổi quyền phải thu hồi phiên cũ; giữ `auth_version` nếu dự án dùng JWT và cơ chế này.

## 3. Nghiệp vụ quản lý căn hộ và hộ gia đình

### NV01 — Quản lý căn hộ

- Ban quản trị tạo căn hộ chỉ với mã căn hộ, tầng, diện tích. Không cần chủ hộ, tài khoản hay người chịu phí lúc tạo.
- Mã căn hộ duy nhất, tầng 1–30, diện tích > 0; mã có thể nhập theo số phòng thực tế. Căn hộ tồn tại độc lập và có thể chưa bán, chưa cho thuê hoặc chưa có người ở.
- Không lưu `apartments.status`, `payer_name`, `payer_phone`, `payer_address`, `owner_user_id` hay `household_id` trong căn hộ. Không có chức năng ngừng quản lý căn hộ riêng trong v1.0.
- Tình trạng VACANT/OCCUPIED suy ra từ hộ đang cư trú (`move_out_date IS NULL`); không lưu cột trùng lặp. Căn hộ trống không đồng nghĩa chưa bán. Không xóa căn hộ đã có lịch sử hoặc hóa đơn.

### NV02 — Tiếp nhận chủ hộ mới (bắt buộc)

1. ADMIN/STAFF chọn căn hộ chưa có hộ đang cư trú.
2. Nhập thông tin chủ hộ: họ tên, ngày sinh, giới tính, CCCD nếu có, số điện thoại, email nếu có, ngày chuyển đến, tên đăng nhập và mật khẩu khởi tạo.
3. Trong **cùng một transaction**, khóa căn hộ và kiểm tra lại tình trạng; tạo tài khoản `RESIDENT`, tạo bản ghi `households` gắn tài khoản và căn hộ, tạo bản ghi `residents` đầu tiên với `relationship = 'HEAD'`, ghi sự kiện chuyển đến.
4. Hoàn tất: hộ có đúng một thành viên là chủ hộ và một tài khoản đăng nhập. Chủ hộ không cần tạo hộ lần nữa.

Nếu lỗi bất kỳ bước nào thì rollback tất cả. Hai nhân viên tiếp nhận cùng một căn hộ đồng thời không được tạo hai hộ hiện tại. Không dùng DRAFT/PENDING cho hộ; yêu cầu thay đổi thành viên mới cần trạng thái xét duyệt.

### NV03 — Quản lý hộ gia đình và thành viên

- Một căn hộ có 0 hoặc 1 hộ đang cư trú, và nhiều hộ trong lịch sử. Một hộ có ít nhất một nhân khẩu là chủ hộ, tối đa một tài khoản đại diện; tại thời điểm tiếp nhận, tài khoản này được tạo luôn.
- `households.user_id` lưu tài khoản chủ hộ. Không có `representative_id`, không có `residents.user_id`, không thêm `is_head`. Nhân khẩu chủ hộ xác định bằng `relationship = 'HEAD'` và đang cư trú. Tên hộ hiển thị có thể suy ra từ họ tên chủ hộ.
- Hộ đang cư trú phải có đúng một nhân khẩu HEAD đang hoạt động và tài khoản đại diện role RESIDENT đang được phép truy cập. Cấm tạo chủ hộ thứ hai qua API thêm thành viên thông thường.
- Chủ hộ xem thông tin căn hộ và thành viên; trực tiếp cập nhật số điện thoại của bản thân và tất cả thành viên đang thuộc hộ mình; gửi yêu cầu thêm thành viên, sửa họ tên/ngày sinh/giới tính/CCCD/quan hệ, hoặc báo thành viên chuyển đi. Ban quản trị có thể trực tiếp ghi nhận các thay đổi với lịch sử.
- Tuổi, tên hộ, số thành viên, trạng thái căn hộ là dữ liệu suy ra. Không lưu mật khẩu, thông tin tài khoản của thành viên không phải chủ hộ.
- Không xóa nhân khẩu đã có lịch sử. Khi rời hộ hoặc qua đời, kết thúc trạng thái cư trú và ghi lý do. Ngày sinh không được ở tương lai. Tạm vắng không đồng nghĩa kết thúc cư trú.

### NV03A — Quản lý thông tin liên hệ (đã chốt)

- Chủ hộ được trực tiếp sửa số điện thoại bản thân và mọi thành viên thuộc hộ mình, không cần xét duyệt. Backend kiểm tra liên kết tài khoản–hộ và thành viên thuộc chính hộ đó trước khi cập nhật; không tin household_id do client gửi.
- Email chỉ lưu tại `users.email` để quản lý tài khoản. Không có `residents.email`. Chủ hộ được trực tiếp sửa email tài khoản của mình, không sửa email tài khoản khác.
- `users.phone` chỉ dùng cho ADMIN/STAFF. RESIDENT không lưu số điện thoại tại users; API truy vấn từ nhân khẩu có `relationship = 'HEAD'` của hộ tương ứng.
- Khi tiếp nhận chủ hộ, lưu email vào users và số điện thoại vào residents trong cùng transaction. Không tạo bản sao số điện thoại chủ hộ trong users.
- Họ tên, ngày sinh, giới tính, CCCD, quan hệ gia đình và thông tin cư trú vẫn cần Ban quản trị xét duyệt; API sửa điện thoại không nhận các trường này. Cư dân không được dùng API cập nhật hồ sơ tài khoản để đổi họ tên nhân khẩu.
- API liên hệ thành viên không trả email. Giá trị điện thoại trống chuẩn hóa thành NULL; kiểm tra định dạng trước khi lưu. Khi chuyển chủ hộ, số điện thoại tài khoản được đọc từ HEAD mới; không sao chép số của HEAD cũ.

### NV04 — Thay đổi chủ hộ

**Đã chốt bổ sung:** chủ hộ mới không được xem hóa đơn của chủ hộ cũ, kể cả khi giữ nguyên ID hộ và căn hộ. Không tự chuyển quyền xem hóa đơn cũ theo `households.user_id` hiện tại. Backend phải kiểm tra quyền ở danh sách, chi tiết và các API/chứng từ liên quan, không chỉ ẩn trên giao diện. Ban quản trị vẫn tra cứu và xử lý hóa đơn cũ theo quyền.

**Cần xác nhận riêng:** với hóa đơn cũ còn UNPAID, ai tiếp tục thanh toán và qua kênh nào khi tài khoản chủ hộ cũ đã bị khóa; không mặc định chuyển trách nhiệm sang chủ hộ mới.

**Đề xuất triển khai** (đã được thảo luận, chưa có yêu cầu chi tiết khác): giữ nguyên ID hộ và căn hộ. Ban quản trị kiểm tra người kế nhiệm là thành viên đang cư trú, cập nhật quan hệ `HEAD` của chủ hộ mới và các quan hệ liên quan, cấp tài khoản riêng cho người mới, khóa/thu hồi phiên của tài khoản cũ, cập nhật `households.user_id` và ghi lịch sử trước/sau (bao gồm ID tài khoản cũ/mới). Không bàn giao mật khẩu cá nhân. Thực hiện nguyên tử; không được để hộ không có chủ hộ hoặc có hai chủ hộ sau commit. Nếu chủ hộ chuyển đi nhưng hộ vẫn ở, phải xử lý người thay thế trong cùng nghiệp vụ.

### NV05 — Hộ gia đình chuyển đi và tiếp nhận hộ mới

1. Chủ hộ gửi yêu cầu `MOVE_OUT_HOUSEHOLD` (ngày dự kiến, lý do). Ban quản trị cũng có thể trực tiếp ghi nhận.
2. Ban quản trị kiểm tra thông tin và công nợ. Chỉ kết thúc cư trú khi xác nhận đã thực sự chuyển đi; ngày chuyển đi không trước ngày chuyển đến. Yêu cầu có ngày dự kiến trong tương lai không giải phóng căn hộ ngay.
3. Trong transaction: cập nhật `households.move_out_date`, kết thúc trạng thái cư trú của các thành viên/đăng ký nội bộ liên quan khi thích hợp, khóa tài khoản và phiên xác thực, ghi `residence_events`, cập nhật yêu cầu.
4. Căn hộ trở thành trống. Có thể tiếp nhận hộ mới qua NV02; tạo hộ, tài khoản mới, không ghi đè hộ cũ.
5. Giữ nguyên toàn bộ lịch sử hộ, nhân khẩu, hóa đơn, phiếu thu. Không chuyển công nợ hộ cũ sang hộ mới. Hộ mới không được xem dữ liệu riêng tư của hộ cũ dù cùng căn hộ.

**Đề xuất triển khai:** cho phép ghi nhận chuyển đi dù còn công nợ, Ban quản trị tiếp tục thu nợ hộ cũ. V1.0 coi mỗi bản ghi `households` là một đợt cư trú tại một căn hộ; nếu hộ quay lại/chuyển căn hộ, tạo đợt mới để không ghi đè lịch sử. Không tạo thêm bảng occupancy nếu chưa cần quản lý ID gia đình xuyên nhiều đợt.

## 4. Xét duyệt, thường trú, tạm trú, tạm vắng

### NV06 — Yêu cầu của cư dân

Bảng `residence_requests` lưu yêu cầu chờ xét duyệt. Loại yêu cầu:

- `ADD_RESIDENT`, `UPDATE_RESIDENT`, `REMOVE_RESIDENT`, `CHANGE_REPRESENTATIVE`.
- `PERMANENT_RESIDENCE`, `TEMPORARY_RESIDENCE`, `TEMPORARY_ABSENCE`.
- `MOVE_OUT_HOUSEHOLD`.
- Đề xuất thêm `END_REGISTRATION` nếu UI cho phép yêu cầu kết thúc một đăng ký; nếu chưa hỗ trợ UI, nhân viên có thể kết thúc trực tiếp.

Trạng thái: `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`. Chỉ cho chuyển từ PENDING sang trạng thái cuối; chủ hộ chỉ được hủy yêu cầu của mình trước khi xử lý. Từ chối phải có lý do. Khi duyệt, kiểm tra lại hộ/nhân khẩu/quyền và dữ liệu hiện tại (không áp dụng payload cũ mù quáng); cập nhật dữ liệu chính thức, lịch sử và trạng thái yêu cầu trong cùng transaction. Khóa bản ghi yêu cầu để tránh hai nhân viên duyệt hai lần. Không deserialize JSON rồi ghi tùy ý vào entity; validate DTO theo từng loại yêu cầu. Không để request của hộ đã chuyển đi sửa dữ liệu hiện tại.

### NV07 — Ghi nhận đăng ký cư trú

Đổi `temporary_registrations` thành `residence_registrations`, hỗ trợ cả 3 loại:

| Loại | Ý nghĩa trong BlueMoon | Quy tắc |
|---|---|---|
| `PERMANENT_RESIDENCE` | Ghi nhận thông tin thường trú | Có ngày bắt đầu; ngày kết thúc có thể NULL |
| `TEMPORARY_RESIDENCE` | Ghi nhận người đến ở tạm thời | Có khoảng thời gian; đề xuất bắt buộc ngày kết thúc |
| `TEMPORARY_ABSENCE` | Ghi nhận người đang cư trú tạm thời vắng mặt | Có khoảng thời gian và nơi đến nếu biết; đề xuất bắt buộc ngày kết thúc |

- Thông tin: nhân khẩu, hộ/căn hộ tại thời điểm ghi nhận, loại, ngày bắt đầu/kết thúc, địa chỉ, lý do, người ghi nhận.
- Một người có thể vừa thường trú vừa tạm vắng; không gộp thành một enum trên `residents`. Thường trú tại chung cư không mặc nhiên được thiết lập khi tiếp nhận hộ, và không phải mọi người đang sống tại đây đều có thường trú tại đây.
- Người đến tạm trú chưa có hồ sơ nhân khẩu: khi duyệt có thể tạo nhân khẩu của hộ tiếp nhận và đăng ký tạm trú trong cùng transaction; không yêu cầu tài khoản riêng. Tạm vắng không tự động đổi `residents.active`.
- Kiểm tra ngày kết thúc >= ngày bắt đầu, chống đăng ký trùng/chồng chéo không hợp lệ cùng loại; không từ chối chỉ vì thường trú và tạm vắng cùng tồn tại. Tra cứu đăng ký theo ngày và trạng thái, không tính đăng ký hết thời hạn là đang hiệu lực chỉ vì status còn ACTIVE.
- Phần mềm quản lý hồ sơ nội bộ và hỗ trợ cung cấp thông tin; Ban quản trị không thay thế cơ quan có thẩm quyền đăng ký thường trú/tạm trú/tạm vắng. Không tự động tuyên bố hoàn tất thủ tục hành chính hoặc xóa thường trú pháp lý khi hộ chuyển đi.

### NV08 — Lịch sử biến động

Ghi `residence_events` cho chuyển đến/chuyển đi, thêm hoặc loại thành viên, cập nhật dữ liệu, chuyển hộ/căn hộ, đổi chủ hộ và ghi nhận/kết thúc đăng ký cư trú. Lưu ngày hiệu lực, lý do, người ghi nhận, snapshot trước/sau và đối tượng liên quan. Có thể tham chiếu yêu cầu nguồn. Lịch sử không sửa/xóa tùy ý. Không đưa mật khẩu, token hoặc thông tin bí mật vào JSON snapshot. Giới hạn quyền truy cập dữ liệu CCCD/ngày sinh và lịch sử.

## 5. Khoản phí, đợt thu phí, hóa đơn

### NV09 — Loại phí bắt buộc

- `SERVICE`: phí dịch vụ chung cư; `MANAGEMENT`: phí quản lý chung cư.
- Cả hai tính theo diện tích m², theo tháng. Ban quản trị quản lý danh mục tên/mô tả/trạng thái sử dụng; ngừng dùng không xóa loại phí đã phát sinh hóa đơn.
- Đơn giá quản lý ở đề từ 7.000 đ/m², dịch vụ dao động 2.500–16.500 đ/m²/tháng. Đây là thông tin mô tả đề, không hardcode đơn giá thực tế hay giới hạn pháp lý vào chương trình. Ban quản trị nhập đơn giá từng kỳ.

### NV10 — Quản lý đợt thu phí (hoàn thiện 03/12/2026)

- Một đợt thu định kỳ duy nhất cho mỗi cặp năm/tháng. Tên bắt buộc tối đa 150 ký tự, mô tả tùy chọn tối đa 500 ký tự. Đề xuất “Thu phí chung cư tháng MM/YYYY”, giữ tên riêng người dùng đã nhập khi đổi tháng/năm trong form tạo. Không đổi tháng/năm sau tạo.
- **Đã xác nhận bổ sung:** phải có cả MANAGEMENT và SERVICE trước khi bắt đầu thu. Trong bản cấu hình chưa bắt đầu, cho bổ sung/loại bỏ rồi bổ sung lại khoản phí; mỗi loại tối đa một lần, đơn giá dương DECIMAL/BigDecimal. Loại bỏ trong bản cấu hình không xóa danh mục và không miễn quy tắc đủ hai khoản. Boundary tích hợp từ chối thiếu khoản bắt buộc; Phase 10 không có thao tác bắt đầu thật.
- Khi phát hành hóa đơn đầu tiên thành công, ghi thời điểm bắt đầu thu thực tế và khóa thông tin định danh, tháng/năm, danh sách khoản phí và đơn giá của kỳ (`pricing_locked_at`). Phát hành, khóa giá và ghi thời điểm bắt đầu phải cùng transaction; thất bại thì rollback. Không khóa toàn bộ thông tin: ngày kết thúc dự kiến vẫn được chỉnh khi OPEN theo NV10B. Kỳ CLOSED không phát hành thêm, vẫn được thu hóa đơn cũ chưa trả.
- Trạng thái **hiển thị**: OPEN + pricing_locked_at NULL → Chưa bắt đầu (xám); OPEN + pricing_locked_at khác NULL → Đang thu phí (xanh dương); CLOSED → Đã kết thúc (xanh lá). Không thêm enum database. collection_started_at là mốc thực tế riêng; không tạo mốc giả cho dữ liệu khóa giá cũ hoặc đợt CLOSED chưa từng bắt đầu.
- Chưa bắt đầu được sửa tên/mô tả, bổ sung/loại bỏ khoản phí và sửa đơn giá; đang thu khóa các cấu hình này, vẫn được sửa ngày kết thúc dự kiến; đã kết thúc chỉ đọc. Backend kiểm tra quyền ADMIN/STAFF và trạng thái với khóa giao dịch. RESIDENT không truy cập API quản trị.
- Không cho kết thúc đợt chưa bắt đầu. Thao tác Kết thúc đợt thu chỉ khi đang thu và cần xác nhận; không tự CLOSED theo ngày kết thúc dự kiến. Dữ liệu CLOSED cũ chưa bắt đầu vẫn giữ nguyên, không mở lại hoặc thêm mốc phát hành giả.
- Hiển thị thống nhất “Đợt thu phí”, “Tạo đợt thu”, “Chi tiết đợt thu”; giữ tên kỹ thuật fee_periods và route. Danh sách 7 cột: tên, phí quản lý, phí dịch vụ, hạn thanh toán, ngày kết thúc dự kiến, trạng thái, thao tác. API cung cấp dữ liệu theo lô và thống kê toàn bộ, không đếm trang hiện tại hoặc gọi từng dòng.
- Phase 11 sẽ bổ sung thao tác Bắt đầu thu phí, khóa cấu hình/phát hành nguyên tử và gửi thông báo đến tài khoản chủ hộ chịu trách nhiệm. Phase 10 không có nút bắt đầu, khóa/mở khóa giá thủ công, scheduler, hóa đơn, thu tiền hoặc thông báo thật.

### NV10A — Thời gian độc lập của từng đợt thu (V22, thay thế quy tắc lịch chung)

- **Bỏ nghiệp vụ Settings lịch thu chung, chốt lịch và trạng thái chốt lịch.** Không có ngày bắt đầu dự kiến, ngày nhắc phí, ngày đến thu hoặc số ngày chờ trong cấu hình Phase 10. Không tự tính lại ngày từ tháng/năm hay cấu hình chung.
- Khi tạo đợt, người quản trị nhập **hạn thanh toán** và **ngày kết thúc dự kiến**, đều bắt buộc. Ngày thuộc năm 1–9999, kết thúc dự kiến không trước hạn thanh toán. Tháng/năm đợt là kỳ kế toán; các ngày được chọn độc lập, có thể ở tháng khác, không có quy tắc kẹp ngày 29–31 hoặc hiệu lực tháng sau.
- Chỉ giữ bốn mốc: `collection_started_at` (bắt đầu thực tế), `due_date` (hạn thanh toán), `expected_end_date` (kết thúc dự kiến), `closed_at` (kết thúc thực tế), đều nằm ở fee_periods. Tận dụng ba trường đã có, chỉ thêm due_date còn thiếu.
- Trước bắt đầu: được sửa hạn thanh toán và ngày kết thúc dự kiến qua form thời gian riêng. Khi đang thu: hạn thanh toán giữ nguyên, chỉ sửa ngày kết thúc dự kiến; ngày mới không trước hạn thanh toán hoặc ngày bắt đầu thực tế theo Asia/Ho_Chi_Minh. Đã kết thúc: chỉ xem.
- Không tự kết thúc theo hạn/ngày dự kiến. Xác nhận **Kết thúc đợt thu** mới ghi closed_at và CLOSED; không cho kết thúc đợt chưa bắt đầu. Hóa đơn/công nợ/lịch sử cũ không bị xóa hay thay người chịu trách nhiệm.
- Mỗi lần sửa ngày có revision chống ghi đè và lịch sử ngày cũ/mới (cả hạn và kết thúc), người, thời điểm, lý do tùy chọn. Giao dịch sửa/bắt đầu/kết thúc khóa cùng dòng đợt. Không thay đổi khoản phí, đơn giá hoặc đợt khác. Cùng dữ liệu là no-op.
- Migration chuyển hạn đã biết từ snapshot lịch cũ sang due_date, giữ nguyên toàn bộ bảng/giá/lịch sử cũ ở dạng lưu trữ. Không còn entity/API đọc ghi Settings hoặc snapshot trong nghiệp vụ mới. Bản ghi cũ thiếu hạn giữ NULL; đợt chưa bắt đầu có thể được người quản trị bổ sung rõ ràng. Đợt đang thu thiếu hạn lịch sử cần đối chiếu, không tự đặt hạn hoặc ngầm gia hạn. Không sửa các ngày lịch sử đang không nhất quán để ép qua constraint.

### NV10B — Giao diện và phạm vi tích hợp

- Sidebar gồm 4 nhóm theo quyền: **TỔNG QUAN**, **QUẢN LÝ CƯ DÂN**, **QUẢN LÝ THU PHÍ**, **TÀI KHOẢN & HỆ THỐNG**. Không hiển thị nhóm rỗng hoặc chức năng ngoài quyền. Giữ route riêng của cư dân cho hộ và yêu cầu của mình, giữ thu gọn/sidebar mobile.
- Tên, tháng/năm, trạng thái, ngày tạo, mô tả tích hợp ở tiêu đề. Chi tiết chỉ có hai card **Thời gian thu phí** và **Danh sách khoản phí áp dụng**; không có card thông tin chung hoặc công cụ tính thử. Lịch sử thời gian mở bằng nút/modal, không trình bày bảng dài thường trực.
- Chỉnh sửa thông tin chung, thời gian và đơn giá là ba form riêng, mở ngay tại trang hiện tại. Sau lưu cập nhật dữ liệu và giữ nguyên tìm kiếm/lọc/phân trang. Nút sửa/kết thúc ở góc phải tiêu đề theo trạng thái. Bảng phí chỉ tên, giá kèm đơn vị và thao tác; khi không được sửa thì bỏ cả cột thao tác. Giữ hai loại phí v1.0 tính theo diện tích, không thêm cách tính hoặc loại phí mới.
- Danh sách vẫn giữ thống kê, tìm/lọc/sort/page; cột thời gian là hạn thanh toán và kết thúc dự kiến mới nhất. Không hiện tổng đơn giá hoặc mốc dự kiến/nhắc/đến thu đã bỏ.
- Phase 11 mới bổ sung **Bắt đầu thu** thật: ghi mốc thực tế một lần, khóa cấu hình, tạo nghĩa vụ/hóa đơn và thông báo cho tài khoản chịu trách nhiệm theo phạm vi dự án. Phase 10 chỉ chuẩn bị boundary giao dịch và hợp đồng hai ngày của đợt; không có endpoint bắt đầu giả, không tự gán pricing_locked_at, phát hành hoặc gửi thông báo. Nghiệp vụ mốc người chịu phí do luồng bắt đầu/phát hành quản lý, không còn ngày kế hoạch từ Settings.

### NV11 — Phát hành hóa đơn

- Một căn hộ tối đa một hóa đơn trong một đợt thu phí; hóa đơn gồm ít nhất một dòng chi tiết. Lưu cả căn hộ và hộ chịu trách nhiệm lúc phát hành; không chỉ dựa vào hộ hiện tại để đọc lịch sử.
- Đơn giá lấy từ đợt thu phí; diện tích từ căn hộ; thông tin người chịu trách nhiệm từ chủ hộ (HEAD), không lấy từ cột payer trên apartments.
- `invoice_items.amount = ROUND(area_snapshot * unit_price_snapshot, 0)`; `invoices.total_amount = SUM(invoice_items.amount)`. Dùng BigDecimal/DECIMAL, quy tắc làm tròn thống nhất, không dùng float/double cho tiền. VND nguyên đồng.
- Ví dụ: 80 m² × 5.000 = 400.000; 80 m² × 7.000 = 560.000; tổng 960.000 đồng.
- Lưu snapshot mã căn hộ, diện tích/đơn giá và tên khoản phí, tên chủ hộ tại thời điểm phát hành (để lịch sử không đổi khi chủ hộ hoặc dữ liệu hiện tại thay đổi). Không cần snapshot địa chỉ người nộp. Không sửa số tiền hóa đơn đã phát hành một cách tùy ý.
- Phát hành đồng thời/nhấn lại không tạo trùng. Hộ mới không tự động nhận hóa đơn của hộ cũ.
- Lưu tham chiếu tài khoản chủ hộ chịu trách nhiệm tại thời điểm chốt/phát hành trên hóa đơn (`responsible_user_id` FK users), bên cạnh tên snapshot. Tham chiếu này phục vụ phân quyền và không đổi theo chủ hộ hiện tại; không dùng họ tên snapshot để xác định quyền. Cư dân chỉ xem hóa đơn đúng hộ và đúng tài khoản chịu trách nhiệm, kể cả khi hộ đã đổi chủ hộ. Mọi đường truy cập phiếu thu, trạng thái thanh toán hoặc xuất chứng từ liên quan phải tuân thủ cùng phạm vi để tránh lộ hóa đơn cũ.

**Đã chốt tại P11.04:** thời điểm chốt là thời điểm bắt đầu thu thực tế. Xác định hộ và tài khoản chủ hộ hiệu lực từ lịch sử tại mốc đó; căn hộ trống không phát hành, hộ đến sau không tự phát sinh hóa đơn bổ sung. Hai hộ cùng tháng vẫn chỉ một hóa đơn/căn/đợt, hộ tại mốc bắt đầu chịu toàn bộ, không chia theo ngày. Hóa đơn giữ hộ/tài khoản lịch sử khi đổi chủ hộ, chuyển đi hoặc khóa tài khoản; không chuyển công nợ sang hộ/chủ hộ mới. Không tự chọn hộ thay thế khi dữ liệu chồng lấn hoặc thiếu tài khoản/lịch sử. Nghiệp vụ điều chỉnh/hủy hóa đơn chưa được chốt (xem mục 11).

Service P11.04 nhận căn hộ và Instant bắt đầu đã cố định do caller truyền, trả các ID hộ/chủ hộ/tài khoản dưới dạng kết quả bất biến hoặc rỗng nếu căn trống; không tự lấy now khi chạy lại. Lịch sử hiện chỉ có effective_date DATE: khi chốt đúng ngày chuyển vào/ra/đổi chủ hộ thì chưa đủ giờ hiệu lực, trả INVOICE_CUTOFF_TIME_AMBIGUOUS thay vì suy giờ từ recorded_at. Lịch sử đổi chủ hộ cùng ngày không chứng minh thứ tự, đứt chuỗi, thiếu snapshot hoặc không khớp tài khoản hiện tại cũng bị chặn. Không thêm giờ hiệu lực giả hoặc thay đổi module cư trú trong task này. Task phát hành sau phải dùng transaction/khóa phù hợp và lưu kết quả vào invoice, không coi resolver chỉ đọc là thao tác phát hành nguyên tử.

## 6. Thanh toán hóa đơn — yêu cầu bắt buộc

**Chỉ thanh toán 100% số tiền của mỗi hóa đơn trong đúng một lần.** Không trả góp, không cộng dồn thanh toán từng phần, không cho cư dân nhập lại số tiền hóa đơn, không xác nhận khi chưa thu đủ. Mỗi hóa đơn tối đa một phiếu thu hợp lệ. Hóa đơn chỉ có `UNPAID` và `PAID` trong luồng chuẩn; trạng thái chờ/lỗi online nằm ở bảng giao dịch, không nằm ở hóa đơn.

### NV12A — Online, QR chuyển khoản

1. Chủ hộ chọn hóa đơn UNPAID thuộc hộ mình. Backend kiểm tra quyền/trạng thái và lấy số tiền từ hóa đơn, không tin amount client gửi.
2. Tạo yêu cầu thanh toán có mã duy nhất, đúng số tiền, nội dung/mã đối soát và tài khoản nhận của Ban quản trị; trả QR hoặc dữ liệu QR, thời hạn nếu nhà cung cấp hỗ trợ. Có thể trả lại QR còn hiệu lực khi bấm lại.
3. Cư dân quét QR qua app ngân hàng. Quét QR hoặc client báo thành công không phải bằng chứng đã nhận tiền.
4. Backend nhận webhook/API đối soát từ ngân hàng/nhà cung cấp; xác minh chữ ký, nguồn gửi, mã giao dịch/mã đối soát, tiền tệ và số tiền thực nhận. Không tin callback từ frontend, không dùng ảnh chụp chuyển khoản làm bằng chứng tự động.
5. Khi giao dịch hợp lệ, trong transaction khóa hóa đơn, kiểm tra chưa PAID và số tiền đúng tuyệt đối; lưu giao dịch, tạo đúng một phiếu thu, cập nhật hóa đơn PAID. Webhook gửi lại không được tạo thêm phiếu thu.
6. Nếu tiền thiếu/thừa, giao dịch tới sau khi hóa đơn đã được thu, hoặc mã đối soát sai: lưu giao dịch thực nhận/ngoại lệ để Ban quản trị đối soát; không coi là thanh toán thành công cho hóa đơn và không tạo phiếu thu thứ hai. Không cộng các giao dịch thiếu để thành đủ. Không tự hoàn tiền khi chưa có nghiệp vụ được duyệt.
7. Frontend truy vấn trạng thái từ backend, hiển thị đang chờ/thành công/hết hạn/sai số tiền; không tự sửa trạng thái hóa đơn.

**Lưu ý:** QR cài sẵn số tiền không thể ngăn tuyệt đối việc chuyển thiếu, thừa hoặc trùng ngoài hệ thống. Quy tắc 100% được áp dụng khi xác nhận hóa đơn, còn tiền thật đã chuyển sai phải được ghi nhận để xử lý. Tránh phát hành QR mới cho hóa đơn đã PAID; QR hết hạn có thể vẫn bị chuyển tiền, cần ghi nhận và đối soát.

### NV12B — Offline, tiền mặt

1. ADMIN/STAFF tìm hóa đơn UNPAID và xem tổng tiền phải nộp.
2. Nhân viên nhận/kiểm đếm tiền. Nếu chưa đủ, không xác nhận thu và không ghi nhận thanh toán từng phần; trả lại tiền nếu đã nhận để kiểm đếm. Nếu đưa thừa, trả lại phần thừa trước khi xác nhận; phiếu thu đúng bằng tổng hóa đơn.
3. Backend khóa hóa đơn, kiểm tra quyền, số tiền thu ròng và tình trạng. Tạo phiếu thu CASH, ghi nhân viên xác nhận, cập nhật PAID trong cùng transaction.
4. Trả mã phiếu thu cho cư dân; có thể xem/in chứng từ. Nếu hóa đơn đã được thanh toán online hoặc offline bởi người khác, từ chối xác nhận mới, hướng dẫn nhân viên xử lý tiền mặt chưa chốt.

### Ràng buộc kỹ thuật chung

- `UNIQUE(receipts.invoice_id)`; đối với thu hóa đơn, `receipts.amount = invoices.total_amount`. Có thể dùng `UNIQUE(invoices.id, total_amount)` + FK ghép `(invoice_id, amount)` để SQL cũng chặn sai số tiền.
- Cả luồng online/offline dùng chung service hoàn tất thanh toán, với khóa hàng `SELECT ... FOR UPDATE`/pessimistic lock và transaction. Kiểm tra tồn tại phiếu thu và trạng thái. Chống callback/retry trùng bằng unique mã giao dịch thực và idempotency.
- Không dùng tổng tiền thực nhận chưa đối soát để đánh dấu PAID. Trạng thái PAID và phiếu thu phải nhất quán; không xóa phiếu thu để tái thanh toán.
- QR và webhook thực tế cần nhà cung cấp có API đối soát. Tách adapter/interface để có thể thay nhà cung cấp; mock/sandbox chỉ dùng môi trường dev/test và ghi nhãn mô phỏng. Chưa có thông tin nhà cung cấp hoặc tài khoản nhận tiền trong tài liệu này.

## 7. Đóng góp tự nguyện, tìm kiếm, thống kê

### NV13 — Đóng góp tự nguyện

- Ban quản trị tạo đợt vận động: mã, tên, mục đích, ngày bắt đầu/kết thúc, trạng thái OPEN/CLOSED. Không tạo công nợ, không bắt buộc mỗi hộ đóng.
- Chủ hộ tự chọn số tiền dương, có thể đóng nhiều lần cho cùng một đợt. Mỗi khoản thực thu có một phiếu thu DONATION, gắn đợt và hộ; không gắn hóa đơn. Không áp dụng quy tắc 100% hóa đơn cho đóng góp tự nguyện.
- Đề xuất mặc định: thu tiền mặt có nhân viên xác nhận; có thể hỗ trợ QR cho đóng góp qua cùng cơ chế đối soát nếu nhóm xác nhận phạm vi. Không đánh dấu đóng góp thành công chỉ vì tạo QR. Đợt hết hạn/đóng không nhận yêu cầu mới.

### NV14 — Tra cứu

Căn hộ theo mã/tầng/tình trạng cư trú; hộ theo tên chủ hộ/căn hộ; nhân khẩu theo họ tên/CCCD/giới tính/tuổi; lịch sử cư trú theo đối tượng/thời gian; đăng ký theo loại/khoảng thời gian; yêu cầu theo trạng thái; hóa đơn theo kỳ/căn hộ/hộ/trạng thái; phiếu thu theo mã/ngày/phương thức; đóng góp theo đợt/hộ. Phân trang, kiểm tra quyền trước truy vấn. Không lộ dữ liệu hộ khác.

### NV15 — Thống kê

- Tài chính theo kỳ hóa đơn: tổng phải thu, đã thu, chưa thu, tỷ lệ thu; số hóa đơn đã/chưa trả, phân loại phí từ invoice_items và phiếu thu. Phân biệt thống kê theo kỳ hóa đơn với dòng tiền theo ngày thu (`paid_at`).
- Đóng góp: tổng đã thu, số hộ tham gia (COUNT DISTINCT household_id), số giao dịch, danh sách hộ/đợt, theo thời gian. Không coi hộ chưa đóng góp là nợ.
- Cư trú: số căn hộ tổng/trống/đang có hộ, số hộ/nhân khẩu hiện tại, thường trú/tạm trú/tạm vắng theo thời điểm, lịch sử chuyển đến/chuyển đi. Phân biệt thành viên đăng ký cư trú với số người hiện diện nếu thống kê cả tạm vắng.
- Không tạo bảng lưu tổng thống kê riêng; truy vấn từ bảng nghiệp vụ, tránh JOIN nhân bản tổng tiền.

## 8. Thiết kế database mục tiêu (Data Dictionary rút gọn)

Đây là thiết kế database mục tiêu. Schema thực thi hiện tại nằm trong `database/database.sql`; đối chiếu các phần chưa hoàn thiện trong [TIEN_DO.md](TIEN_DO.md) trước khi triển khai. Không mặc định file SQL cũ đã đúng hoặc đã được áp dụng. PK dùng BIGINT AUTO_INCREMENT; FK cùng kiểu với PK; NN = NOT NULL, UQ = UNIQUE; timestamp dùng DATETIME(6) nhất quán. Trừ trường được nêu nullable, quy định NN theo ý nghĩa nghiệp vụ và schema cũ. Các trường generated do DB tự tính, không ghi từ JPA. Dùng khóa ngoại hạn chế xóa dữ liệu nghiệp vụ, không CASCADE DELETE lịch sử.

### 8.1 Danh sách bảng

| Bảng | Vai trò | Thay đổi chính |
|---|---|---|
| `users` | Tài khoản | 3 role, bỏ OWNER |
| `apartments` | Căn hộ độc lập | Chỉ 6 cột |
| `households` | Một đợt cư trú của hộ | Tài khoản chủ hộ, ngày đến/đi; bỏ mã, tên, active, representative_id |
| `residents` | Nhân khẩu | Không có user_id; HEAD xác định chủ hộ |
| `residence_requests` | Yêu cầu cư dân | Bổ sung mới |
| `residence_events` | Lịch sử biến động | Giữ, mở rộng loại sự kiện |
| `residence_registrations` | Thường trú/tạm trú/tạm vắng | Đổi tên từ temporary_registrations, mở rộng enum |
| `fee_types` | Loại phí bắt buộc | Giữ |
| `fee_periods` | Đợt thu phí tháng | Giữ |
| `period_fee_items` | Đơn giá theo kỳ | Giữ |
| `invoices` | Hóa đơn | Gắn hộ lịch sử, bỏ snapshot địa chỉ |
| `invoice_items` | Chi tiết hóa đơn | Giữ công thức và snapshot |
| `contribution_campaigns` | Đợt đóng góp | Giữ |
| `receipts` | Phiếu thu thành công | FK giao dịch online, thu đúng tổng |
| `payment_transactions` | Yêu cầu/phiên thanh toán QR | Bổ sung mới |
| `payment_events` | Khoản tiền thực nhận/ngoại lệ đối soát | Đề xuất kỹ thuật nếu nhà cung cấp có thể gửi nhiều khoản tiền cho một mã QR |
| `account_management_lock` | Khóa đồng thời quản trị tài khoản | Giữ nếu đang được dùng |
| `apartment_code_sequence` | Sinh mã căn hộ | Chỉ giữ nếu vẫn cần sinh mã tự động |

15 bảng nghiệp vụ chính (tính cả giao dịch QR), một bảng đối soát bổ sung đề xuất, hai bảng kỹ thuật có điều kiện; số bảng vật lý cuối cùng phụ thuộc adapter và cơ chế sinh mã/khóa của repository. Không thêm bảng chỉ vì muốn tăng số lượng.

### 8.2 Tài khoản, căn hộ, hộ và nhân khẩu

| Bảng | Cột và kiểu dữ liệu chính | Ràng buộc |
|---|---|---|
| `users` | `id BIGINT`, `username VARCHAR(64)`, `password_hash VARCHAR(100)` hoặc kích thước phù hợp encoder, `full_name VARCHAR(120)`, `role ENUM`, `active BOOLEAN`, `auth_version BIGINT`, `email VARCHAR(254)`, `phone VARCHAR(20)`, `created_at`, `updated_at` | username NN/UQ; 3 role; active mặc định TRUE; email nullable; phone nullable, chỉ dùng cho ADMIN/STAFF và phải NULL với RESIDENT; auth_version dùng cho cơ chế thu hồi phiên/token |
| `apartments` | `id BIGINT`, `code VARCHAR(32)`, `floor INT`, `area DECIMAL(10,2)`, `created_at`, `updated_at` | Tất cả NN; code UQ; floor 1–30; area > 0 |
| `households` | `id BIGINT`, `apartment_id BIGINT`, `user_id BIGINT`, `move_in_date DATE`, `move_out_date DATE`, `current_apartment_id BIGINT`, `created_at`, `updated_at` | apartment_id FK/NN; user_id FK/NN/UQ; move_out_date nullable, >= move_in_date; current_apartment_id generated/UQ |
| `residents` | `id BIGINT`, `household_id BIGINT`, `full_name VARCHAR(120)`, `birth_date DATE`, `gender ENUM('MALE','FEMALE','OTHER')`, `relationship VARCHAR(60)`, `phone VARCHAR(20)`, `identity_number VARCHAR(32)`, `active BOOLEAN`, `created_at`, `updated_at` | household_id FK/NN; phone/identity_number nullable; active mặc định TRUE; một HEAD đang hoạt động/hộ; giấy tờ không được trùng giữa người đang cư trú |

Không thêm `households.code`, `name`, `active`, `status`, `move_out_reason`, `owner_user_id`, `representative_id`; không thêm `residents.user_id`, `is_head`. `relationship` dùng giá trị HEAD chuẩn hóa cho chủ hộ và tập giá trị thống nhất cho các quan hệ khác. `users.phone` chỉ dùng cho ADMIN/STAFF. Với RESIDENT, `users.phone` phải NULL; số điện thoại truy vấn từ nhân khẩu HEAD của hộ tương ứng, không lưu đồng bộ hai bản sao. `users.full_name` có thể giữ để tương thích tài khoản nhưng họ tên nhân khẩu HEAD là nguồn chính thức; cư dân không được trực tiếp đổi họ tên. `users.active` là trạng thái tài khoản, không đồng nghĩa cư trú.

Ràng buộc tối đa một hộ hiện tại/căn hộ:

```sql
current_apartment_id BIGINT GENERATED ALWAYS AS (
  CASE WHEN move_out_date IS NULL THEN apartment_id ELSE NULL END
) STORED,
UNIQUE (current_apartment_id)
```

Đề xuất chặn hai chủ hộ cùng hoạt động ở DB:

```sql
active_head_household_id BIGINT GENERATED ALWAYS AS (
  CASE WHEN active = TRUE AND relationship = 'HEAD' THEN household_id ELSE NULL END
) STORED,
UNIQUE (active_head_household_id)
```

Generated column kỹ thuật này là tùy chọn để tăng toàn vẹn; không phải thuộc tính nghiệp vụ hiển thị. UNIQUE chỉ đảm bảo tối đa một HEAD; Service phải đảm bảo đúng một HEAD sau transaction khi hộ đang cư trú. Không dùng generated column tham chiếu `AUTO_INCREMENT`. MySQL CHECK không kiểm tra dữ liệu liên bảng; kiểm tra role, active, liên kết hộ/chủ hộ bằng Service và khóa thích hợp. Không bắt buộc một hộ lịch sử phải giữ HEAD active sau khi kết thúc cư trú.

**Lưu ý CCCD và lịch sử:** schema cũ có UNIQUE toàn cục trên identity_number. Nếu một người chuyển hộ hoặc quay lại và mỗi đợt tạo bản ghi nhân khẩu mới, UNIQUE toàn cục sẽ cản lưu lịch sử. Đề xuất chỉ unique CCCD đã chuẩn hóa trong tập nhân khẩu active (generated nullable + UNIQUE hoặc cơ chế tương đương); người đã chuyển đi vẫn giữ hồ sơ cũ. Không dùng chuỗi rỗng thay NULL. Không tự gộp hồ sơ cũ chỉ dựa vào họ tên. Nếu dự án đã có mô hình một ID nhân khẩu xuyên các đợt, giữ mô hình đó và lưu đầy đủ lịch sử chuyển hộ; không phá vỡ dữ liệu cũ. Việc sửa mô hình danh tính lớn ngoài v1.0 cần xác nhận riêng.

### 8.3 Cư trú

| Bảng | Thuộc tính | Ràng buộc |
|---|---|---|
| `residence_requests` | id; household_id; resident_id nullable; request_type ENUM; request_data JSON; reason VARCHAR(500); status ENUM; requested_by; reviewed_by nullable; review_note VARCHAR(500); created_at; reviewed_at nullable | FK hộ/nhân khẩu/users; request_type theo mục 4; status mặc định PENDING; duyệt/từ chối có người và thời điểm; mục tiêu phải thuộc hộ yêu cầu |
| `residence_events` | id; resident_id, household_id, apartment_id nullable; event_type ENUM; effective_date DATE; reason VARCHAR(500); before_snapshot JSON; after_snapshot JSON; recorded_by; recorded_at | FK đối tượng và users; ít nhất một đối tượng khác NULL; lưu lịch sử không ghi đè |
| `residence_registrations` | id; resident_id; household_id; apartment_id (giữ nếu cần ngữ cảnh lịch sử); registration_type ENUM; start_date DATE; end_date DATE nullable; address VARCHAR(255); reason VARCHAR(500); status ENUM('ACTIVE','ENDED','CANCELLED'); created_by; created_at; updated_at | FK; resident_id NN; loại gồm PERMANENT_RESIDENCE, TEMPORARY_RESIDENCE, TEMPORARY_ABSENCE; end_date >= start_date; nhất quán hộ/căn hộ tại thời điểm đăng ký |

Ánh xạ form thêm thành viên của RESIDENT: `startDate` (ngày bắt đầu sinh sống) và `note` nằm trong `residence_requests.request_data` khi chờ duyệt. Khi được duyệt, ngày chuyển thành `residence_events.effective_date` của sự kiện MOVE_IN; ghi chú dùng `residents.note` đã có. Không tạo cột ngày bắt đầu trùng trong residents hoặc coi đây là bản đăng ký thường trú/tạm trú. Chỉ cập nhật nhân khẩu và sự kiện trong transaction phê duyệt; thành viên mới không có tài khoản đăng nhập.

Kiểu các ID/FK là BIGINT; request_data NN, người gửi NN. `event_type` giữ MOVE_IN, MOVE_OUT, TRANSFER_HOUSEHOLD, TRANSFER_APARTMENT, UPDATE; bổ sung CHANGE_REPRESENTATIVE, REGISTER_RESIDENCE, END_REGISTRATION nếu cần phân loại thống kê. Có thể thêm request_id FK nullable vào sự kiện để truy vết yêu cầu nếu repository cần, không bắt buộc. Index theo household_id/status/created_at; resident_id/type/start_date; household_id/effective_date; apartment_id/effective_date. Bảo toàn địa chỉ/ngữ cảnh lịch sử nếu nhân khẩu đổi hộ.

### 8.4 Phí và hóa đơn

| Bảng | Thuộc tính | Ràng buộc |
|---|---|---|
| `fee_types` | id; code VARCHAR(32); name VARCHAR(120); description VARCHAR(500); calculation_method ENUM('BY_AREA'); active BOOLEAN; created_at; updated_at | code/name UQ; active mặc định TRUE; description nullable |
| `fee_periods` | id; year SMALLINT; month TINYINT; name VARCHAR(120) nếu cần; status ENUM('OPEN','CLOSED'); pricing_locked_at nullable; closed_at nullable; created_by; created_at | UQ(year,month); month 1–12; FK users; mặc định OPEN |
| `period_fee_items` | id; fee_period_id; fee_type_id; unit VARCHAR(32); unit_price DECIMAL(15,2); created_at | FK, UQ(fee_period_id,fee_type_id); unit mặc định VND/M2/MONTH; unit_price > 0 |
| `invoices` | id; invoice_no VARCHAR(40); apartment_id; household_id; fee_period_id; responsible_user_id; apartment_code_snapshot VARCHAR(32); apartment_area_snapshot DECIMAL(10,2); payer_name_snapshot VARCHAR(120); total_amount DECIMAL(18,0); status ENUM('UNPAID','PAID'); issued_by; issued_at | invoice_no UQ; UQ(apartment_id,fee_period_id); UQ(id,total_amount) cho FK ghép; total > 0; FK ghép hộ/căn hộ; FK tài khoản chịu trách nhiệm và người phát hành |
| `invoice_items` | id; invoice_id; fee_type_id; fee_name_snapshot VARCHAR(120); unit_snapshot VARCHAR(32); area_snapshot DECIMAL(10,2); unit_price_snapshot DECIMAL(15,2); amount DECIMAL(18,0) | FK; UQ(invoice_id,fee_type_id); diện tích/đơn giá/thành tiền > 0; CHECK amount = ROUND(area_snapshot*unit_price_snapshot,0) |

Đề xuất bỏ `household_name_snapshot` khi hộ không có name riêng, giữ `payer_name_snapshot` để lưu tên chủ hộ lúc phát hành; bỏ `payer_address_snapshot`. Cân nhắc bỏ `payer_phone_snapshot`, `fee_periods.name`, hoặc các snapshot lặp lại nếu không dùng trong chứng từ, nhưng không đánh mất dữ liệu lịch sử cần thiết. Giữ trạng thái hóa đơn UNPAID/PAID vì đã thống nhất luồng cập nhật. Không tự thay thành trạng thái suy ra nếu gây đổi API đang dùng. Tổng hóa đơn là ràng buộc liên bảng phải đảm bảo trong Service. Có thể dùng FK ghép (household_id, apartment_id) nếu có unique key tương ứng và phù hợp lịch sử. Index đợt thu phí/status, hộ/kỳ, căn hộ/kỳ.

P11.01 dùng schema V24/B24: household_id/responsible_user_id bắt buộc, FK ghép household_id/apartment_id tham chiếu UNIQUE households(id,apartment_id); không buộc responsible_user_id bằng households.user_id hiện tại vì chủ hộ có thể thay đổi. Không thêm snapshot điện thoại/địa chỉ hoặc trường thanh toán chưa cần thiết. CHECK dòng phí kiểm tra số tiền đã cung cấp theo công thức nêu trên; chưa có code tính tiền/phát hành/thanh toán. Điều kiện ít nhất một dòng, tổng bằng tổng dòng và chọn người chịu trách nhiệm do service task sau kiểm tra nguyên tử; không giả định FK/CHECK tự bảo đảm các điều kiện liên bảng này.

### 8.5 Đóng góp, phiếu thu, thanh toán QR

| Bảng | Thuộc tính | Ràng buộc |
|---|---|---|
| `contribution_campaigns` | id; code VARCHAR(40); name VARCHAR(160); purpose VARCHAR(500); start_date DATE; end_date DATE nullable; status ENUM('OPEN','CLOSED'); created_by; created_at | code UQ; ngày kết thúc >= ngày bắt đầu; FK users |
| `receipts` | id; receipt_no VARCHAR(40); receipt_type ENUM('INVOICE','DONATION'); invoice_id nullable; campaign_id nullable; household_id nullable; amount DECIMAL(18,0); payment_method ENUM('CASH','BANK_TRANSFER'); payer_name VARCHAR(120); payer_phone VARCHAR(20) nếu cần; note VARCHAR(500); collected_by nullable; payment_transaction_id nullable; paid_at; request_id VARCHAR(100) nullable | receipt_no UQ; invoice_id UQ; request_id UQ; payment_transaction_id UQ/FK; amount > 0; FK ghép hóa đơn/số tiền; CHECK nguồn phiếu thu và người xác nhận |
| `payment_transactions` | id; invoice_id; transaction_code VARCHAR(100); expected_amount DECIMAL(18,0); received_amount DECIMAL(18,0) nullable; provider_transaction_id VARCHAR(100) nullable; status ENUM; created_at; expired_at nullable; paid_at nullable | invoice FK; transaction_code UQ; provider_transaction_id UQ theo phạm vi provider nếu có; expected_amount > 0; chỉ đúng số tiền mới SUCCESS; một hóa đơn có thể có nhiều lần tạo QR |
| `payment_events` (đề xuất khi cần) | id; payment_transaction_id nullable; provider VARCHAR(50); provider_event_id hoặc mã giao dịch thực VARCHAR(100); received_amount DECIMAL(18,0); currency VARCHAR(3); received_at; reconciliation_status ENUM; reason VARCHAR(500) nullable; created_at | Unique theo provider + mã giao dịch thực; khóa ngoại đến phiên QR nếu tìm được; ghi nhận tiền sai số, trùng, không tìm được mã hoặc đến sau khi hết hạn; chống replay; không lưu payload chứa bí mật không cần thiết |

`payment_transactions.status`: PENDING, SUCCESS, FAILED, EXPIRED, AMOUNT_MISMATCH; có thể thêm RECONCILIATION_REQUIRED để thể hiện chuyển đến muộn/đã trả. Nếu dùng `payment_events`, mỗi dòng là một khoản tiền thực nhận/ngoại lệ độc lập; một phiên QR có thể nhận nhiều sự kiện. Không ghi đè mất khoản tiền thực nhận thứ hai. `received_amount` trên phiên chỉ lưu số tiền của giao dịch được chọn/đối soát, không cộng dồn để thanh toán. Nếu adapter bảo đảm một giao dịch thực duy nhất/phiên, có thể đơn giản hóa, nhưng phải chứng minh vẫn lưu được ngoại lệ và chống xử lý trùng.

Ràng buộc phiếu thu:

- INVOICE: invoice_id NN, campaign_id NULL, household_id suy ra từ hóa đơn (đề xuất không lưu lặp ở phiếu; nếu giữ để tương thích thì bắt buộc nhất quán với invoice). `amount = invoice.total_amount`.
- DONATION: invoice_id NULL, campaign_id và household_id NN; amount > 0; request_id duy nhất nếu cần idempotency. Không unique (campaign_id, household_id) vì được đóng nhiều lần.
- CASH: collected_by NN (nhân viên có quyền), payment_transaction_id NULL.
- BANK_TRANSFER tự động: payment_transaction_id NN, collected_by có thể NULL; FK giao dịch phải đúng hóa đơn và là giao dịch hợp lệ. Không gán tài khoản nhân viên giả để lấp NULL. Nếu hỗ trợ đối soát chuyển khoản thủ công cho dữ liệu cũ thì có người xác nhận và nguồn bằng chứng hợp lệ, không giả mạo giao dịch provider.
- Chỉ tạo receipts khi tiền được xác nhận thành công. Không dùng receipts cho yêu cầu đang chờ. Khi tiền đã thực nhận nhưng sai số hoặc trùng, lưu ở lớp đối soát, không tính vào báo cáo hóa đơn đã thanh toán.

Nếu bật QR đóng góp, mở rộng nguồn giao dịch theo loại INVOICE/DONATION với XOR và FK campaign/household thích hợp; không thêm hóa đơn giả. V1.0 không nhất thiết phải bật chức năng này khi chưa được chốt.

### 8.6 Bảng kỹ thuật và index

- `account_management_lock(id TINYINT PK CHECK id=1)`: giữ nếu Service đang dùng khóa singleton để bảo đảm không vô hiệu hóa ADMIN cuối cùng trong thao tác đồng thời. Chỉ bỏ khi có cơ chế thay thế tương đương.
- `apartment_code_sequence(id INT PK, next_value BIGINT NN)`: có thể bỏ nếu mã phòng nhập theo thực tế và UQ(code) đủ; nếu đang dùng thì kiểm tra luồng sinh mã/migration trước khi bỏ.
- Index bổ sung theo FK và truy vấn thường dùng: apartments(floor), households(apartment_id,move_out_date), residents(household_id,active), requests(household_id,status,created_at), events theo household/apartment/time, registrations theo resident/type/date, invoices(fee_period_id,status), receipts(paid_at), receipts(campaign_id,paid_at), payment_transactions(invoice_id,status). Không tạo trùng index đã được PK/UQ bao phủ nếu không cần.

## 9. ERD logic rút gọn

```mermaid
erDiagram
    APARTMENTS ||--o{ HOUSEHOLDS : lich_su_cu_tru
    USERS ||--o| HOUSEHOLDS : tai_khoan_chu_ho
    HOUSEHOLDS ||--|{ RESIDENTS : thanh_vien
    HOUSEHOLDS ||--o{ RESIDENCE_REQUESTS : gui_yeu_cau
    RESIDENTS o|--o{ RESIDENCE_REQUESTS : lien_quan
    HOUSEHOLDS o|--o{ RESIDENCE_EVENTS : lich_su
    RESIDENTS o|--o{ RESIDENCE_EVENTS : bien_dong
    APARTMENTS o|--o{ RESIDENCE_EVENTS : lien_quan
    RESIDENTS ||--o{ RESIDENCE_REGISTRATIONS : dang_ky
    HOUSEHOLDS o|--o{ RESIDENCE_REGISTRATIONS : ngu_canh
    FEE_TYPES ||--o{ PERIOD_FEE_ITEMS : loai_phi
    FEE_PERIODS ||--o{ PERIOD_FEE_ITEMS : don_gia
    APARTMENTS ||--o{ INVOICES : phat_sinh
    HOUSEHOLDS ||--o{ INVOICES : chiu_trach_nhiem
    FEE_PERIODS ||--o{ INVOICES : ky_thu
    INVOICES ||--|{ INVOICE_ITEMS : chi_tiet
    FEE_TYPES ||--o{ INVOICE_ITEMS : khoan_phi
    INVOICES o|--o| RECEIPTS : thanh_toan
    INVOICES ||--o{ PAYMENT_TRANSACTIONS : tao_QR
    PAYMENT_TRANSACTIONS o|--o| RECEIPTS : xac_nhan_online
    PAYMENT_TRANSACTIONS o|--o{ PAYMENT_EVENTS : doi_soat
    CONTRIBUTION_CAMPAIGNS o|--o{ RECEIPTS : dong_gop
    HOUSEHOLDS o|--o{ RECEIPTS : ho_dong_gop
```

Lưu ý: ERD logic đã lược bỏ các FK actor và khóa ngoại phụ. `payment_events` là bảng đề xuất; quan hệ hộ–hóa đơn NN theo mặc định chỉ thu hộ đang cư trú. Tạo ERD vật lý/DBML sau khi quyết định schema và cập nhật migration thực tế.

## 10. Kiểm thử bắt buộc và tiêu chí nghiệm thu

| Mã | Ca kiểm thử | Kết quả mong đợi |
|---|---|---|
| T01 | Tạo căn hộ không có chủ hộ | Thành công, hiển thị trống |
| T02 | Tạo trùng mã, tầng ngoài 1–30, diện tích <= 0 | Từ chối |
| T03 | Tiếp nhận chủ hộ mới | Tạo 1 user RESIDENT, 1 household, 1 resident HEAD, 1 event trong một transaction |
| T04 | Tiếp nhận lỗi giữa chừng | Rollback toàn bộ, không user/hộ mồ côi |
| T05 | Hai nhân viên nhận hai hộ cùng căn hộ đồng thời | Chỉ một thành công |
| T06 | Chủ hộ thêm thành viên thường | Tạo yêu cầu; sau duyệt mới có nhân khẩu chính thức, không có tài khoản mới |
| T07 | Thêm HEAD thứ hai hoặc gán role ADMIN từ client | Từ chối |
| T08 | Cư dân dùng ID của hộ khác để đọc/sửa | Từ chối trên backend, không lộ dữ liệu |
| T09 | Hai nhân viên duyệt cùng yêu cầu | Chỉ thực hiện nghiệp vụ một lần |
| T10 | Từ chối/hủy yêu cầu | Không thay đổi dữ liệu chính thức |
| T11 | Một người thường trú và tạm vắng đồng thời | Hợp lệ; vẫn thuộc hộ |
| T12 | Ngày đăng ký không hợp lệ, chồng chéo cùng loại | Từ chối theo quy tắc |
| T13 | Hộ chuyển đi, hộ mới đến cùng căn hộ | Lịch sử hộ cũ giữ nguyên; tài khoản cũ mất quyền; hộ mới không xem dữ liệu cũ |
| T14 | Chủ hộ báo chuyển đi ngày tương lai | Chưa giải phóng căn hộ trước khi xác nhận thực tế |
| T15 | Đổi chủ hộ | Hộ giữ nguyên ID; đúng một HEAD; quyền/tài khoản cũ bị thu hồi; có lịch sử |
| T16 | Phát hành hóa đơn 80m², 5.000 + 7.000 đ/m² | Tổng đúng 960.000 đ, đúng hai chi tiết |
| T17 | Phát hành lại hoặc đồng thời cho cùng căn hộ/kỳ | Không có hóa đơn trùng |
| T18 | Thay đổi đơn giá/căn hộ/chủ hộ sau phát hành | Hóa đơn cũ không đổi; giá kỳ đã khóa không sửa tùy ý |
| T19 | Tạo QR hóa đơn 960.000 đ với amount client 500.000 | Backend dùng 960.000 hoặc từ chối dữ liệu không hợp lệ; không tạo QR thiếu tiền |
| T20 | Webhook giả/chữ ký sai | Không xác nhận thanh toán |
| T21 | Webhook xác minh được, đúng mã và 960.000 đ | Một phiếu thu, PAID |
| T22 | Webhook chuyển 500.000 hoặc 1.000.000 đ | Lưu ngoại lệ thực nhận; không xác nhận PAID |
| T23 | Nhiều khoản thiếu cộng lại bằng tổng hóa đơn | Không tự cộng dồn thành thanh toán thành công |
| T24 | Webhook trùng mã giao dịch thực | Không tạo thêm phiếu thu, idempotent |
| T25 | Hai khoản tiền thật khác nhau cho cùng mã QR, hoặc tiền đến sau khi đã PAID | Lưu khoản dư/trùng để đối soát, không thêm phiếu thu hóa đơn |
| T26 | Nhân viên thu tiền mặt thiếu | Không xác nhận, UNPAID |
| T27 | Đưa 1.000.000 đ tiền mặt cho hóa đơn 960.000 | Trả lại 40.000; chỉ ghi 960.000 sau xác nhận |
| T28 | Online và offline hoàn tất đồng thời | Tối đa một phiếu thu; ngoại lệ ghi nhận, không mất tiền thật đã chuyển |
| T29 | Lỗi giữa lúc tạo phiếu thu và cập nhật hóa đơn | Rollback, không lệch PAID/receipt |
| T30 | Hộ đóng góp 2 lần cùng đợt hoặc không đóng | Hợp lệ; tổng đúng, không có công nợ |
| T31 | Thống kê đã thu/chưa thu/đóng góp | Đúng kỳ và đúng ngày thu; không nhân đôi do JOIN; chỉ phiếu thu thành công |
| T32 | Migration từ schema cũ có dữ liệu | Không mất hộ, người, hóa đơn, phiếu thu; báo các dòng xung đột cần xử lý |

Nếu không có MySQL 8.4 thật, phải nói rõ giới hạn kiểm thử; H2/mock không thay thế kiểm thử constraint/generated column và đồng thời trên MySQL. Với thanh toán, test bằng mock/sandbox có chữ ký và event mẫu; không dùng tiền thật hoặc thông tin ngân hàng giả làm cấu hình production.

## 11. Các quyết định chưa chốt tuyệt đối — không tự mở rộng

| Vấn đề | Mặc định đề xuất | Điều cần xác nhận khi ảnh hưởng triển khai |
|---|---|---|
| Thu phí căn hộ trống | Không lập hóa đơn, không lưu người chịu phí tại apartments | Nếu muốn thu căn hộ đã bán nhưng không ở, cần mô hình người chịu phí độc lập |
| Chuyển đi còn công nợ | Cho ghi nhận chuyển đi; công nợ thuộc hộ cũ, staff xử lý | Có yêu cầu thanh toán hết trước khi chuyển đi không? |
| Hai hộ cùng tháng | Một hóa đơn/căn hộ/kỳ, hộ tại thời điểm bắt đầu thu thực tế chịu toàn bộ | Không chia theo ngày; dữ liệu DATE không đủ phân biệt thay đổi ngay ngày chốt thì trả lỗi đối chiếu |
| Hộ quay lại/chuyển căn hộ | Một bản ghi households cho mỗi đợt cư trú, giữ lịch sử | Có cần giữ ID hộ xuyên nhiều đợt hay không |
| Hủy/điều chỉnh hóa đơn, hoàn tiền | Chưa hỗ trợ luồng tự động; ghi nhận ngoại lệ và chuyển đối soát | Không xóa phiếu thu; nếu hỗ trợ cần quy tắc kế toán/ràng buộc mới |
| QR online | Tách adapter, mock/sandbox trước khi có cấu hình thật | Nhà cung cấp, tài khoản nhận, webhook/API credentials, thời hạn QR |
| QR đóng góp | Tiền mặt trước; QR là mở rộng nhỏ nếu xác nhận | Có cần tích hợp cả đóng góp vào online v1.0 không |
| Chống trùng CCCD | Unique trong tập đang cư trú nếu dùng hồ sơ theo đợt | Cần đối chiếu schema/migration nếu có dữ liệu cũ |
| Cột dư thừa/bảng kỹ thuật | Bỏ khi không cần và không làm hỏng API/lịch sử/concurrency | Không tự drop dữ liệu đang dùng |

Không coi các mặc định trên là yêu cầu nguyên văn từ đề bài. Nếu phải chọn để làm tiến độ, dùng mặc định có thể đảo ngược, nêu rõ trong báo cáo, và tránh thay đổi dữ liệu thật không được phép.

## 12. Trình tự triển khai đề xuất

1. Rà soát repository và tạo kế hoạch migration; thống nhất role, liên kết hộ–tài khoản, bỏ thuộc tính đã chốt, xử lý dữ liệu cũ trước khi áp constraint mới. Không tự suy ra move_in_date hoặc HEAD nếu thiếu bằng chứng; xuất danh sách cần xác nhận.
2. Hoàn thiện authentication/authorization và APIs quản lý căn hộ, tiếp nhận chủ hộ, nhân khẩu, yêu cầu, lịch sử, thường trú/tạm trú/tạm vắng. Kiểm thử quyền và vòng đời cư trú.
3. Hoàn thiện loại phí, đợt thu phí, khóa giá, phát hành hóa đơn và snapshot; kiểm thử số tiền và idempotency.
4. Hoàn thiện thu tiền mặt, service thanh toán nguyên tử dùng chung; xây adapter QR, callback xác minh, đối soát sai số/trùng; cấu hình mock/sandbox khi chưa có provider thật.
5. Hoàn thiện đóng góp tự nguyện, tra cứu, thống kê; rà soát UI theo từng role và trạng thái lỗi.
6. Cập nhật ERD (DBML/Mermaid), README, cấu hình mẫu không có secrets, hướng dẫn chạy/migration, các bài test và báo cáo kết quả.

### Đầu ra mong muốn từ Codex

- Mã nguồn đã cập nhật theo phạm vi trên (không chỉ mô tả phương án).
- Schema SQL/migrations MySQL 8.4 và ERD đồng bộ với entity thực tế.
- Backend API và giao diện React hoạt động theo đúng role và nghiệp vụ.
- Unit/integration tests cho các tình huống chính; báo kết quả build/test thực tế, lỗi và blocker.
- Tóm tắt file đã sửa, quyết định kỹ thuật đã thực hiện, dữ liệu cần migration thủ công, phần chưa làm và hướng dẫn cấu hình thanh toán QR.

## 13. Nguồn tài liệu dùng chung

Đây là đặc tả nghiệp vụ v1.0 duy nhất, đã tiếp nhận các quyết định bổ sung của người dùng. Phần mô tả nghiệp vụ và thứ tự triển khai đề xuất ở trên không phải trạng thái hoàn thành.

- [TIEN_DO.md](TIEN_DO.md): nguồn duy nhất theo dõi phase hiện tại, toàn bộ đầu việc, phụ thuộc, phân công và điều kiện hoàn thành. Cập nhật file đó sau mỗi PR, không tạo checklist tiến độ khác trong spec.
- [README.md](README.md): cài/chạy và cấu trúc dự án.
- [docs/API.md](docs/API.md): hợp đồng API đang triển khai.
- [docs/TESTING.md](docs/TESTING.md): cách kiểm thử, bằng chứng và giới hạn đã kiểm chứng.
- [database/README.md](database/README.md): quản lý schema và ERD hiện tại. Schema đầy đủ đã triển khai chỉ ở database/database.sql; migration V1–V10 giữ nguyên cho việc kiểm tra/nâng cấp database cũ.

Các quyết định chưa chốt ở mục 11 và các ghi chú Cần xác nhận vẫn giữ nguyên. Điểm nào chặn task được dẫn lại trong TIEN_DO.md; không coi đề xuất hoặc checkbox kế hoạch là nghiệp vụ đã được duyệt hay tính năng đã hoàn thành. Lịch sử tài liệu tra trong Git.


## Cập nhật tiếp nhận hộ gia đình (02/12/2026)

Ban quản trị tiếp nhận chủ hộ và toàn bộ thành viên trong một transaction qua `POST /api/household-intake`. Payload giữ `representative`, `account`, `apartmentId`, `moveInDate`, bổ sung `members` (mặc định rỗng). Mỗi thành viên có fullName, birthDate, gender, relationship, identityNumber và phone tùy chọn; không có email hoặc tài khoản riêng. Chủ hộ được gán HEAD, tài khoản RESIDENT. Mỗi nhân khẩu có MOVE_IN trong residence_events, không tạo residence_requests hay đăng ký thường trú tự động. Khóa căn hộ và unique current_apartment_id bảo vệ tiếp nhận đồng thời.

Giao diện có bốn bước: cư trú, chủ hộ/tài khoản, thành viên, xác nhận. Giữ dữ liệu khi quay lại; chủ hộ không thể bị xóa. Tổng nhân khẩu gồm chủ hộ. Yêu cầu nhân khẩu dùng cho thay đổi sau tiếp nhận; cập nhật số điện thoại tiếp tục dùng API liên hệ hiện có và kiểm tra phạm vi hộ.

V16 kiểm tra dữ liệu cũ trước ALTER; identity_number VARCHAR(12) NOT NULL, UNIQUE toàn hệ thống và CHECK đúng 12 chữ số; phone vẫn NULL. Không tạo định danh giả, không xóa hoặc ghi đè dữ liệu cũ. Chạy truy vấn rà soát NULL, sai định dạng và GROUP BY identity_number HAVING COUNT(*) > 1 trước triển khai; sửa bằng giấy tờ xác thực và sao lưu trước migration.

Giới hạn: mô hình residents gắn một household chưa hỗ trợ đầy đủ tái tiếp nhận/chuyển hộ qua nhiều đợt. Khi định danh đã có trong lịch sử, từ chối tạo bản ghi trùng. Cần thiết kế luồng tái sử dụng nhân khẩu và liên kết các đợt cư trú, giữ events của hộ cũ, trước khi mở chức năng tái tiếp nhận.
## Cập nhật tạo đợt thu — 11/12/2026

Danh mục khoản phí cố định cho sửa đơn giá mặc định hoặc để trống. Giá hợp lệ là số dương, tối đa 13 chữ số nguyên và 2 số lẻ. Giá danh mục chỉ dùng cho đợt tạo mới; không sửa giá đợt đã tạo. Điện–Nước sử dụng biểu giá theo bậc tại mục riêng.

Form tạo đợt chỉ nhập thông tin đợt. Khi tạo, tự thêm tất cả khoản phí cố định đang sử dụng vào bảng khoản phí ở trang chi tiết, lấy giá mặc định từ danh mục. Khoản chưa có giá hiện “Chưa nhập giá”; sửa giá/xóa khoản ngay tại bảng. Khi bắt đầu thu phải kiểm tra toàn bộ khoản được áp dụng đã có giá dương. Đợt Điện–Nước tiếp tục dùng biểu giá bậc thang và chỉ số công tơ.
