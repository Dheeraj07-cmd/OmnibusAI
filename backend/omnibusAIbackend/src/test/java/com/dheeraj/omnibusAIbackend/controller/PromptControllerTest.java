package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.entity.Prompt;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.PromptRepository;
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
class PromptControllerTest {

    @Mock
    private PromptRepository promptRepository;

    @Mock
    private AnalyticsService analyticsService;

    @InjectMocks
    private PromptController promptController;

    private User owner;
    private User otherUser;

    @BeforeEach
    void setUp() {
        owner = User.builder().id(1L).email("owner@omnibusai.com").build();
        otherUser = User.builder().id(2L).email("other@omnibusai.com").build();
    }

    @Test
    void getPrompts_shouldReturnUserPromptsAndSystemTemplates() {
        Prompt systemPrompt = Prompt.builder().id(1L).title("SQL Generator").isSystemTemplate(true).build();
        Prompt userPrompt = Prompt.builder().id(2L).user(owner).title("My Prompt").isSystemTemplate(false).build();

        when(promptRepository.findByUserIdOrIsSystemTemplateTrueOrderByCreatedAtDesc(1L))
                .thenReturn(List.of(userPrompt, systemPrompt));

        ResponseEntity<List<Prompt>> response = promptController.getPrompts(owner);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(userPrompt, systemPrompt);
    }

    @Test
    void createPrompt_shouldForceNonSystemTemplateAndLogActivity() {
        Prompt request = Prompt.builder()
                .title("Code Reviewer")
                .description("Reviews PRs")
                .content("Review this diff")
                .category("Programming")
                .tags("code,review")
                .isSystemTemplate(true) // Controller must ignore and set false
                .build();

        Prompt saved = Prompt.builder().id(20L).user(owner).title("Code Reviewer").isSystemTemplate(false).build();
        when(promptRepository.save(any(Prompt.class))).thenReturn(saved);

        ResponseEntity<Prompt> response = promptController.createPrompt(owner, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);

        ArgumentCaptor<Prompt> captor = ArgumentCaptor.forClass(Prompt.class);
        verify(promptRepository).save(captor.capture());
        assertThat(captor.getValue().getUser()).isEqualTo(owner);
        assertThat(captor.getValue().isSystemTemplate()).isFalse();
        assertThat(captor.getValue().isFavorite()).isFalse();
        verify(analyticsService).logActivity(owner, "Created custom prompt", "Prompt Library", "Success", 0);
    }

    @Test
    void deletePrompt_whenOwnedCustomPrompt_shouldDeleteAndReturnOk() {
        Prompt custom = Prompt.builder().id(20L).user(owner).title("Custom").isSystemTemplate(false).build();
        when(promptRepository.findById(20L)).thenReturn(Optional.of(custom));

        ResponseEntity<Void> response = promptController.deletePrompt(owner, 20L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(promptRepository).delete(custom);
        verify(analyticsService).logActivity(owner, "Deleted prompt", "Prompt Library", "Success", 0);
    }

    @Test
    void deletePrompt_whenSystemTemplate_shouldThrowForbidden() {
        Prompt systemPrompt = Prompt.builder().id(1L).user(null).title("System").isSystemTemplate(true).build();
        when(promptRepository.findById(1L)).thenReturn(Optional.of(systemPrompt));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                promptController.deletePrompt(owner, 1L)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(promptRepository, never()).delete(any());
    }

    @Test
    void deletePrompt_whenOwnedByAnotherUser_shouldThrowForbidden() {
        Prompt othersPrompt = Prompt.builder().id(20L).user(owner).title("Private").isSystemTemplate(false).build();
        when(promptRepository.findById(20L)).thenReturn(Optional.of(othersPrompt));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                promptController.deletePrompt(otherUser, 20L)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(promptRepository, never()).delete(any());
    }

    @Test
    void deletePrompt_whenNotFound_shouldThrowNotFound() {
        when(promptRepository.findById(404L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                promptController.deletePrompt(owner, 404L)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}