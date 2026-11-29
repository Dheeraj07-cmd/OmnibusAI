package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.entity.Analytics;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.AnalyticsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsControllerTest {

    @Mock
    private AnalyticsRepository analyticsRepository;

    @InjectMocks
    private AnalyticsController analyticsController;

    @Test
    @SuppressWarnings("unchecked")
    void getLiveAnalytics_shouldAggregateTokensCallsChartsAndRecentActivity() {
        User user = User.builder().id(1L).email("dheeraj@omnibusai.com").build();
        LocalDateTime now = LocalDateTime.now();

        Analytics log1 = Analytics.builder()
                .user(user).action("Chat (gpt-4o)").module("Chat").status("Success")
                .tokensUsed(300).createdAt(now)
                .build();
        Analytics log2 = Analytics.builder()
                .user(user).action("Chat (gpt-4o)").module("Chat").status("Success")
                .tokensUsed(200).createdAt(now.minusDays(1))
                .build();
        Analytics log3 = Analytics.builder()
                .user(user).action("Deep Research query").module("Research").status("Success")
                .tokensUsed(500).createdAt(now.minusDays(2))
                .build();

        List<Analytics> logs = List.of(log1, log2, log3);
        when(analyticsRepository.findByUserIdAndCreatedAtAfter(eq(1L), any(LocalDateTime.class)))
                .thenReturn(logs);
        when(analyticsRepository.findTop10ByUserIdOrderByCreatedAtDesc(1L))
                .thenReturn(logs);

        ResponseEntity<Map<String, Object>> response = analyticsController.getLiveAnalytics(user);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("totalTokens")).isEqualTo(1000);
        assertThat(body.get("totalCalls")).isEqualTo(3);

        List<Map<String, Object>> tokenData = (List<Map<String, Object>>) body.get("tokenData");
        assertThat(tokenData).hasSize(7);

        List<Map<String, Object>> apiData = (List<Map<String, Object>>) body.get("apiData");
        assertThat(apiData).hasSize(2);
        assertThat(apiData).anySatisfy(entry -> {
            assertThat(entry.get("module")).isEqualTo("Chat");
            assertThat(entry.get("calls")).isEqualTo(2L);
        });
        assertThat(apiData).anySatisfy(entry -> {
            assertThat(entry.get("module")).isEqualTo("Research");
            assertThat(entry.get("calls")).isEqualTo(1L);
        });

        List<Map<String, Object>> recentActivity = (List<Map<String, Object>>) body.get("recentActivity");
        assertThat(recentActivity).hasSize(3);
        assertThat(recentActivity.get(0)).containsEntry("action", "Chat (gpt-4o)")
                .containsEntry("module", "Chat")
                .containsEntry("status", "Success");
    }

    @Test
    @SuppressWarnings("unchecked")
    void getLiveAnalytics_whenNoLogsExist_shouldReturnZeroTotalsAndSevenZeroDays() {
        User user = User.builder().id(1L).email("dheeraj@omnibusai.com").build();

        when(analyticsRepository.findByUserIdAndCreatedAtAfter(eq(1L), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());
        when(analyticsRepository.findTop10ByUserIdOrderByCreatedAtDesc(1L))
                .thenReturn(Collections.emptyList());

        ResponseEntity<Map<String, Object>> response = analyticsController.getLiveAnalytics(user);

        Map<String, Object> body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("totalTokens")).isEqualTo(0);
        assertThat(body.get("totalCalls")).isEqualTo(0);

        List<Map<String, Object>> tokenData = (List<Map<String, Object>>) body.get("tokenData");
        assertThat(tokenData).hasSize(7);
        assertThat(tokenData).allMatch(day -> Integer.valueOf(0).equals(day.get("tokens")));
    }
}