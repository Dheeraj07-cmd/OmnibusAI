package com.dheeraj.omnibusAIbackend.service;

import com.dheeraj.omnibusAIbackend.config.AsyncConfig;
import com.dheeraj.omnibusAIbackend.entity.Analytics;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.AnalyticsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private final AnalyticsRepository analyticsRepository;

    @Async(AsyncConfig.ANALYTICS_EXECUTOR)
    public void logActivity(User user, String action, String module, String status, int estimatedTokens) {
        if (user == null || user.getId() == null) {
            return;
        }
        try {
            Analytics activityLog = Analytics.builder()
                    .user(user)
                    .action(action)
                    .module(module)
                    .status(status)
                    .tokensUsed(estimatedTokens)
                    .build();

            analyticsRepository.save(activityLog);
            log.info("Activity saved | module={} | action={} | tokens={}", module, action, estimatedTokens);
        } catch (DataIntegrityViolationException e) {
            // Expected race when an async log executes right after a user deletes their account
            log.debug("Skipped analytics log for deleted user {}", user.getId());
        } catch (PessimisticLockingFailureException e) {
            log.warn("Skipped analytics log due to DB lock contention for user {}", user.getId());
        } catch (Exception e) {
            log.error("Failed to save analytics activity: {}", e.getMessage());
        }
    }
}