# API hiện tại của BlueMoon

Prefix `/api`; JSON UTF-8. Tài liệu này mô tả code đang chạy sau Phase 7 (**V15**), còn [spec](../BlueMoon_v1.0_Codex_Spec.md) mô tả đích v1.0. Không có API phí/hóa đơn/QR/đóng góp đang hoạt động ở thời điểm này.

## Quy ước chung

Xác thực bằng session cookie `JSESSIONID`. Gọi `GET /api/auth/csrf` và gửi header có tên/value do response cung cấp trước mọi POST/PUT/PATCH; token trước login mất hiệu lực và mỗi thao tác ghi lấy CSRF mới trước khi gửi. Frontend không cần một request lấy CSRF phụ để quyết định login đã thành công hay chưa. Client dùng credentials và không tự gửi role/userId để quyết định quyền. Backend kiểm tra `active`/`auth_version` ở mỗi request và kiểm tra lại trước khi ghi.

Danh sách nghiệp vụ dùng `page` từ 0, `size` mặc định 20 và tối đa 100, `sort` dạng `field,asc|desc`; response `{items,page,size,totalElements,totalPages}`. `residence-requests` trả mảng hoặc trang 20 bản ghi/trang theo endpoint tương ứng. ID nghiệp vụ thường trả chuỗi để bảo toàn `BIGINT`; API auth hiện dùng ID số. Ngày `DATE` dạng `YYYY-MM-DD`; timestamp ISO UTC.

Lỗi JSON có `code`/`message`/`fieldErrors`/`details`/`timestamp`. `400`: validation hoặc trường JSON không được hỗ trợ; `401`: thiếu/hết phiên; `403`: quyền hoặc CSRF; `404`: không tìm thấy hoặc nằm ngoài phạm vi; `409`: trùng/xung đột; `422`: điều kiện nghiệp vụ; `503`: database chưa sẵn sàng. Các trường không thuộc DTO (bao gồm các trường cũ đã gỡ như `code`, `status`, `representativeResidentId`, `dateOfBirth`, `nationalId`) bị từ chối `400 INVALID_REQUEST`.

## Xác thực và hồ sơ

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/health` | Công khai; `SELECT 1` rồi trả `status: "UP"` |
| GET | `/auth/csrf` | Công khai; trả `headerName`/`token` |
| POST | `/auth/login` | `{username,password}`; đổi mã phiên, trả `id`/`username`/`fullName`/`role` |
| GET | `/auth/me` | Phiên hợp lệ; đọc lại tài khoản hiện tại |
| POST | `/auth/logout` | Hủy phiên, trả `204` |
| POST | `/auth/change-password` | Đổi mật khẩu, thu hồi phiên cũ |
| GET, PUT | `/users/me` | Hồ sơ của người đăng nhập |
| GET | `/dev/overview` | Chỉ profile `dev`; thống kê tài khoản, không trả bí mật |

`PUT /users/me` nhận `{fullName,email,phone}`. `ADMIN`/`STAFF` sửa hồ sơ và lưu điện thoại tại `users`. `RESIDENT` phải giữ nguyên họ tên `HEAD` đang hoạt động của hộ đang cư trú (`moveOutDate IS NULL`); `email` lưu `users.email`, `phone` ghi `residents.phone` của `HEAD`, `users.phone` luôn `NULL`. Đổi họ tên trực tiếp trả `403 RESIDENT_APPROVAL_REQUIRED`. Email/phone trống chuẩn hóa `NULL`; email tối đa 254 ký tự, điện thoại 7–15 chữ số với dấu `+` tùy chọn. Mật khẩu không được ghi log/trả ra API.

Login chỉ nhận `username`/`password`; JSON có `role`/`userId`/`active` hoặc trường dư trả `400 INVALID_REQUEST`, không dùng giá trị client để cấp quyền. `username` được trim; `password` giữ nguyên khoảng trắng. Đăng nhập hỗ trợ `ADMIN`/`STAFF`/`RESIDENT`.

Khi một phiên đang tồn tại bị khóa/thu hồi hoặc sai `auth_version`, filter hủy phiên và xóa `JSESSIONID`. API được bảo vệ trả **401 UNAUTHENTICATED**, kể cả POST/PUT còn giữ token CSRF cũ. Nếu database tạm lỗi khi kiểm tra tài khoản của phiên, trả `503 DATABASE_UNAVAILABLE` dạng JSON và không hủy phiên server chỉ vì lỗi kết nối.

## Tài khoản — ADMIN và STAFF

| Method | URL | Payload / query |
|---|---|---|
| GET | `/users` | `q`, `role`, `status`, `page`, `size`, `sort` |
| POST | `/users` | Chỉ ADMIN; `username`, `password`, `fullName`, `role` chỉ ADMIN/STAFF (mặc định STAFF) |
| PUT | `/users/{id}` | `fullName`, `email`, `phone`; điện thoại `RESIDENT` sửa ở nhân khẩu |
| PATCH | `/users/{id}/role` | Chỉ ADMIN; `{role}` chỉ ADMIN/STAFF, tài khoản đích không được là RESIDENT |
| PATCH | `/users/{id}/status` | `{active}` |

Chỉ có `ADMIN`/`STAFF`/`RESIDENT` từ DB đến DTO. ADMIN xem/tìm/lọc đủ ba vai trò, nhưng chỉ cấp trực tiếp ADMIN/STAFF. STAFF chỉ xem danh sách RESIDENT (backend tự giới hạn), sửa email và khóa/mở RESIDENT theo quy tắc cư trú; không cấp tài khoản trực tiếp, không đổi role hoặc sửa/khóa ADMIN/STAFF. Lọc ADMIN/STAFF bằng phiên STAFF trả 403. POST của STAFF trả 403; ADMIN gửi role RESIDENT trả 400 với `fieldErrors.role`. RESIDENT chỉ được tạo cùng nghiệp vụ tiếp nhận hộ hoặc thay đổi chủ hộ, không qua endpoint này.

Bảo vệ ADMIN hoạt động cuối cùng kể cả thao tác đồng thời; đổi quyền/trạng thái tăng `auth_version`. Không cho chuyển đổi giữa RESIDENT và ADMIN/STAFF: role đích RESIDENT trả 400; role đích ADMIN/STAFF trên tài khoản RESIDENT trả `409 RESIDENT_ROLE_IMMUTABLE`, kể cả tài khoản chưa liên kết hộ hoặc đã chuyển đi. RESIDENT đang gắn hộ chưa chuyển đi (`move_out_date IS NULL`) khi khóa trả `409 HOUSEHOLD_STILL_RESIDING`; tài khoản chưa gắn hộ không có ràng buộc khóa này và không bị tự xóa. Giữ nguyên nghiệp vụ tự khóa khi hộ chuyển đi hoặc đổi chủ hộ.

DTO quản lý tài khoản bổ sung `residing: boolean` suy ra từ hộ đang cư trú gắn tài khoản (ADMIN/STAFF là false), dùng để vô hiệu hóa Khóa trên UI. Không thêm cột DB; backend vẫn kiểm tra lại trong transaction trước khi ghi. Giao diện Việt hóa nhãn vai trò, API tiếp tục dùng enum gốc.

## Căn hộ — mô hình độc lập & lịch sử cư trú

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/apartments` | `ADMIN`/`STAFF` tra cứu toàn bộ; `RESIDENT` chỉ nhận căn hộ thuộc hộ đang cư trú (`move_out_date IS NULL`) của chính mình (hoặc rỗng nếu chưa có hộ) |
| GET | `/apartments/{id}` | `ADMIN`/`STAFF` xem mọi căn hộ; `RESIDENT` chỉ xem đúng căn hộ của hộ đang cư trú mình (ID khác hoặc không có hộ đang cư trú trả `403 FORBIDDEN`) |
| GET | `/apartments/statistics` | `ADMIN`/`STAFF`; `{ total, occupied, vacant }` độc lập bộ lọc/phân trang (`RESIDENT` trả `403`) |
| GET | `/apartments/{id}/residence-history` | `ADMIN`/`STAFF`; danh sách mọi đợt cư trú `{ id, headName, moveInDate, moveOutDate, current }` tại căn hộ |
| GET | `/apartments/{id}/events` | `ADMIN`/`STAFF`; danh sách `ResidenceEventResponse` phát sinh tại căn hộ |
| POST | `/apartments` | `ADMIN`/`STAFF` tạo căn hộ độc lập mới (`201 Created`) |
| PUT | `/apartments/{id}` | `ADMIN`/`STAFF` cập nhật `code`, `floor`, `area` |

- Query danh sách: `q` (mã căn tối đa 32 ký tự, escape wildcard `%`/`_`), `floor` (`1..30`), `occupancy` (`VACANT` hoặc `OCCUPIED`), `page`, `size`, `sort` (`code|floor|area|createdAt|updatedAt,asc|desc`).
- Payload tạo/sửa chỉ nhận `{code, floor, area}` (`code` in hoa `1..32`, unique `409 APARTMENT_CODE_TAKEN`; `floor` `1..30`; `area > 0`, `DECIMAL(10,2)`).
- Response trả `occupied` (`boolean`), `occupancyStatus` (`"OCCUPIED"` | `"VACANT"`) và `household` suy ra động từ điều kiện `households.move_out_date IS NULL`. Khi căn trống hoặc mọi đợt hộ trước đều đã có `move_out_date`, `household` là `null`.
- Không cung cấp `DELETE /apartments/{id}` (`ADMIN`/`STAFF` nhận `405 Method Not Allowed`, `RESIDENT` nhận `403 Forbidden`).

## Hộ gia đình, tiếp nhận và vòng đời cư trú (V15)

| Method | URL | Quyền | Nội dung |
|---|---|---|---|
| GET | `/households` | `ADMIN`/`STAFF` | Tìm `q`, `active` / `status` (`true`/`ACTIVE`/`RESIDING` hoặc `false`/`INACTIVE`/`MOVED_OUT`), `apartmentId`, `page`, `size`, `sort` (`moveInDate,desc` mặc định; hợp lệ `moveInDate`, `moveOutDate`, `createdAt`, `updatedAt`) |
| GET | `/households/me` | `RESIDENT` | Đọc `HouseholdDetailResponse` của hộ đang cư trú (`move_out_date IS NULL`) gắn phiên; chưa có hộ/hộ đã đi trả `404` |
| GET | `/households/{id}` | `ADMIN`/`STAFF` | Chi tiết hộ + thông tin `account` + danh sách thành viên (cả `active = true` và `active = false`) |
| GET | `/households/{id}/events` | `ADMIN`/`STAFF` | Lịch sử `ResidenceEventResponse` thuộc hộ |
| GET | `/household-intake/apartment-candidates`, `/households/apartment-candidates` | `ADMIN`/`STAFF` | Danh sách căn hộ đang trống (`move_out_date IS NULL` không tồn tại) |
| POST | `/household-intake`, `/households` | `ADMIN`/`STAFF` | Tiếp nhận đợt cư trú mới nguyên tử (căn đang trống + tài khoản `RESIDENT` mới + hộ mới + nhân khẩu `HEAD` mới + sự kiện `MOVE_IN`) |
| PUT | `/households/{id}` | `ADMIN`/`STAFF` | Cập nhật `moveInDate`, `note` (không cho sửa khi hộ đã chuyển đi; chặn `code` cũ) |
| PUT | `/households/{id}/representative` | `ADMIN`/`STAFF` | Đổi chủ hộ nguyên tử: chuyển `HEAD` sang thành viên đang `active`, cấp tài khoản `RESIDENT` mới, khóa & thu hồi phiên tài khoản cũ, xử lý chủ hộ cũ (đặt quan hệ mới hoặc rời hộ), ghi `CHANGE_REPRESENTATIVE` (và `MOVE_OUT` nếu chủ hộ cũ rời hộ) |
| POST | `/households/{id}/move-out` | `ADMIN`/`STAFF` | Xác nhận cả hộ chuyển đi: nhận `{moveOutDate, reason}`, chặn ngày tương lai và ngày trước `moveInDate`, đánh dấu toàn bộ nhân khẩu `active = false`, khóa & thu hồi phiên tài khoản `RESIDENT`, ghi sự kiện `MOVE_OUT`, giải phóng căn hộ về `VACANT` |

Payload tiếp nhận (`POST /household-intake` hoặc `POST /households`):

```json
{
  "apartmentId": 1,
  "moveInDate": "2026-12-01",
  "note": null,
  "account": {"username": "head_demo", "password": "<mat-khau-khoi-tao>", "email": null},
  "representative": {
    "fullName": "Chủ hộ demo",
    "birthDate": "1990-01-01",
    "gender": "MALE",
    "phone": "0900000001",
    "identityNumber": null,
    "note": null
  }
}
```

Payload đổi chủ hộ (`PUT /households/{id}/representative`):

```json
{
  "residentId": 2,
  "account": {"username": "head_moi", "password": "<mat-khau-khoi-tao>", "email": "moi@example.com"},
  "previousHeadMoveOut": false,
  "previousHeadRelationship": "Vợ",
  "effectiveDate": "2026-12-02",
  "reason": "Thay đổi chủ hộ theo nguyện vọng gia đình"
}
```

- Khi `previousHeadMoveOut = false`, `previousHeadRelationship` bắt buộc và không được là `HEAD`. Khi `previousHeadMoveOut = true`, chủ hộ cũ được chuyển `active = false` cùng sự kiện `MOVE_OUT` (giữ quan hệ không phải `HEAD`).
- Mỗi `households` là một đợt cư trú độc lập gắn `user_id NOT NULL UNIQUE`. Khi tiếp nhận hộ mới (hoặc hộ cũ chuyển lại/chuyển căn), luôn tạo bản ghi hộ mới với tài khoản `RESIDENT` riêng; căn trống mới nhận được (`uk_households_current_apartment`).

## Nhân khẩu và biến động (`ADMIN`/`STAFF`)

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/residents` | `q`, `apartmentId`, `householdId`, `active`/`status` (`true`/`false`), `page`, `size`, `sort` (`fullName`, `birthDate`, `active`, `createdAt`, `updatedAt`) |
| GET | `/residents/{id}` | Chi tiết nhân khẩu (`birthDate`, `gender`, `relationship`, `representative`, `phone`, `identityNumber`, `active`, `note`) |
| GET | `/residents/{id}/events` | Lịch sử `ResidenceEventResponse` của nhân khẩu |
| POST | `/residents` | Thêm thành viên vào hộ đang cư trú (`householdId`, `fullName`, `birthDate`, `gender`, `relationship`, `phone`, `identityNumber`, `note`), ghi `MOVE_IN` |
| PUT | `/residents/{id}` | Cập nhật nhân khẩu đang `active` (`fullName`, `birthDate`, `gender`, `relationship`, `phone`, `identityNumber`, `note`), ghi `UPDATE` với `beforeSnapshot`/`afterSnapshot` |
| POST | `/residents/{id}/move-out` | Ghi nhận thành viên rời hộ / qua đời (`{effectiveDate, reason}`): chặn ngày tương lai và trước `moveInDate`, chặn trực tiếp trên `HEAD`, giữ bản ghi với `active = false` và ghi `MOVE_OUT` |

- `birthDate` (không ở tương lai) và `gender` (`MALE`/`FEMALE`/`OTHER`) là bắt buộc trên cả tạo mới và cập nhật nhân khẩu.
- `identityNumber` tùy chọn (8–20 ký tự chữ/số, chuẩn hóa in hoa), duy nhất trong tập `active = true` (`uk_residents_active_identity_number`, trùng trả `409 RESIDENT_IDENTITY_NUMBER_TAKEN`). Người đã rời hộ (`active = false`) giải phóng CCCD để tiếp nhận lại ở đợt/hộ mới.
- Không hỗ trợ `DELETE` nhân khẩu hay hộ gia đình.

## Cổng liên hệ & yêu cầu của `RESIDENT`

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/households/me` | `RESIDENT` có hộ đang cư trú (`move_out_date IS NULL`) đọc chi tiết hộ hiện tại từ phiên; quản trị (`ADMIN`/`STAFF`) nhận `403` |
| GET | `/household-contacts/household` | Endpoint tương thích cho `RESIDENT` đọc hộ đang cư trú hiện tại từ phiên |
| GET | `/household-contacts` | Danh sách thành viên đang `active` trong hộ hiện tại (`id`, `fullName`, `relationship`, `phone`) |
| PUT | `/household-contacts/members/{id}/phone` | `RESIDENT` cập nhật `{phone: string|null}` trực tiếp cho thành viên đang `active` thuộc hộ mình |
| GET | `/residence-requests/members/{id}` | `RESIDENT` đọc thông tin chuẩn hóa (`fullName`, `birthDate`, `gender`, `relationship`, `identityNumber`) của thành viên đang `active` thuộc hộ mình |
| POST | `/residence-requests/add-member` | `RESIDENT` gửi đề nghị thêm thành viên mới `{reason, data, phone, startDate, note}` -> tạo yêu cầu `PENDING`, chưa tạo nhân khẩu |
| POST | `/residence-requests` | `RESIDENT` gửi đề nghị sửa hồ sơ thành viên `{residentId, reason, data}` -> tạo yêu cầu `PENDING` |
| POST | `/residence-requests/remove-member` | `RESIDENT` gửi đề nghị báo thành viên rời hộ / qua đời `{residentId, effectiveDate, reason}` (chặn `HEAD`) -> `PENDING` |
| POST | `/residence-requests/change-representative` | `RESIDENT` gửi đề nghị đổi chủ hộ `{residentId, previousHeadMoveOut, previousHeadRelationship?, effectiveDate, reason}` -> `PENDING` |
| POST | `/residence-requests/move-out-household` | `RESIDENT` gửi đề nghị xác nhận cả hộ chuyển đi `{moveOutDate, reason}` (cho phép đề xuất ngày dự kiến tương lai) -> `PENDING` |
| POST | `/residence-requests/registrations` | `RESIDENT` gửi đề nghị `PERMANENT_RESIDENCE` / `TEMPORARY_RESIDENCE` / `TEMPORARY_ABSENCE` (`residentId` hoặc `newResident` khi tạm trú mới, `startDate`, `endDate?`, `addressOrDestination?`, `reason`) -> `PENDING` |
| GET | `/residence-requests/mine` | `RESIDENT` xem `{ items, statistics: { PENDING, APPROVED, REJECTED, CANCELLED }, totalElements, totalPages, page, size }` hỗ trợ lọc `status`, `requestType`, `q` |
| GET | `/residence-requests` | `ADMIN`/`STAFF` xem/lọc (`status`, `requestType`, `q`, `page`) tất cả yêu cầu để xét duyệt; `RESIDENT` chỉ xem yêu cầu mình gửi trong hộ hiện tại |
| GET | `/residence-requests/statistics` | `ADMIN`/`STAFF` đọc thống kê tổng số yêu cầu theo `PENDING`, `APPROVED`, `REJECTED`, `CANCELLED` |
| PUT | `/residence-requests/{id}/review` | `ADMIN`/`STAFF` duyệt hoặc từ chối (`{approved, note?, account?, effectiveDate?}`); duyệt nguyên tử cho cả 8 loại yêu cầu + ghi `residence_events` / `residence_registrations`. Riêng `CHANGE_REPRESENTATIVE` yêu cầu `account`; `MOVE_OUT_HOUSEHOLD` từ chối duyệt nếu ngày hiệu lực ở tương lai |
| PUT | `/residence-requests/{id}/cancel` | `RESIDENT` hủy yêu cầu `PENDING` của chính mình |

## Đăng ký thường trú / tạm trú / tạm vắng (`/api/residence-registrations`)

| Method | URL | Quyền / nội dung |
|---|---|---|
| GET | `/residence-registrations` | `ADMIN`/`STAFF` tra cứu phân trang toàn khu (`q`, `householdId`, `residentId`, `registrationType`, `status`, `effectiveState`, `asOfDate`, `page`, `size`, `sort`); `RESIDENT` chỉ xem đăng ký thuộc hộ đang cư trú của mình (trả `403` nếu truy vấn hộ/nhân khẩu khác) |
| GET | `/residence-registrations/{id}` | Xem chi tiết hồ sơ đăng ký; `RESIDENT` bị chặn nếu thuộc hộ khác |
| POST | `/residence-registrations` | `ADMIN`/`STAFF` tạo trực tiếp hồ sơ `PERMANENT_RESIDENCE`, `TEMPORARY_RESIDENCE` (chọn `residentId` có sẵn hoặc `newResident` tạm trú mới với CCCD 12 số) hoặc `TEMPORARY_ABSENCE`; chặn chồng lấn `ACTIVE` cùng loại + cùng nhân khẩu; ghi `REGISTER_RESIDENCE` (và `MOVE_IN` nếu có người tạm trú mới) |
| POST | `/residence-requests/registrations` | Luồng cư dân gửi yêu cầu tạo đăng ký để Ban quản trị duyệt |
| POST | `/residence-registrations/{id}/end` | `ADMIN`/`STAFF` kết thúc/hủy đăng ký đang `ACTIVE` (`{effectiveDate, reason}`) -> đặt `ENDED` (hoặc `CANCELLED` nếu `effectiveDate < startDate`), ghi `ended_by` và sự kiện `END_REGISTRATION` |

Cho phép cùng một nhân khẩu đồng thời giữ đăng ký `PERMANENT_RESIDENCE` và `TEMPORARY_ABSENCE` đang hiệu lực mà không tự đặt `residents.active = FALSE`. Khi thành viên rời hộ hoặc cả hộ chuyển đi, các đăng ký `TEMPORARY_RESIDENCE` / `TEMPORARY_ABSENCE` đang `ACTIVE` sẽ tự động đóng và ghi `END_REGISTRATION`, đồng thời giữ nguyên lịch sử thường trú pháp lý.

`data` trong `ADD_RESIDENT` và `UPDATE_RESIDENT` sử dụng bộ trường `{ fullName, birthDate, gender, relationship, identityNumber }` (không chứa `status` hay `dateOfBirth`/`nationalId`; `birthDate` không ở tương lai và `gender` bắt buộc). Không dùng luồng `ADD_RESIDENT`/`UPDATE_RESIDENT` để gán `HEAD`, đổi chủ hộ hoặc chuyển cả hộ đi.

## Biến động cư trú (`ResidenceEventResponse`)

Các endpoint `GET /api/residence-events` (`ADMIN`/`STAFF` tra cứu phân trang toàn khu theo `q`, `eventType`, `householdId`, `apartmentId`, `residentId`, `fromDate`, `toDate`, `page`, `size`, `sort`), `GET /api/households/{id}/events`, `GET /api/residents/{id}/events` (`ADMIN`/`STAFF`) và `GET /api/apartments/{id}/events` (`ADMIN`/`STAFF`) trả danh sách biến động theo thứ tự mặc định `effectiveDate DESC, recordedAt DESC, id DESC`:

```json
{
  "id": "10",
  "residentId": "5",
  "residentName": "Nguyễn Văn B",
  "householdId": "2",
  "apartmentId": "1",
  "apartmentCode": "CH-000001",
  "eventType": "MOVE_OUT",
  "effectiveDate": "2026-12-01",
  "reason": "Chuyển ra ở riêng",
  "beforeSnapshot": "{...}",
  "afterSnapshot": "{...}",
  "recordedById": "1",
  "recordedByName": "Quản trị viên",
  "recordedAt": "2026-12-01T10:15:30Z"
}
```

Loại biến động hỗ trợ trong schema `residence_events`: `MOVE_IN`, `MOVE_OUT`, `TRANSFER_HOUSEHOLD`, `TRANSFER_APARTMENT`, `UPDATE`, `CHANGE_REPRESENTATIVE`, `REGISTER_RESIDENCE`, `END_REGISTRATION`.

# Quy tắc mật khẩu

Quản lý tài khoản chỉ cho tạo/gán `ADMIN`, `STAFF` hoặc `RESIDENT`. Tạo tài khoản, cấp tài khoản chủ hộ khi tiếp nhận/đổi chủ hộ và đổi mật khẩu: tối thiểu **6 ký tự**, tối đa **72 byte UTF-8**, không chỉ gồm khoảng trắng và không tự trim mật khẩu.
