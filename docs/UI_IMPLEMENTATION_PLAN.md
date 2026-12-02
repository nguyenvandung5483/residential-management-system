# BlueMoon Modern — Kế hoạch triển khai theo giai đoạn

Căn cứ kế hoạch: khảo sát mã nguồn ngày **02/12/2026**, chỉ thực hiện giai đoạn 0. Kết quả, trạng thái duyệt và blocker nằm tại mục **BlueMoon Modern — UI-0** trong [TIEN_DO.md](../TIEN_DO.md). Chưa thực hiện redesign. Các đường dẫn dưới đây tính từ gốc repository; file mới chỉ là đề xuất cho đợt được duyệt.

## Căn cứ từ frontend thực tế

- React 19.3.1, React Router 7.18.5, TypeScript 5.9.3 strict, Vite 8.3.8; npm với `frontend/package-lock.json`. Chưa có Tailwind, UI kit, thư viện icon hoặc biểu đồ. CSS thuần tại `frontend/src/styles/global.css`, wizard có `frontend/src/features/households/components/intake.css`. Giữ stack và lockfile; không cài package trong giai đoạn 0.
- CSS hiện dùng Segoe UI, nhiều màu/kích thước viết trực tiếp, sidebar tối; cần tập trung token và chuyển sidebar sáng. Đề xuất font hệ thống trước, chỉ thêm Be Vietnam Pro local khi có asset/giấy phép; dùng SVG outline hiện có, không cần thêm Lucide/Radix/shadcn chỉ để khởi động redesign.
- Có sẵn Button, Input, Badge, Table, Pagination, PageState, Modal/ConfirmDialog/ModalForm, scrollLock, WorkspacePage trong `frontend/src/components/ui/`. Modal dùng native dialog, phục hồi focus và khóa nền; cần kiểm tra hồi quy thay vì thay hệ thống modal. Table chưa có sorting dùng chung; select/date hiện dùng phần tử native.
- `AppLayout.tsx` đã có một `.app-scroll`, grid viewport động, menu mobile và sidebar thu gọn; `WorkspacePage` dùng portal thay nội dung khi mở wizard, giữ nháp và khôi phục cuộn. Giai đoạn 2 bảo toàn cơ chế này, chỉ đổi trình bày và cải thiện khả năng truy cập sau kiểm tra.
- `frontend/src/lib/api.ts` dùng `/api` hoặc VITE_API_BASE_URL, cookie `credentials: include`, ApiError/fieldErrors và sự kiện hết phiên. AuthProvider lấy CSRF trước thao tác ghi; không thay transport, session hoặc auth guard trong redesign. Vite proxy mặc định backend 8080, dev frontend 5173.
- Các trang danh sách căn/hộ/nhân khẩu dùng DTO phân trang `items/page/size/totalElements/totalPages`; ID và diện tích là chuỗi trong type frontend. Không ép ID hoặc tiền qua Number để hiển thị. `active`, `occupied`, `occupancyStatus`, `representative` là dữ liệu DTO, không suy ra rằng phải thêm cột DB.

### Route và quyền cần giữ

Nguồn: `frontend/src/app/App.tsx`, `ProtectedRoute.tsx`, `layouts/Sidebar.tsx`; backend vẫn quyết định quyền dữ liệu.

| Route | Quyền/đích hiện tại |
|---|---|
| `/`, `/login`, `/403`, fallback 404 | Trang health công khai; login qua GuestRoute; trang trạng thái |
| `/dashboard`, `/profile` | Mọi tài khoản đã đăng nhập; dashboard hiện chỉ có thông tin tài khoản |
| `/apartments`, `/apartments/:id` | ADMIN/STAFF/RESIDENT; cư dân chỉ dữ liệu căn của mình, không nút quản lý |
| `/households`, `/households/:id`, `/residents` | ADMIN/STAFF |
| `/residence-requests` | ADMIN/STAFF xét duyệt; RESIDENT chuyển `/my-requests` hoặc `/my-household` theo query cũ |
| `/my-household`, `/my-requests` | RESIDENT |
| `/users` | ADMIN/STAFF; STAFF quản lý trong phạm vi cư dân, không đổi thành ADMIN-only |
| `/dev/ui` | Chỉ DEV và ADMIN; tái sử dụng preview này cho giai đoạn 1 |

Chưa có route hóa đơn, đóng góp, báo cáo, đăng ký cư trú hay route tiếp nhận độc lập. Wizard được mở từ hộ gia đình hoặc chi tiết căn trống; giữ URL/query hiện có.

### Dữ liệu và API phục vụ thiết kế

| Phần | Hợp đồng đang dùng, tiền tố `/api` | Hệ quả thiết kế |
|---|---|---|
| Căn hộ | GET `/apartments`, `/apartments/statistics`, `/{id}`, `/{id}/residence-history`, `/{id}/events`; POST/PUT căn hộ | Ba KPI toàn bộ đã có; không lấy tổng trang hiện tại làm KPI |
| Hộ/nhân khẩu | GET `/households`, `/{id}`, `/households/me`, `/residents`, `/{id}` và events; PUT hộ/nhân khẩu, PUT representative, POST move-out | Có detail, thành viên, lịch sử trước/sau; household list chưa có API bộ KPI như ảnh 03 |
| Tiếp nhận | GET `/household-intake/apartment-candidates`; POST `/household-intake/validate?step=0\|1\|2`; POST `/household-intake` | Đã có members, validation từng bước và transaction; restyle wizard có sẵn, không xây lại bằng nhiều API tạo người |
| Yêu cầu | GET `/residence-requests?page=`, `/mine`, `/members/{id}`; POST yêu cầu UPDATE hoặc `/add-member`; PUT `/{id}/review`, `/{id}/cancel` | List quản trị trả mảng 20 dòng, không tổng/status filter/ngữ cảnh đầy đủ; phần detail ảnh 04 cần xử lý phụ thuộc riêng |
| Liên hệ/hồ sơ | PUT `/household-contacts/members/{id}/phone`; GET/PUT `/users/me`; auth/change-password, users management | Điện thoại sửa trực tiếp, email ở tài khoản, thông tin nhân khẩu khác gửi duyệt |
| Tài chính/đăng ký/báo cáo | Chưa có controller/DTO thực thi trong các thư mục module tương ứng | Không tạo menu/route giả hoặc số liệu 0 thay cho dữ liệu chưa tồn tại |

## Phạm vi file cho từng đợt sau khi được duyệt

Các đường dẫn viết gọn dưới đây đều dưới `frontend/src/`. Không đổi API/DB để hoàn thiện hình mẫu. Các phụ thuộc UI-B01…UI-B06 được quản lý duy nhất ở TIEN_DO.md.

| Đợt | File hiện có dự kiến tác động | Phạm vi khả thi và điều kiện |
|---|---|---|
| 1 | `styles/global.css`, `components/ui/{Button,Input,Badge,Table,Pagination,PageState,Modal}.tsx`, `features/dev/UiPreviewPage.tsx` | Token; trạng thái/focus; bổ sung variant và wrapper cần dùng. Có thể thêm `components/ui/PageHeader.tsx`, `StatCard.tsx`, `SectionCard.tsx`, `FormField.tsx`, `FilterBar.tsx` khi có nơi sử dụng; chưa cần thư viện chart/toast/date picker mới |
| 2 | `layouts/{AppLayout,Sidebar,Header}.tsx`, `styles/global.css`, `app/pageTitle.ts`; tham chiếu `components/ui/{WorkspacePage,scrollLock}` | Sidebar sáng, logo SVG nội bộ, header/nhóm menu đúng quyền; không thêm search/notification giả. Bảo toàn scroll và portal |
| 3 | `features/dashboard/DashboardPage.tsx`, `styles/global.css`, component dùng chung từ đợt 1 | Dashboard ADMIN/STAFF bước đầu: KPI căn hộ từ statistics và liên kết route thật. Bento tài chính/biến động/KPI chưa có nguồn tổng hợp chỉ làm sau UI-B01; duyệt phong cách trên phần dữ liệu thật |
| 4A | `features/apartments/pages/{ApartmentsPage,ApartmentDetailPage}.tsx`, `components/{ApartmentForm,ApartmentIcon}.tsx` trong feature này | Restyle list/filter/detail/modal; giữ query và hai thao tác dòng; RESIDENT chỉ đọc căn mình |
| 4B | `features/households/pages/{HouseholdsPage,HouseholdDetailPage}.tsx`, `components/{HouseholdEditModal,ChangeRepresentativeModal,HouseholdMoveOutModal,ResidenceEventsSection}.tsx` | Restyle hộ và lifecycle đã có. Không thêm bộ lọc ngày/số người hoặc tổng KPI chưa có hợp đồng; tài chính/đăng ký trong chi tiết chờ module tương ứng |
| 4C | `features/households/components/{HouseholdCreateModal.tsx,intake.css}`, `features/households/intakeValidation.ts` (chỉ khi cần tích hợp hiển thị lỗi) | Giữ logic/payload/validation, bốn bước và một HEAD. Không coi tiếp nhận nhiều người là phần thiếu; giữ giới hạn tái tiếp nhận V16 |
| 5A | `features/residents/pages/ResidentsPage.tsx`, `components/{ResidentFormModal,ResidentMoveOutModal}.tsx`, `features/households/components/ResidenceEventsSection.tsx` | Redesign nhân khẩu/lịch sử, che CCCD danh sách. Đăng ký cư trú chờ UI-B02; không triển khai từ enum event đơn thuần |
| 5B | `features/residents/pages/ResidenceRequestsPage.tsx`, `features/residents/ownRequests.ts`, `components/OwnRequestDetails.tsx` nếu tái dùng được | List/detail trên dữ liệu đang trả; đủ ngữ cảnh/trước-sau/lọc server chờ UI-B03. Không dùng dữ liệu hiện tại giả làm snapshot lúc gửi |
| 6A/6B/6C | Chưa có feature frontend để sửa; vị trí mới đề xuất `features/fees/`, `features/invoices/`, `features/contributions/` | Chỉ chốt tên file sau task nghiệp vụ Phase 9–15 cung cấp DTO/quyền/lỗi. Ảnh 05 chưa thể tích hợp; QR thêm phụ thuộc provider |
| 7A | `features/dashboard/DashboardPage.tsx`, `features/households/pages/OwnHouseholdPage.tsx`, `features/residents/pages/MyRequestsPage.tsx`, `components/{OwnMemberModal,OwnRequestDetails}.tsx`, `features/residents/ownRequests.ts` | Dữ liệu hộ/me, pending và phone đã có; giữ pending riêng, ownership và query cũ; tài chính cư dân chờ UI-B01 |
| 7B | Chưa có feature tài chính cư dân; sau khi có module dùng chung ở 6B/6C mới chốt file | Chờ API/kiểm thử quyền theo tài khoản chịu trách nhiệm, không dùng householdId hiện tại cấp quyền hóa đơn cũ |
| 7C | `features/auth/{pages/LoginPage,components/LoginForm}.tsx`, `features/profile/{pages/ProfilePage,components/ChangePasswordForm}.tsx`, `features/users/{pages/UsersPage,components/UserEditor}.tsx`, `app/{App,StatusPage}.tsx` | Restyle cả trang `/` và 403/404. Thống kê chưa có module chờ task riêng; bảo toàn STAFF quản lý cư dân |
| 7D | `tests/layout-browser.mjs`, `tests/intake-browser.{html,tsx}`, `tests/{format,intake-validation}.test.ts` dưới `frontend/`; CSS/component phát sinh lỗi | Hồi quy các route có thật/3 role và state lỗi. Không viết test chỉ kiểm tra class/màu; kiểm tra hành vi scroll/focus/payload/không submit trùng |

### Cách chia phạm vi để nghiệm thu

Giữ thứ tự 1 → 2 → 3 (duyệt phong cách) → 4A/4B/4C → phần nhân khẩu 5A → phần khả thi 5B → 7A/7C. Những phần phụ thuộc backend ở 3, 4B, 5A, 5B và toàn bộ 6A–6C/7B chỉ lên lịch khi task nghiệp vụ tương ứng đã được giao, cung cấp API và được kiểm chứng; không tự bỏ qua gate để tuyên bố xong toàn đợt. QA chạy cho mỗi phần khả thi, 7D toàn hệ thống sau khi các phụ thuộc được giải quyết. Mỗi đợt đều dừng duyệt riêng.

Baseline và lệnh đã chạy nằm tại TIEN_DO.md/UI-0. Các đợt triển khai dùng Node portable 22.23.5, không dùng Node 20.17 trên PATH. Chạy build, test:format, test:intake; repository không có script lint hoặc test tổng. Browser harness có sẵn cần Vite và Chrome debug 9334, fixture khác dữ liệu thật. QA bổ sung 1366×768, 1920×1080, 768px, 390px, zoom thật 125–150%, keyboard/focus, loading/empty/error và modal lồng nhau; không coi kết quả browser lịch sử là kiểm thử mới.

### Cách dùng mười ảnh tham chiếu

Ảnh 01–06: lấy sidebar sáng, card sáng, bảng rõ và nhịp spacing; không lặp banner lớn trên các trang bảng. Ảnh 07–10: chỉ lấy bố cục bước/form/xác nhận, đổi sidebar tối và màu cũ sang token Modern. Không sao chép search toàn cục, chuông thông báo, Settings/phân quyền động, báo cáo hoặc xuất Excel khi chưa có chức năng. Phí gửi xe trong 01/05 ngoài v1.0; không suy ra hạn thanh toán từ ảnh. Ảnh 03 có tổng 456/đang ở 456/đã đi 128 không đồng nhất: định nghĩa phạm vi trước khi hiển thị. Ảnh 06 hiện CCCD đầy đủ ở bảng: che bớt theo UI spec, xem đầy đủ trong chi tiết có quyền. Các ảnh wizard có số người khác nhau là các ví dụ riêng, không phải dữ liệu để gán mặc định.

## Nguyên tắc làm việc

Đọc `UI_DESIGN_SPEC.md`, `BlueMoon_v1.0_Codex_Spec.md` và `TIEN_DO.md` tại đường dẫn hiện có trong repo, ảnh liên quan và hướng dẫn repository (AGENTS.md nếu có). Chỉ làm giai đoạn được giao. Giữ nghiệp vụ, dữ liệu và API; không chạy migration/reset DB. Nếu backend chưa đáp ứng đặc tả mới thì ghi blocker và đề xuất task riêng, không tự sửa trong đợt UI. Không ghi đè thay đổi đang làm của người dùng. Trước khi sửa kiểm tra git status; người dùng tự duyệt và commit mỗi đợt, không tự commit/push nếu chưa được yêu cầu.

## Danh mục giai đoạn UI (không phải bảng tiến độ)

| Giai đoạn | Phạm vi |
|---|---|
| 0 | Audit, lập kế hoạch theo repository |
| 1 | Design tokens, component nền tảng |
| 2 | App shell, sidebar/header, scroll/responsive |
| 3 | Dashboard ADMIN/STAFF, duyệt phong cách |
| 4A | Danh sách, chi tiết, sửa/thêm căn hộ |
| 4B | Hộ gia đình và chi tiết hộ |
| 4C | Wizard tiếp nhận hộ |
| 5A | Nhân khẩu, đăng ký cư trú |
| 5B | Danh sách và chi tiết xét duyệt |
| 6A | Loại phí, kỳ thu, phát hành hóa đơn |
| 6B | Hóa đơn, phiếu thu, QR/tiền mặt |
| 6C | Đóng góp tự nguyện |
| 7A | Tổng quan và hộ gia đình RESIDENT, yêu cầu của tôi |
| 7B | Hóa đơn, lịch sử thanh toán, đóng góp RESIDENT |
| 7C | Login, hồ sơ, tài khoản, lỗi, thống kê còn lại |
| 7D | QA toàn hệ thống và hoàn thiện |

Trạng thái: TODO / IN_PROGRESS / BLOCKED / READY_FOR_REVIEW / DONE. DONE chỉ sau kiểm tra và người dùng chấp nhận; không tự động chuyển giai đoạn. Có thể chia nhỏ hơn nếu phạm vi thực tế lớn.

## 0 — Audit

Không chỉnh code ứng dụng. Xác định stack, package manager, CSS/theme, route và role, layout/scroll, component, API/DTO, test/build/lint scripts và dữ liệu/môi trường kiểm thử. Liệt kê file thật cần sửa ở mỗi đợt; tìm sai lệch nghiệp vụ (đặc biệt tiếp nhận nhiều thành viên, CCCD, quyền cập nhật điện thoại). Xác định baseline build/test nếu an toàn; không cài package hoặc chạy migration không cần. Cập nhật phạm vi kế hoạch tại đây và ghi blocker vào TIEN_DO.md. **Gate:** kế hoạch phù hợp repo, không có thay đổi code.

## 1 — Nền tảng UI

Token, font, spacing, typography; button, field/input/select, badge, card, modal, table, pagination, empty/loading/error/toast theo nhu cầu; tái dùng hiện có. Không redesign các trang nghiệp vụ. Có thể dùng màn hình dev/preview nội bộ nếu stack hỗ trợ, không thêm route production giả. **Gate:** component states, focus, tiếng Việt, build; không ảnh hưởng nghiệp vụ.

## 2 — App shell

Sidebar sáng, logo, header, menu role, responsive drawer/collapse, scroll chính, modal và bảng rộng; giữ URL và auth guard. **Gate:** ADMIN/STAFF/RESIDENT điều hướng đúng; không nested scroll ở desktop/mobile/zoom; không mất chức năng.

## 3 — Dashboard

Theo ảnh 01; banner nhỏ, KPI, biểu đồ/danh sách dựa trên API thực tế. Không tự thêm dữ liệu giả. **Gate:** người dùng duyệt phong cách trước khi nhân rộng; kiểm tra loading/empty/error và logic số liệu.

## 4A — Căn hộ

Theo ảnh 02. List + filter/pagination; hai thao tác Chi tiết/Chỉnh sửa; thêm căn hộ; chi tiết hiện hộ hiện tại/lịch sử; tiếp nhận hộ từ căn trống. **Gate:** căn trống/có hộ, form validation, lưu và tải lại, route đúng; không thêm cột trạng thái.

## 4B — Hộ gia đình

Theo ảnh 03. Danh sách, bộ lọc, chi tiết, thành viên, đăng ký/lịch sử, đường dẫn tài chính. Nút đổi chủ hộ/kết thúc cư trú có xác nhận, đúng quyền. **Gate:** hộ đang ở/đã đi, truy cập lịch sử, không lộ dữ liệu sang hộ khác.

## 4C — Wizard tiếp nhận

Ảnh 07–10, form nhiều bước với CCCD bắt buộc/phone tùy chọn, một HEAD và một user, giữ bản nháp, xác nhận toàn bộ, không tự tạo yêu cầu. **Gate:** hộ một người/nhiều người, trùng CCCD, căn đã có hộ, validation/rollback theo API thực tế. Nếu backend chỉ tạo chủ hộ, ghi blocker và dừng phần tích hợp; không giả lập nhiều API rời.

## 5A — Nhân khẩu và đăng ký cư trú

Danh sách/chi tiết, dữ liệu giấy tờ bảo mật, đăng ký thường trú/tạm trú/tạm vắng tách biệt, các form nghiệp vụ hiện có. **Gate:** lọc, tra cứu, quyền, trường hợp thường trú và tạm vắng đồng thời, ngày hợp lệ.

## 5B — Yêu cầu nhân khẩu

Ảnh 04. List + detail, ngữ cảnh căn/chủ hộ/người gửi, trước/sau cho UPDATE, lý do từ chối, chỉ PENDING có nút xử lý. **Gate:** approve/reject/cancel theo quyền, xử lý trùng/stale, không sửa dữ liệu trước duyệt.

## 6A — Thiết lập thu phí

Loại phí, kỳ, đơn giá, phát hành; giữ quy tắc diện tích, kỳ và snapshot. **Gate:** không phát hành trùng, phí đúng, khóa giá theo nghiệp vụ; không thêm phí v2.0.

## 6B — Hóa đơn, phiếu thu, thanh toán

Ảnh 05. Bảng, lọc, chi tiết, QR xác minh, tiền mặt đủ/thừa/thiếu, phiếu thu và lịch sử. **Gate:** đúng 100%, không thanh toán từng phần, không tự báo PAID, chống trùng theo backend. Provider thiếu cấu hình thì ghi blocker, không dùng tiền thật để test.

## 6C — Đóng góp

Các đợt đóng góp, thu và thống kê theo nghiệp vụ hiện tại. **Gate:** tự nguyện, nhiều lần, không công nợ; không tự thêm QR nếu chưa chốt.

## 7A — Cư dân: tổng quan, gia đình, yêu cầu

Ảnh 06. Hiển thị đúng hộ, danh sách thành viên chính thức, số điện thoại sửa trực tiếp, email tài khoản, các thay đổi khác gửi duyệt; theo dõi/hủy yêu cầu. **Gate:** role/ownership, pending không tính nhân khẩu, không lộ hộ khác.

## 7B — Cư dân: tài chính

Hóa đơn, QR, lịch sử, đóng góp trong phạm vi hộ. **Gate:** số tiền cố định, trạng thái thật, không truy cập hóa đơn hộ cũ/khác, lỗi QR xử lý rõ.

## 7C — Các trang còn lại

Login, profile, đổi mật khẩu, tài khoản, thống kê, 403/404 và modal còn lại. **Gate:** route thật, đúng role, nhất quán token; không sót giao diện cũ ở phạm vi được kiểm tra.

## 7D — QA và hoàn thiện

Build/lint/test theo repo; regression route và role; desktop 1366×768/1920×1080, tablet/mobile, zoom; focus/keyboard, scroll, tiếng Việt; loading/empty/error; form validation/submit trùng; bảng và modal. Chụp browser nếu có. Không tuyên bố đã chạy nếu môi trường không hỗ trợ; ghi lệnh, kết quả, blockers. So sánh với baseline; chỉ sửa lỗi nằm trong UI, không tự mở rộng nghiệp vụ.

## Mẫu nhật ký (ghi trong TIEN_DO.md sau mỗi đợt)

### Giai đoạn: [ID] — [ngày]
- Trạng thái: TODO
- Phạm vi thực tế:
- File đã sửa / lý do:
- Quyết định kỹ thuật / thư viện:
- Kiểm tra thực tế (lệnh → kết quả):
- Màn hình đã kiểm tra / ảnh chụp:
- Sai lệch nghiệp vụ hoặc API cần xử lý riêng:
- Blocker / phần chưa chạy được:
- Việc cần người dùng duyệt:

## Quy tắc ghi blocker (tại TIEN_DO.md)

Blocker sau khảo sát giai đoạn 0 được ghi tại TIEN_DO.md/UI-0. Khi phát hiện vấn đề mới, ghi mã, mô tả, bằng chứng (file/route/API), mức ảnh hưởng, phương án đề xuất và giai đoạn bị chặn tại đó. Không chuyển blocker thành tính năng giả.

## Ưu tiên tài liệu hiện có trong repository

Không tạo bản sao hay ghi đè đặc tả nghiệp vụ. Đọc `BlueMoon_v1.0_Codex_Spec.md` và `TIEN_DO.md` tại vị trí thực tế trong repository; nếu phần cũ mâu thuẫn với cập nhật nghiệp vụ ngày 02/12/2026, ưu tiên cập nhật mới đã chốt và báo điểm xung đột. `UI_IMPLEMENTATION_PLAN.md` chỉ mô tả phạm vi/thứ tự redesign; mọi trạng thái, nhật ký và blocker ghi ở `TIEN_DO.md` hiện có. Không tạo bảng theo dõi tiến độ song song. Giữ nguyên API, quyền xem hóa đơn theo tài khoản chịu trách nhiệm, lịch thu phí và các nghiệp vụ đã chốt.
