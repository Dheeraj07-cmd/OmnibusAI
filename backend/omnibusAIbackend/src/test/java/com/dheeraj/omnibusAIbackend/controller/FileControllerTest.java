package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.entity.FileRecord;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.FileRecordRepository;
import com.dheeraj.omnibusAIbackend.service.AnalyticsService;
import com.dheeraj.omnibusAIbackend.service.CloudinaryService;
import com.dheeraj.omnibusAIbackend.service.FileIntelligenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileControllerTest {

    @Mock private CloudinaryService cloudinaryService;
    @Mock private FileRecordRepository fileRecordRepository;
    @Mock private AnalyticsService analyticsService;
    @Mock private FileIntelligenceService fileIntelligenceService;

    @InjectMocks
    private FileController fileController;

    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder().id(7L).email("dheeraj@omnibusai.com").build();
    }

    @Test
    void getUserFiles_shouldReturnUserFilesOrderedByUploadedAtDesc() {
        FileRecord record = FileRecord.builder().id(1L).user(user).fileName("notes.pdf").build();
        when(fileRecordRepository.findByUserIdOrderByUploadedAtDesc(7L)).thenReturn(List.of(record));

        ResponseEntity<List<FileRecord>> response = fileController.getUserFiles(user);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(record);
    }

    @Test
    void uploadFile_whenUnsupportedType_shouldThrowBadRequest() {
        MockMultipartFile exeFile = new MockMultipartFile(
                "file", "malware.exe", "application/x-msdownload", "bad".getBytes()
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                fileController.uploadFile(user, exeFile)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verifyNoInteractions(cloudinaryService, fileIntelligenceService, fileRecordRepository, analyticsService);
    }

    @Test
    void uploadFile_whenProcessingAndUploadSucceed_shouldSaveRecordAndLogAnalytics() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "manual.pdf", "application/pdf", "sample-pdf-content".getBytes()
        );
        FileRecord saved = FileRecord.builder()
                .id(10L)
                .user(user)
                .fileName("manual.pdf")
                .fileUrl("https://res.cloudinary.com/demo/manual.pdf")
                .fileType("application/pdf")
                .fileSize(file.getSize())
                .build();

        when(cloudinaryService.uploadFile(file, "7")).thenReturn("https://res.cloudinary.com/demo/manual.pdf");
        when(fileRecordRepository.save(any(FileRecord.class))).thenReturn(saved);

        ResponseEntity<?> response = fileController.uploadFile(user, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(saved);

        verify(fileIntelligenceService).processAndStoreFile(7L, file);

        ArgumentCaptor<FileRecord> captor = ArgumentCaptor.forClass(FileRecord.class);
        verify(fileRecordRepository).save(captor.capture());
        assertThat(captor.getValue().getFileName()).isEqualTo("manual.pdf");
        assertThat(captor.getValue().getFileUrl()).isEqualTo("https://res.cloudinary.com/demo/manual.pdf");

        verify(analyticsService).logActivity(user, "Uploaded & Vectorized: manual.pdf", "Files", "Success", 500);
    }

    @Test
    @SuppressWarnings("unchecked")
    void uploadFile_whenVectorizationFails_shouldReturn500AndSkipDbSave() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "corrupt.pdf", "application/pdf", "bad-data".getBytes()
        );
        when(cloudinaryService.uploadFile(file, "7"))
                .thenReturn("https://res.cloudinary.com/demo/corrupt.pdf");
        doThrow(new RuntimeException("Tika parse failure"))
                .when(fileIntelligenceService).processAndStoreFile(7L, file);

        ResponseEntity<?> response = fileController.uploadFile(user, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body).containsEntry("error", "File processing failed. Please try again later.");

        verifyNoInteractions(fileRecordRepository, analyticsService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void uploadFile_whenCloudinaryUploadFails_shouldReturn500AndSkipDbSave() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "manual.pdf", "application/pdf", "data".getBytes()
        );
        when(cloudinaryService.uploadFile(file, "7")).thenThrow(new RuntimeException("Cloudinary timeout"));

        ResponseEntity<?> response = fileController.uploadFile(user, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body).containsEntry("error", "File processing failed. Please try again later.");

        verifyNoInteractions(fileIntelligenceService, fileRecordRepository, analyticsService);
    }

    @Test
    void streamFileChat_shouldLogActivityAndReturnUserScopedRagStream() {
        when(fileIntelligenceService.askQuestionStream(7L, "What is the SLA?"))
                .thenReturn(Flux.just("The SLA is ", "99.9%."));

        List<String> emitted = fileController.streamFileChat("What is the SLA?", user)
                .collectList()
                .block();

        assertThat(emitted).containsExactly("The SLA is ", "99.9%.");
        verify(analyticsService).logActivity(user, "Queried Knowledge Base", "File Intelligence", "Success", 200);
    }
}