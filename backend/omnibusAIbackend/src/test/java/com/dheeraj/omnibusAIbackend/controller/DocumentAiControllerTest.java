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
import reactor.core.publisher.Flux;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DocumentAiControllerTest {

    @Mock private ChatClient.Builder chatClientBuilder;
    @Mock private ChatClient chatClient;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamResponseSpec;
    @Mock private AnalyticsService analyticsService;

    private DocumentAiController documentAiController;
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
        documentAiController = new DocumentAiController(chatClientBuilder, aiResilienceService, analyticsService);
        user = User.builder().id(1L).email("dheeraj@omnibusai.com").build();
    }

    @Test
    void streamAssistText_shouldBuildContextPromptStreamChunksAndLogActivity() {
        ChatResponse chunk1 = new ChatResponse(List.of(new Generation(new AssistantMessage("## Summary\n"))));
        ChatResponse chunk2 = new ChatResponse(List.of(new Generation(new AssistantMessage("Concise overview."))));

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamResponseSpec);
        when(streamResponseSpec.chatResponse()).thenReturn(Flux.just(chunk1, chunk2));

        DocumentAiController.AiAssistRequest request =
                new DocumentAiController.AiAssistRequest("Long draft paragraph", "Summarize this");

        List<String> emitted = documentAiController.streamAssistText(request, user)
                .collectList()
                .block();

        assertThat(emitted).containsExactly("## Summary\n", "Concise overview.");

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(requestSpec).user(promptCaptor.capture());
        assertThat(promptCaptor.getValue())
                .contains("Long draft paragraph")
                .contains("Summarize this");

        verify(analyticsService).logActivity(eq(user), eq("AI Document Assist"), eq("Documents"), eq("Success"), anyInt());
    }

    @Test
    void streamAssistText_whenChunkHasNullResult_shouldEmitEmptyString() {
        ChatResponse emptyChunk = mock(ChatResponse.class);
        when(emptyChunk.getResult()).thenReturn(null);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamResponseSpec);
        when(streamResponseSpec.chatResponse()).thenReturn(Flux.just(emptyChunk));

        DocumentAiController.AiAssistRequest request =
                new DocumentAiController.AiAssistRequest("Draft", "Expand");

        List<String> emitted = documentAiController.streamAssistText(request, user)
                .collectList()
                .block();

        assertThat(emitted).containsExactly("");
        verify(analyticsService).logActivity(eq(user), eq("AI Document Assist"), eq("Documents"), eq("Success"), anyInt());
    }
}