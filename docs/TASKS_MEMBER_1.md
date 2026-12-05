# Danh sách task thành viên 1 — 04/12/2026

Tiếp nối Task 01–11 trong TIEN_DO.md; không thay đổi phân công thành viên khác hoặc ấn định task tiếp theo khi chưa được giao.

| Phạm vi | Trạng thái |
|---|---|
| Task 01–10: hóa đơn/đợt thu và giao diện Phase 11 | Đã triển khai; còn nghiệm thu thủ công và INVOICE_CUTOFF_TIME_AMBIGUOUS. |
| Task 11: thống kê hóa đơn P15.02 | Compile/build và ba ca thiết yếu qua; chưa kiểm chứng tiền thật/đối soát. |
| Task 12: P12.01 receipts và completion | Đã triển khai, compile và chín ca thiết yếu qua trên MySQL riêng; chờ review/tích hợp, chưa endpoint/UI thanh toán. |
| Thu tiền mặt gọi completion | Chưa triển khai, chờ task được giao; cần quyền/CSRF và identity ổn định. |
| QR/đối soát với thành viên 2 | Chưa triển khai; xác minh provider, lưu giao dịch thật/ngoại lệ; chỉ gọi completion khi thành công đúng tiền. |
| Phối hợp Phase 13–14 | Hợp đồng tại API.md; cần hòa giải một model/schema khi merge, writer invoice phải delegate completion. Campaign validation/FK thuộc tích hợp Phase 13; không làm thay API đọc/in/UI Phase 14. |
| Nghiệm thu thực tế | Chưa hoàn tất; DB ứng dụng không được migrate tự động, chỉ thử schema riêng. |

Dừng ở Task 12, không commit/push hoặc tự migrate/repair database ứng dụng.
