package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.entity.ChatMessage;
import com.dheeraj.omnibusAIbackend.entity.Conversation;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.ChatMessageRepository;
import com.dheeraj.omnibusAIbackend.repository.ConversationRepository;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConversationControllerTest {

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private ChatMessageRepository chatMessageRepository;

    @Mock
    private AnalyticsService analyticsService;

    @InjectMocks
    private ConversationController conversationController;

    private User owner;
    private User otherUser;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(conversationController, "defaultModel", "gpt-4o-mini");
        owner = User.builder().id(1L).email("owner@omnibusai.com").build();
        otherUser = User.builder().id(2L).email("other@omnibusai.com").build();
    }

    @Test
    void getUserConversations_shouldReturnOrderedConversations() {
        Conversation conv = Conversation.builder().id(10L).user(owner).title("Architecture Chat").build();
        when(conversationRepository.findByUserIdOrderByUpdatedAtDesc(1L)).thenReturn(List.of(conv));

        ResponseEntity<List<Conversation>> response = conversationController.getUserConversations(owner);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(conv);
    }

    @Test
    void createConversation_withEmptyRequest_shouldUseDefaultTitleAndModel() {
        Conversation saved = Conversation.builder()
                .id(10L)
                .user(owner)
                .title("New Conversation")
                .aiModel("gpt-4o-mini")
                .build();

        when(conversationRepository.save(any(Conversation.class))).thenReturn(saved);

        ResponseEntity<Conversation> response =
                conversationController.createConversation(owner, Collections.emptyMap());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(saved);

        ArgumentCaptor<Conversation> captor = ArgumentCaptor.forClass(Conversation.class);
        verify(conversationRepository).save(captor.capture());
        assertThat(captor.getValue().getTitle()).isEqualTo("New Conversation");
        assertThat(captor.getValue().getAiModel()).isEqualTo("gpt-4o-mini");
        verify(analyticsService).logActivity(owner, "New Thread: New Conversation", "Workspace", "Success", 0);
    }

    @Test
    void createConversation_withCustomTitleAndModel_shouldPersistCustomValues() {
        Conversation saved = Conversation.builder()
                .id(11L)
                .user(owner)
                .title("Docker Help")
                .aiModel("gpt-4o")
                .build();

        when(conversationRepository.save(any(Conversation.class))).thenReturn(saved);

        ResponseEntity<Conversation> response = conversationController.createConversation(
                owner, Map.of("title", "Docker Help", "aiModel", "gpt-4o")
        );

        assertThat(response.getBody().getTitle()).isEqualTo("Docker Help");
        assertThat(response.getBody().getAiModel()).isEqualTo("gpt-4o");
    }

    @Test
    void getMessages_whenOwnedByUser_shouldReturnMessagesInChronologicalOrder() {
        Conversation conv = Conversation.builder().id(10L).user(owner).title("Chat").build();
        ChatMessage m1 = ChatMessage.builder().id(1L).conversation(conv).role("user").content("Hi").build();
        ChatMessage m2 = ChatMessage.builder().id(2L).conversation(conv).role("assistant").content("Hello!").build();

        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conv));
        when(chatMessageRepository.findByConversationIdOrderByCreatedAtAsc(10L)).thenReturn(List.of(m1, m2));

        ResponseEntity<List<ChatMessage>> response = conversationController.getMessages(owner, 10L);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(m1, m2);
    }

    @Test
    void getMessages_whenOwnedByAnotherUser_shouldThrowForbidden() {
        Conversation conv = Conversation.builder().id(10L).user(owner).title("Private").build();
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conv));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                conversationController.getMessages(otherUser, 10L)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verifyNoInteractions(chatMessageRepository);
    }

    @Test
    void saveMessage_whenOwnedByUser_shouldUpdateConversationAndSaveMessage() {
        Conversation conv = Conversation.builder().id(10L).user(owner).title("Chat").build();
        ChatMessage request = ChatMessage.builder().role("user").content("Explain SSE").tokensUsed(12).build();
        ChatMessage savedMsg = ChatMessage.builder()
                .id(100L).conversation(conv).role("user").content("Explain SSE").tokensUsed(12).build();

        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conv));
        when(chatMessageRepository.save(any(ChatMessage.class))).thenReturn(savedMsg);

        ResponseEntity<ChatMessage> response = conversationController.saveMessage(owner, 10L, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isEqualTo(savedMsg);
        verify(conversationRepository).save(conv);
        verify(chatMessageRepository).save(any(ChatMessage.class));
    }

    @Test
    void saveMessage_whenConversationNotFound_shouldThrowNotFound() {
        ChatMessage request = ChatMessage.builder().role("user").content("Hello").build();
        when(conversationRepository.findById(999L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                conversationController.saveMessage(owner, 999L, request)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        verifyNoInteractions(chatMessageRepository);
    }
}