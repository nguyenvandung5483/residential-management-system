package com.bluemoon.modules.donation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CampaignRequest(
        @Size(max = 32, message = "Mã đợt đóng góp tối đa 32 ký tự") String code,
        @NotBlank(message = "Tên đợt đóng góp không được để trống")
        @Size(max = 150, message = "Tên đợt đóng góp tối đa 150 ký tự") String name,
        @NotBlank(message = "Mục đích đợt đóng góp không được để trống")
        @Size(max = 500, message = "Mục đích đợt đóng góp tối đa 500 ký tự") String purpose,
        @NotNull(message = "Vui lòng chọn ngày bắt đầu") LocalDate startsOn,
        @NotNull(message = "Vui lòng chọn ngày kết thúc") LocalDate endsOn) {

    public CampaignRequest(String name, String purpose, LocalDate startsOn, LocalDate endsOn) {
        this(null, name, purpose, startsOn, endsOn);
    }
}
