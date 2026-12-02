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
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CodeAssistantControllerTest {

    @Mock private ChatClient.Builder chatClientBuilder;
    @Mock private ChatClient chatClient;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.CallResponseSpec callResponseSpec;
    @Mock private AnalyticsService analyticsService;


    private CodeAssistantController codeAssistantController;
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
        codeAssistantController = new CodeAssistantController(chatClientBuilder, aiResilienceService, analyticsService,  "gpt-4o-mini");
        user = User.builder().id(1L).email("dheeraj@omnibusai.com").build();

    }


    @Test
    void analyzeCode_withUsageMetadata_shouldReturnGeneratedCodeAndLogExactTokens() {
        ChatResponseMetadata metadata = mock(ChatResponseMetadata.class);
        Usage usage = mock(Usage.class);
        when(usage.getTotalTokens()).thenReturn(240);
        when(metadata.getUsage()).thenReturn(usage);

        ChatResponse chatResponse = new ChatResponse(
                List.of(new Generation(new AssistantMessage("int sum(int a, int b) { return a + b; }"))),
                metadata
        );

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.options(any(OpenAiChatOptions.class))).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
        when(callResponseSpec.chatResponse()).thenReturn(chatResponse);

        CodeAssistantController.CodeRequest request = new CodeAssistantController.CodeRequest(
                "int sum(int a, int b) {}", "Java", "Implement addition"
        );

        ResponseEntity<Map<String, String>> response = codeAssistantController.analyzeCode(request, user);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("code", "int sum(int a, int b) { return a + b; }");

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        verify(requestSpec).user(promptCaptor.capture());
        assertThat(promptCaptor.getValue())
                .contains("Language: Java")
                .contains("Implement addition");

        verify(analyticsService).logActivity(user, "Generated Java Code", "Code Copilot", "Success", 240);
    }

    @Test
    void analyzeCode_whenUsageMetadataIsNull_shouldLogZeroTokens() {
        ChatResponseMetadata metadata = mock(ChatResponseMetadata.class);
        when(metadata.getUsage()).thenReturn(null);

        ChatResponse chatResponse = new ChatResponse(
                List.of(new Generation(new AssistantMessage("print('ok')"))),
                metadata
        );

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user(anyString())).thenReturn(requestSpec);
        when(requestSpec.options(any(OpenAiChatOptions.class))).thenReturn(requestSpec);
        when(requestSpec.call()).thenReturn(callResponseSpec);
        when(callResponseSpec.chatResponse()).thenReturn(chatResponse);

        CodeAssistantController.CodeRequest request = new CodeAssistantController.CodeRequest(
                "", "Python", "Print ok"
        );

        ResponseEntity<Map<String, String>> response = codeAssistantController.analyzeCode(request, user);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsEntry("code", "print('ok')");
        verify(analyticsService).logActivity(user, "Generated Python Code", "Code Copilot", "Success", 0);
    }
}