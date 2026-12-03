package com.dheeraj.omnibusAIbackend.service;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimitService {

    private final long aiRequestsPerMinute;
    private final long fileUploadsPerHour;
    private final long authRequestsPerMinute;

    private final Map<Long, Bucket> aiBuckets = new ConcurrentHashMap<>();
    private final Map<Long, Bucket> uploadBuckets = new ConcurrentHashMap<>();
    private final Map<String, Bucket> authBuckets = new ConcurrentHashMap<>();

    public RateLimitService(
            @Value("${app.rate-limit.ai-requests-per-minute:20}") long aiRequestsPerMinute,
            @Value("${app.rate-limit.file-uploads-per-hour:5}") long fileUploadsPerHour,
            @Value("${app.rate-limit.auth-requests-per-minute:20}") long authRequestsPerMinute) {
        this.aiRequestsPerMinute = aiRequestsPerMinute;
        this.fileUploadsPerHour = fileUploadsPerHour;
        this.authRequestsPerMinute = authRequestsPerMinute;
    }

    public ConsumptionProbe tryConsumeAiRequest(Long userId) {
        Bucket bucket = aiBuckets.computeIfAbsent(userId, id -> createBucket(aiRequestsPerMinute, Duration.ofMinutes(1)));
        return bucket.tryConsumeAndReturnRemaining(1);
    }

    public ConsumptionProbe tryConsumeFileUpload(Long userId) {
        Bucket bucket = uploadBuckets.computeIfAbsent(userId, id -> createBucket(fileUploadsPerHour, Duration.ofHours(1)));
        return bucket.tryConsumeAndReturnRemaining(1);
    }

    public ConsumptionProbe tryConsumeAuthRequest(String clientIp) {
        Bucket bucket = authBuckets.computeIfAbsent(clientIp, ip ->
                Bucket.builder()
                        .addLimit(limit -> limit.capacity(authRequestsPerMinute)
                                .refillIntervally(authRequestsPerMinute, Duration.ofMinutes(1)))
                        .build()
        );
        return bucket.tryConsumeAndReturnRemaining(1);
    }

    public void clearAllBuckets() {
        aiBuckets.clear();
        uploadBuckets.clear();
        authBuckets.clear();
    }

    private Bucket createBucket(long capacity, Duration refillDuration) {
        return Bucket.builder()
                .addLimit(limit -> limit.capacity(capacity).refillGreedy(capacity, refillDuration))
                .build();
    }
}