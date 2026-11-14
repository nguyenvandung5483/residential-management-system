# Phase 6 — API căn hộ

GET dành cho ADMIN/STAFF; POST/PUT chỉ ADMIN và cần CSRF. Backend kiểm tra lại active/role/auth_version của người thực hiện trong transaction, khóa tài khoản trước khi ghi. Thiếu phiên: 401; STAFF ghi: 403; thiếu CSRF: 403 CSRF_INVALID.

## GET /api/apartments

Query: `q` tìm một phần mã căn (trim, không phân biệt hoa/thường, tối đa 32 ký tự, escape `%/_/!`); `floor` tùy chọn 1–100; `status` bỏ trống hoặc ACTIVE/INACTIVE; `page` từ 0; `size` 1–100, mặc định 20. `sort` mặc định `code,asc`, cho phép code/floor/area/status/createdAt/updatedAt và asc/desc; thêm ID tăng dần để ổn định thứ tự.

Response giống PageResponse Phase 5: `items`, `page`, `size`, `totalElements`, `totalPages`. Tìm/lọc/phân trang tại MySQL. Trang vượt phạm vi trả items rỗng. UI giữ bộ lọc/trang trong URL, trở về trang đầu khi đổi lọc, điều chỉnh về trang cuối hợp lệ khi dữ liệu giảm.

## GET /api/apartments/{id}

Response 200:

```json
{
  "id": "1", "code": "A101", "floor": 1, "area": "70.25", "status": "ACTIVE",
  "payerName": null, "payerPhone": null, "payerAddress": null, "billingReady": false,
  "createdAt": "2026-11-14T00:00:00Z", "updatedAt": "2026-11-14T00:00:00Z"
}
```

ID và diện tích là chuỗi. Diện tích lưu DECIMAL(8,2), trả đúng 2 chữ số thập phân. Thời điểm ISO UTC. `billingReady` chỉ thể hiện trạng thái ACTIVE và đã có họ tên/số điện thoại người chịu phí; không đại diện cho toàn bộ điều kiện phát hành hóa đơn ở phase sau.

## POST /api/apartments, PUT /api/apartments/{id}

```json
{
  "code": "A101", "floor": 1, "area": "70.25", "status": "ACTIVE",
  "payerName": "Nguyễn Văn An", "payerPhone": "+84901234567", "payerAddress": "Hà Nội"
}
```

- code: bắt buộc, trim/in hoa, 1–32 chữ/số ASCII hoặc `.`, `_`, `-`; bắt đầu chữ/số. Unique constraint tại MySQL và kiểm tra nghiệp vụ. Tạo/sửa đồng thời trùng mã chỉ lưu được một bản; 409 APARTMENT_CODE_TAKEN và fieldErrors.code, kể cả unique constraint phát hiện ở thời điểm ghi.
- floor: bắt buộc, số nguyên 1–100. Đây là giới hạn dữ liệu hiện tại của tòa nhà; chưa quản lý tầng hầm.
- area: bắt buộc, 0.01–100000 m², tối đa 2 chữ số thập phân; không tự làm tròn số thừa. UI hỗ trợ dấu phẩy thập phân và chuyển sang dấu chấm khi gửi. Backend dùng BigDecimal, không tính bằng float.
- status: bắt buộc ACTIVE/INACTIVE; không phải tình trạng có người ở/trống. Liên kết hộ/cư dân và tình trạng ở sẽ nối ở Phase 7.
- payerName: tùy chọn, trim, tối đa 120 ký tự; payerPhone tùy chọn gồm 7–15 chữ số, cho phép `+` đầu; payerAddress tùy chọn tối đa 255 ký tự. Null/bỏ trường/trống được lưu NULL. Có thể nhập thiếu người chịu phí nhưng phải bổ sung trước phát hành hóa đơn.
- PUT thay toàn bộ trường được phép. Không nhận ID/householdId/occupied/billingReady/timestamp hoặc trường lạ. Không đổi ID/createdAt khi sửa.
- JSON số thực không được ép thành tầng nguyên; enum không nhận số thứ tự. Cấu hình Jackson từ chối float-as-int và numbers-for-enums.

POST thành công 201, Location `/api/apartments/{id}`, body DTO. PUT thành công 200, body DTO mới; khóa bản ghi căn hộ đích trong transaction. Không có DELETE; method không hỗ trợ trả 405 METHOD_NOT_ALLOWED. Ngừng sử dụng giữ dữ liệu, không xóa chứng từ. UI xác nhận trước khi chuyển ACTIVE sang INACTIVE. Chưa có hộ/hóa đơn/chứng từ ở phase này; các liên kết bổ sung ở phase sau.

Migration V4 tạo apartments, unique mã, CHECK tầng/diện tích và index tầng. Không sửa V1–V3; không seed căn giả vào database dev.

Lỗi: 400 VALIDATION_ERROR (fieldErrors), 400 INVALID_REQUEST (JSON/enum/tham số sai kiểu), 404 APARTMENT_NOT_FOUND, 409 APARTMENT_CODE_TAKEN; lỗi quyền/phiên/CSRF như trên.

## Gắn tài khoản chủ hộ
ADMIN cấp tài khoản OWNER tại POST /api/users trước. GET /api/apartments/owner-candidates?q=&page= trả tối đa 10 tài khoản OWNER đang hoạt động. PUT /api/apartments/{id}/owner nhận {"userId":"123"}, cần ADMIN và CSRF. Căn hộ phải ACTIVE; gắn lại cùng tài khoản là idempotent, tài khoản khác trả 409 OWNER_ALREADY_ASSIGNED. Không đổi vai trò tài khoản đã gắn căn hộ (409 OWNER_HAS_APARTMENTS). Khóa tài khoản giữ liên kết và vô hiệu phiên cũ. Một tài khoản có thể gắn nhiều căn hộ. Response căn hộ bổ sung owner (null hoặc id, username, fullName, phone, active). OWNER chỉ đọc danh sách/chi tiết căn hộ của mình; căn hộ khác trả 404. Thông tin người chịu phí được nhập riêng.

Mã căn hộ tự sinh: POST cấp CH-000001 tăng dần bằng bộ đếm khóa transaction. Client không cần gửi code; giá trị code gửi lên được bỏ qua. PUT giữ nguyên mã. Mã cũ được giữ, bộ đếm khởi tạo sau mã CH lớn nhất đang có.

Form thêm căn hộ chọn chủ hộ ngay trong form, bỏ nhóm nhập người chịu phí. POST hỗ trợ ownerUserId: kiểm tra OWNER active, căn hộ ACTIVE và tạo kèm liên kết trong cùng transaction. Form sửa hiển thị chủ hộ hiện tại.
