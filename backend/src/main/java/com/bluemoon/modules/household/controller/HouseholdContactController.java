package com.bluemoon.modules.household.controller;

import com.bluemoon.modules.household.service.HouseholdContactService;
import com.bluemoon.modules.household.service.HouseholdContactService.MemberContact;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/household-contacts")
public class HouseholdContactController {
    private final HouseholdContactService contacts;
    public HouseholdContactController(HouseholdContactService contacts) { this.contacts = contacts; }

    @GetMapping
    public List<MemberContact> own(@AuthenticationPrincipal SessionUser actor) { return contacts.readOwn(actor); }

    @GetMapping("/household")
    public com.bluemoon.modules.household.dto.HouseholdDetailResponse household(@AuthenticationPrincipal SessionUser actor) { return contacts.readOwnHousehold(actor); }

    @PutMapping("/members/{id}/phone")
    public MemberContact update(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id,
            @Valid @RequestBody PhoneRequest body) { return contacts.updatePhone(actor, id, body.phone()); }

    public record PhoneRequest(
            @Size(max=20, message="Số điện thoại quá dài")
            @Pattern(regexp="\\+?[0-9]{7,15}", message="Số điện thoại gồm 7–15 chữ số, có thể bắt đầu bằng +") String phone) {
        public PhoneRequest { phone = phone == null || phone.isBlank() ? null : phone.strip(); }
        @JsonAnySetter public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported phone field"); }
        @Override public String toString() { return "PhoneRequest[REDACTED]"; }
    }
}
