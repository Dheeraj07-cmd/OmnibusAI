package com.dheeraj.omnibusAIbackend.security;

import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.service.RateLimitService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RateLimitFilterTest {

    @Mock
    private FilterChain filterChain;

    private RateLimitFilter rateLimitFilter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        RateLimitService rateLimitService = new RateLimitService(2, 1, 2);
        rateLimitFilter = new RateLimitFilter(rateLimitService, new ObjectMapper());
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateUser(Long id) {
        User user = User.builder().id(id).email("user" + id + "@omnibusai.com").role(User.Role.USER).build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities())
        );
    }

    @Test
    void doFilterInternal_aiEndpoint_shouldAllowWithinLimitAndReturn429WhenExceeded() throws Exception {
        authenticateUser(10L);

        // Request 1 -> Allowed (1 remaining)
        MockHttpServletRequest req1 = new MockHttpServletRequest("GET", "/api/chat/stream");
        MockHttpServletResponse res1 = new MockHttpServletResponse();
        rateLimitFilter.doFilterInternal(req1, res1, filterChain);
        assertThat(res1.getStatus()).isEqualTo(200);
        assertThat(res1.getHeader("X-Rate-Limit-Remaining")).isEqualTo("1");

        // Request 2 -> Allowed (0 remaining)
        MockHttpServletRequest req2 = new MockHttpServletRequest("POST", "/api/code/assist");
        MockHttpServletResponse res2 = new MockHttpServletResponse();
        rateLimitFilter.doFilterInternal(req2, res2, filterChain);
        assertThat(res2.getStatus()).isEqualTo(200);
        assertThat(res2.getHeader("X-Rate-Limit-Remaining")).isEqualTo("0");

        // Request 3 -> Blocked (429)
        MockHttpServletRequest req3 = new MockHttpServletRequest("GET", "/api/research/stream");
        MockHttpServletResponse res3 = new MockHttpServletResponse();
        rateLimitFilter.doFilterInternal(req3, res3, filterChain);

        assertThat(res3.getStatus()).isEqualTo(429);
        assertThat(res3.getHeader("Retry-After")).isNotBlank();
        assertThat(res3.getHeader("X-Rate-Limit-Remaining")).isEqualTo("0");
        assertThat(res3.getContentAsString()).contains("Rate limit exceeded");

        verify(filterChain, times(2)).doFilter(any(), any());
    }

    @Test
    void doFilterInternal_nonRateLimitedCrudEndpoint_shouldBypassLimiter() throws Exception {
        authenticateUser(10L);

        for (int i = 0; i < 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/bookmarks");
            MockHttpServletResponse res = new MockHttpServletResponse();
            rateLimitFilter.doFilterInternal(req, res, filterChain);
            assertThat(res.getStatus()).isEqualTo(200);
            assertThat(res.getHeader("X-Rate-Limit-Remaining")).isNull();
        }

        verify(filterChain, times(5)).doFilter(any(), any());
    }

    @Test
    void doFilterInternal_authEndpoint_shouldThrottleByXForwardedForIp() throws Exception {
        for (int i = 0; i < 2; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/auth/login");
            req.addHeader("X-Forwarded-For", "203.0.113.5, 10.0.0.1");
            MockHttpServletResponse res = new MockHttpServletResponse();
            rateLimitFilter.doFilterInternal(req, res, filterChain);
            assertThat(res.getStatus()).isEqualTo(200);
        }

        MockHttpServletRequest blockedReq = new MockHttpServletRequest("POST", "/api/auth/login");
        blockedReq.addHeader("X-Forwarded-For", "203.0.113.5, 10.0.0.1");
        MockHttpServletResponse blockedRes = new MockHttpServletResponse();
        rateLimitFilter.doFilterInternal(blockedReq, blockedRes, filterChain);

        assertThat(blockedRes.getStatus()).isEqualTo(429);
        verify(filterChain, times(2)).doFilter(any(), any());
    }

    @Test
    void doFilterInternal_optionsPreflight_shouldAlwaysBypassLimiter() throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("OPTIONS", "/api/auth/login");
        MockHttpServletResponse res = new MockHttpServletResponse();

        rateLimitFilter.doFilterInternal(req, res, filterChain);

        assertThat(res.getStatus()).isEqualTo(200);
        verify(filterChain).doFilter(req, res);
    }
}