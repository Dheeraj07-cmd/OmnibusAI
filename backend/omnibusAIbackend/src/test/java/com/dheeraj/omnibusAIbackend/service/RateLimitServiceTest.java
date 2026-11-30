package com.dheeraj.omnibusAIbackend.service;

import io.github.bucket4j.ConsumptionProbe;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitServiceTest {

    private RateLimitService rateLimitService;

    @BeforeEach
    void setUp() {
        rateLimitService = new RateLimitService(3, 2, 2);
    }

    @Test
    void tryConsumeAiRequest_shouldBlockAfterLimitAndIsolateBetweenUsers() {
        assertThat(rateLimitService.tryConsumeAiRequest(1L).isConsumed()).isTrue();
        assertThat(rateLimitService.tryConsumeAiRequest(1L).isConsumed()).isTrue();
        assertThat(rateLimitService.tryConsumeAiRequest(1L).isConsumed()).isTrue();

        ConsumptionProbe blocked = rateLimitService.tryConsumeAiRequest(1L);
        assertThat(blocked.isConsumed()).isFalse();
        assertThat(blocked.getRemainingTokens()).isZero();
        assertThat(blocked.getNanosToWaitForRefill()).isPositive();

        // User 2 must still have a full independent bucket
        ConsumptionProbe user2Probe = rateLimitService.tryConsumeAiRequest(2L);
        assertThat(user2Probe.isConsumed()).isTrue();
        assertThat(user2Probe.getRemainingTokens()).isEqualTo(2);
    }

    @Test
    void tryConsumeFileUpload_shouldEnforceUploadQuotaPerUser() {
        assertThat(rateLimitService.tryConsumeFileUpload(1L).isConsumed()).isTrue();
        assertThat(rateLimitService.tryConsumeFileUpload(1L).isConsumed()).isTrue();
        assertThat(rateLimitService.tryConsumeFileUpload(1L).isConsumed()).isFalse();
    }

    @Test
    void tryConsumeAuthRequest_shouldEnforceQuotaPerClientIp() {
        assertThat(rateLimitService.tryConsumeAuthRequest("10.0.0.1").isConsumed()).isTrue();
        assertThat(rateLimitService.tryConsumeAuthRequest("10.0.0.1").isConsumed()).isTrue();
        assertThat(rateLimitService.tryConsumeAuthRequest("10.0.0.1").isConsumed()).isFalse();

        assertThat(rateLimitService.tryConsumeAuthRequest("10.0.0.2").isConsumed()).isTrue();
    }
}