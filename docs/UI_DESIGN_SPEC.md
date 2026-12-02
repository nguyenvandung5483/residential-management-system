# BlueMoon Modern — Đặc tả thiết kế UI/UX v1.0

**Phiên bản:** 02/12/2026 · **Phạm vi:** React frontend · **Trạng thái:** thiết kế mục tiêu, chưa nghiệm thu.

## 1. Mục tiêu và thứ tự ưu tiên

Redesign BlueMoon thành sản phẩm SaaS quản lý chung cư hiện đại, kết hợp Modern Minimal, Premium Property Management và Bento Grid (chủ yếu ở dashboard). Sidebar sáng, typography rõ, bảng dễ đọc, màu xanh dương có điểm nhấn; không chỉ đổi màu giao diện cũ.

Đọc bản `BlueMoon_v1.0_Codex_Spec.md` hiện có trong repo để hiểu nghiệp vụ, `UI_IMPLEMENTATION_PLAN.md` để biết phạm vi từng đợt, `CODEX_PROMPTS.md` để thực hiện đúng một giai đoạn. Ảnh trong `ui-references/` là tham chiếu bố cục/thẩm mỹ, **không phải đặc tả chức năng**. Khi xung đột, ưu tiên nghiệp vụ đã chốt. Không sửa DB, Flyway, hợp đồng API hoặc logic backend trong đợt redesign nếu chưa được giao riêng; nếu thiếu API hoặc nghiệp vụ chưa khớp thì ghi blocker, không hardcode hay giả lập thành công.

- Giữ React, routing, xác thực, phân quyền ADMIN/STAFF/RESIDENT và dữ liệu thật; tận dụng component và stack hiện có.
- Không cài thư viện trùng chức năng, không chuyển framework để làm đẹp. Có thể dùng Lucide React, Radix/shadcn nếu tương thích; chọn sau khi audit.
- Không thêm tính năng v2.0 (phí gửi xe, điện/nước/internet, phương tiện), thông báo/tìm kiếm toàn cục/xuất Excel/hạn thanh toán nếu chưa có nghiệp vụ tương ứng.
- Các số liệu, tên, mã, ảnh tòa nhà trong mockup chỉ là minh họa; không đưa dữ liệu mẫu vào production. Không sao chép các số liệu thiếu nhất quán giữa mockup.

## 2. Design tokens

| Token | Giá trị | Sử dụng |
|---|---|---|
| primary | #2563EB | CTA, liên kết, trạng thái active |
| primary-hover | #1D4ED8 | hover CTA |
| primary-subtle | #EFF6FF | menu active, icon nền nhạt |
| brand-deep | #112B56 | banner có điểm nhấn |
| canvas | #F7F8FC | nền toàn app |
| surface | #FFFFFF | sidebar/header/card |
| text | #0F172A | chữ chính |
| text-secondary | #64748B | chữ phụ |
| text-muted | #94A3B8 | chi tiết phụ không thiết yếu; không dùng cho chữ nhỏ cần đọc nếu thiếu tương phản |
| border | #E2E8F0 | đường phân cách, card |
| success / subtle | #15803D / #F0FDF4 | đã duyệt, đã thanh toán, đang cư trú |
| warning / subtle | #B45309 / #FFFBEB | chờ duyệt, chờ xác nhận |
| danger / subtle | #B91C1C / #FEF2F2 | lỗi, từ chối |
| neutral / subtle | #475569 / #F1F5F9 | căn hộ trống, đã chuyển đi, đã hủy |

Ưu tiên Be Vietnam Pro (hỗ trợ tiếng Việt), fallback Inter hoặc sans-serif hệ thống. Dùng font có nguồn và giấy phép phù hợp; không phụ thuộc CDN không ổn định. H1 28–32px/700; H2 18–20px/600; body 14px; label 13–14px/500; caption 12–13px; số thống kê 28–36px/700. Line-height 1.4–1.6. Số tiền dùng tabular numbers nếu font hỗ trợ.

Spacing theo bội số 4: 4/8/12/16/24/32. Card radius 12–16px; button/input 8px, cao 40–44px; modal radius 16px. Viền nhẹ, shadow rất nhẹ; không làm mọi khối thành card lồng nhau. Transition 150–200ms, hỗ trợ reduced motion. Icon outline Lucide đồng nhất 16–20px, không dùng emoji làm icon chức năng. Mỗi token được khai báo tập trung (CSS variables hoặc theme hiện tại). Dùng trạng thái kèm chữ/icon, không chỉ dựa vào màu sắc.

## 3. Layout và nhận diện

- Sidebar trắng khoảng 240px; logo trăng khuyết xanh + BlueMoon (SVG nội bộ nếu cần); menu nhóm theo nghiệp vụ hiện có. Active màu xanh; hỗ trợ thu gọn và tooltip. Mobile dùng drawer có thể đóng và điều hướng bàn phím.
- Header cao khoảng 64px, trắng, breadcrumb hoặc tiêu đề, avatar chữ, menu hồ sơ/đổi mật khẩu/đăng xuất. Search/notification chỉ hiện nếu có chức năng thực tế.
- Nội dung desktop tận dụng chiều rộng, padding 24–32px, bảng không bị bó trong container hẹp; form đọc dễ có thể giới hạn chiều rộng hợp lý. Mobile padding 16px; card grid tự xuống dòng.
- Sidebar/header cố định trong app shell; một vùng cuộn dọc chính, chiều cao viewport động (`100dvh` với fallback); flex children `min-height:0`, `min-width:0`. Không nested scrollbar, không cuộn ngang toàn app, không cắt nội dung. Bảng rộng được cuộn ngang riêng. Sidebar dài có vùng cuộn riêng khi thực sự cần.
- Modal có focus trap, Esc/close theo quy tắc an toàn, focus trở về nút mở; khóa scroll nền, body modal scroll khi cần, footer/header rõ ràng. Scrollbar mảnh 5–8px tùy trình duyệt, vẫn dễ thao tác.
- Banner kiến trúc hiện đại dùng ở dashboard/login/empty state phù hợp, không lặp banner lớn ở mọi bảng. Asset local SVG hoặc ảnh có quyền dùng; không lấy screenshot UI làm background. Không sử dụng ảnh có dữ liệu nhạy cảm.

## 4. Component dùng chung

AppLayout, Sidebar, Header, PageHeader, Breadcrumb; StatCard, SectionCard, DetailSection; DataTable (header, sorting, row actions, loading/empty/error), FilterBar, SearchInput, Pagination; StatusBadge; Button (primary/secondary/ghost/destructive); Input, Select, DatePicker, FormField (label, required, help/error); Modal, ConfirmDialog, FormStepper; Toast, LoadingSkeleton, EmptyState, ErrorState. Dùng thư viện biểu đồ hiện tại nếu có. Không tạo component không cần dùng.

Tất cả form: lỗi theo trường, giữ dữ liệu khi lỗi, disable submit khi đang gửi, không submit trùng, thông báo kết quả thật. Bảng: xử lý loading/empty/error, không hiển thị phân trang giả khi không có dữ liệu; giữ bộ lọc khi điều hướng nếu phù hợp. Nút icon có tooltip và accessible name; focus visible, tương phản phù hợp, điều hướng bàn phím. Tối thiểu kiểm tra 1366×768, 1920×1080, tablet 768px và mobile 390px; zoom 125–150%.

## 5. Trang nghiệp vụ ADMIN/STAFF

### 5.1 Tổng quan — `01-dashboard.png`

Banner nhỏ với hình kiến trúc, chỉ số tổng căn hộ/có hộ/trống, nhân khẩu, yêu cầu chờ duyệt và tài chính. Bento Grid: biểu đồ thu phí theo kỳ, tỷ lệ thu, biến động cư trú, danh sách hóa đơn chưa thanh toán và yêu cầu cần xử lý. Chỉ dùng số liệu API thực tế; phân biệt số hộ với số nhân khẩu và tỷ lệ theo số tiền với tỷ lệ theo số hóa đơn. Không tạo % thay đổi không có dữ liệu. Card điều hướng khi có route phù hợp.

### 5.2 Căn hộ — `02-apartments.png`

Ba chỉ số tổng/có hộ/trống; nút Thêm căn hộ; tìm mã, tầng, tình trạng, sắp xếp, phân trang. Bảng mã, tầng, diện tích, tình trạng, chủ hộ, ngày chuyển vào, thao tác. **Mỗi dòng chỉ Chi tiết và Chỉnh sửa.** Chi tiết mở trang riêng: thông tin căn hộ, hộ hiện tại, lịch sử cư trú. Căn trống có nút Tiếp nhận hộ (chọn sẵn căn); căn có hộ có nút Xem chi tiết hộ; lịch sử vẫn tra cứu được. Chỉnh sửa modal chỉ mã/tầng/diện tích. Tình trạng cư trú suy ra từ hộ, không lưu trường mới. Căn trống dùng màu trung tính, không coi là lỗi.

### 5.3 Hộ gia đình — `03-households.png`

Thống kê tổng số hộ trong phạm vi lọc, đang ở, đã chuyển đi; yêu cầu chờ nếu có. Tổng phải nhất quán với định nghĩa và phạm vi. Bảng ID hộ (có thể định dạng hiển thị từ ID, không thêm code), căn hộ, chủ hộ, số nhân khẩu, ngày vào/ra, tình trạng, chi tiết/lịch sử. Nút Tiếp nhận hộ ở đầu trang. Chi tiết: thông tin căn hộ, chủ hộ, tài khoản, thành viên, đăng ký cư trú, lịch sử, hóa đơn/phiếu thu. Đổi chủ hộ/kết thúc cư trú có xác nhận; hộ lịch sử chỉ thao tác được theo nghiệp vụ cho phép, không ghi đè hộ cũ.

### 5.4 Tiếp nhận hộ — `07-onboarding-residence.png` đến `10-onboarding-confirm.png`

Dùng wizard bốn bước, mỗi bước hiển thị trạng thái, Quay lại/Tiếp tục, giữ dữ liệu khi đi lại; không lưu dở dang dữ liệu chính thức.

1. Căn hộ trống, ngày chuyển vào bắt buộc; tầng/diện tích chỉ đọc.
2. Chủ hộ: họ tên/ngày sinh/giới tính/CCCD 12 chữ số/tên đăng nhập/mật khẩu bắt buộc; phone và email tùy chọn; HEAD và RESIDENT tự xác định. Không hiển thị mật khẩu ở bước xác nhận.
3. Danh sách thành viên có sẵn HEAD, không cho loại bỏ; thêm/sửa/loại bỏ bản nháp thành viên khác. Họ tên/ngày sinh/giới tính/quan hệ/CCCD bắt buộc; phone tùy chọn; không email/tài khoản riêng; cho phép hộ một người. Kiểm tra trùng CCCD trong form và qua API khi có. Có tổng số nhân khẩu.
4. Xác nhận căn hộ, ngày vào, chủ hộ, tên đăng nhập, toàn bộ thành viên; gọi API tiếp nhận nguyên tử. Không tạo yêu cầu xét duyệt cho thành viên ban đầu. Khi lỗi giữ form, chỉ báo thành công khi backend xác nhận.

Nếu API chưa hỗ trợ toàn bộ thành viên/transaction, ghi blocker; không gọi chuỗi API tạo từng người để giả lập tính nguyên tử. Không mặc định thường trú.

### 5.5 Nhân khẩu và đăng ký cư trú

Bảng họ tên, giấy tờ (che bớt ở danh sách), ngày sinh, giới tính, căn hộ, quan hệ, số điện thoại, tình trạng cư trú, thao tác. Tìm kiếm/lọc theo dữ liệu hỗ trợ. Chi tiết hiển thị CCCD đầy đủ chỉ với quyền phù hợp. Thường trú/tạm trú và tạm vắng là đăng ký riêng; có thể đồng thời thường trú và tạm vắng. Không nhầm người đang ở với người đã đăng ký thường trú. Hỗ trợ các luồng hiện có; không tự thêm thủ tục pháp lý.

### 5.6 Xét duyệt yêu cầu — `04-residence-requests.png`

Danh sách: mã (định dạng từ ID nếu cần), loại, căn hộ, chủ hộ, người liên quan, ngày gửi, trạng thái, chi tiết. Lọc tất cả/chờ duyệt/đã duyệt/từ chối/đã hủy. Chi tiết: thông tin yêu cầu (người gửi, ngày, loại, trạng thái), thông tin hộ (căn, chủ hộ, số người, ngày vào), nội dung đề nghị và phần xử lý. UPDATE phải so sánh trước/sau, đánh dấu trường đổi; ADD hiển thị hồ sơ đề nghị; các loại cư trú/chuyển đi hiển thị trường tương ứng. Từ chối bắt buộc lý do; duyệt có ghi chú tùy chọn; chỉ PENDING có nút xử lý; có quay lại và thông tin người/ngày xử lý khi có. Không thay đổi dữ liệu chính thức trước duyệt. Kiểm tra lỗi dữ liệu stale/đã duyệt từ API.

### 5.7 Tài chính — `05-invoices.png`

Loại phí, kỳ thu, đơn giá, phát hành hóa đơn, chi tiết, phiếu thu, đóng góp dùng cùng pattern bảng/form. Hóa đơn: chỉ số số hóa đơn đã/chưa trả và số tiền phải/đã/chưa thu theo phạm vi kỳ; lọc căn hộ, kỳ, trạng thái; bảng mã, căn, hộ, kỳ, tổng, trạng thái, thao tác. Giữ hóa đơn lịch sử đúng hộ cũ. Phí bắt buộc chỉ dịch vụ và quản lý theo diện tích cho v1.0.

Chi tiết hóa đơn: từng khoản, diện tích/đơn giá tại thời điểm phát hành, tổng, trạng thái, phiếu thu nếu có. Thanh toán đúng 100% một lần. QR: lấy số tiền/mã từ backend, hiển thị QR thật chỉ khi cấu hình hợp lệ, chờ xác nhận thực nhận, không cho đổi số tiền hoặc tự báo PAID. Thu tiền mặt: nhập tiền khách đưa, thiếu không cho xác nhận, thừa hiển thị tiền trả lại, phiếu thu đúng tổng hóa đơn. Không tạo thu trùng khi online/offline đồng thời. Đóng góp tự nguyện là luồng riêng, cho nhập số tiền và nhiều lần theo nghiệp vụ; không biến thành hóa đơn bắt buộc. Không tự mở rộng hoàn tiền/hủy hóa đơn/provider.

## 6. Giao diện RESIDENT — `06-resident.png`

Cùng design system, navigation chỉ chức năng có quyền. Tổng quan: căn hộ của mình, chủ hộ, số người, hóa đơn chưa trả/tổng tiền, yêu cầu chờ, đóng góp đang mở và thao tác nhanh có route. Không dùng dashboard toàn chung cư.

Hộ gia đình: thông tin căn hộ/chủ hộ/ngày vào/số người; danh sách đầy đủ thành viên chính thức ngay sau tiếp nhận; yêu cầu chờ duyệt riêng, không tính vào tổng. Thêm thành viên là gửi yêu cầu sau tiếp nhận; CCCD bắt buộc, điện thoại tùy chọn; không chọn hộ khác, không chọn HEAD. Xem chi tiết, sửa trực tiếp số điện thoại mọi thành viên trong hộ; email chỉ sửa tại hồ sơ tài khoản; thay đổi quan trọng gửi duyệt. CCCD che bớt ở danh sách, chỉ xem theo quyền. Yêu cầu của tôi có lọc, chi tiết, lý do từ chối, hủy PENDING. Hóa đơn và lịch sử thanh toán chỉ của hộ mình, thanh toán theo mục 5.7; đóng góp riêng. Không cấp tài khoản cho từng thành viên.

## 7. Trang khác và kiểm thử

Đồng bộ login, profile, đổi mật khẩu, quản lý tài khoản, thống kê, các route cư trú, 403/404, modal, form và empty state hiện có. Không xây nút/route giả để đủ mockup. Không thêm dark mode trong phạm vi này trừ khi đã có và cần duy trì.

Nghiệm thu: đúng nghiệp vụ/role; dữ liệu API thật; không nested scroll; responsive, tiếng Việt, keyboard/focus; loading/empty/error; không lỗi console nghiêm trọng; build/lint/test theo scripts thực tế. Kiểm tra ảnh chụp browser nếu môi trường cho phép, ghi rõ trường hợp không chạy được. So sánh với ảnh mẫu để đánh giá bố cục chứ không sao chép tuyệt đối. Sửa trong phạm vi giai đoạn, cập nhật kế hoạch, dừng để người dùng duyệt trước đợt tiếp theo.

## Ưu tiên tài liệu hiện có trong repository

Không tạo bản sao hay ghi đè đặc tả nghiệp vụ. Đọc `BlueMoon_v1.0_Codex_Spec.md` và `TIEN_DO.md` tại vị trí thực tế trong repository; nếu phần cũ mâu thuẫn với cập nhật nghiệp vụ ngày 02/12/2026, ưu tiên cập nhật mới đã chốt và báo điểm xung đột. `UI_IMPLEMENTATION_PLAN.md` chỉ mô tả phạm vi/thứ tự redesign; mọi trạng thái, nhật ký và blocker ghi ở `TIEN_DO.md` hiện có. Không tạo bảng theo dõi tiến độ song song. Giữ nguyên API, quyền xem hóa đơn theo tài khoản chịu trách nhiệm, lịch thu phí và các nghiệp vụ đã chốt.
