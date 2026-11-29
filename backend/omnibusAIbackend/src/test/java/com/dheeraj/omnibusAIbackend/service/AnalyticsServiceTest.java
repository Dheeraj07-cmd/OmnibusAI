package com.dheeraj.omnibusAIbackend.service;

import com.dheeraj.omnibusAIbackend.entity.Analytics;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.AnalyticsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private AnalyticsRepository analyticsRepository;

    @InjectMocks
    private AnalyticsService analyticsService;

    @Test
    void logActivity_shouldBuildAndSaveAnalyticsRecord() {
        User user = User.builder().id(1L).email("dheeraj@omnibusai.com").build();

        analyticsService.logActivity(user, "Chat (gpt-4o)", "Chat", "Success", 350);

        ArgumentCaptor<Analytics> captor = ArgumentCaptor.forClass(Analytics.class);
        verify(analyticsRepository).save(captor.capture());

        Analytics saved = captor.getValue();
        assertThat(saved.getUser()).isEqualTo(user);
        assertThat(saved.getAction()).isEqualTo("Chat (gpt-4o)");
        assertThat(saved.getModule()).isEqualTo("Chat");
        assertThat(saved.getStatus()).isEqualTo("Success");
        assertThat(saved.getTokensUsed()).isEqualTo(350);
    }

    @Test
    void logActivity_whenRepositoryThrows_shouldSwallowExceptionGracefully() {
        User user = User.builder().id(1L).email("dheeraj@omnibusai.com").build();
        when(analyticsRepository.save(any(Analytics.class))).thenThrow(new RuntimeException("DB unavailable"));

        assertDoesNotThrow(() ->
                analyticsService.logActivity(user, "Chat", "Chat", "Success", 100)
        );
    }
}