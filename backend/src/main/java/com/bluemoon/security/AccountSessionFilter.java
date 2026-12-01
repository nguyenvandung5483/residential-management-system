package com.bluemoon.security;

import com.bluemoon.modules.user.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;
import com.bluemoon.common.dto.ApiErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DataAccessException;
import java.nio.charset.StandardCharsets;

public class AccountSessionFilter extends OncePerRequestFilter {
    private final UserRepository users;
    private final ObjectMapper mapper;
    private final SessionTerminator sessions;
    public AccountSessionFilter(UserRepository users, ObjectMapper mapper, SessionTerminator sessions) {
        this.users = users;
        this.mapper = mapper;
        this.sessions = sessions;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof SessionUser principal) {
            com.bluemoon.modules.user.entity.UserAccount account;
            try {
                account = users.findById(principal.id()).orElse(null);
            } catch (DataAccessException error) {
                // A temporary DB outage is not evidence that the server-side session was revoked.
                SecurityContextHolder.clearContext();
                jsonError(response, 503, "DATABASE_UNAVAILABLE", "Database chưa sẵn sàng. Vui lòng thử lại.");
                return;
            }
            if (account == null || !account.isActive() || account.getAuthVersion() != principal.authVersion()) {
                sessions.terminate(request, response);
                if (!allowsAnonymousRecovery(request)) {
                    jsonError(response, 401, "UNAUTHENTICATED", "Phiên đăng nhập đã hết hiệu lực. Vui lòng đăng nhập lại.");
                    return;
                }
            } else {
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(SessionUser.from(account), null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + account.getRole().name()))));
                SecurityContextHolder.setContext(context);
            }
        }
        chain.doFilter(request, response);
    }

    private boolean allowsAnonymousRecovery(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return "/error".equals(path)
                || ("GET".equals(request.getMethod()) && List.of("/api/health", "/api/auth/csrf", "/api/dev/overview").contains(path))
                || ("POST".equals(request.getMethod()) && "/api/auth/login".equals(path));
    }

    private void jsonError(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        mapper.writeValue(response.getWriter(), ApiErrorResponse.of(code, message));
    }
}
