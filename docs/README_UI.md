# Hướng dẫn sử dụng bộ tài liệu BlueMoon Modern

1. Sao lưu hoặc tạo nhánh Git riêng trước khi redesign.
2. Giải nén bộ tài liệu vào dự án, đặt các file Markdown và thư mục `ui-references/` trong `docs/`. Nếu đã có file trùng tên, đối chiếu với bản trong repo trước khi thay thế.
3. Giữ nguyên file `BlueMoon_v1.0_Codex_Spec.md` và `TIEN_DO.md` đang có trong repository tại đường dẫn hiện tại. Bộ ZIP này không chứa hai file đó. Đặc tả nghiệp vụ là nguồn duy nhất về nghiệp vụ; TIEN_DO.md là nguồn duy nhất về tiến độ.
4. Mở `CODEX_PROMPTS.md`, gửi Prompt 0 cho Codex. Chỉ triển khai từng giai đoạn khi đã duyệt giai đoạn trước.

## Tài liệu

- `UI_DESIGN_SPEC.md`: thiết kế mục tiêu và nguyên tắc UI.
- `UI_IMPLEMENTATION_PLAN.md`: kế hoạch theo giai đoạn; nhật ký, trạng thái và blocker theo dõi tại TIEN_DO.md; hiện chưa audit mã nguồn.
- `CODEX_PROMPTS.md`: prompt khởi đầu, prompt tái sử dụng và prompt sửa lỗi.
- `BlueMoon_v1.0_Codex_Spec.md` và `TIEN_DO.md`: đọc bản hiện có trong repository, không tạo bản sao trong docs/.
- `ui-references/`: 6 ảnh BlueMoon Modern và 4 ảnh wizard trước đó. Wizard dùng bố cục tham chiếu, phải đổi sang design system mới; sidebar, dữ liệu mẫu, số thành viên có thể không nhất quán giữa ảnh, không dùng làm dữ liệu thực. Một số ảnh có phí gửi xe, hạn thanh toán, tìm kiếm toàn cục, thông báo hoặc các số liệu không khớp: không triển khai tính năng ngoài nghiệp vụ chỉ vì ảnh có hiển thị.

Không có mã nguồn ứng dụng trong bộ này. Chưa kiểm tra repository, API hoặc build/test; không có thay đổi DB/SQL/Flyway. Các sai lệch giữa backend và đặc tả mới là task nghiệp vụ riêng, không phải nhiệm vụ tự động của đợt UI.

## Ưu tiên tài liệu hiện có trong repository

Không tạo bản sao hay ghi đè đặc tả nghiệp vụ. Đọc `BlueMoon_v1.0_Codex_Spec.md` và `TIEN_DO.md` tại vị trí thực tế trong repository; nếu phần cũ mâu thuẫn với cập nhật nghiệp vụ ngày 02/12/2026, ưu tiên cập nhật mới đã chốt và báo điểm xung đột. `UI_IMPLEMENTATION_PLAN.md` chỉ mô tả phạm vi/thứ tự redesign; mọi trạng thái, nhật ký và blocker ghi ở `TIEN_DO.md` hiện có. Không tạo bảng theo dõi tiến độ song song. Giữ nguyên API, quyền xem hóa đơn theo tài khoản chịu trách nhiệm, lịch thu phí và các nghiệp vụ đã chốt.
