# Phase 7 — Hộ gia đình và cư dân

GET /api/households?q=&apartmentId=&page=0&size=20
GET /api/households/{id} trả hộ và members.
POST /api/households nhận apartmentId và representative gồm fullName, birthDate, gender (MALE/FEMALE/OTHER), relationship, phone và identityNumber tùy chọn.
POST /api/households/{id}/members thêm thành viên.
PUT /api/households/{id}/members/{residentId} sửa thành viên.
PUT /api/households/{id}/representative nhận residentId thuộc hộ đang hoạt động.
GET /api/residents?q=&householdId=&apartmentId=&active=&page=0&size=20

ADMIN ghi với CSRF; STAFF đọc; OWNER không truy cập các API nội bộ này. Tạo hộ khóa căn hộ, kiểm tra ACTIVE và hộ hiện tại; tạo hộ cùng đại diện trong transaction. Database bảo vệ duy nhất một hộ active/căn hộ. Ngày sinh không vượt ngày hiện tại; số điện thoại không bắt buộc. Phase 8 sẽ xử lý chuyển đi và lịch sử.

Kiểm thử: 67 tests backend pass, frontend production build pass. Chưa chạy browser test cho Phase 7.

Điều chỉnh tạo hộ: POST nhận name, apartmentId, ownerUserId; chọn tài khoản OWNER active có sẵn thay cho nhập representative. Nếu căn hộ đã có chủ hộ phải chọn cùng tài khoản; nếu chưa có thì gắn tài khoản vào căn hộ trong transaction. Hộ mới chưa có hồ sơ cư dân, thêm thành viên riêng sau đó. Response bổ sung name, ownerUserId, ownerName, ownerUsername.

Phân quyền bổ sung:
- ADMIN quản lý tất cả hộ và thành viên; STAFF chỉ tra cứu.
- OWNER xem các hộ đứng tên tài khoản mình, tạo hộ cho căn hộ đã được ADMIN gắn với mình, thêm/sửa thành viên và chọn người đại diện trong hộ mình. Truy cập hộ của OWNER khác trả 404.
- RESIDENT là tài khoản cư dân thông thường, có hồ sơ cá nhân và đổi mật khẩu; không có quyền quản lý căn hộ, hộ hay danh sách cư dân.
