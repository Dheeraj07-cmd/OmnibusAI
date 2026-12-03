package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.entity.FileRecord;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.FileRecordRepository;
import com.dheeraj.omnibusAIbackend.service.AnalyticsService;
import com.dheeraj.omnibusAIbackend.service.AsyncFileProcessingService;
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
import java.util.Optional;
import java.util.concurrent.RejectedExecutionException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileControllerTest {

    @Mock private CloudinaryService cloudinaryService;
    @Mock private FileRecordRepository fileRecordRepository;
    @Mock private AnalyticsService analyticsService;
    @Mock private FileIntelligenceService fileIntelligenceService;
    @Mock private AsyncFileProcessingService asyncFileProcessingService;

    @InjectMocks
    private FileController fileController;

    private User user;
    private User otherUser;

    @BeforeEach
    void setUp() {
        user = User.builder().id(7L).email("dheeraj@omnibusai.com").build();
        otherUser = User.builder().id(9L).email("other@omnibusai.com").build();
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
    void getFileProcessingStatus_whenOwnedByUser_shouldReturnStatusPayload() {
        FileRecord record = FileRecord.builder()
                .id(10L).user(user).fileName("manual.pdf")
                .processingStatus(FileRecord.ProcessingStatus.READY).build();
        when(fileRecordRepository.findById(10L)).thenReturn(Optional.of(record));

        ResponseEntity<Map<String,Object>> response = fileController.getFileProcessingStatus(user, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody())
                .containsEntry("id", 10L)
                .containsEntry("fileName", "manual.pdf")
                .containsEntry("processingStatus", FileRecord.ProcessingStatus.READY);
    }

    @Test
    void getFileProcessingStatus_whenOwnedByAnotherUser_shouldThrowForbidden() {
        FileRecord record = FileRecord.builder().id(10L).user(user).fileName("private.pdf").build();
        when(fileRecordRepository.findById(10L)).thenReturn(Optional.of(record));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                fileController.getFileProcessingStatus(otherUser, 10L)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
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
        verifyNoInteractions(cloudinaryService, asyncFileProcessingService, fileRecordRepository);
    }

    @Test
    void uploadFile_whenUploadSucceeds_shouldSaveProcessingRecordDispatchAsyncAndReturn202() throws Exception {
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
                .processingStatus(FileRecord.ProcessingStatus.PROCESSING)
                .build();

        when(cloudinaryService.uploadFile(file, "7")).thenReturn("https://res.cloudinary.com/demo/manual.pdf");
        when(fileRecordRepository.save(any(FileRecord.class))).thenReturn(saved);

        ResponseEntity<?> response = fileController.uploadFile(user, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
        assertThat(response.getBody()).isEqualTo(saved);

        ArgumentCaptor<FileRecord> captor = ArgumentCaptor.forClass(FileRecord.class);
        verify(fileRecordRepository).save(captor.capture());
        assertThat(captor.getValue().getProcessingStatus()).isEqualTo(FileRecord.ProcessingStatus.PROCESSING);

        verify(asyncFileProcessingService).processFileInBackground(
                eq(10L), eq(user), eq(file.getBytes()), eq("manual.pdf")
        );
    }

    @Test
    @SuppressWarnings("unchecked")
    void uploadFile_whenAsyncQueueIsFull_shouldMarkFailedAndReturn503() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "manual.pdf", "application/pdf", "data".getBytes()
        );
        FileRecord saved = FileRecord.builder()
                .id(10L).user(user).fileName("manual.pdf")
                .processingStatus(FileRecord.ProcessingStatus.PROCESSING).build();

        when(cloudinaryService.uploadFile(file, "7")).thenReturn("https://res.cloudinary.com/demo/manual.pdf");
        when(fileRecordRepository.save(any(FileRecord.class))).thenReturn(saved);
        doThrow(new RejectedExecutionException("Queue full"))
                .when(asyncFileProcessingService).processFileInBackground(anyLong(), any(), any(), anyString());

        ResponseEntity<?> response = fileController.uploadFile(user, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(saved.getProcessingStatus()).isEqualTo(FileRecord.ProcessingStatus.FAILED);
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body.get("error")).contains("queue is busy");
    }

    @Test
    @SuppressWarnings("unchecked")
    void uploadFile_whenCloudinaryUploadFails_shouldReturn500AndSkipDbAndAsync() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "manual.pdf", "application/pdf", "data".getBytes()
        );
        when(cloudinaryService.uploadFile(file, "7")).thenThrow(new RuntimeException("Cloudinary timeout"));

        ResponseEntity<?> response = fileController.uploadFile(user, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body).containsEntry("error", "File upload failed. Please try again later.");

        verifyNoInteractions(asyncFileProcessingService, fileRecordRepository);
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