package com.dheeraj.omnibusAIbackend.service;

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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Flux;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileIntelligenceServiceTest {

    @Mock private ChatClient.Builder chatClientBuilder;
    @Mock private ChatClient chatClient;
    @Mock private ChatClient.ChatClientRequestSpec requestSpec;
    @Mock private ChatClient.StreamResponseSpec streamResponseSpec;
    @Mock private HttpClient httpClient;
    @Mock private HttpResponse<String> httpResponse;

    private FileIntelligenceService fileIntelligenceService;

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.build()).thenReturn(chatClient);

        AiResilienceService aiResilienceService = new AiResilienceService(
                CircuitBreakerRegistry.ofDefaults(),
                RetryRegistry.of(RetryConfig.custom().maxAttempts(1).build()),
                45L
        );
        fileIntelligenceService = new FileIntelligenceService(
                chatClientBuilder, aiResilienceService,
                "test-gemini-key",
                "https://generativelanguage.googleapis.com/v1beta",
                "models/text-embedding-004"
        );
        ReflectionTestUtils.setField(fileIntelligenceService, "httpClient", httpClient);
    }

    @SuppressWarnings("unchecked")
    private Map<Long, CopyOnWriteArrayList<FileIntelligenceService.DocumentChunk>> getStoreMap() {
        return (Map<Long, CopyOnWriteArrayList<FileIntelligenceService.DocumentChunk>>)
                ReflectionTestUtils.getField(fileIntelligenceService, "userDocumentStores");
    }

    @Test
    @SuppressWarnings("unchecked")
    void processAndStoreFile_shouldExtractTextAndStoreEmbeddingsUnderUserId() throws Exception {
        MockMultipartFile textFile = new MockMultipartFile(
                "file",
                "architecture.txt",
                "text/plain",
                "OmnibusAI uses Spring Boot, MySQL, React, and Cloudinary for enterprise AI workflows.".getBytes()
        );

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("{\"embedding\":{\"values\":[0.9, 0.1, 0.0]}}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(httpResponse);

        fileIntelligenceService.processAndStoreFile(1L, textFile);

        List<FileIntelligenceService.DocumentChunk> userChunks = getStoreMap().get(1L);
        assertThat(userChunks).isNotEmpty();
        assertThat(userChunks.get(0).text()).contains("OmnibusAI");
        assertThat(userChunks.get(0).embedding()).containsExactly(0.9f, 0.1f, 0.0f);
    }

    @Test
    @SuppressWarnings("unchecked")
    void processAndStoreFile_whenGeminiReturnsErrorStatus_shouldThrowRuntimeException() throws Exception {
        MockMultipartFile textFile = new MockMultipartFile(
                "file", "doc.txt", "text/plain", "Sample content for embedding failure test.".getBytes()
        );

        when(httpResponse.statusCode()).thenReturn(403);
        when(httpResponse.body()).thenReturn("API key invalid");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(httpResponse);

        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                fileIntelligenceService.processAndStoreFile(1L, textFile)
        );

        assertThat(ex.getMessage()).contains("Gemini Embedding Error (403)");
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchContext_shouldRankByCosineSimilarityAndReturnTopThreeChunks() throws Exception {
        CopyOnWriteArrayList<FileIntelligenceService.DocumentChunk> store = new CopyOnWriteArrayList<>();
        store.add(new FileIntelligenceService.DocumentChunk("Least relevant chunk", new float[]{0.0f, 1.0f}));
        store.add(new FileIntelligenceService.DocumentChunk("Most relevant chunk", new float[]{1.0f, 0.0f}));
        store.add(new FileIntelligenceService.DocumentChunk("Second relevant chunk", new float[]{0.8f, 0.2f}));
        store.add(new FileIntelligenceService.DocumentChunk("Third relevant chunk", new float[]{0.5f, 0.5f}));
        getStoreMap().put(1L, store);

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("{\"embedding\":{\"values\":[1.0, 0.0]}}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(httpResponse);

        String context = fileIntelligenceService.searchContext(1L, "query");

        assertThat(context).isEqualTo(
                "Most relevant chunk\n\n---\n\nSecond relevant chunk\n\n---\n\nThird relevant chunk"
        );
        assertThat(context).doesNotContain("Least relevant chunk");
    }

    @Test
    void searchContext_shouldStrictlyIsolateDocumentsBetweenUsers() {
        CopyOnWriteArrayList<FileIntelligenceService.DocumentChunk> user1Store = new CopyOnWriteArrayList<>();
        user1Store.add(new FileIntelligenceService.DocumentChunk("User 1 confidential salary", new float[]{1.0f, 0.0f}));
        getStoreMap().put(1L, user1Store);

        // User 2 has no uploaded documents — must get empty context and never see User 1's chunks
        String user2Context = fileIntelligenceService.searchContext(2L, "salary");

        assertThat(user2Context).isEmpty();
        verifyNoInteractions(httpClient);
    }

    @Test
    void deleteUserDocuments_shouldRemoveOnlyTargetUsersChunks() {
        getStoreMap().put(1L, new CopyOnWriteArrayList<>(List.of(
                new FileIntelligenceService.DocumentChunk("User 1 doc", new float[]{1.0f})
        )));
        getStoreMap().put(2L, new CopyOnWriteArrayList<>(List.of(
                new FileIntelligenceService.DocumentChunk("User 2 doc", new float[]{1.0f})
        )));

        fileIntelligenceService.deleteUserDocuments(1L);

        assertThat(getStoreMap()).doesNotContainKey(1L);
        assertThat(getStoreMap()).containsKey(2L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchContext_whenEmbeddingCallFails_shouldReturnEmptyString() throws Exception {
        getStoreMap().put(1L, new CopyOnWriteArrayList<>(List.of(
                new FileIntelligenceService.DocumentChunk("Doc", new float[]{1.0f, 0.0f})
        )));
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new RuntimeException("Connection refused"));

        String context = fileIntelligenceService.searchContext(1L, "query");

        assertThat(context).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    void askQuestionStream_shouldInjectRetrievedContextAndStreamChunks() throws Exception {
        getStoreMap().put(1L, new CopyOnWriteArrayList<>(List.of(
                new FileIntelligenceService.DocumentChunk("JWT expires in 24 hours.", new float[]{1.0f, 0.0f})
        )));

        when(httpResponse.statusCode()).thenReturn(200);
        when(httpResponse.body()).thenReturn("{\"embedding\":{\"values\":[1.0, 0.0]}}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(httpResponse);

        ChatResponse chunk1 = new ChatResponse(List.of(new Generation(new AssistantMessage("JWT expires "))));
        ChatResponse chunk2 = new ChatResponse(List.of(new Generation(new AssistantMessage("in 24 hours."))));

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.system(anyString())).thenReturn(requestSpec);
        when(requestSpec.user("When does JWT expire?")).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamResponseSpec);
        when(streamResponseSpec.chatResponse()).thenReturn(Flux.just(chunk1, chunk2));

        List<String> emitted = fileIntelligenceService.askQuestionStream(1L, "When does JWT expire?")
                .collectList()
                .block();

        assertThat(emitted).containsExactly("JWT expires ", "in 24 hours.");

        ArgumentCaptor<String> systemPromptCaptor = ArgumentCaptor.forClass(String.class);
        verify(requestSpec).system(systemPromptCaptor.capture());
        assertThat(systemPromptCaptor.getValue()).contains("JWT expires in 24 hours.");
    }
}