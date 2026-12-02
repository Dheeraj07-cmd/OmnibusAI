package com.dheeraj.omnibusAIbackend.service;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.function.Supplier;

@Slf4j
@Service
public class AiResilienceService {

    public static final String AI_PROVIDER = "aiProvider";

    private final CircuitBreaker circuitBreaker;
    private final Retry retry;
    private final long streamTimeoutSeconds;

    public AiResilienceService(
            CircuitBreakerRegistry circuitBreakerRegistry,
            RetryRegistry retryRegistry,
            @Value("${app.ai.stream-timeout-seconds:45}") long streamTimeoutSeconds) {
        this.circuitBreaker = circuitBreakerRegistry.circuitBreaker(AI_PROVIDER);
        this.retry = retryRegistry.retry(AI_PROVIDER);
        this.streamTimeoutSeconds = streamTimeoutSeconds;
    }

    //Executes synchronous AI calls
    public <T> T executeAiCall(Supplier<T> supplier) {
        Supplier<T> decorated = CircuitBreaker.decorateSupplier(
                circuitBreaker,
                Retry.decorateSupplier(retry, supplier)
        );
        return decorated.get();
    }

    public Flux<String> wrapStream(Flux<String> stream, String fallbackMessage) {
        return stream
                .timeout(Duration.ofSeconds(streamTimeoutSeconds))
                .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
                .onErrorResume(CallNotPermittedException.class, ex -> {
                    log.warn("AI circuit breaker is OPEN — returning fallback response");
                    return Flux.just(fallbackMessage);
                })
                .onErrorResume(ex -> {
                    log.error("AI stream failed or timed out: {}", ex.getMessage());
                    return Flux.just(fallbackMessage);
                });
    }

    public CircuitBreaker getCircuitBreaker() {
        return circuitBreaker;
    }
}