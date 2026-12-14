package com.bluemoon.modules.auth.controller;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.modules.auth.service.AuthService;
import com.bluemoon.security.SessionUser;
import com.bluemoon.security.SessionTerminator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final SecurityContextRepository contexts;
    private final CsrfTokenRepository tokens;
    private final SessionTerminator sessions;

    public AuthController(AuthService auth, SecurityContextRepository contexts, CsrfTokenRepository tokens, SessionTerminator sessions) {
        this.auth = auth;
        this.contexts = contexts;
        this.tokens = tokens;
        this.sessions = sessions;
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) { return new CsrfResponse(token.getHeaderName(), token.getToken()); }

    @PostMapping("/login")
    public UserResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request, HttpServletResponse response) {
        var user = auth.authenticate(body.username(), body.password());
        var authentication = UsernamePasswordAuthenticationToken.authenticated(user, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
        new ChangeSessionIdAuthenticationStrategy().onAuthentication(authentication, request, response);
        new CsrfAuthenticationStrategy(tokens).onAuthentication(authentication, request, response);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        return UserResponse.from(user);
    }

    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal SessionUser user) { return UserResponse.from(user); }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        sessions.terminate(request, response);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(BadCredentialsException.class)
    ResponseEntity<ApiErrorResponse> invalidCredentials() {
        return ResponseEntity.status(401).body(ApiErrorResponse.of("INVALID_CREDENTIALS", "Tên đăng nhập hoặc mật khẩu không đúng"));
    }

    public record LoginRequest(
            @NotBlank(message = "Vui lòng nhập tên đăng nhập") @Size(max = 64, message = "Tên đăng nhập tối đa 64 ký tự") String username,
            @NotBlank(message = "Vui lòng nhập mật khẩu") @Size(max = 256, message = "Mật khẩu quá dài") String password) {
        @com.fasterxml.jackson.annotation.JsonAnySetter
        public void rejectUnknown(String field, Object value) { throw new IllegalArgumentException("Unsupported login field"); }
        @Override public String toString() { return "LoginRequest[credentials=REDACTED]"; }
    }
    public record CsrfResponse(String headerName, String token) {}
    public record UserResponse(Long id, String username, String fullName, String role) {
        static UserResponse from(SessionUser user) { return new UserResponse(user.id(), user.username(), user.fullName(), user.role().name()); }
    }
}
