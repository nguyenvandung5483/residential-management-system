# API Phase 5 — Quản lý tài khoản

Tất cả endpoint dưới đây yêu cầu ADMIN. STAFF nhận `403 FORBIDDEN`, kể cả GET danh sách. Không có phiên hợp lệ nhận 401. Các thao tác ghi cần CSRF từ `GET /api/auth/csrf`. `/api/users/me` vẫn dành cho cả ADMIN/STAFF theo Phase 4.

## Danh sách: GET /api/users

| Query | Quy ước |
| --- | --- |
| q | Tìm một phần họ tên/tên đăng nhập, trim, tối đa 120 ký tự; `%`, `_`, `!` được tìm như ký tự thường |
| role | Bỏ trống hoặc ADMIN/STAFF |
| status | Bỏ trống hoặc ACTIVE/INACTIVE |
| page | Từ 0, mặc định 0 |
| size | 1–100, mặc định 20 |
| sort | Mặc định createdAt,desc; trường cho phép: username, fullName, role, active, createdAt, updatedAt; hướng asc/desc; thêm ID tăng dần để ổn định thứ tự |

Response 200:

```json
{
  "items": [{
    "id": "1", "username": "admin", "fullName": "Quản trị BlueMoon",
    "email": null, "phone": null, "role": "ADMIN", "active": true,
    "createdAt": "2026-11-14T00:00:00Z", "updatedAt": "2026-11-14T00:00:00Z"
  }],
  "page": 0, "size": 20, "totalElements": 1, "totalPages": 1
}
```

ID là chuỗi; thời điểm ISO UTC, UI hiển thị giờ Việt Nam. DTO không có hash/mật khẩu/auth_version. Tìm/lọc/phân trang thực hiện tại backend. Trang ngoài phạm vi trả items rỗng; frontend tự chuyển về trang cuối hợp lệ và đưa về trang đầu khi đổi bộ lọc.

## Cấp tài khoản: POST /api/users

```json
{
  "username": "staff02",
  "fullName": "Nguyễn Văn An",
  "password": "Initial-Password-Example",
  "role": "STAFF"
}
```

- username: trim; 3–64 ký tự ASCII chữ/số hoặc `.`, `_`, `-`; bắt đầu bằng chữ/số. Duy nhất theo collation MySQL (không phân biệt hoa/thường).
- fullName: trim, bắt buộc, 1–120 ký tự.
- password: không trim; ít nhất 12 ký tự theo độ dài UTF-16, tối đa 72 byte UTF-8, không toàn khoảng trắng; backend băm BCrypt.
- role: ADMIN hoặc STAFF; bỏ trường/null mặc định STAFF. Tài khoản mới active=true, auth_version=0; email/phone ban đầu null, bổ sung qua sửa thông tin.
- Không nhận các trường khác, gồm ID/active/passwordHash/authVersion.

Thành công trả 201, Location `/api/users/{id}` và DTO tài khoản như phần danh sách. Tên trùng trả `409 USERNAME_TAKEN`, fieldErrors.username. Giữ unique constraint `users.username` tại database. Mật khẩu không xuất hiện trong response hoặc toString của DTO. Không có chức năng gửi mật khẩu qua email/tự đặt lại mật khẩu của người khác ở phase này.

## Sửa thông tin: PUT /api/users/{id}

Body `fullName`, `email`, `phone` và quy tắc validation/trim/null giống `PUT /api/users/me` tại [Phase 4](./phase-4.md). Đây là cập nhật đầy đủ các trường cá nhân, username chỉ đọc; không đổi role/active/passwordHash/auth_version. Payload có trường ngoài phạm vi bị từ chối trước khi ghi. Thành công 200 với DTO mới; phiên của tài khoản được sửa vẫn hợp lệ, header đọc họ tên mới ở request tiếp theo.

## Đổi vai trò: PATCH /api/users/{id}/role

Body `{"role":"ADMIN"}` hoặc `{"role":"STAFF"}`. Thành công trả 200 và DTO mới. Thay đổi thật tăng auth_version, mọi phiên cũ bị từ chối ở request tiếp theo. Gửi lại vai trò hiện tại không tăng version.

## Khóa/mở: PATCH /api/users/{id}/status

Body `{"active":false}` để khóa hoặc `{"active":true}` để mở. Thành công trả 200 và DTO mới. Mỗi thay đổi trạng thái thật tăng auth_version, kể cả mở khóa, để phiên cũ không sống lại sau mở khóa. Tài khoản bị khóa không đăng nhập được; đăng nhập lại sau mở khóa tạo phiên mới. Gửi lại trạng thái hiện tại không tăng version.

Hai PATCH chỉ nhận đúng trường nêu trên. UI yêu cầu xác nhận trước khi gọi API; nếu tự đổi quyền/khóa, frontend xóa trạng thái phiên và yêu cầu đăng nhập lại.

## Transaction và bảo vệ ADMIN cuối cùng

Migration V3 tạo `account_management_lock` với một bản ghi cố định ID=1. Mọi thao tác quản lý tài khoản (tạo/sửa/quyền/trạng thái) khóa bản ghi này bằng SELECT FOR UPDATE ngay đầu transaction. Sau đó khóa và kiểm tra lại active/role/auth_version của người thực hiện, rồi khóa tài khoản đích trước khi cập nhật. Khóa được giữ đến commit/rollback. Profile/đổi mật khẩu cá nhân tiếp tục dùng cơ chế Phase 4.

Trước khi khóa hoặc hạ quyền một ADMIN đang hoạt động, đếm số ADMIN hoạt động trong cùng transaction sau khi có khóa. Nếu chỉ còn một người, trả `409 LAST_ACTIVE_ADMIN` và không ghi thay đổi nào. Khóa cố định tuần tự hóa các yêu cầu, bao gồm hai ADMIN cùng tự khóa/hạ quyền, để không cùng đọc số lượng cũ rồi loại bỏ cả hai. Request đã qua bộ lọc nhưng người thực hiện vừa bị thu hồi quyền/phiên trước khi ghi nhận 401/403.

## Các lỗi

| Mã HTTP/code | Ý nghĩa |
| --- | --- |
| 400 VALIDATION_ERROR | Giá trị form/bộ lọc/phân trang/sắp xếp không hợp lệ; có fieldErrors |
| 400 INVALID_REQUEST | JSON có trường không cho phép, sai enum hoặc tham số không đúng kiểu |
| 401 UNAUTHENTICATED | Phiên thiếu/hết hiệu lực hoặc người thực hiện bị thu hồi trước khi ghi |
| 403 FORBIDDEN | STAFF gọi API quản lý |
| 403 CSRF_INVALID | Request ghi thiếu/sai CSRF; phiên cũ dùng token cũ sau thu hồi cũng bị chặn |
| 404 USER_NOT_FOUND | ID tài khoản đích không tồn tại |
| 409 USERNAME_TAKEN | Tên đăng nhập đã được dùng |
| 409 LAST_ACTIVE_ADMIN | Không được khóa/hạ quyền ADMIN hoạt động cuối cùng |
