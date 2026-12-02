package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.service.AiResilienceService;
import com.dheeraj.omnibusAIbackend.service.AnalyticsService;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.openai.OpenAiChatOptions;
import reactor.core.publisher.Flux;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatControllerTest {

    @Mock private ChatClient.Builder chatClientBuilder;
    @Mock private ChatClient chatClient;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamResponseSpec;
    @Mock private AnalyticsService analyticsService;

    private ChatController chatController;
    private User user;

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.defaultSystem(anyString())).thenReturn(chatClientBuilder);
        when(chatClientBuilder.build()).thenReturn(chatClient);

        AiResilienceService aiResilienceService = new AiResilienceService(
                CircuitBreakerRegistry.ofDefaults(),
                RetryRegistry.of(RetryConfig.custom().maxAttempts(1).build()),
                45L
        );
        chatController = new ChatController(chatClientBuilder, aiResilienceService, analyticsService, "gpt-4o-mini");
        user = User.builder().id(1L).email("dheeraj@omnibusai.com").build();
    }

    @Test
    void streamChat_withNullModel_shouldUseDefaultModelStreamTokensAndLogAnalytics() {
        ChatResponse chunk1 = new ChatResponse(List.of(new Generation(new AssistantMessage("Hi "))));
        ChatResponse chunk2 = new ChatResponse(List.of(new Generation(new AssistantMessage("there friend"))));

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user("Hello world")).thenReturn(requestSpec);
        when(requestSpec.options(any(OpenAiChatOptions.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamResponseSpec);
        when(streamResponseSpec.chatResponse()).thenReturn(Flux.just(chunk1, chunk2));

        List<String> emitted = chatController.streamChat("Hello world", null, user)
                .collectList()
                .block();

        assertThat(emitted).containsExactly("Hi ", "there friend");

        ArgumentCaptor<OpenAiChatOptions> optionsCaptor = ArgumentCaptor.forClass(OpenAiChatOptions.class);
        verify(requestSpec).options(optionsCaptor.capture());
        assertThat(optionsCaptor.getValue().getModel()).isEqualTo("gpt-4o-mini");

        // Prompt: 2 words * 1.5 = 3 | Response: 3 words * 1.5 = 4 | Total = 7
        verify(analyticsService).logActivity(user, "Chat (gpt-4o-mini)", "Chat", "Success", 7);
    }

    @Test
    void streamChat_withCustomModel_shouldOverrideDefaultModel() {
        ChatResponse chunk = new ChatResponse(List.of(new Generation(new AssistantMessage("Done"))));

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user("Explain Docker")).thenReturn(requestSpec);
        when(requestSpec.options(any(OpenAiChatOptions.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamResponseSpec);
        when(streamResponseSpec.chatResponse()).thenReturn(Flux.just(chunk));

        List<String> emitted = chatController.streamChat("Explain Docker", "gpt-4o", user)
                .collectList()
                .block();

        assertThat(emitted).containsExactly("Done");

        ArgumentCaptor<OpenAiChatOptions> optionsCaptor = ArgumentCaptor.forClass(OpenAiChatOptions.class);
        verify(requestSpec).options(optionsCaptor.capture());
        assertThat(optionsCaptor.getValue().getModel()).isEqualTo("gpt-4o");
        verify(analyticsService).logActivity(eq(user), eq("Chat (gpt-4o)"), eq("Chat"), eq("Success"), anyInt());
    }

    @Test
    void streamChat_whenChunkHasNullResult_shouldEmitEmptyStringSafely() {
        ChatResponse emptyChunk = mock(ChatResponse.class);
        when(emptyChunk.getResult()).thenReturn(null);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user("Ping")).thenReturn(requestSpec);
        when(requestSpec.options(any(OpenAiChatOptions.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamResponseSpec);
        when(streamResponseSpec.chatResponse()).thenReturn(Flux.just(emptyChunk));

        List<String> emitted = chatController.streamChat("Ping", "", user)
                .collectList()
                .block();

        assertThat(emitted).containsExactly("");
        verify(analyticsService).logActivity(eq(user), eq("Chat (gpt-4o-mini)"), eq("Chat"), eq("Success"), anyInt());
    }
}