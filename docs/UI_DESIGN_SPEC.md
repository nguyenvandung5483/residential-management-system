# BlueMoon Modern — Đặc tả thiết kế UI/UX v1.0

## Task 08 — hóa đơn quản lý

ADMIN/STAFF có menu Hóa đơn trong nhóm Quản lý thu phí. `/invoices` dùng PageHeader, DataTableCard, FilterBar, SearchInput, SelectControl, Table và Pagination hiện có; không thêm thống kê hoặc thao tác ghi. Hàng gồm mã/căn/chủ hộ/đợt/tiền/hạn/badge/icon mắt có tooltip. UNPAID chưa quá hạn màu warning, PAID success, overdue danger; cờ quá hạn lấy từ API.

`/invoices/:id` gồm breadcrumb, icon quay lại giữ query, card thông tin gọn và bảng khoản phí. Mã hóa đơn/trạng thái hiển thị một lần; thông tin căn/diện tích/chủ hộ/đợt/ngày phát hành/hạn nhóm thành lưới responsive. Bảng giữ snapshot tên phí, đơn giá và đơn vị, diện tích làm số lượng, thành tiền; tổng tiền nổi bật phía cuối. Không link sang hồ sơ cư dân hiện tại hoặc thay snapshot. Tiền VND giữ decimal string từ API; đơn giá có phần lẻ vẫn giữ chính xác. Bảng cuộn ngang trong vùng riêng khi màn hình hẹp, trạng thái tải/trống/lỗi dùng component chung. Chỉ build được kiểm tra ở Task 08; nghiệm thu thủ công theo docs/TESTING.md.

## Task 06 — Bắt đầu thu phí

Giữ bố cục đợt thu hiện có. Danh sách thêm icon CirclePlay với tooltip Bắt đầu thu phí; trang chi tiết có nút chữ cùng icon. Chỉ hiện cho đợt OPEN/chưa bắt đầu theo dữ liệu backend; thiếu SERVICE/MANAGEMENT hoặc ngày bắt buộc thì disable kèm tooltip. Route vẫn giới hạn ADMIN/STAFF.

Dùng ConfirmDialog hiện tại: nêu rõ phát hành hóa đơn, gửi thông báo, khóa khoản phí/đơn giá/hạn thanh toán; vẫn sửa ngày kết thúc dự kiến khi OPEN. Khi xử lý, khóa confirm/hủy/đóng và ngăn gửi lặp. Thành công mở Modal kết quả gồm thời điểm bắt đầu, số hóa đơn, căn bỏ qua và tổng tiền từ API; tải lại dữ liệu quản lý. Lỗi hiển thị trong dialog, mất phản hồi không suy thành công hoặc tự gửi lại POST.

Đợt đang thu/đã đóng có LockKeyhole, nút khóa disabled và tooltip lý do dùng được bằng hover/Tab; giữ đơn giá hiển thị, bỏ thao tác sửa/xóa/bổ sung. Thời điểm bắt đầu lấy từ backend; expectedEndDate vẫn chỉnh qua component thời gian khi OPEN. Không thêm trang hóa đơn/thanh toán/thông báo cư dân, tính thử hoặc Settings. Kiểm thử frontend và giới hạn tại docs/TESTING.md.

### Phase 10 — Đợt thu độc lập, giao diện gọn (V22)

Sidebar 4 nhóm chữ in hoa 10px/màu xám: Tổng quan (Tổng quan); Quản lý cư dân (Căn hộ, Hộ gia đình, Nhân khẩu, Yêu cầu nhân khẩu); Quản lý thu phí (Danh mục khoản phí, Đợt thu phí); Tài khoản & hệ thống (Quản lý tài khoản, Hồ sơ cá nhân). Link cao tối thiểu 38px, khoảng cách 2px trong nhóm; giữ active/hover/tooltip, quyền từng link, route hộ/yêu cầu riêng của RESIDENT và thu gọn. Nhóm không có link được phép thì ẩn. Không có Cài đặt lịch thu phí.

Chi tiết giữ tên/tháng/trạng thái/ngày tạo/mô tả ở tiêu đề, các nút sửa hoặc kết thúc ở góc phải. Chỉ hai card: **Thời gian thu phí**, **Danh sách khoản phí áp dụng**. Padding 18px, gap 14px, không lặp thông tin hoặc giải thích dài. Không có card Thông tin chung, Tính thử, Chốt lịch, ngày bắt đầu dự kiến, nhắc/đến thu hoặc chờ sau hạn.

Thời gian chỉ bốn mốc: bắt đầu thực tế, hạn thanh toán, kết thúc dự kiến, kết thúc thực tế. Hiện mốc phù hợp trạng thái, thiếu mốc lịch sử dùng “—”, không suy diễn từ khóa giá. Form tạo bắt buộc nhập hạn/kết thúc; form thời gian riêng cho sửa cả hai khi chưa bắt đầu, chỉ kết thúc khi đang thu, readonly sau kết thúc. CalendarCog mở modal tại chỗ; lịch sử dùng nút History mở Modal/Table/Pagination, không có bảng thường trực. Lỗi/stale revision hiển thị trong modal.

Bảng phí có tên, đơn giá kèm đ/m² và thao tác; bỏ mã phí, tổng đơn giá và cả cột thao tác khi readonly. Giá giữ định dạng Việt Nam và decimal string; không thay công thức, danh mục hoặc cách tính v1.0. Sửa metadata, thời gian, đơn giá là các modal độc lập, lưu xong cập nhật tại chỗ, giữ query/filter/page. Không điều hướng khi bấm Pencil/CalendarCog.

Danh sách giữ 4 StatCard API thật, 7 cột và filter/sort/page; thay cột bắt đầu bằng **Hạn thanh toán**. Trạng thái vẫn suy OPEN+pricing_locked_at NULL (xám)/khác NULL (xanh dương)/CLOSED (xanh lá), không tạo mốc thực tế giả cho legacy. Sidebar CalendarDays; Eye/Pencil/CalendarCog đúng trạng thái; không có khóa/mở khóa giá thủ công. Bắt đầu thu thật chưa thuộc Phase 10 nên chưa hiển thị nút giả hoặc phát sinh nghĩa vụ thanh toán.

**Phiên bản:** 03/12/2026 · **Phạm vi:** React frontend · **Trạng thái:** đặc tả chung; kết quả nghiệm thu từng module theo TIEN_DO.md.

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
- Menu sidebar có chữ không hiện tooltip khi hover/focus, kể cả drawer mobile. Chỉ hiện tooltip tên chức năng khi thu gọn còn icon; giữ aria-label và không dùng HTML title. Chân sidebar không lặp lại thương hiệu; nút 36px dùng PanelLeftClose/PanelLeftOpen, không tooltip hoặc chữ nổi, giữ aria-label/aria-expanded và focus. Căn phải khi mở rộng, giữa khi thu gọn; drawer mobile ẩn chân sidebar.
- Header cao khoảng 64px, trắng, breadcrumb hoặc tiêu đề, avatar chữ, menu hồ sơ/đổi mật khẩu/đăng xuất. Search/notification chỉ hiện nếu có chức năng thực tế.
- Nội dung desktop tận dụng chiều rộng, padding 24–32px, bảng không bị bó trong container hẹp; form đọc dễ có thể giới hạn chiều rộng hợp lý. Mobile padding 16px; card grid tự xuống dòng.
- Sidebar/header cố định trong app shell; một vùng cuộn dọc chính, chiều cao viewport động (`100dvh` với fallback); flex children `min-height:0`, `min-width:0`. Không nested scrollbar, không cuộn ngang toàn app, không cắt nội dung. Bảng rộng được cuộn ngang riêng. Sidebar dài có vùng cuộn riêng khi thực sự cần.
- Modal có focus trap, Esc/close theo quy tắc an toàn, focus trở về nút mở; khóa scroll nền, body modal scroll khi cần, footer/header rõ ràng. Scrollbar mảnh 5–8px tùy trình duyệt, vẫn dễ thao tác.
- Banner kiến trúc hiện đại dùng ở dashboard/login/empty state phù hợp, không lặp banner lớn ở mọi bảng. Asset local SVG hoặc ảnh có quyền dùng; không lấy screenshot UI làm background. Không sử dụng ảnh có dữ liệu nhạy cảm.

## 4. Component dùng chung

### Icon và nút thao tác BlueMoon Modern — 02/12/2026

- Dùng duy nhất `lucide-react` cho icon chức năng. Package được chốt tại **1.86.0** trong package.json/lockfile, đã kiểm tra các named export thực tế; không dùng tên icon suy đoán, emoji hoặc thêm thư viện icon khác. Cách dùng theo [Lucide React](https://lucide.dev/guide/react/getting-started).
- `components/ui/AppIcon.tsx` tập trung ánh xạ tên ngữ nghĩa → Lucide component bằng static imports. Các trang dùng AppIcon, không tự vẽ lại SVG chức năng. ApartmentIcon cũ chỉ là compatibility export sang AppIcon; logo BlueMoon và minh họa kiến trúc dashboard giữ SVG nguyên bản.
- `ActionButton` dùng lại Button, tập trung icon và tone theo tác vụ. `IconButton` dành cho nút chỉ có icon, bắt buộc label, có aria-label và Tooltip chung; không thêm HTML title. Tận dụng RowActions hiện có để căn hàng/gap. Không thêm DropdownMenu khi các thao tác hiện tại đã phù hợp; không xây chức năng mới chỉ để dùng icon.
- Token trong `components/ui/icons.css`: sidebar 20px, button/row action 18px, StatCard 24px, stroke 1.8, nút icon 36×36px, radius 8px, gap 8px, hover/transition 150ms. Có focus outline, disabled giảm độ đậm và không kích hoạt; hỗ trợ reduced motion. Nút có chữ có thể rộng theo nội dung, chiều cao khoảng 36px.
- Tone dùng palette hiện có: primary xanh dương; success xanh lá; warning cam; danger đỏ; neutral xám. Bổ sung đúng hai token permission `#7C3AED`/`#F5F3FF` cho phân quyền theo yêu cầu, không thay primary/logo hoặc bảng màu thương hiệu. Nền tác vụ nhạt, viền nhẹ; hover nhấn bằng viền trong.
- Tooltip dùng Popover top layer, hiện khi hover hoặc focus, định vị theo viewport để không bị table/modal cắt; đặt trong dialog khi có. Escape ẩn tooltip, blur rời tác vụ sẽ đóng; aria-label luôn có trên nút và aria-describedby nối với tooltip đang mở. Tooltip chỉ có tên chức năng. Chặn nghiệp vụ dùng blockedReason mở WarningDialog khi click; disabled chỉ dùng cho trạng thái không cần nhận click như đang xử lý.

| Tác vụ | Icon Lucide | Tone |
|---|---|---|
| Xem chi tiết / Chỉnh sửa | Eye / Pencil | Primary |
| Đổi vai trò, phân quyền | ShieldCheck | Permission |
| Khóa / Mở khóa | LockKeyhole / LockKeyholeOpen | Danger / Success |
| Đặt lại mật khẩu (khi có nghiệp vụ) | KeyRound | Warning |
| Cấp tài khoản / Thêm thành viên | UserRoundPlus | Primary |
| Thành viên chuyển đi | UserRoundMinus | Danger |
| Xóa | Trash2 | Danger |
| Phê duyệt / Từ chối | CircleCheck / CircleX | Success / Danger |
| Hủy yêu cầu | CircleX | Neutral |
| Ngừng sử dụng / Kích hoạt lại | CirclePause / CirclePlay | Warning / Success |
| Lịch sử | History | Neutral |
| Tìm kiếm / Bộ lọc / Xóa bộ lọc | Search / ListFilter / FilterX | Neutral |
| Làm mới / Đăng xuất / Cài đặt | RefreshCw / LogOut / Settings | Neutral |
| QR / Thu tiền mặt / Hóa đơn (module sau) | QrCode / Banknote / Receipt | Primary / Success / Primary |
| Thêm căn hộ | Building2, có thể kết hợp Plus | Primary |
| Thao tác khác / Quay lại / Đóng modal | Ellipsis / ArrowLeft / X | Neutral |

| Mục điều hướng | Icon Lucide |
|---|---|
| Tổng quan / Căn hộ / Hộ gia đình | LayoutDashboard / Building2 / House |
| Nhân khẩu / Yêu cầu nhân khẩu / Đăng ký cư trú | UsersRound / ClipboardList / ContactRound |
| Quản lý tài khoản / Hồ sơ cá nhân | ShieldCheck / UserRound |
| Hóa đơn / Thanh toán / Đóng góp | Receipt / Wallet / HandHeart |
| Thống kê / Cài đặt | ChartNoAxesColumn / Settings |

Chỉ hiển thị mục điều hướng/tác vụ đã có route, nghiệp vụ và quyền tương ứng. Bảng tài khoản ưu tiên IconButton gọn cho Sửa/Đổi vai trò/Khóa hoặc Mở khóa, giữ nguyên mọi điều kiện ẩn/disabled theo role và tình trạng cư trú. Không dùng DoorOpen cho khóa, hủy yêu cầu hoặc chuyển vai trò; DoorOpen chỉ diễn đạt căn hộ trống.

### Quy chuẩn danh sách nhỏ gọn — giai đoạn A/B, 02/12/2026

Hai trang mẫu Căn hộ và Hộ gia đình đã được người dùng cho phép dùng làm chuẩn. Tiếp tục áp dụng cho các danh sách đã triển khai: Nhân khẩu, Tài khoản, Yêu cầu nhân khẩu và Yêu cầu của tôi. Giữ logo, palette và nghiệp vụ hiện có; không tạo trang tài chính/đăng ký cư trú mới khi chưa có module.

- `ListPageLayout` → `PageHeader` → `StatCardGroup` (khi có dữ liệu) → `DataTableCard`: tiêu đề danh sách và tổng bản ghi, `FilterBar`, `Table`, `Pagination`. Không tách card bộ lọc riêng; không lặp eyebrow, banner hoặc mô tả thống kê dưới từng thẻ.
- Dùng lại Button/Input/DropdownSelect/SelectControl/Badge/Table/PageState/StatCard; không tạo hệ thống trạng thái, bảng hoặc loading/empty/error thứ hai. `SearchInput` bổ sung icon tìm kiếm; `RowActions` gom các hành động nghiệp vụ đã có, dùng icon outline hiện có và accessible label.
- Token danh sách nằm tại `components/ui/list-page.css`: khoảng cách section 20px, padding trang desktop 24px/mobile 16px, card padding 16px/radius 12px, input/select 40px, button 36–40px, thao tác dòng 34px; StatCard tối thiểu 100px (mobile 88px), tên và số bên phải icon. H1 30px/mobile 28px, body vẫn 14px. Không scale/zoom hoặc giảm font để ép nội dung.
- Bảng có header cao tối thiểu 42px, dòng tối thiểu 54px (tự tăng khi xuống dòng), padding ô 10px 12px, hover nhẹ; ngày dùng formatter dd/MM/yyyy, dữ liệu thiếu dùng “—”. Caption giữ cho công nghệ hỗ trợ, ẩn trực quan trong vùng bảng có định vị để không gây cuộn document.
- `Pagination.sizeControl` là slot tùy chọn: khoảng bản ghi/tổng bên trái; kích thước trang, trước/số trang/sau bên phải, tự xuống dòng trên màn hình nhỏ. Chỉ hiển thị phân trang khi có kết quả hợp lệ; các trang chưa chuyển vẫn dùng API component cũ.
- Khi API chỉ trả mảng một trang và không có tổng (`/residence-requests` quản trị), dùng `Pagination` với `itemCount`/`hasNext`, không truyền `total`: chỉ hiện khoảng dòng và số trang hiện tại, không dựng tổng hoặc số trang cuối. Giữ nút quay lại khi trang sau rỗng. Không bổ sung lọc/sắp xếp/tìm kiếm khi API và UI hiện có chưa hỗ trợ.
- `StatCard` có thêm tone warning/danger dựa trên token có sẵn, dùng cho yêu cầu chờ duyệt/từ chối; `StatCardGroup` có class dense cho nhóm nhiều chỉ số. Không thêm KPI cho Nhân khẩu/Tài khoản khi không có dữ liệu tổng hợp phù hợp.
- Nhân khẩu dùng toolbar nhiều trường chung, CCCD che trừ bốn số cuối trên bảng; dữ liệu đầy đủ vẫn nằm trong form/chi tiết theo quyền. Yêu cầu quản trị dùng bảng tóm tắt, mở Modal có sẵn để xem nội dung và xử lý PENDING; các điều kiện duyệt/từ chối và payload được giữ nguyên. Yêu cầu cư dân giữ thống kê API, lọc trạng thái, chi tiết và xác nhận hủy.
- CSS kích thước mới chỉ áp dụng bên trong `.ui-list-page`; không thay đổi modal, wizard, dashboard hoặc các danh sách chưa được giao. Chỉ còn CSS riêng cho cột/avatar và chiều rộng tối thiểu theo nghiệp vụ.
- Thống kê căn hộ dùng `/apartments/statistics`. Thống kê hộ dùng `totalElements` của hai truy vấn danh sách `active=true/false`, `size=1`, cùng từ khóa tìm kiếm: gồm tất cả các trang và lịch sử; bộ lọc trạng thái chỉ áp dụng bảng. Không cộng số dòng đang hiển thị hoặc giả lập số 0 khi lỗi.
- Một vùng cuộn nội dung chính; bảng chỉ cuộn ngang riêng khi cần. Tại 1440×900, zoom 100%, tiêu đề, chỉ số, toolbar và các dòng dữ liệu đầu phải nhìn thấy ngay khi mở trang.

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

Loại phí, đợt thu phí, đơn giá, phát hành hóa đơn, chi tiết, phiếu thu, đóng góp dùng cùng pattern bảng/form. Hóa đơn: chỉ số số hóa đơn đã/chưa trả và số tiền phải/đã/chưa thu theo phạm vi kỳ; lọc căn hộ, kỳ, trạng thái; bảng mã, căn, hộ, kỳ, tổng, trạng thái, thao tác. Giữ hóa đơn lịch sử đúng hộ cũ. Phí bắt buộc chỉ dịch vụ và quản lý theo diện tích cho v1.0.

Chi tiết hóa đơn: từng khoản, diện tích/đơn giá tại thời điểm phát hành, tổng, trạng thái, phiếu thu nếu có. Thanh toán đúng 100% một lần. QR: lấy số tiền/mã từ backend, hiển thị QR thật chỉ khi cấu hình hợp lệ, chờ xác nhận thực nhận, không cho đổi số tiền hoặc tự báo PAID. Thu tiền mặt: nhập tiền khách đưa, thiếu không cho xác nhận, thừa hiển thị tiền trả lại, phiếu thu đúng tổng hóa đơn. Không tạo thu trùng khi online/offline đồng thời. Đóng góp tự nguyện là luồng riêng, cho nhập số tiền và nhiều lần theo nghiệp vụ; không biến thành hóa đơn bắt buộc. Không tự mở rộng hoàn tiền/hủy hóa đơn/provider.

## 6. Giao diện RESIDENT — `06-resident.png`

Cùng design system, navigation chỉ chức năng có quyền. Tổng quan: căn hộ của mình, chủ hộ, số người, hóa đơn chưa trả/tổng tiền, yêu cầu chờ, đóng góp đang mở và thao tác nhanh có route. Không dùng dashboard toàn chung cư.

Hộ gia đình: thông tin căn hộ/chủ hộ/ngày vào/số người; danh sách đầy đủ thành viên chính thức ngay sau tiếp nhận; yêu cầu chờ duyệt riêng, không tính vào tổng. Thêm thành viên là gửi yêu cầu sau tiếp nhận; CCCD bắt buộc, điện thoại tùy chọn; không chọn hộ khác, không chọn HEAD. Xem chi tiết, sửa trực tiếp số điện thoại mọi thành viên trong hộ; email chỉ sửa tại hồ sơ tài khoản; thay đổi quan trọng gửi duyệt. CCCD che bớt ở danh sách, chỉ xem theo quyền. Yêu cầu của tôi có lọc, chi tiết, lý do từ chối, hủy PENDING. Hóa đơn và lịch sử thanh toán chỉ của hộ mình, thanh toán theo mục 5.7; đóng góp riêng. Không cấp tài khoản cho từng thành viên.

## 7. Trang khác và kiểm thử

Đồng bộ login, profile, đổi mật khẩu, quản lý tài khoản, thống kê, các route cư trú, 403/404, modal, form và empty state hiện có. Không xây nút/route giả để đủ mockup. Không thêm dark mode trong phạm vi này trừ khi đã có và cần duy trì.

Nghiệm thu: đúng nghiệp vụ/role; dữ liệu API thật; không nested scroll; responsive, tiếng Việt, keyboard/focus; loading/empty/error; không lỗi console nghiêm trọng; build/lint/test theo scripts thực tế. Kiểm tra ảnh chụp browser nếu môi trường cho phép, ghi rõ trường hợp không chạy được. So sánh với ảnh mẫu để đánh giá bố cục chứ không sao chép tuyệt đối. Sửa trong phạm vi giai đoạn, cập nhật kế hoạch, dừng để người dùng duyệt trước đợt tiếp theo.

## Ưu tiên tài liệu hiện có trong repository

Không tạo bản sao hay ghi đè đặc tả nghiệp vụ. Đọc `BlueMoon_v1.0_Codex_Spec.md` và `TIEN_DO.md` tại vị trí thực tế trong repository; nếu phần cũ mâu thuẫn với cập nhật nghiệp vụ ngày 02/12/2026, ưu tiên cập nhật mới đã chốt và báo điểm xung đột. `UI_IMPLEMENTATION_PLAN.md` chỉ mô tả phạm vi/thứ tự redesign; mọi trạng thái, nhật ký và blocker ghi ở `TIEN_DO.md` hiện có. Không tạo bảng theo dõi tiến độ song song. Giữ nguyên API, quyền xem hóa đơn theo tài khoản chịu trách nhiệm, lịch thu phí và các nghiệp vụ đã chốt.


### Tooltip và thao tác dạng icon


Trang danh mục khoản phí `/fee-types` chỉ hiện với ADMIN/STAFF. Dùng PageHeader, DataTableCard, FilterBar, Table (DataTable hiện có), Badge (StatusBadge hiện có), RowActions, IconButton và Pagination; không tạo component bảng/badge tương đương. Sáu cột: mã, tên, mô tả, đơn vị đ/m²/tháng, trạng thái, thao tác. Dữ liệu/tổng dòng lấy từ API; mã SERVICE/MANAGEMENT là hai lựa chọn nghiệp vụ, không phải bản ghi mẫu. Không có đơn giá ở bảng hoặc form. Eye đọc lại chi tiết từ API; Pencil mở Modal form; CirclePause/CirclePlay mở ConfirmDialog. Lỗi validation hoặc nghiệp vụ hiển thị trong form/hộp thoại, không nằm trong tooltip.

`Toast` dùng chung tại components/ui/Toast.tsx cho thông báo thành công: role status/aria-live polite, có nút đóng với aria-label/Tooltip, không tự biến mất trước khi người dùng đọc. Nền surface, viền trái success, màu chữ text, radius 12px; đặt cố định góc phải dưới, không gây tràn viewport mobile. Không tạo toast riêng cho từng trang.

- Dùng `IconButton` và `Tooltip` chung; không thêm HTML `title` hay tooltip riêng. Tooltip chỉ ghi tên chức năng, không chứa tên, ID hoặc lý do chặn. Giữ `aria-label`.
- Tooltip nền `#0F172A`, chữ trắng 12px, bo góc 8px, padding 6px 10px; delay 250ms, chuyển opacity 120ms (tôn trọng reduced motion). Ưu tiên phía trên, dùng portal và popover để tránh overflow; hỗ trợ hover, focus và Escape.
- Thao tác hợp lệ mở form hoặc ConfirmDialog. Chặn nghiệp vụ dùng `blockedReason` trên ActionButton/IconButton: nút vẫn nhận click và keyboard, có `aria-disabled`, mở WarningDialog chung và không gọi handler thay đổi dữ liệu. Không dùng `disabled` cho trường hợp này; disabled chỉ dùng khi đang xử lý hoặc điều khiển không cần giải thích.
- Không có quyền: ẩn thao tác theo phạm vi phân quyền hiện hành. Backend luôn kiểm tra lại quyền và nghiệp vụ, kể cả trạng thái thay đổi sau khi tải trang. Không suy luận ADMIN cuối cùng từ một trang kết quả có phân trang/lọc; dùng kiểm tra có thẩm quyền ở backend.

### Danh sách và chi tiết nhân khẩu

- Danh sách dùng `ListPageLayout`, `DataTableCard` (đơn vị `countLabel`), `StatCardGroup`, `StatCard`, `RowActions`, `IconButton` và phân trang chung. `IconButton` hỗ trợ `to` để giữ liên kết điều hướng; `tooltipLabel` chỉ dùng tên chức năng khi cần rõ ngữ cảnh.
- `StatCard` có thể nhận `onClick` và `selected`: dùng nút phủ trong thẻ, hỗ trợ bàn phím và `aria-pressed`. Lọc bằng tham số có sẵn, về trang đầu và giữ các bộ lọc khác. Thống kê lấy tổng toàn bộ từ API, không đếm số dòng của trang hiện tại; khi lỗi không hiển thị số 0 giả.
- Danh sách nhân khẩu có tám cột, avatar chữ cái, không chứa CCCD; tìm kiếm CCCD vẫn hoạt động. Bộ lọc hộ, gồm hộ lịch sử, nằm trong phần nâng cao. Không hiển thị hướng dẫn cuộn ngang cố định theo độ rộng màn hình.
- Chi tiết có breadcrumb, liên kết quay về giữ bộ lọc, ba tab hỗ trợ phím mũi tên/Home/End. Hiển thị CCCD đầy đủ trong phạm vi ADMIN/STAFF như API hiện có. Tái sử dụng form sửa/rời hộ và lịch sử đã triển khai; tab đăng ký cư trú chỉ thông báo chưa hỗ trợ cho đến khi hoàn thành nghiệp vụ Phase 8. Không suy diễn thường trú/tạm trú/tạm vắng từ trường `active`.
