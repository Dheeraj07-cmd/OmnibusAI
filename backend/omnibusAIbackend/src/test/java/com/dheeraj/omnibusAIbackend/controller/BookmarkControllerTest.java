package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.entity.Bookmark;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.BookmarkRepository;
import com.dheeraj.omnibusAIbackend.service.AnalyticsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
class BookmarkControllerTest {

    @Mock
    private BookmarkRepository bookmarkRepository;

    @Mock
    private AnalyticsService analyticsService;

    @InjectMocks
    private BookmarkController bookmarkController;

    private User owner;
    private User otherUser;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(1L).email("owner@omnibusai.com").build();
        otherUser = User.builder().id(2L).email("other@omnibusai.com").build();
    }

    @Test
    void getUserBookmarks_shouldReturnOrderedListForUser() {
        Bookmark b1 = Bookmark.builder().id(10L).user(owner).title("Spring Docs").url("https://spring.io").build();
        when(bookmarkRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(b1));

        ResponseEntity<List<Bookmark>> response = bookmarkController.getUserBookmarks(owner);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(b1);
    }

    @Test
    void createBookmark_shouldAssignAuthenticatedUserSaveAndLogActivity() {
        Bookmark request = Bookmark.builder()
                .title("Spring AI")
                .url("https://docs.spring.io/spring-ai")
                .description("Reference docs")
                .build();

        Bookmark saved = Bookmark.builder()
                .id(10L)
                .user(owner)
                .title("Spring AI")
                .url("https://docs.spring.io/spring-ai")
                .description("Reference docs")
                .build();

        when(bookmarkRepository.save(any(Bookmark.class))).thenReturn(saved);

        ResponseEntity<Bookmark> response = bookmarkController.createBookmark(owner, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(saved);

        ArgumentCaptor<Bookmark> captor = ArgumentCaptor.forClass(Bookmark.class);
        verify(bookmarkRepository).save(captor.capture());
        assertThat(captor.getValue().getUser()).isEqualTo(owner);
        verify(analyticsService).logActivity(owner, "Saved bookmark: Spring AI", "Bookmarks", "Success", 0);
    }

    @Test
    void deleteBookmark_whenOwnedByUser_shouldDeleteAndReturnNoContent() {
        Bookmark existing = Bookmark.builder().id(10L).user(owner).title("Docs").url("https://spring.io").build();
        when(bookmarkRepository.findById(10L)).thenReturn(Optional.of(existing));

        ResponseEntity<Void> response = bookmarkController.deleteBookmark(owner, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(bookmarkRepository).delete(existing);
        verify(analyticsService).logActivity(owner, "Deleted bookmark", "Bookmarks", "Success", 0);
    }

    @Test
    void deleteBookmark_whenNotFound_shouldThrowNotFound() {
        when(bookmarkRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                bookmarkController.deleteBookmark(owner, 99L)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(bookmarkRepository, never()).delete(any());
    }

    @Test
    void deleteBookmark_whenOwnedByAnotherUser_shouldThrowForbidden() {
        Bookmark existing = Bookmark.builder().id(10L).user(owner).title("Private").url("https://private.io").build();
        when(bookmarkRepository.findById(10L)).thenReturn(Optional.of(existing));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                bookmarkController.deleteBookmark(otherUser, 10L)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(bookmarkRepository, never()).delete(any());
        verifyNoInteractions(analyticsService);
    }
}