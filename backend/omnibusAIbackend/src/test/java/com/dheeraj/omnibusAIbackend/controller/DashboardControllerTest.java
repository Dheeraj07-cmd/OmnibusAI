package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.BookmarkRepository;
import com.dheeraj.omnibusAIbackend.repository.DocumentRepository;
import com.dheeraj.omnibusAIbackend.repository.FileRecordRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardControllerTest {

    @Mock private DocumentRepository documentRepository;
    @Mock private FileRecordRepository fileRecordRepository;
    @Mock private BookmarkRepository bookmarkRepository;

    @InjectMocks
    private DashboardController dashboardController;

    @Test
    void getUserStats_shouldReturnAllCountsAndActivePlan() {
        User user = User.builder().id(5L).email("dheeraj@omnibusai.com").build();

        when(documentRepository.countByUserId(5L)).thenReturn(4L);
        when(fileRecordRepository.countByUserId(5L)).thenReturn(9L);
        when(bookmarkRepository.countByUserId(5L)).thenReturn(12L);

        ResponseEntity<Map<String,Object>> response = dashboardController.getUserStats(user);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactlyInAnyOrderEntriesOf(Map.of(
                "documents", 4L,
                "files", 9L,
                "bookmarks", 12L,
                "activePlan", "Pro Tier (Free Trial)"
        ));
    }
}