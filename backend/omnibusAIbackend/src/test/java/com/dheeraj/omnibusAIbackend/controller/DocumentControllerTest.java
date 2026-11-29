package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.entity.Document;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.DocumentRepository;
import com.dheeraj.omnibusAIbackend.service.AnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentControllerTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private AnalyticsService analyticsService;

    @InjectMocks
    private DocumentController documentController;

    private User owner;
    private User otherUser;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(1L).email("owner@omnibusai.com").build();
        otherUser = User.builder().id(2L).email("other@omnibusai.com").build();
    }

    @Test
    void getUserDocuments_shouldReturnUserDocumentsOrderedByUpdatedAt() {
        Document doc = Document.builder().id(5L).user(owner).title("Design Doc").content("# Intro").build();
        when(documentRepository.findByUserIdOrderByUpdatedAtDesc(1L)).thenReturn(List.of(doc));

        ResponseEntity<List<Document>> response = documentController.getUserDocuments(owner);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(doc);
    }

    @Test
    void createOrUpdateDocument_whenIdIsNull_shouldCreateNewDocument() {
        Document request = Document.builder().title("Spec").content("Details").build();
        Document saved = Document.builder().id(5L).user(owner).title("Spec").content("Details").build();

        when(documentRepository.save(any(Document.class))).thenReturn(saved);

        ResponseEntity<Document> response = documentController.createOrUpdateDocument(owner, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(saved);
        verify(analyticsService).logActivity(owner, "Created new document", "Documents", "Success", 0);
    }

    @Test
    void createOrUpdateDocument_whenOwnedExistingId_shouldUpdateFieldsAndSave() {
        Document existing = Document.builder().id(5L).user(owner).title("Old").content("Old text").build();
        Document request = Document.builder().id(5L).title("New Title").content("Updated text").build();

        when(documentRepository.findById(5L)).thenReturn(Optional.of(existing));
        when(documentRepository.save(existing)).thenReturn(existing);

        ResponseEntity<Document> response = documentController.createOrUpdateDocument(owner, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(existing.getTitle()).isEqualTo("New Title");
        assertThat(existing.getContent()).isEqualTo("Updated text");
        verify(analyticsService).logActivity(owner, "Updated document", "Documents", "Success", 0);
    }

    @Test
    void createOrUpdateDocument_whenEditingAnotherUsersDocument_shouldThrowForbidden() {
        Document existing = Document.builder().id(5L).user(owner).title("Private").content("Secret").build();
        Document request = Document.builder().id(5L).title("Hacked").content("Overwrite").build();

        when(documentRepository.findById(5L)).thenReturn(Optional.of(existing));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                documentController.createOrUpdateDocument(otherUser, request)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(documentRepository, never()).save(any());
        verifyNoInteractions(analyticsService);
    }

    @Test
    void deleteDocument_whenOwnedByUser_shouldDeleteAndReturnNoContent() {
        Document existing = Document.builder().id(5L).user(owner).title("Spec").build();
        when(documentRepository.findById(5L)).thenReturn(Optional.of(existing));

        ResponseEntity<Void> response = documentController.deleteDocument(owner, 5L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(documentRepository).delete(existing);
        verify(analyticsService).logActivity(owner, "Deleted Document", "Documents", "Success", 0);
    }

    @Test
    void deleteDocument_whenNotFound_shouldThrowNotFound() {
        when(documentRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                documentController.deleteDocument(owner, 99L)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteDocument_whenOwnedByAnotherUser_shouldThrowForbidden() {
        Document existing = Document.builder().id(5L).user(owner).title("Spec").build();
        when(documentRepository.findById(5L)).thenReturn(Optional.of(existing));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                documentController.deleteDocument(otherUser, 5L)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(documentRepository, never()).delete(any());
    }
}