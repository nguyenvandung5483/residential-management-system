package com.bluemoon.modules.user.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.common.dto.PageResponse;
import com.bluemoon.modules.user.dto.*;
import com.bluemoon.modules.user.service.UserManagementException;
import com.bluemoon.modules.user.service.UserManagementService;
import com.bluemoon.security.SessionUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserManagementController {
    private final UserManagementService users;
    public UserManagementController(UserManagementService users) { this.users = users; }

    @GetMapping
    public PageResponse<ManagedUserResponse> list(@AuthenticationPrincipal SessionUser actor, @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String role, @RequestParam(defaultValue = "") String status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort) {
        return users.list(actor, q, role, status, page, size, sort);
    }
    @PostMapping
    public ResponseEntity<ManagedUserResponse> create(@AuthenticationPrincipal SessionUser actor, @Valid @RequestBody CreateUserRequest body) {
        var result = users.create(actor, body);
        return ResponseEntity.created(URI.create("/api/users/" + result.id())).body(result);
    }
    @PutMapping("/{id}")
    public ManagedUserResponse update(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody UpdateProfileRequest body) {
        return users.updateContact(actor, id, body);
    }
    @PatchMapping("/{id}/role")
    public ManagedUserResponse role(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody ChangeUserRoleRequest body) {
        return users.changeRole(actor, id, body.role());
    }
    @PatchMapping("/{id}/status")
    public ManagedUserResponse status(@AuthenticationPrincipal SessionUser actor, @PathVariable Long id, @Valid @RequestBody ChangeUserStatusRequest body) {
        return users.changeStatus(actor, id, body.active());
    }
    @ExceptionHandler(UserManagementException.class)
    ResponseEntity<ApiErrorResponse> failure(UserManagementException error) {
        return ResponseEntity.status(error.status()).body(new ApiErrorResponse(error.code(), error.getMessage(), error.fields(), Map.of(), Instant.now()));
    }
}
