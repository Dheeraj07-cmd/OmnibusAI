package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.entity.FileRecord;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.FileRecordRepository;
import com.dheeraj.omnibusAIbackend.service.AnalyticsService;
import com.dheeraj.omnibusAIbackend.service.AsyncFileProcessingService;
import com.dheeraj.omnibusAIbackend.service.CloudinaryService;
import com.dheeraj.omnibusAIbackend.service.FileIntelligenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.RejectedExecutionException;

@Slf4j
@RestController
@RequestMapping("/api/files")
@RequiredArgsConstructor
public class FileController {

    private static final Set<String> ALLOWED_DOCUMENT_TYPES = Set.of(
            "application/pdf",
            "text/plain",
            "text/markdown",
            "text/csv",
            "application/json",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    );

    private final CloudinaryService cloudinaryService;
    private final FileRecordRepository fileRecordRepository;
    private final AnalyticsService analyticsService;
    private final FileIntelligenceService fileIntelligenceService;
    private final AsyncFileProcessingService asyncFileProcessingService;

    @GetMapping
    public ResponseEntity<List<FileRecord>> getUserFiles(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(fileRecordRepository.findByUserIdOrderByUploadedAtDesc(user.getId()));
    }

    @GetMapping("/{id}/status")
    public ResponseEntity<Map<String, Object>> getFileProcessingStatus(
            @AuthenticationPrincipal User user,
            @PathVariable Long id) {

        FileRecord record = fileRecordRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found"));

        if (!record.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        Map<String, Object> body = new HashMap<>();
        body.put("id", record.getId());
        body.put("fileName", record.getFileName());
        body.put("processingStatus", record.getProcessingStatus());
        body.put("processingError", record.getProcessingError());
        return ResponseEntity.ok(body);
    }

    @PostMapping("/upload")
    public ResponseEntity<?> uploadFile(@AuthenticationPrincipal User user, @RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file cannot be empty");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_DOCUMENT_TYPES.contains(contentType.toLowerCase())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported file type. Allowed formats: PDF, TXT, MD, CSV, JSON, DOC, DOCX"
            );
        }

        try {
            byte[] fileBytes = file.getBytes();
            String originalFilename = file.getOriginalFilename();

            // Upload to Cloudinary first for durable storage
            String documentUrl = cloudinaryService.uploadFile(file, String.valueOf(user.getId()));

            // Persist FileRecord immediately with PROCESSING status
            FileRecord record = FileRecord.builder()
                    .user(user)
                    .fileName(originalFilename)
                    .fileUrl(documentUrl)
                    .fileType(contentType)
                    .fileSize(file.getSize())
                    .processingStatus(FileRecord.ProcessingStatus.PROCESSING)
                    .build();

            FileRecord savedRecord = fileRecordRepository.save(record);

            // Hand off heavy Tika parsing + Gemini embeddings to @Async worker pool
            try {
                asyncFileProcessingService.processFileInBackground(savedRecord.getId(), user, fileBytes, originalFilename);
            } catch (RejectedExecutionException ex) {
                savedRecord.setProcessingStatus(FileRecord.ProcessingStatus.FAILED);
                savedRecord.setProcessingError("Processing queue is currently full. Please retry shortly.");
                fileRecordRepository.save(savedRecord);
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(Map.of("error", "File processing queue is busy. Please retry in a moment."));
            }

            return ResponseEntity.status(HttpStatus.ACCEPTED).body(savedRecord);
        } catch (Exception e) {
            log.error("File upload failed for user {}: {}", user.getId(), e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "File upload failed. Please try again later."));
        }
    }

    @GetMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> streamFileChat(@RequestParam String query, @AuthenticationPrincipal User user) {
        if (query == null || query.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Query cannot be empty");
        }
        analyticsService.logActivity(user, "Queried Knowledge Base", "File Intelligence", "Success", 200);
        return fileIntelligenceService.askQuestionStream(user.getId(), query);
    }
}