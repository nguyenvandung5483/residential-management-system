# API hiện tại của BlueMoon

Prefix `/api`; JSON UTF-8. Tài liệu này mô tả code đang chạy, còn [spec](../BlueMoon_v1.0_Codex_Spec.md) mô tả đích v1.0. Không có API phí/hóa đơn/QR/đóng góp đang hoạt động ở thời điểm này.

## Quy ước chung

Xác thực bằng session cookie JSESSIONID. Gọi GET auth/csrf và gửi header có tên/value do response cung cấp trước mọi POST/PUT/PATCH; token trước login mất hiệu lực và mỗi thao tác ghi lấy CSRF mới trước khi gửi. Frontend không cần một request lấy CSRF phụ để quyết định login đã thành công hay chưa. Client dùng credentials và không tự gửi role/userId để quyết định quyền. Backend kiểm tra active/auth_version ở mỗi request và kiểm tra lại trước khi ghi.

Danh sách nghiệp vụ dùng page từ 0, size mặc định 20 và tối đa 100, sort dạng `field,asc|desc`; response `{items,page,size,totalElements,totalPages}`. residence-requests trả mảng, cố định 20 bản ghi/trang. ID nghiệp vụ thường trả chuỗi để bảo toàn BIGINT; API auth hiện dùng ID số. Ngày DATE dạng YYYY-MM-DD; timestamp ISO UTC.

Lỗi JSON có code/message/fieldErrors/details/timestamp. 400: validation hoặc trường JSON không được hỗ trợ; 401: thiếu/hết phiên; 403: quyền hoặc CSRF; 404: không tìm thấy hoặc nằm ngoài phạm vi; 409: trùng/xung đột; 422: điều kiện nghiệp vụ; 503: database chưa sẵn sàng. Các trường không thuộc DTO bị từ chối, không ghi tùy ý vào entity.

API đọc bổ sung cho quản lý căn hộ (ADMIN/STAFF; RESIDENT trả 403):

- `GET /apartments/statistics`: `{ total, occupied, vacant }` trên toàn bộ căn hộ, độc lập bộ lọc/phân trang. Có hộ cư trú theo nguồn ACTIVE hiện hành; không lưu thống kê vào database.
- `GET /apartments/{id}/residence-history`: danh sách `{ id, headName, moveInDate, moveOutDate, current }`; `id` là ID hộ dạng chuỗi để mở `/households/{id}`. Chỉ trả các hộ thực sự còn liên kết tới căn hộ trong schema hiện tại. `moveOutDate` hiện null vì schema V12 chưa lưu ngày đi; không suy ra từ updated_at. Căn không tồn tại trả 404. Dữ liệu nhiều đợt cư trú đầy đủ chờ migration Phase 7, không tạo bảng/cột phụ cho giao diện.

Thêm thành viên qua yêu cầu (P08.02a, V13): `POST /residence-requests/add-member` dành RESIDENT có hộ ACTIVE, body `{ reason, data: { fullName, dateOfBirth, gender, relationship, nationalId, status: "RESIDING" }, phone }`. Không nhận `householdId`, `residentId`, tài khoản hoặc email; hộ lấy từ phiên. Không cho thêm HEAD hoặc đổi trạng thái cư trú qua luồng này. Trả 201 `{ status: "PENDING" }`, chưa tạo nhân khẩu. Danh sách yêu cầu bổ sung `requestType` và hiển thị cả ADD_RESIDENT; `data` của ADD_RESIDENT là toàn bộ body trên, UPDATE_RESIDENT giữ định dạng cũ. Dùng API review/cancel hiện có; ADMIN/STAFF duyệt tạo thành viên và cập nhật trạng thái nguyên tử, gắn residentId được tạo, không tạo users. Kiểm tra lại hộ/chủ hộ/CCCD khi duyệt; yêu cầu đã xử lý trả 409. Từ chối hoặc hủy không tạo thành viên.

Hợp đồng RESIDENT cập nhật ở V14:

- `GET /household-contacts/household`: `HouseholdDetailResponse` của hộ ACTIVE gắn với phiên, gồm căn/chủ hộ/ngày đến và members chính thức; không nhận householdId. Không có hộ hợp lệ trả 404, quản trị không truy cập endpoint cư dân.
- `GET /residence-requests/mine?status=&requestType=&page=0`: `{ items, statistics: { PENDING, APPROVED, REJECTED, CANCELLED }, totalElements, totalPages, page, size: 20 }`. Phạm vi hộ hiện tại + người gửi. Thống kê bao gồm tất cả trạng thái trên toàn bộ yêu cầu thuộc phạm vi, không chỉ trang/bộ lọc hiện tại; totalElements áp dụng lọc. Status/type không hợp lệ trả 400. Items kèm residentId, requestType, residentName, data, reason, status, reviewNote, createdAt, reviewedAt.
- Body ADD_RESIDENT bổ sung `startDate` bắt buộc, `note` tùy chọn tối đa 255 ký tự; ngày sinh/giới tính bắt buộc khi gửi yêu cầu mới. Ngày bắt đầu không trước ngày sinh/ngày hộ đến hoặc sau hôm nay. Các dữ liệu này nằm trong request_data, không tạo cột dư. Yêu cầu cũ thiếu startDate cần hủy và gửi lại; không tự backfill ngày.
- Khi duyệt ADD_RESIDENT: residents.note nhận note, residence_events MOVE_IN nhận effective_date=startDate, actor là người duyệt, snapshot sau là hồ sơ đã tạo. Duyệt UPDATE_RESIDENT ghi UPDATE với snapshot trước/sau, ngày hiệu lực là ngày duyệt. Ghi sự kiện, hồ sơ và trạng thái yêu cầu trong cùng transaction; gửi/từ chối/hủy chưa ghi sự kiện. Không tạo tài khoản thành viên mới.
- UPDATE_RESIDENT không được thay status hiện tại: đăng ký thường trú/tạm trú/tạm vắng dùng nghiệp vụ riêng. Phone không nằm trong yêu cầu sửa hồ sơ, vẫn dùng `PUT /household-contacts/members/{id}/phone` để sửa trực tiếp.

## Xác thực và hồ sơ

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/health` | Công khai; SELECT 1 rồi trả status UP |
| GET | `/auth/csrf` | Công khai; trả headerName/token |
| POST | `/auth/login` | `{username,password}`; đổi mã phiên, trả id/username/fullName/role |
| GET | `/auth/me` | Phiên hợp lệ; đọc lại tài khoản hiện tại |
| POST | `/auth/logout` | Hủy phiên, trả 204 |
| POST | `/auth/change-password` | Đổi mật khẩu, thu hồi phiên cũ |
| GET, PUT | `/users/me` | Hồ sơ của người đăng nhập |
| GET | `/dev/overview` | Chỉ profile dev; thống kê tài khoản, không trả bí mật |

PUT users/me nhận `{fullName,email,phone}`. ADMIN/STAFF sửa hồ sơ và lưu điện thoại tại users. RESIDENT phải giữ nguyên họ tên HEAD; email lưu users.email, phone ghi residents.phone của HEAD, users.phone luôn NULL. Đổi họ tên trực tiếp trả 403 RESIDENT_APPROVAL_REQUIRED. Email/phone trống chuẩn hóa NULL; email tối đa 254 ký tự, điện thoại 7–15 chữ số với dấu + tùy chọn. Mật khẩu không được ghi log/trả ra API.

Login chỉ nhận username/password; JSON có role/userId/active hoặc trường dư trả 400 INVALID_REQUEST, không dùng giá trị client để cấp quyền. Username được trim; password giữ nguyên khoảng trắng. Đăng nhập hỗ trợ ADMIN/STAFF/RESIDENT. OWNER đã bị loại khỏi enum/schema ở Phase 5.

Khi một phiên đang tồn tại bị khóa/thu hồi hoặc sai auth_version, filter hủy phiên và xóa JSESSIONID. API được bảo vệ trả **401 UNAUTHENTICATED**, kể cả POST/PUT còn giữ token CSRF cũ; frontend chuyển về login và thông báo cần đăng nhập lại. Phiên hợp lệ gửi thiếu/sai CSRF vẫn trả 403 CSRF_INVALID. Health/CSRF/login được đi tiếp theo chính sách public để có thể lấy token ẩn danh và đăng nhập lại.

Nếu database tạm lỗi khi kiểm tra tài khoản của phiên, trả 503 DATABASE_UNAVAILABLE dạng JSON và không hủy phiên server chỉ vì lỗi kết nối. Có thể thử kiểm tra lại phiên khi kết nối phục hồi. Không trả chi tiết kết nối ra response.

## Tài khoản — ADMIN và STAFF

| Method | URL | Payload / query |
|---|---|---|
| GET | `/users` | q, role, status, page, size, sort |
| POST | `/users` | username, password, fullName, role |
| PUT | `/users/{id}` | fullName, email, phone; điện thoại RESIDENT sửa ở nhân khẩu |
| PATCH | `/users/{id}/role` | `{role}` |
| PATCH | `/users/{id}/status` | `{active}` |

Chỉ có ADMIN/STAFF/RESIDENT từ DB đến DTO. ADMIN quản lý cả ba role. STAFF chỉ xem danh sách RESIDENT (backend tự giới hạn), cấp RESIDENT, sửa email và khóa/mở RESIDENT; không được đổi role hoặc sửa/khóa ADMIN/STAFF, kể cả gửi payload hoặc ID trực tiếp. Lọc role ADMIN/STAFF bằng phiên STAFF trả 403. Họ tên cư dân ở quản lý tài khoản chỉ đọc, sửa theo hồ sơ nhân khẩu/xét duyệt; phone trả từ HEAD và không ghi vào users.

Bảo vệ ADMIN hoạt động cuối cùng kể cả thao tác đồng thời; đổi quyền/trạng thái tăng auth_version. RESIDENT đang gắn hộ không được đổi sang role khác. Khóa RESIDENT có hộ ACTIVE trả 409 HOUSEHOLD_STILL_RESIDING; chỉ cho khóa sau khi hộ INACTIVE. Không tự chuyển trạng thái cư trú khi khóa tài khoản. Tài khoản chưa gắn hộ không có hộ ACTIVE để bảo vệ.

## Căn hộ — mô hình độc lập (Phase 6)

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/apartments` | ADMIN/STAFF tra cứu toàn bộ; RESIDENT chỉ nhận căn hộ thuộc hộ ACTIVE của chính mình (hoặc rỗng nếu chưa gắn hộ) |
| GET | `/apartments/{id}` | ADMIN/STAFF xem mọi căn hộ; RESIDENT chỉ xem đúng căn hộ của hộ ACTIVE mình (ID khác hoặc không có hộ ACTIVE trả `403 FORBIDDEN`) |
| POST | `/apartments` | ADMIN/STAFF tạo căn hộ độc lập mới (`201 Created`) |
| PUT | `/apartments/{id}` | ADMIN/STAFF cập nhật `code`, `floor`, `area` |

- Query danh sách: `q` (mã căn tối đa 32 ký tự, escape wildcard `%`/`_`), `floor` (`1..30`), `occupancy` (`VACANT` hoặc `OCCUPIED`), `page`, `size`, `sort` (`code|floor|area|createdAt|updatedAt,asc|desc`). RESIDENT không được dùng tham số client để mở rộng phạm vi khỏi `actor.id()` từ phiên đăng nhập.
- Payload tạo/sửa chỉ nhận `{code, floor, area}`:
  - `code`: bắt buộc, `1..32` ký tự sau trim, chuẩn hóa in hoa, `UNIQUE` (trùng trả `409 APARTMENT_CODE_TAKEN`, `fieldErrors.code`).
  - `floor`: số nguyên từ `1` đến `30`.
  - `area`: số dương `> 0`, tối đa `99999999.99` (`DECIMAL(10,2)`), tối đa 2 chữ số thập phân (trả chuỗi chính xác như `"36.00"`).
  - Gửi các trường cũ (`status`, `payerName`, `payerPhone`, `payerAddress`, `ownerUserId`) hoặc trường lạ bị từ chối `400 INVALID_REQUEST`.
- Response trả `occupied` (`boolean`), `occupancyStatus` (`"OCCUPIED"` | `"VACANT"`) và `household` suy ra động từ hộ đang cư trú tại một điểm truy vấn dùng chung (hiện tại `households.status = 'ACTIVE'`, sẵn sàng đổi sang `move_out_date IS NULL` tại P07.02). Khi căn trống (`VACANT`) hoặc chỉ có hộ `INACTIVE`, `household` luôn là `null`.
- **Quy tắc bảo vệ xóa & sửa lịch sử:** không cung cấp endpoint `DELETE /apartments/{id}` (`ADMIN`/`STAFF` nhận `405 Method Not Allowed`, `RESIDENT` nhận `403 Forbidden`), kết hợp khóa ngoại `households.apartment_id -> apartments.id` để chống xóa cứng căn hộ có dữ liệu hộ/cư trú. Khi căn hộ đã gắn hộ gia đình, vẫn cho phép sửa `code`, `floor`, `area` qua `PUT /apartments/{id}` vì quan hệ dùng surrogate `id`; ở các phase hóa đơn (Phase 9–11), hóa đơn đã phát hành phải snapshot `code` và `area` tại thời điểm lập hóa đơn để bảo toàn lịch sử kỳ cũ.
- Các route cũ `/apartments/owner-candidates`, `/apartments/{id}/owner`, `/apartments/{id}/copy-representative-payer` và DTO `owner`/`payer*`/`status` đã được gỡ bỏ hoàn toàn.

## Hộ, tiếp nhận và nhân khẩu

| Method | URL | Quyền |
|---|---|---|
| GET | `/households`, `/households/{id}`, `/residents`, `/residents/{id}` | ADMIN/STAFF; cổng RESIDENT triển khai ở Phase 6–7 |
| GET | `/household-intake/apartment-candidates` | ADMIN/STAFF |
| POST | `/household-intake` | ADMIN/STAFF; tiếp nhận tài khoản–hộ–HEAD nguyên tử |
| GET | `/households/apartment-candidates` | ADMIN; route cũ |
| POST, PUT | `/households`, `/households/{id}` | ADMIN; POST cần account như intake |

`moveInDate` bắt buộc khi POST `/household-intake`, POST `/households` và PUT `/households/{id}` (ngày ISO `yyyy-MM-dd`). Thiếu hoặc null trả 400 với `fieldErrors.moveInDate`; không tự lấy ngày hiện tại hoặc ngày tạo hộ. PUT là cập nhật đầy đủ thông tin hộ: sửa riêng ghi chú vẫn phải gửi ngày chuyển vào. Dữ liệu cũ thiếu ngày vẫn đọc được để quản trị xác nhận và bổ sung trước migration Phase 7.
| PUT | `/households/{id}/representative` | ADMIN; residentId và tài khoản mới khi hộ đã gắn tài khoản |
| POST, PUT | `/residents`, `/residents/{id}` | ADMIN |

Intake nhận:

```json
{
  "apartmentId": 1,
  "moveInDate": "2026-12-01",
  "note": null,
  "account": {"username": "head_demo", "password": "<mat-khau-khoi-tao>", "email": null},
  "representative": {
    "fullName": "Chủ hộ demo", "dateOfBirth": "1990-01-01", "gender": "MALE",
    "phone": "0900000001", "nationalId": null, "status": "RESIDING", "note": null
  }
}
```

Username 3–64 ký tự chữ/số hoặc . _ -; mật khẩu từ 6 ký tự và tối đa 72 byte UTF-8. Tạo RESIDENT, households.user_id và HEAD trong cùng transaction. Hộ có mã HG tự sinh và khóa căn hộ để chống tiếp nhận trùng. Email chỉ thuộc account, không có email trong DTO cư dân. Không thêm HEAD thứ hai qua API thêm thành viên. Đổi chủ hộ cấp account mới và khóa/thu hồi phiên tài khoản cũ.

Resident payload: householdId khi tạo, fullName, dateOfBirth, gender, relationship, phone, nationalId, status, note. status hiện có RESIDING/TEMPORARY_RESIDENT/TEMPORARY_ABSENT/MOVED_OUT; biểu mẫu thông thường không cho đặt MOVED_OUT. Ngày sinh không ở tương lai; nationalId tùy chọn, 8–20 ký tự chữ/số, unique. Quan hệ chủ hộ chuẩn hóa HEAD. Không hỗ trợ DELETE dữ liệu hộ/nhân khẩu.

## Liên hệ của cư dân — RESIDENT

| Method | URL | Nội dung |
|---|---|---|
| GET | `/household-contacts` | Danh sách id/fullName/relationship/phone của thành viên trong hộ mình |
| PUT | `/household-contacts/members/{id}/phone` | Chỉ nhận `{phone: string|null}` |

Chỉ hộ ACTIVE gắn tài khoản hiện tại, thành viên chưa chuyển đi. ID hộ khác/không tồn tại đều trả 404. Không nhận householdId, email hay trường nhân khẩu khác từ client. Khóa và kiểm tra lại tài khoản/hộ trước khi ghi.

## Yêu cầu sửa thông tin chính thức

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/residence-requests/members/{id}` | RESIDENT đọc thông tin thành viên thuộc hộ mình |
| POST | `/residence-requests` | RESIDENT; residentId, reason, data |
| GET | `/residence-requests?page=0` | RESIDENT chỉ yêu cầu mình gửi trong hộ hiện tại; ADMIN/STAFF xem để duyệt |
| PUT | `/residence-requests/{id}/review` | ADMIN/STAFF; `{approved,note?}` |
| PUT | `/residence-requests/{id}/cancel` | RESIDENT hủy yêu cầu PENDING của mình |

`data` chỉ gồm fullName/dateOfBirth/gender/relationship/nationalId/status; không có email/phone. Submit chỉ tạo PENDING, không sửa dữ liệu chính thức. Khi duyệt, khóa yêu cầu và kiểm tra lại hộ/chủ hộ/thành viên/snapshot; dữ liệu đã thay đổi trả 409, không áp payload cũ. Duyệt và sửa dữ liệu cùng transaction, giữ nguyên điện thoại vừa cập nhật. Từ chối phải có lý do. Chỉ PENDING chuyển sang APPROVED/REJECTED/CANCELLED; xử lý lại trả 409.

Hiện hỗ trợ UPDATE_RESIDENT; không dùng luồng này để đổi chủ hộ, chuyển hộ hoặc chuyển thành viên đi. Các loại yêu cầu còn lại trong spec chưa triển khai.
# Quy tắc mật khẩu

Quản lý tài khoản chỉ cho tạo/gán ADMIN, STAFF hoặc RESIDENT. Payload role OWNER bị từ chối 400 INVALID_REQUEST ngay khi đọc DTO; database cũng không còn giá trị enum này sau V11.

Tạo tài khoản, cấp tài khoản chủ hộ và đổi mật khẩu: tối thiểu **6 ký tự**, tối đa **72 byte UTF-8**. Mật khẩu không được chỉ chứa khoảng trắng; không tự trim mật khẩu. Đăng nhập dùng nguyên mật khẩu đã cấp, không áp dụng kiểm tra độ dài tối thiểu lên mật khẩu hiện tại.

