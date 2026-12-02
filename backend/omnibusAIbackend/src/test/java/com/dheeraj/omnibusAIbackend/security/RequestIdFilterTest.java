package com.dheeraj.omnibusAIbackend.security;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    @AfterEach
    void cleanup() {
        MDC.clear();
    }

    @Test
    void doFilterInternal_withoutHeader_shouldGenerateIdPopulateMdcAndClearAfterward() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/user/me");
        MockHttpServletResponse response = new MockHttpServletResponse();
        AtomicReference<String> mdcInsideChain = new AtomicReference<>();

        FilterChain chain = (req, res) -> mdcInsideChain.set(MDC.get(RequestIdFilter.MDC_KEY));

        filter.doFilterInternal(request, response, chain);

        String responseId = response.getHeader(RequestIdFilter.REQUEST_ID_HEADER);
        assertThat(responseId).isNotBlank().hasSize(8);
        assertThat(mdcInsideChain.get()).isEqualTo(responseId);
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void doFilterInternal_withClientHeader_shouldSanitizeAndPropagateId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/user/me");
        request.addHeader(RequestIdFilter.REQUEST_ID_HEADER, "req-abc-123\r\nInjected");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilterInternal(request, response, (req, res) -> {});

        assertThat(response.getHeader(RequestIdFilter.REQUEST_ID_HEADER)).isEqualTo("req-abc-123Injected");
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }
}