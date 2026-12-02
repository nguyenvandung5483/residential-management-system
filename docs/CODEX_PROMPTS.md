# BlueMoon Modern — Prompt theo từng giai đoạn

Chỉ sao chép một prompt mỗi lần. Sau khi kiểm tra giao diện và kết quả test, người dùng mới chuyển sang giai đoạn tiếp theo. Không cần gửi lại toàn bộ đặc tả dài.

## Prompt 0 — Bắt đầu (gửi trước tiên)

```text
Đóng vai Senior UI/UX Designer và Senior Frontend Developer của BlueMoon.
Đọc docs/UI_DESIGN_SPEC.md, BlueMoon_v1.0_Codex_Spec.md và TIEN_DO.md tại đường dẫn hiện có trong repo,
docs/UI_IMPLEMENTATION_PLAN.md và ảnh trong docs/ui-references/.
Thực hiện duy nhất giai đoạn 0: audit frontend và lập kế hoạch theo repo thực tế.
Xác định stack, route, role, component, API, các file cần sửa, baseline test/build,
các sai lệch nghiệp vụ và blocker. Cập nhật phạm vi UI_IMPLEMENTATION_PLAN.md; ghi tiến độ và blocker vào TIEN_DO.md.
Chưa sửa code ứng dụng, chưa redesign, không chạy migration hoặc thay backend.
Báo cáo kết quả và dừng để tôi duyệt kế hoạch.
```

## Prompt dùng chung — Gửi khi bắt đầu một giai đoạn mới

Thay `[ID]` bằng mã trong bảng dưới. Có thể dùng prompt này trong phiên Codex mới.

```text
Đọc docs/UI_DESIGN_SPEC.md, BlueMoon_v1.0_Codex_Spec.md và TIEN_DO.md tại đường dẫn hiện có trong repo,
docs/UI_IMPLEMENTATION_PLAN.md và ảnh tham chiếu liên quan.
Đọc nhật ký giai đoạn trước và kiểm tra git status.
Thực hiện trực tiếp trên mã nguồn DUY NHẤT giai đoạn [ID] trong kế hoạch.
Giữ nguyên nghiệp vụ, phân quyền, database, API và dữ liệu hiện có;
không tự mở rộng phạm vi, không giả lập dữ liệu hoặc chức năng chưa có.
Nếu phát hiện thiếu API hoặc sai lệch nghiệp vụ, ghi blocker thay vì tự sửa backend.
Tận dụng component dùng chung và tuân thủ design system BlueMoon Modern.
Chạy build/lint/test phù hợp và kiểm tra giao diện thực tế nếu có thể.
Cập nhật nhật ký, trạng thái và blocker trong TIEN_DO.md;
báo cáo file đã sửa, kết quả thực tế, ảnh chụp nếu có, phần chưa kiểm tra.
Dừng sau giai đoạn này; không tự chuyển giai đoạn hoặc commit/push.
```

## Mã giai đoạn và trọng tâm cần nhắc thêm

| ID | Nội dung gửi kèm prompt dùng chung |
|---|---|
| 1 | Chỉ xây design tokens và UI component dùng chung. Chưa redesign trang nghiệp vụ. |
| 2 | Chỉ làm app shell, sidebar/header, responsive, một scrollbar chính; giữ route/role. |
| 3 | Redesign dashboard ADMIN/STAFF theo ảnh 01. Dừng để tôi duyệt phong cách. |
| 4A | Căn hộ theo ảnh 02, mỗi dòng chỉ Chi tiết và Chỉnh sửa; tiếp nhận hộ ở chi tiết căn trống. |
| 4B | Hộ gia đình theo ảnh 03; chi tiết hộ, lịch sử, thành viên, đúng quyền. |
| 4C | Wizard theo ảnh 07–10, tiếp nhận toàn bộ người, CCCD bắt buộc, phone tùy chọn; không giả lập transaction. |
| 5A | Nhân khẩu, thường trú/tạm trú/tạm vắng, bảo mật CCCD. |
| 5B | Xét duyệt theo ảnh 04, có căn hộ/chủ hộ/người gửi, trước/sau, lý do từ chối. |
| 6A | Loại phí, kỳ thu, đơn giá, phát hành hóa đơn. |
| 6B | Hóa đơn theo ảnh 05, phiếu thu, QR/tiền mặt; chỉ thanh toán 100% một lần. |
| 6C | Đóng góp tự nguyện, không biến thành phí bắt buộc. |
| 7A | Tổng quan/hộ gia đình/yêu cầu của cư dân theo ảnh 06; sửa trực tiếp số điện thoại đúng quyền. |
| 7B | Hóa đơn, lịch sử thanh toán, đóng góp của cư dân. |
| 7C | Login, hồ sơ, quản lý tài khoản, thống kê, 403/404 và trang còn lại. |
| 7D | QA toàn hệ thống; không thêm tính năng mới, báo cáo kiểm thử thật. |

## Prompt sửa giao diện sau khi xem thực tế

```text
Đọc UI_DESIGN_SPEC.md. Chỉ sửa các vấn đề sau trong giai đoạn đang duyệt:
[Đính kèm ảnh chụp và mô tả lỗi cụ thể]
Giữ nguyên nghiệp vụ, layout/token/component đã duyệt. Không redesign lại các trang khác.
Kiểm tra lại màn hình bị lỗi và các component liên quan. Báo kết quả, dừng.
```

## Cách quản lý phiên làm việc

- Có thể mở phiên mới sau một giai đoạn lớn; dùng tài liệu và nhật ký để chuyển giao context.
- Nếu cần nhánh Git riêng: `git switch -c feature/bluemoon-modern-ui` (chỉ khi đã kiểm tra các thay đổi đang làm).
- Chạy web, xem giao diện, kiểm tra thao tác thực tế rồi commit khi hài lòng. Nếu chưa ổn, dùng prompt sửa lỗi thay vì tiếp tục.

## Ưu tiên tài liệu hiện có trong repository

Không tạo bản sao hay ghi đè đặc tả nghiệp vụ. Đọc `BlueMoon_v1.0_Codex_Spec.md` và `TIEN_DO.md` tại vị trí thực tế trong repository; nếu phần cũ mâu thuẫn với cập nhật nghiệp vụ ngày 02/12/2026, ưu tiên cập nhật mới đã chốt và báo điểm xung đột. `UI_IMPLEMENTATION_PLAN.md` chỉ mô tả phạm vi/thứ tự redesign; mọi trạng thái, nhật ký và blocker ghi ở `TIEN_DO.md` hiện có. Không tạo bảng theo dõi tiến độ song song. Giữ nguyên API, quyền xem hóa đơn theo tài khoản chịu trách nhiệm, lịch thu phí và các nghiệp vụ đã chốt.
