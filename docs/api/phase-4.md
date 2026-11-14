# API Phase 4 — Hồ sơ cá nhân

## Phần 1: GET /api/users/me

ADMIN/STAFF có phiên hợp lệ. Thiếu phiên hoặc phiên bị thu hồi nhận `401 UNAUTHENTICATED`.

API lấy ID từ principal của phiên; không nhận ID người cần xem từ client. Query id/username không cho đọc tài khoản khác. Response dùng DTO, không trả entity, mật khẩu/hash, auth_version hoặc active.

```json
{
  "id": "1",
  "username": "admin",
  "fullName": "Quản trị BlueMoon",
  "email": null,
  "phone": null,
  "role": "ADMIN",
  "createdAt": "2026-11-14T00:00:00Z",
  "updatedAt": "2026-11-14T00:00:00Z"
}
```

ID là chuỗi; role ADMIN/STAFF. createdAt/updatedAt là ISO UTC; frontend hiển thị theo Asia/Ho_Chi_Minh. Giá trị timestamp trong ví dụ chỉ minh họa.

Migration `V2__add_user_contact_fields.sql` thêm email VARCHAR(254), phone VARCHAR(20), cho phép NULL. Không sửa V1 và không thay dữ liệu/mật khẩu/vai trò hiện tại. Tài khoản chưa có liên hệ trả null; không tự điền dữ liệu liên hệ giả.

## Phần 2: PUT /api/users/me

ADMIN/STAFF có phiên hợp lệ và CSRF. Chỉ sửa thông tin của người đang đăng nhập. Body:

```json
{
  "fullName": "Nguyễn Văn An",
  "email": "an@example.test",
  "phone": "+84901234567"
}
```

- fullName: bắt buộc, trim, 1–120 ký tự sau trim; không được toàn khoảng trắng.
- email: tùy chọn, tối đa 254 ký tự, định dạng email có phần domain sau dấu chấm.
- phone: tùy chọn, 7–15 chữ số, có thể bắt đầu bằng +; không có khoảng trắng/dấu phân cách ở giữa.
- Email/phone trim trước validation; null, bỏ trường hoặc chuỗi trống/toàn khoảng trắng sẽ lưu NULL. Đây là PUT đầy đủ các trường được phép sửa, không phải cập nhật từng phần.
- JSON chỉ nhận fullName/email/phone. Mọi trường khác (gồm id, username, role, active, passwordHash, password, authVersion) bị từ chối với 400 INVALID_REQUEST; không áp dụng thay đổi một phần.
- Validation trả 400 VALIDATION_ERROR và fieldErrors. Thiếu/sai CSRF trả 403 CSRF_INVALID. Không có phiên hợp lệ trả 401 UNAUTHENTICATED khi CSRF hợp lệ.

Thành công trả 200 với ProfileResponse giống GET, chứa dữ liệu sau chuẩn hóa và updatedAt mới. Không đổi username, role, active, hash mật khẩu, auth_version, createdAt hay tài khoản khác. Không cần đăng nhập lại sau đổi họ tên/liên hệ. AuthProvider cập nhật fullname từ response cho header; request me tiếp theo đọc tên mới từ database.

Service dùng transaction và câu UPDATE chỉ có ba trường cá nhân cùng updatedAt; điều kiện ID, active và auth_version được kiểm tra ngay lúc ghi để tránh request hồ sơ cũ ghi đè trạng thái bảo mật mới. Cập nhật không còn hợp lệ trả 401. DTO ghi log che dữ liệu cá nhân trong toString.

POST /api/auth/change-password thuộc phần 3, chưa triển khai.
