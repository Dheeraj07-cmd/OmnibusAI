package com.dheeraj.omnibusAIbackend.service;

import com.dheeraj.omnibusAIbackend.exception.TransientAiException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AiResilienceServiceTest {

    private AiResilienceService aiResilienceService;

    @BeforeEach
    void setUp() {
        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .slidingWindowSize(4)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .build();

        RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(3)
                .waitDuration(Duration.ofMillis(10))
                .retryExceptions(TransientAiException.class)
                .build();

        aiResilienceService = new AiResilienceService(
                CircuitBreakerRegistry.of(cbConfig),
                RetryRegistry.of(retryConfig),
                1L
        );
    }

    @Test
    void executeAiCall_shouldRetryTransientErrorsAndSucceed() {
        AtomicInteger attempts = new AtomicInteger(0);

        String result = aiResilienceService.executeAiCall(() -> {
            if (attempts.incrementAndGet() < 3) {
                throw new TransientAiException("429 Too Many Requests");
            }
            return "recovered-response";
        });

        assertThat(result).isEqualTo("recovered-response");
        assertThat(attempts.get()).isEqualTo(3);
    }

    @Test
    void executeAiCall_shouldNotRetryNonTransientErrors() {
        AtomicInteger attempts = new AtomicInteger(0);

        assertThrows(IllegalArgumentException.class, () ->
                aiResilienceService.executeAiCall(() -> {
                    attempts.incrementAndGet();
                    throw new IllegalArgumentException("Bad API request");
                })
        );

        assertThat(attempts.get()).isEqualTo(1);
    }

    @Test
    void executeAiCall_whenFailureThresholdExceeded_shouldOpenCircuitBreaker() {
        for (int i = 0; i < 2; i++) {
            assertThrows(IllegalStateException.class, () ->
                    aiResilienceService.executeAiCall(() -> {
                        throw new IllegalStateException("Upstream down");
                    })
            );
        }

        assertThat(aiResilienceService.getCircuitBreaker().getState())
                .isEqualTo(CircuitBreaker.State.OPEN);

        assertThrows(CallNotPermittedException.class, () ->
                aiResilienceService.executeAiCall(() -> "never-executed")
        );
    }

    @Test
    void wrapStream_whenUpstreamErrors_shouldReturnGracefulFallback() {
        Flux<String> failingStream = Flux.error(new RuntimeException("OpenAI 502"));

        List<String> result = aiResilienceService.wrapStream(failingStream, "Fallback response")
                .collectList()
                .block();

        assertThat(result).containsExactly("Fallback response");
    }

    @Test
    void wrapStream_whenCircuitIsOpen_shouldReturnFallbackImmediatelyWithoutSubscribing() {
        aiResilienceService.getCircuitBreaker().transitionToOpenState();
        AtomicInteger subscriptions = new AtomicInteger(0);

        Flux<String> guardedStream = Flux.defer(() -> {
            subscriptions.incrementAndGet();
            return Flux.just("live-token");
        });

        List<String> result = aiResilienceService.wrapStream(guardedStream, "Circuit open fallback")
                .collectList()
                .block();

        assertThat(result).containsExactly("Circuit open fallback");
        assertThat(subscriptions.get()).isZero();
    }
}