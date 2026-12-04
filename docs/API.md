# API hiện tại của BlueMoon

Prefix `/api`; JSON UTF-8. Đã triển khai danh mục phí, đợt thu phí/đơn giá và thời gian độc lập (**V22**). Settings/chốt lịch đã gỡ khỏi nghiệp vụ; dữ liệu cũ chỉ lưu trữ. [Spec](../BlueMoon_v1.0_Codex_Spec.md) mô tả đích v1.0. Chưa triển khai bắt đầu thu thật, hóa đơn, thông báo, QR hoặc đóng góp.

## Đợt thu phí và đơn giá — Phase 10 (V22)

Frontend giữ `/fee-periods` và `/fee-periods/:id`, chỉ ADMIN/STAFF. UI dùng thuật ngữ Đợt thu phí, nhập giá kiểu Việt Nam (5.000 hoặc 5.000,50), gửi unitPrice dưới dạng chuỗi canonical 5000.00/5000.50, không tính tiền bằng Number. Không có nút bắt đầu hoặc khóa/mở khóa giá thủ công. Chi tiết/quay lại giữ bộ lọc/trang.

Chỉ ADMIN/STAFF cho mọi `/fee-periods` và `/fee-periods/**`, kể cả GET. RESIDENT nhận 403; thiếu/hết phiên nhận 401. Thao tác ghi cần CSRF và kiểm tra lại người gọi trong transaction bằng AdminWriteGuard, không nhận createdBy/userId/role do client gửi.

| Method | URL | Payload / kết quả |
|---|---|---|
| POST | `/fee-periods` | `{year,month,name,description?,dueDate,expectedEndDate}`; 201, Location, OPEN/chưa bắt đầu |
| PUT | `/fee-periods/{id}` | `{name,description?}`; chỉ trước bắt đầu, không đổi tháng/năm |
| GET | `/fee-periods` | `q`, `year`, `month`, `status` cũ và/hoặc `state`, `page`, `size`, `sort`; PageResponse |
| GET | `/fee-periods/statistics` | `{total,notStarted,collecting,ended}` toàn bộ, không chỉ trang hiện tại |
| GET | `/fee-periods/{id}` | `{period,items}`; bao gồm giá đã khóa/kỳ CLOSED/loại phí đã ngừng dùng |
| POST | `/fee-periods/{id}/items` | `{feeTypeId,unitPrice}`; 201 và Location tới dòng giá theo loại phí |
| GET | `/fee-periods/{id}/items/{feeTypeId}` | Chi tiết đơn giá của loại phí trong kỳ |
| PUT | `/fee-periods/{id}/items/{feeTypeId}` | `{unitPrice}`; không thay loại phí, đơn vị hoặc kỳ |
| DELETE | `/fee-periods/{id}/items/{feeTypeId}` | 204; chỉ trước bắt đầu, đánh dấu không áp dụng trong bản cấu hình, không xóa danh mục |
| POST | `/fee-periods/{id}/close` | Không body hoặc `{}`; chỉ đợt đang thu mới kết thúc, đợt chưa bắt đầu trả 409 FEE_PERIOD_NOT_STARTED; CLOSED gọi lại không đổi closedAt |

Validation và hợp đồng:

- Năm nguyên 1–9999, tháng nguyên 1–12; unique năm/tháng. Name bắt buộc/không trắng/tối đa 150 ký tự, description tùy chọn/tối đa 500. `displayName` vẫn là MM/YYYY suy ra để giữ tương thích; `name` là tên người dùng đặt. Không chỉnh năm/tháng sau tạo.
- Đơn giá BigDecimal/DECIMAL(15,2), phải dương, tối đa 13 chữ số nguyên và 2 số lẻ; không tự làm tròn input vượt scale. API nhận số thập phân hoặc chuỗi thập phân; response `unitPrice` luôn là **chuỗi** với hai số lẻ để client không mất độ chính xác. Đơn vị cố định VND/M2/MONTH, không nhận từ client. Không hardcode đơn giá thực tế.
- Một feeTypeId chỉ có một dòng trong kỳ. Khi thêm hoặc sửa, kỳ phải OPEN, pricingLockedAt NULL và loại phí phải đang active. Phí ngừng dùng vẫn giữ mọi dòng giá cũ và được tra cứu; kích hoạt lại rồi mới tiếp tục cấu hình nếu kỳ chưa khóa/đóng. PUT chỉ sửa dòng đã tồn tại; không phải upsert.
- FeePeriodResponse giữ các trường cũ và bổ sung `name,description,displayState,collectionStartedAt,dueDate,expectedEndDate,managementUnitPrice,serviceUnitPrice,managementFeeState,serviceFeeState`. Giá là chuỗi hoặc null; trạng thái khoản phí APPLIES/NOT_CONFIGURED/NOT_APPLICABLE. Loại đã bỏ khỏi bản cấu hình không xuất hiện trong `items`; thêm lại khôi phục cùng dòng với giá mới, không thêm trùng. Dòng giá giữ `{id,feeTypeId,feeCode,feeName,feeActive,unit,unitPrice,createdAt}`. List lấy giá theo tập ID; thời gian đọc trực tiếp từ fee_periods, không đọc archive lịch hoặc gọi từng dòng/N+1.
- `q` tối đa 150 ký tự, tìm tên hoặc MM/YYYY/YYYY-MM/năm, escape wildcard. `state` rỗng hoặc NOT_STARTED/COLLECTING/ENDED, suy từ OPEN+pricing_locked_at/CLOSED; status cũ OPEN/CLOSED vẫn được hỗ trợ. Không suy từ collectionStartedAt vì legacy có thể thiếu mốc. Page từ 0, size 1–100. Sort year/month/name/status/expectedEndDate/createdAt/closedAt/pricingLockedAt, thêm id ổn định.
- JSON ngoài DTO bị 400: status/pricingLockedAt/createdBy khi tạo, year/month khi PUT metadata, feeName/unit khi tạo giá, feeTypeId khi PUT giá, trường dư trong body kết thúc. Không có DELETE đợt thu, API mở lại hoặc khóa/mở khóa giá thủ công.
- 409: FEE_PERIOD_EXISTS, PERIOD_FEE_ITEM_EXISTS, FEE_PERIOD_CLOSED, FEE_PERIOD_PRICING_LOCKED, FEE_TYPE_INACTIVE. 404: FEE_PERIOD_NOT_FOUND, PERIOD_FEE_ITEM_NOT_FOUND hoặc FEE_TYPE_NOT_FOUND. Unique database bảo vệ cả các request tạo đồng thời, lỗi trùng kèm fieldErrors. Sai input 400; quyền/phiên/CSRF theo quy ước chung.

Transaction và ranh giới Phase 11:

- Mọi thay đổi đơn giá và đóng kỳ đều khóa PESSIMISTIC_WRITE trên **cùng dòng fee_periods**. Cấu hình khóa thêm dòng fee_types để đồng bộ với ngừng dùng; trạng thái kỳ/phí và giá được refresh bằng locking read, kể cả khi caller đã có entity hoặc snapshot MySQL REPEATABLE READ cũ. Sửa giá chỉ thay dòng được chọn trong kỳ chưa khóa, không xóa giá kỳ khác hay giá lịch sử.
- `FeePeriodPricingService.lockForIssuance(actor,periodId)` là boundary nội bộ MANDATORY, caller phải có transaction. Kiểm tra OPEN và đủ cả SERVICE/MANAGEMENT đang áp dụng (rỗng: 422 FEE_PERIOD_PRICING_EMPTY, thiếu khoản: 422 FEE_PERIOD_PRICING_INCOMPLETE), bỏ qua các dòng applicable=false. Lấy giá bằng locking/current reads, khóa phí theo ID, đặt pricing_locked_at một lần, trả DTO bất biến. Phase 11 phải dùng BillingContext boundary dùng thời gian riêng của đợt và lưu hóa đơn nguyên tử; không có HTTP endpoint bắt đầu/khóa thủ công ở Phase 10.
- Phase 11 phải gọi service này **trước khi thay đổi dữ liệu phát hành**, rồi tạo hóa đơn/snapshot trong cùng transaction; mọi lỗi sau đó phải rollback cả khóa giá. Phải giữ khóa kỳ tới commit và cùng thứ tự khóa người gọi → kỳ → dữ liệu đơn giá/loại phí. Không tách thành transaction REQUIRES_NEW, không dùng read thông thường có snapshot cũ để lấy giá phát hành. Chưa tạo hóa đơn, tính tiền hoặc triển khai task Phase 11 tại đây.
- Đóng kỳ không yêu cầu đã thu hết tiền, không sửa đơn giá và không chuyển trạng thái hóa đơn. Kỳ đóng không cho cấu hình/phát hành mới; nghiệp vụ thanh toán Phase 11 vẫn phải cho thu hóa đơn cũ mà không áp điều kiện kỳ OPEN. Không có API thanh toán trong 10A.

## Danh mục khoản phí — Phase 9A

Frontend Phase 9B: trang `/fee-types`, route và menu chỉ ADMIN/STAFF. Form tạo chỉ gửi `{code,name,description}`, form sửa chỉ `{name,description}`; trạng thái dùng PATCH riêng sau ConfirmDialog. Bảng/chi tiết lấy dữ liệu thật từ các endpoint dưới đây; đơn vị hiển thị VNĐ/m²/tháng theo BY_AREA, không có trường đơn giá. Không bổ sung endpoint hoặc thay hợp đồng 9A.

Tất cả endpoint `/fee-types` và `/fee-types/**` chỉ dành cho ADMIN/STAFF; RESIDENT nhận 403, thiếu phiên nhận 401. Mọi thao tác ghi cần CSRF và kiểm tra lại tài khoản/`auth_version` trong transaction.

| Method | URL | Payload / query |
|---|---|---|
| POST | `/fee-types` | `{code,name,description?}`; trả 201 và Location |
| PUT | `/fee-types/{id}` | `{name,description?}`; thay tên/mô tả, bỏ mô tả hoặc chuỗi trống lưu NULL |
| GET | `/fee-types/{id}` | Chi tiết, kể cả loại đã ngừng dùng |
| GET | `/fee-types` | `q`, `code`, `active`, `page`, `size`, `sort` |
| PATCH | `/fee-types/{id}/status` | `{active:true|false}`; ngừng sử dụng/kích hoạt lại, giữ ID/mã và dữ liệu lịch sử |

- Mã chỉ SERVICE/MANAGEMENT; khi tạo chuẩn hóa trim và uppercase. Tên trim, bắt buộc 1–120 ký tự; mô tả tùy chọn tối đa 500 ký tự, trim và trống thành NULL. Tên duy nhất theo collation MySQL `utf8mb4_unicode_ci` (không phân biệt hoa/thường/dấu), kể cả loại đang ngừng dùng. Mã cũng không được tái sử dụng sau ngừng dùng.
- Response: `{id,code,name,description,calculationMethod,active,createdAt,updatedAt}`. ID là chuỗi BIGINT; `calculationMethod` luôn BY_AREA (m²/tháng), active mặc định true. Không có đơn giá, kỳ thu hay số tiền.
- Mã và cách tính cố định sau tạo. JSON có trường dư (`unitPrice`, `price`, `calculationMethod`, `code` trong PUT, v.v.) bị từ chối 400; không âm thầm bỏ qua. Không cung cấp DELETE, trả 405 với quản trị có CSRF hợp lệ.
- `q` tối đa 120 ký tự, tìm mã/tên/mô tả; `%`, `_`, `!` được escape thành ký tự thường. `code` rỗng hoặc SERVICE/MANAGEMENT; `active` rỗng hoặc `true`/`false`. Trang từ 0, size 1–100, mặc định 20. Sort mặc định `code,asc`, cho phép code/name/active/createdAt/updatedAt với asc/desc, thêm id để ổn định thứ tự. Response phân trang theo quy ước chung.
- Trùng mã/tên trả 409 `FEE_TYPE_CODE_TAKEN`/`FEE_TYPE_NAME_TAKEN`, kèm `fieldErrors`. Unique database bảo vệ cả thao tác đồng thời; không chỉ kiểm tra trước khi lưu. Không tìm thấy trả 404 `FEE_TYPE_NOT_FOUND`. Đổi trạng thái cùng giá trị là thao tác an toàn, không tạo bản ghi mới.

Liên kết Phase 10A đã triển khai: `period_fee_items.fee_type_id` tham chiếu `fee_types.id` BIGINT bằng FK RESTRICT, unique `(fee_period_id,fee_type_id)`; đơn vị VND/M2/MONTH và đơn giá dương nằm ở từng kỳ, không thêm vào fee_types. Cấu hình giá khóa/kiểm tra lại loại phí active trong cùng transaction, đồng bộ với PATCH status. Ngừng dùng không xóa dữ liệu kỳ hoặc chứng từ cũ; hóa đơn sau này lưu snapshot tên theo đặc tả. API và giao diện đợt thu ở mục Phase 10 phía trên; Settings lịch chung đã gỡ. Danh mục ban đầu rỗng; tạo SERVICE và MANAGEMENT qua POST, không seed đơn giá hay tự tạo loại phí khác.

## Xác thực, phân trang và lỗi chung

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

## Thời gian độc lập của đợt thu — V22

- POST `/api/fee-periods` bắt buộc dueDate và expectedEndDate (ISO yyyy-MM-dd), ngoài year/month/name và description tùy chọn. Không dùng Settings hoặc tự sinh ngày. End >= due; năm 1–9999. Giá và trạng thái bắt đầu không thay đổi khi tạo.
- GET `/api/fee-periods/{id}/timing`: `{periodId,revision,actualStartedAt,dueDate,expectedEndDate,actualEndedAt,canEdit,canEditDueDate,blockedReason}`. Không có plannedStartDate/reminder/collection/wait/schedule version. Ngày thực tế thiếu trả null, không suy từ pricingLockedAt.
- PUT cùng URL: `{expectedRevision,expectedEndDate,dueDate?,reason?}`. Trước bắt đầu được sửa cả hai; sau bắt đầu chỉ sửa end, body thay due bị 409 FEE_PERIOD_DEADLINE_LOCKED. Bỏ due trong body thì giữ hạn hiện có. End không trước due hoặc ngày thực tế bắt đầu theo giờ Việt Nam; reason tùy chọn tối đa 500. Revision cũ 409, CLOSED 409, cùng dữ liệu no-op. ADMIN/STAFF, CSRF bắt buộc; RESIDENT 403.
- GET `/{id}/timing/history?page=0&size=10`: PageResponse, tối đa 100/trang, id giảm dần; có ngày kết thúc cũ/mới, previousDueDate/newDueDate, actor/name/time/reason. Mốc hạn của audit cũ không biết thì null. Endpoint chỉ đọc, không sửa/xóa lịch sử.
- **Đã gỡ** `/api/billing-settings` và `/api/fee-periods/{id}/schedule` (GET/POST); không còn nghiệp vụ chốt/preview/Settings chung. Bảng lịch cũ chỉ lưu trữ; không có entity/service/controller vận hành chúng. Không có API bắt đầu/phát hành/thanh toán ở Phase 10.
- `FeePeriodBillingContextService.forIssuance` là boundary MANDATORY chuẩn bị cho Phase 11, trả timing độc lập và pricing; đòi OPEN, hai ngày hợp lệ, đủ hai loại phí. Caller Phase 11 phải lưu hóa đơn/nghĩa vụ cùng transaction; thất bại rollback cả giá khóa và bắt đầu thực tế. Chưa kết nối HTTP hoặc scheduler, không có lịch nhắc/ngày đến thu/chờ trong hợp đồng này.
- V22 copy hạn có thật từ snapshot cũ, không sửa expected_end_date/start/close/giá hoặc audit cũ. Legacy thiếu hạn: pending được nhập rõ ràng, active cần đối chiếu; không tự gia hạn khi chưa có nghiệp vụ đồng bộ hóa đơn. Ngày kết thúc chỉ là mốc quản lý, không tự CLOSED. Công nợ/hóa đơn cũ vẫn được thanh toán sau kết thúc theo Phase 11/12.

# Phiếu thu và chứng từ (Phase 14 — V24)

## Endpoints HTTP chỉ đọc (Immutable Receipts)

Phiếu thu là chứng từ kế toán bất biến: **không có** endpoint `POST`/`PUT`/`PATCH`/`DELETE` trên `/api/receipts` hoặc `/api/receipts/{id}` (gửi các method này trả `405 METHOD_NOT_ALLOWED`).

| Method & Path | Quyền | Mô tả & Tham số |
| --- | --- | --- |
| `GET /api/receipts` | `ADMIN`, `STAFF`, `RESIDENT` | Danh sách phiếu thu phân trang (`page`, `size`, `sort` thuộc `{paidAt, amount, receiptCode, createdAt}`, mặc định `paidAt,desc`). Hỗ trợ lọc `fromDate`, `toDate` (`YYYY-MM-DD`, quy đổi theo ranh giới ngày giờ Việt Nam `Asia/Ho_Chi_Minh`, bắt buộc `fromDate <= toDate`), `receiptType` (`INVOICE`/`DONATION`), `paymentMethod` (`CASH`/`QR`), `householdId`, `donationCampaignId`, `invoiceId`, `q` (tìm theo mã phiếu, căn hộ, người nộp, tiêu đề). Với `RESIDENT`: chỉ trả phiếu có `payer_user_id == currentUser.id`; truyền `householdId` của hộ khác trả `403 FORBIDDEN`. |
| `GET /api/receipts/me` | `ADMIN`, `STAFF`, `RESIDENT` | Alias danh sách chứng từ của tài khoản đang đăng nhập (`fromDate`, `toDate`, `receiptType`, `paymentMethod`, `q`, `page`, `size`, `sort`), luôn giới hạn `payer_user_id == currentUser.id` đối với `RESIDENT`. |
| `GET /api/receipts/{id}` | `ADMIN`, `STAFF`, `RESIDENT` | Chi tiết một phiếu thu kèm `items` snapshot, `payerUserId`, `payerName`, `confirmedById`, `confirmedByName`, `paymentChannel`, `paidAt`, `note`. Với `RESIDENT`: chỉ xem được khi `payer_user_id == currentUser.id`, trả `403 FORBIDDEN` nếu chứng từ thuộc tài khoản khác — bao gồm chứng từ của chủ hộ cũ trên cùng hộ/căn hộ sau khi đổi chủ hộ (`T27`) hoặc chuyển đến mới. |

## Hợp đồng nội bộ cho Phase 11–12 & Phase 13 (`ReceiptService`)

- `ReceiptService.createInvoiceReceipt(CreateInvoiceReceiptCommand)` (`@Transactional` tham gia giao dịch thanh toán hóa đơn ở Phase 11–12): khóa hàng hộ gia đình trước khi kiểm tra trùng `invoiceId`, từ chối kênh chứa `PENDING`/`MISMATCH`/`FAILED`, bắt buộc `payerUserId` (`RESIDENT`) và `confirmedByUserId` (`ADMIN`/`STAFF` khi `CASH`), trùng `invoiceId` trả `409 RECEIPT_ALREADY_EXISTS`.
- `ReceiptService.createDonationReceipt(CreateDonationReceiptCommand)` (`@Transactional` tham gia giao dịch thu đóng góp ở Phase 13): chỉ nhận `PaymentMethod.CASH` có `confirmedByUserId` (`ADMIN`/`STAFF`), cho phép một hộ đóng góp nhiều lần trong cùng `donationCampaignId`, tự gắn `payerUserId` theo tài khoản chủ hộ nếu hộ đang cư trú (`null` nếu hộ đã chuyển đi) và giữ nguyên snapshot tên chủ hộ/căn hộ tại thời điểm thu.

## Phase 13 — Đóng góp tự nguyện (V25)

| Method | Endpoint | Quyền | Mô tả |
| --- | --- | --- | --- |
| GET | `/donation-campaigns` | `ADMIN`, `STAFF`, `RESIDENT` | Danh sách phân trang, lọc `status=OPEN/CLOSED`, tìm `q`; cư dân chỉ đọc thông tin đợt. |
| POST | `/donation-campaigns` | `ADMIN`, `STAFF` | Tạo đợt với `name`, `purpose`, `startsOn`, `endsOn`; mã được sinh tự động. |
| PUT | `/donation-campaigns/{id}` | `ADMIN`, `STAFF` | Sửa khi đợt còn OPEN và trước ngày bắt đầu. |
| POST | `/donation-campaigns/{id}/close` | `ADMIN`, `STAFF` | Đóng đợt; không mở lại. |
| POST | `/donation-campaigns/{id}/donations` | `ADMIN`, `STAFF` | `{householdId, amount, note?}`; tiền mặt VND số nguyên dương, chỉ trong thời gian OPEN; phát hành phiếu DONATION và cho phép nhiều lần/hộ. Không tạo công nợ. |
| GET | `/donation-campaigns/{id}/statistics` | `ADMIN`, `STAFF` | Tổng tiền thực thu, số hộ DISTINCT và số giao dịch từ phiếu DONATION. |

Lịch sử hộ tra qua `GET /receipts?receiptType=DONATION&householdId={id}`; RESIDENT vẫn bị giới hạn theo `payer_user_id` hiện tại và không kế thừa phiếu của chủ hộ cũ. CSRF bắt buộc cho thao tác ghi. QR đóng góp chưa hỗ trợ.

# Quy tắc mật khẩu

Quản lý tài khoản chỉ cho tạo/gán `ADMIN`, `STAFF` hoặc `RESIDENT`. Tạo tài khoản, cấp tài khoản chủ hộ khi tiếp nhận/đổi chủ hộ và đổi mật khẩu: tối thiểu **6 ký tự**, tối đa **72 byte UTF-8**, không chỉ gồm khoảng trắng và không tự trim mật khẩu.
