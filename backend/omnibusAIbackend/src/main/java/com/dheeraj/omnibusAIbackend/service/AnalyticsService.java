package com.dheeraj.omnibusAIbackend.service;

import com.dheeraj.omnibusAIbackend.entity.Analytics;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.AnalyticsRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class AnalyticsService {

    private final AnalyticsRepository analyticsRepository;

    @Transactional
    public void logActivity(User user, String action, String module, String status, int estimatedTokens) {
        try{
            Analytics log1 = Analytics.builder()
                .user(user)
                .action(action)
                .module(module)
                .status(status)
                .tokensUsed(estimatedTokens)
                .build();

            analyticsRepository.save(log1);
            log.info("Activity saved | module={} | action={} | tokens={}", module, action, estimatedTokens);
        } catch (Exception e) {
            log.error("Failed to save analytics activity: {}", e.getMessage());
        }
    }
}