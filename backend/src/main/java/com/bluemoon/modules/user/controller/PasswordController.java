package com.bluemoon.modules.user.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.modules.user.dto.ChangePasswordRequest;
import com.bluemoon.modules.user.service.PasswordChangeException;
import com.bluemoon.modules.user.service.PasswordService;
import com.bluemoon.security.SessionTerminator;
import com.bluemoon.security.SessionUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/auth/change-password")
public class PasswordController {
    private final PasswordService passwords;
    private final SessionTerminator sessions;
    public PasswordController(PasswordService passwords, SessionTerminator sessions) { this.passwords = passwords; this.sessions = sessions; }

    @PostMapping
    public ResponseEntity<Void> change(@AuthenticationPrincipal SessionUser user, @Valid @RequestBody ChangePasswordRequest body,
                                       HttpServletRequest request, HttpServletResponse response) {
        passwords.change(user, body);
        sessions.terminate(request, response);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(PasswordChangeException.class)
    ResponseEntity<ApiErrorResponse> failure(PasswordChangeException error) {
        return ResponseEntity.status(error.status()).body(new ApiErrorResponse(error.code(), error.getMessage(), error.fields(), Map.of(), Instant.now()));
    }
}
