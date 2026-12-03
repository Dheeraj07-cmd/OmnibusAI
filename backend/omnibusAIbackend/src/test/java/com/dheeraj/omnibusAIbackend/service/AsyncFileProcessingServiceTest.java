package com.dheeraj.omnibusAIbackend.service;

import com.dheeraj.omnibusAIbackend.entity.FileRecord;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.FileRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AsyncFileProcessingServiceTest {

    @Mock private FileIntelligenceService fileIntelligenceService;
    @Mock private FileRecordRepository fileRecordRepository;
    @Mock private AnalyticsService analyticsService;

    @InjectMocks
    private AsyncFileProcessingService asyncFileProcessingService;

    private User user;
    private FileRecord record;

    @BeforeEach
    void setUp() {
        user = User.builder().id(7L).email("dheeraj@omnibusai.com").build();
        record = FileRecord.builder()
                .id(10L)
                .user(user)
                .fileName("guide.pdf")
                .processingStatus(FileRecord.ProcessingStatus.PROCESSING)
                .build();
    }

    @Test
    void processFileInBackground_whenVectorizationSucceeds_shouldMarkReadyAndLogSuccess() throws Exception {
        byte[] bytes = "pdf-data".getBytes();
        when(fileRecordRepository.findById(10L)).thenReturn(Optional.of(record));

        asyncFileProcessingService.processFileInBackground(10L, user, bytes, "guide.pdf").join();

        verify(fileIntelligenceService).processAndStoreFile(7L, bytes, "guide.pdf");
        assertThat(record.getProcessingStatus()).isEqualTo(FileRecord.ProcessingStatus.READY);
        assertThat(record.getProcessingError()).isNull();
        verify(fileRecordRepository).save(record);
        verify(analyticsService).logActivity(user, "Uploaded & Vectorized: guide.pdf", "Files", "Success", 500);
    }

    @Test
    void processFileInBackground_whenVectorizationFails_shouldMarkFailedWithErrorAndLogFailure() throws Exception {
        byte[] bytes = "corrupt".getBytes();
        doThrow(new RuntimeException("Tika parse failure"))
                .when(fileIntelligenceService).processAndStoreFile(7L, bytes, "guide.pdf");
        when(fileRecordRepository.findById(10L)).thenReturn(Optional.of(record));

        asyncFileProcessingService.processFileInBackground(10L, user, bytes, "guide.pdf").join();

        assertThat(record.getProcessingStatus()).isEqualTo(FileRecord.ProcessingStatus.FAILED);
        assertThat(record.getProcessingError()).isEqualTo("Tika parse failure");
        verify(fileRecordRepository).save(record);
        verify(analyticsService).logActivity(user, "Vectorization Failed: guide.pdf", "Files", "Failed", 0);
    }
}