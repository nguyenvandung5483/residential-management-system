# Phase 7 — API hộ gia đình, người đại diện và cư dân

GET `/api/households`, `/api/households/{id}`, `/api/residents`, `/api/residents/{id}` dành cho `ADMIN`, `STAFF` và `OWNER`. `OWNER` chỉ xem được hộ và cư dân thuộc các căn hộ gắn với tài khoản của mình; truy cập đối tượng ngoài phạm vi trả `404`. `GET /api/households/apartment-candidates`, mọi `POST`/`PUT` trên `/api/households`, `/api/residents` và `POST /api/apartments/{id}/copy-representative-payer` chỉ dành cho `ADMIN` và yêu cầu CSRF. Backend khóa bản ghi tài khoản người thực hiện và kiểm tra lại `active`/`role`/`auth_version` trong transaction trước khi ghi. Thiếu phiên: `401`; sai vai trò: `403 FORBIDDEN`; thiếu CSRF: `403 CSRF_INVALID`.

## Migration V7

`V7__create_households_and_residents.sql` tạo:

- `household_code_sequence`: bộ đếm sinh mã tự động `HG-000001`.
- `households`: `code` (`UNIQUE uk_households_code`), `apartment_id` (`NULL` khi chuyển đi ở phase sau, `UNIQUE uk_households_apartment`), `representative_resident_id` (`UNIQUE uk_households_representative`, composite FK `fk_households_representative_member` tới `residents(id, household_id)`), `status` (`ACTIVE`/`INACTIVE`), `move_in_date` (`DATE`), `note`, `created_at`, `updated_at`.
- `residents`: `household_id` (`FK` tới `households`), `full_name`, `date_of_birth` (`DATE`), `gender` (`MALE`/`FEMALE`/`OTHER`), `relationship`, `phone`, `national_id` (`UNIQUE uk_residents_national_id`), `email`, `status` (`RESIDING`/`TEMPORARY_RESIDENT`/`TEMPORARY_ABSENT`/`MOVED_OUT`), `note`, `created_at`, `updated_at`.

## GET /api/households

Query: `q` tìm một phần mã hộ, mã căn hộ hoặc họ tên người đại diện (trim, không phân biệt hoa/thường, tối đa 120 ký tự, escape `%`, `_`, `!`); `status` bỏ trống hoặc `ACTIVE`/`INACTIVE`; `apartmentId` tùy chọn; `page` từ 0; `size` 1–100, mặc định 20; `sort` mặc định `code,asc` (cho phép `code`, `status`, `moveInDate`, `createdAt`, `updatedAt` + `asc`/`desc` kèm `id`).

`memberCount` đếm số thành viên có `status <> 'MOVED_OUT'` thuộc hộ (bao gồm `RESIDING`, `TEMPORARY_RESIDENT`, `TEMPORARY_ABSENT`). ID trả dạng chuỗi, `moveInDate` dạng `YYYY-MM-DD`, thời điểm ISO 8601 UTC.

## GET /api/households/apartment-candidates

Chỉ `ADMIN`. Trả danh sách căn hộ đang `ACTIVE` và chưa có hộ hiện tại (`PageResponse`, tối đa 20 căn mỗi trang, tìm theo mã căn `q`), kèm thông tin tài khoản `owner` (nếu có) để giao diện gợi ý sẵn vào biểu mẫu tạo người đại diện.

## GET /api/households/{id}

Response `200` trả `HouseholdDetailResponse` gồm thông tin hộ, `apartment` tóm tắt, `representative` tóm tắt, `memberCount` và danh sách `members` (`ResidentResponse[]`).

## POST /api/households

Chỉ `ADMIN`. Tạo hộ gia đình và người đại diện trong **cùng một `@Transactional`**:

```json
{
  "code": null,
  "apartmentId": 1,
  "moveInDate": "2026-11-01",
  "note": "Hộ gia đình tầng 1",
  "representative": {
    "fullName": "Nguyễn Văn An",
    "dateOfBirth": "1990-04-15",
    "gender": "MALE",
    "phone": "0901234567",
    "nationalId": "001090012345",
    "email": "an@example.com",
    "status": "RESIDING",
    "note": null
  }
}
```

- `code`: tùy chọn; nếu bỏ trống/null thì tự sinh dạng `HG-000001` bằng khóa `household_code_sequence`. Nếu nhập thì kiểm tra `1–32` ký tự ASCII và trùng (`409 HOUSEHOLD_CODE_TAKEN`).
- `apartmentId`: bắt buộc; khóa bản ghi căn hộ (`FOR UPDATE`), phải đang `ACTIVE` (`422 APARTMENT_INACTIVE` nếu ngừng sử dụng) và chưa có hộ (`409 HOUSEHOLD_APARTMENT_OCCUPIED`).
- `representative`: bắt buộc; `fullName` bắt buộc (`1–120` ký tự); `phone`, `nationalId`, `email`, `dateOfBirth`, `gender` tùy chọn; `dateOfBirth` không ở tương lai theo giờ Việt Nam; `status` mặc định `RESIDING` (không cho `MOVED_OUT`). Người đại diện được gán `relationship = "Chủ hộ"`.
- Nếu xảy ra lỗi ở bước tạo người đại diện hoặc gắn đại diện, toàn bộ transaction (bao gồm bản ghi `households`) được rollback.

Thành công trả `201 Created`, `Location: /api/households/{id}`, body `HouseholdDetailResponse`.

## PUT /api/households/{id}

Chỉ `ADMIN`. Chỉ cho phép cập nhật `moveInDate` và `note`. Không cho nhận `apartmentId`, `code`, `status`, `representativeResidentId` hay trường lạ (`@JsonAnySetter` trả `400 INVALID_REQUEST`). Nghiệp vụ chuyển căn hộ thuộc Phase 8.

## PUT /api/households/{id}/representative

Chỉ `ADMIN`. Body `{"residentId": 12}` (`@JsonAnySetter` chặn trường lạ). Khóa bản ghi hộ và cư dân đích:

- Hộ phải đang `ACTIVE` (`422 HOUSEHOLD_INACTIVE`).
- Cư dân phải thuộc chính hộ đó (`422 REPRESENTATIVE_NOT_IN_HOUSEHOLD`) và chưa `MOVED_OUT` (`422 REPRESENTATIVE_MOVED_OUT`).
- Idempotent nếu chọn lại chính người đại diện hiện tại. Khi đổi sang thành viên khác, đại diện cũ (nếu quan hệ là `"Chủ hộ"`) chuyển thành `"Thành viên"`, đại diện mới chuyển thành `"Chủ hộ"` và cập nhật `representative_resident_id`.

## GET /api/residents, GET /api/residents/{id}

Query danh sách: `q` tìm theo họ tên, SĐT, CCCD, mã hộ hoặc mã căn; `apartmentId`, `householdId` tùy chọn; `status` bỏ trống hoặc `RESIDING`/`TEMPORARY_RESIDENT`/`TEMPORARY_ABSENT`/`MOVED_OUT`; `page`, `size`, `sort` (mặc định `fullName,asc`, cho phép `fullName`, `dateOfBirth`, `status`, `createdAt`, `updatedAt`).

## POST /api/residents, PUT /api/residents/{id}

Chỉ `ADMIN`.

- `POST /api/residents`: bắt buộc `householdId`, `fullName`, `relationship`. Hộ phải đang `ACTIVE`. Không ép trẻ nhỏ phải có `phone` hay `nationalId` (cho phép `null`/trống; chuỗi trống được chuẩn hóa thành `NULL`). `nationalId` nếu có phải duy nhất (`409 RESIDENT_NATIONAL_ID_TAKEN`). `status` không nhận `MOVED_OUT`.
- `PUT /api/residents/{id}`: cập nhật hồ sơ (`fullName`, `dateOfBirth`, `gender`, `relationship`, `phone`, `nationalId`, `email`, `status`, `note`). **Không cho phép gửi `householdId`** (`@JsonAnySetter` trả `400 INVALID_REQUEST`); nghiệp vụ chuyển hộ thuộc Phase 8.

## Cập nhật API căn hộ

- `GET /api/apartments` và `GET /api/apartments/{id}` bổ sung `occupied` (suy ra từ hộ `ACTIVE` gắn với căn hộ, không lưu cột độc lập) và `household` (`null` nếu trống; ở chi tiết căn hộ kèm `representative` và danh sách `members`).
- `POST /api/apartments/{id}/copy-representative-payer`: chỉ `ADMIN`; sao chép họ tên và SĐT của người đại diện hộ hiện tại vào `payerName`/`payerPhone` của căn hộ (`422 HOUSEHOLD_REPRESENTATIVE_MISSING` nếu căn hộ chưa có hộ hoặc người đại diện).

Không hỗ trợ `DELETE` trên `/api/households` và `/api/residents` (`405 METHOD_NOT_ALLOWED`).
