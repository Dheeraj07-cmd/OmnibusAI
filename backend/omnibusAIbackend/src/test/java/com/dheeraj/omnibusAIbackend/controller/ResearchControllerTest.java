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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResearchControllerTest {

    @Mock private ChatClient.Builder chatClientBuilder;
    @Mock private ChatClient chatClient;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamResponseSpec;
    @Mock private AnalyticsService analyticsService;

    private ResearchController researchController;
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
        researchController = new ResearchController(chatClientBuilder, aiResilienceService, analyticsService, "gpt-4o-mini");
        user = User.builder().id(1L).email("dheeraj@omnibusai.com").build();
    }

    @Test
    void streamResearch_shouldWrapQueryUseDefaultModelAndLogActivity() {
        ChatResponse chunk1 = new ChatResponse(List.of(new Generation(new AssistantMessage("# Findings\n"))));
        ChatResponse chunk2 = new ChatResponse(List.of(new Generation(new AssistantMessage("## Sources"))));

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.options(any(OpenAiChatOptions.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamResponseSpec);
        when(streamResponseSpec.chatResponse()).thenReturn(Flux.just(chunk1, chunk2));

        List<String> emitted = researchController.streamResearch("Spring AI RAG", user)
                .collectList()
                .block();

        assertThat(emitted).containsExactly("# Findings\n", "## Sources");

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(requestSpec).user(promptCaptor.capture());
        assertThat(promptCaptor.getValue())
                .isEqualTo("Conduct comprehensive research on the following topic: Spring AI RAG");

        ArgumentCaptor<OpenAiChatOptions> optionsCaptor = ArgumentCaptor.forClass(OpenAiChatOptions.class);
        verify(requestSpec).options(optionsCaptor.capture());
        assertThat(optionsCaptor.getValue().getModel()).isEqualTo("gpt-4o-mini");

        verify(analyticsService).logActivity(eq(user), eq("Deep Research query"), eq("Research"), eq("Success"), anyInt());
    }

    @Test
    void streamResearch_whenChunkHasNullResult_shouldEmitEmptyString() {
        ChatResponse emptyChunk = mock(ChatResponse.class);
        when(emptyChunk.getResult()).thenReturn(null);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.options(any(OpenAiChatOptions.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamResponseSpec);
        when(streamResponseSpec.chatResponse()).thenReturn(Flux.just(emptyChunk));

        List<String> emitted = researchController.streamResearch("Zero Trust", user)
                .collectList()
                .block();

        assertThat(emitted).containsExactly("");
        verify(analyticsService).logActivity(eq(user), eq("Deep Research query"), eq("Research"), eq("Success"), anyInt());
    }
}