package com.bluemoon.modules.household.dto;

import com.bluemoon.common.QueryUtils;
import com.bluemoon.modules.household.entity.RegistrationType;
import com.bluemoon.modules.resident.entity.Gender;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.Locale;

public record CreateHouseholdRequest(
        @NotNull(message = "Vui lòng chọn căn hộ")
        @Positive(message = "Căn hộ chưa hợp lệ")
        Long apartmentId,
        @NotNull(message = "Vui lòng nhập ngày chuyển vào")
        LocalDate moveInDate,
        @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
        String note,
        @NotNull(message = "Vui lòng nhập thông tin người đại diện")
        @Valid
        RepresentativeInput representative,
        @NotNull(message = "Vui lòng nhập tài khoản chủ hộ")
        @Valid
        AccountInput account,
        @Valid java.util.List<@NotNull @Valid MemberInput> members,
        RegistrationType registrationType,
        LocalDate registrationEndDate) {

    public CreateHouseholdRequest {
        note = QueryUtils.optional(note);
        members = members == null ? java.util.List.of() : java.util.List.copyOf(members);
        registrationType = registrationType == null ? RegistrationType.PERMANENT_RESIDENCE : registrationType;
    }

    @JsonAnySetter
    public void rejectUnknown(String field, Object value) {
        throw new IllegalArgumentException("Unsupported household field: " + field);
    }

    @Override
    public String toString() { return "CreateHouseholdRequest[details=REDACTED]"; }

    public record RepresentativeInput(
            @NotBlank(message = "Vui lòng nhập họ và tên người đại diện")
            @Size(max = 120, message = "Họ và tên tối đa 120 ký tự")
            String fullName,
            @NotNull(message = "Vui lòng nhập ngày sinh người đại diện")
            @PastOrPresent(message = "Ngày sinh không được ở tương lai")
            LocalDate birthDate,
            @NotNull(message = "Vui lòng chọn giới tính người đại diện")
            Gender gender,
            @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +")
            String phone,
            @NotBlank(message = "Vui lòng nhập số định danh cá nhân")
            @Pattern(regexp = "[0-9]{12}", message = "Số định danh phải gồm đúng 12 chữ số")
            String identityNumber,
            @Size(max = 255, message = "Ghi chú tối đa 255 ký tự")
            String note) {

        public RepresentativeInput {
            fullName = QueryUtils.optional(fullName);
            phone = QueryUtils.optional(phone);
            identityNumber = identityNumber == null || identityNumber.isBlank()
                    ? null
                    : identityNumber.strip().toUpperCase(Locale.ROOT);
            note = QueryUtils.optional(note);
        }

        @JsonAnySetter
        public void rejectUnknown(String field, Object value) {
            throw new IllegalArgumentException("Unsupported representative field: " + field);
        }

        @Override
        public String toString() { return "RepresentativeInput[details=REDACTED]"; }
    }

    public CreateHouseholdRequest(Long apartmentId, LocalDate moveInDate, String note,
            RepresentativeInput representative, AccountInput account) {
        this(apartmentId, moveInDate, note, representative, account, java.util.List.of(), null, null);
    }

    public CreateHouseholdRequest(Long apartmentId, LocalDate moveInDate, String note,
            RepresentativeInput representative, AccountInput account, java.util.List<MemberInput> members) {
        this(apartmentId, moveInDate, note, representative, account, members, null, null);
    }

    public record MemberInput(
            @NotBlank(message = "Vui lòng nhập họ và tên")
            @Size(max = 120, message = "Họ và tên tối đa 120 ký tự") String fullName,
            @NotNull(message = "Vui lòng nhập ngày sinh")
            @PastOrPresent(message = "Ngày sinh không được ở tương lai") LocalDate birthDate,
            @NotNull(message = "Vui lòng chọn giới tính") Gender gender,
            @NotBlank(message = "Vui lòng chọn quan hệ với chủ hộ")
            @Size(max = 60, message = "Quan hệ tối đa 60 ký tự") String relationship,
            @NotBlank(message = "Vui lòng nhập số định danh cá nhân")
            @Pattern(regexp = "[0-9]{12}", message = "Số định danh phải gồm đúng 12 chữ số") String identityNumber,
            @Pattern(regexp = "\\+?[0-9]{7,15}", message = "Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +") String phone) {
        public MemberInput {
            fullName = QueryUtils.optional(fullName);
            relationship = QueryUtils.optional(relationship);
            identityNumber = QueryUtils.optional(identityNumber);
            phone = QueryUtils.optional(phone);
        }
        @JsonAnySetter
        public void rejectUnknown(String field, Object value) {
            throw new IllegalArgumentException("Unsupported member field: " + field);
        }
        @Override public String toString() { return "MemberInput[REDACTED]"; }
    }

    public record AccountInput(
            @NotBlank(message = "Vui lòng nhập tên đăng nhập")
            @Pattern(regexp = "[A-Za-z0-9][A-Za-z0-9._-]{2,63}", message = "Tên đăng nhập gồm 3–64 chữ/số hoặc dấu . _ -; bắt đầu bằng chữ/số")
            String username,
            @NotBlank(message = "Vui lòng nhập mật khẩu khởi tạo")
            @Size(min = 6, max = 72, message = "Mật khẩu cần ít nhất 6 ký tự và tối đa 72 byte UTF-8")
            String password,
            @Email(message = "Email chưa đúng định dạng")
            @Size(max = 254, message = "Email tối đa 254 ký tự")
            String email) {

        public AccountInput {
            username = QueryUtils.optional(username);
            email = QueryUtils.optional(email);
        }

        @JsonAnySetter
        public void rejectUnknown(String field, Object value) {
            throw new IllegalArgumentException("Unsupported household account field: " + field);
        }

        @Override
        public String toString() { return "AccountInput[username=" + username + ", password=REDACTED]"; }
    }
}
