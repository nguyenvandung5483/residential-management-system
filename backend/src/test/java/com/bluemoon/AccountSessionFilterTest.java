package com.bluemoon;

import com.bluemoon.modules.user.repository.UserRepository;
import com.bluemoon.modules.user.entity.Role;
import com.bluemoon.security.AccountSessionFilter;
import com.bluemoon.security.SessionTerminator;
import com.bluemoon.security.SessionUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AccountSessionFilterTest {
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    @Test void databaseOutageReturnsJson503WithoutDestroyingAnExistingSession() throws Exception {
        var users=mock(UserRepository.class);
        var sessions=mock(SessionTerminator.class);
        var mapper=new ObjectMapper().findAndRegisterModules();
        var identity=new SessionUser(42L,"test_user","Auth test",Role.STAFF,1L);
        var context=SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(identity,null,List.of()));
        SecurityContextHolder.setContext(context);
        var session=new MockHttpSession();
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,context);
        var request=new MockHttpServletRequest("GET","/api/auth/me");request.setSession(session);
        var response=new MockHttpServletResponse();
        when(users.findById(42L)).thenThrow(new DataAccessResourceFailureException("private database details"));
        var chain=mock(jakarta.servlet.FilterChain.class);
        new AccountSessionFilter(users,mapper,sessions).doFilter(request,response,chain);
        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(mapper.readTree(response.getContentAsString()).get("code").asText()).isEqualTo("DATABASE_UNAVAILABLE");
        assertThat(response.getContentAsString()).doesNotContain("private database details");
        assertThat(session.isInvalid()).isFalse();
        assertThat(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)).isSameAs(context);
        verifyNoInteractions(sessions,chain);
    }
}
