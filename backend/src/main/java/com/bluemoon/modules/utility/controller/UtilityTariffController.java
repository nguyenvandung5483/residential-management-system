package com.bluemoon.modules.utility.controller;

import com.bluemoon.modules.utility.dto.UpdateUtilityTariffsRequest;
import com.bluemoon.modules.utility.dto.UtilityTariffResponse;
import com.bluemoon.modules.utility.entity.UtilityType;
import com.bluemoon.modules.utility.service.UtilityTariffService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/utility-tariffs")
public class UtilityTariffController {
    private final UtilityTariffService service;

    public UtilityTariffController(UtilityTariffService service) {
        this.service = service;
    }

    @GetMapping
    public List<UtilityTariffResponse> list(@AuthenticationPrincipal SessionUser actor) {
        return service.listAll(actor);
    }

    @PutMapping("/{utilityType}")
    public UtilityTariffResponse update(
            @AuthenticationPrincipal SessionUser actor,
            @PathVariable UtilityType utilityType,
            @Valid @RequestBody UpdateUtilityTariffsRequest body) {
        return service.update(actor, utilityType, body);
    }
}
