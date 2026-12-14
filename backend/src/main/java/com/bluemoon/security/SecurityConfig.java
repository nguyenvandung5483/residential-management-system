package com.bluemoon.security;

import com.bluemoon.common.dto.ApiErrorResponse;
import com.bluemoon.modules.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;
import java.nio.charset.StandardCharsets;

@Configuration
public class SecurityConfig {
    @Bean
    org.springframework.security.web.context.SecurityContextRepository securityContextRepository() {
        return new org.springframework.security.web.context.HttpSessionSecurityContextRepository();
    }

    @Bean
    org.springframework.security.web.csrf.CsrfTokenRepository csrfTokenRepository() {
        return new org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository();
    }
    @Bean
    PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    UserDetailsService userDetailsService(UserRepository users) {
        return username -> users.findByUsername(username)
                .map(account -> User.withUsername(account.getUsername()).password(account.getPasswordHash())
                        .roles(account.getRole().name()).disabled(!account.isActive()).build())
                .orElseThrow(() -> new UsernameNotFoundException("Account not found"));
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, Environment environment, ObjectMapper mapper,
            UserRepository users, org.springframework.security.web.context.SecurityContextRepository contexts,
            org.springframework.security.web.csrf.CsrfTokenRepository tokens, SessionTerminator sessions) throws Exception {
        http.securityContext(context -> context.securityContextRepository(contexts))
                .csrf(csrf -> csrf.csrfTokenRepository(tokens)
                        .ignoringRequestMatchers("/api/payments/webhook", "/api/payments/qr/callback", "/api/auth/forgot-password", "/api/auth/reset-password"))
                .addFilterAfter(new AccountSessionFilter(users, mapper, sessions), org.springframework.security.web.context.SecurityContextHolderFilter.class);
        http.formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(requests -> {
                    requests.requestMatchers("/api/health", "/error").permitAll();
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/auth/csrf").permitAll();
                    requests.requestMatchers(org.springframework.http.HttpMethod.POST, "/api/auth/login", "/api/auth/forgot-password", "/api/auth/reset-password").permitAll();
                    // Own profile is available to all roles; STAFF management is scoped in the service.
                    requests.requestMatchers("/api/users/me").authenticated();
                    requests.requestMatchers("/api/admin/integration-settings", "/api/admin/integration-settings/**").hasRole("ADMIN");
                    requests.requestMatchers("/api/household-contacts", "/api/household-contacts/**").hasRole("RESIDENT");
                    requests.requestMatchers("/api/household-intake", "/api/household-intake/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers("/api/residence-requests", "/api/residence-requests/**").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/residence-registrations", "/api/residence-registrations/**").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers("/api/residence-registrations", "/api/residence-registrations/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers("/api/residence-events", "/api/residence-events/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.POST, "/api/users").hasRole("ADMIN");
                    requests.requestMatchers("/api/users", "/api/users/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/apartments", "/api/apartments/**").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers("/api/apartments", "/api/apartments/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/households/me").hasRole("RESIDENT");
                    requests.requestMatchers("/api/households/apartment-candidates").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers("/api/households", "/api/households/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers("/api/residents", "/api/residents/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers("/api/vehicles", "/api/vehicles/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers("/api/my-vehicles", "/api/my-vehicles/**").hasRole("RESIDENT");
                    requests.requestMatchers("/api/fee-types", "/api/fee-types/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/utility-tariffs").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers(org.springframework.http.HttpMethod.PUT, "/api/utility-tariffs/**").hasRole("ADMIN");
                    requests.requestMatchers("/api/fee-periods", "/api/fee-periods/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.POST, "/api/payments/webhook").permitAll();
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/billing/invoices").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/billing/invoices/**").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers("/api/billing/invoices/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.POST, "/api/invoices/*/cash-payment").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.POST, "/api/payments/qr/callback").permitAll();
                    requests.requestMatchers(org.springframework.http.HttpMethod.POST, "/api/invoices/*/qr-payment").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/payment-transactions/*").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers(org.springframework.http.HttpMethod.POST, "/api/payment-transactions/*/simulate-success").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/payment-reconciliation").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/invoices", "/api/invoices/**").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers("/api/invoice-statistics", "/api/invoice-statistics/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers("/api/reports", "/api/reports/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/dashboard").authenticated();
                    requests.requestMatchers("/api/notifications/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/donations").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/community-articles", "/api/community-articles/**").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers("/api/community-articles", "/api/community-articles/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/donation-campaigns", "/api/donation-campaigns/**").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers(org.springframework.http.HttpMethod.POST, "/api/donation-campaigns/*/qr-mock-settle").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    requests.requestMatchers("/api/donation-campaigns", "/api/donation-campaigns/**").hasAnyRole("ADMIN", "STAFF");
                    requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/receipts", "/api/receipts/**").hasAnyRole("ADMIN", "STAFF", "RESIDENT");
                    if (environment.acceptsProfiles(Profiles.of("dev"))) {
                        requests.requestMatchers(org.springframework.http.HttpMethod.GET, "/api/dev/overview").permitAll();
                    }
                    requests.requestMatchers("/api/auth/me", "/api/auth/logout", "/api/auth/change-password").authenticated();
                    requests.anyRequest().hasAnyRole("ADMIN", "STAFF");
                })
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> {
                            response.setStatus(401);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                            mapper.writeValue(response.getWriter(), ApiErrorResponse.of("UNAUTHENTICATED", "Vui lòng đăng nhập"));
                        })
                        .accessDeniedHandler((request, response, exception) -> {
                            response.setStatus(403);
                            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                            mapper.writeValue(response.getWriter(), exception instanceof CsrfException
                                    ? ApiErrorResponse.of("CSRF_INVALID", "Yêu cầu bảo mật chưa hợp lệ")
                                    : ApiErrorResponse.of("FORBIDDEN", "Bạn không có quyền thực hiện thao tác này"));
                        }));
        return http.build();
    }
}
