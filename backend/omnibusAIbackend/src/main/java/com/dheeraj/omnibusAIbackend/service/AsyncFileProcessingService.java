package com.dheeraj.omnibusAIbackend.service;

import com.dheeraj.omnibusAIbackend.config.AsyncConfig;
import com.dheeraj.omnibusAIbackend.entity.FileRecord;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.FileRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Slf4j
@Service
@RequiredArgsConstructor
public class AsyncFileProcessingService {

    private final FileIntelligenceService fileIntelligenceService;
    private final FileRecordRepository fileRecordRepository;
    private final AnalyticsService analyticsService;

    @Async(AsyncConfig.FILE_PROCESSING_EXECUTOR)
    public CompletableFuture<Void> processFileInBackground(
            Long fileRecordId,
            User user,
            byte[] fileBytes,
            String originalFilename) {

        log.info("Starting async RAG vectorization | fileRecordId={} | userId={} | file={}",
                fileRecordId, user.getId(), originalFilename);

        try {
            fileIntelligenceService.processAndStoreFile(user.getId(), fileBytes, originalFilename);

            fileRecordRepository.findById(fileRecordId).ifPresent(record -> {
                record.setProcessingStatus(FileRecord.ProcessingStatus.READY);
                record.setProcessingError(null);
                fileRecordRepository.save(record);
            });

            analyticsService.logActivity(user, "Uploaded & Vectorized: " + originalFilename, "Files", "Success", 500);
            log.info("Completed async RAG vectorization | fileRecordId={}", fileRecordId);
        } catch (Exception e) {
            log.error("Async RAG vectorization failed | fileRecordId={} | error={}", fileRecordId, e.getMessage(), e);

            fileRecordRepository.findById(fileRecordId).ifPresent(record -> {
                record.setProcessingStatus(FileRecord.ProcessingStatus.FAILED);
                record.setProcessingError(truncateError(e.getMessage()));
                fileRecordRepository.save(record);
            });

            analyticsService.logActivity(user, "Vectorization Failed: " + originalFilename, "Files", "Failed", 0);
        }

        return CompletableFuture.completedFuture(null);
    }

    private String truncateError(String message) {
        if (message == null || message.isBlank()) {
            return "Document vectorization failed";
        }
        return message.length() > 490 ? message.substring(0, 490) : message;
    }
}