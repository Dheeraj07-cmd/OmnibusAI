package com.dheeraj.omnibusAIbackend.service;

import com.dheeraj.omnibusAIbackend.exception.TransientAiException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

@Slf4j
@Service
public class FileIntelligenceService {

    private static final int MAX_CHUNKS_PER_USER = 500;

    private final ChatClient chatClient;
    private final String apiKey;
    private final String baseUrl;
    private final String embeddingModel;
    private final AiResilienceService aiResilienceService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    // Thread-safe, strictly user-isolated in-memory Vector Store for RAG
    private final Map<Long, CopyOnWriteArrayList<DocumentChunk>> userDocumentStores = new ConcurrentHashMap<>();

    public record DocumentChunk(String text, float[] embedding) {}

    public FileIntelligenceService(
            ChatClient.Builder chatClientBuilder,
            AiResilienceService aiResilienceService,
            @Value("${gemini.native.api-key}") String apiKey,
            @Value("${gemini.native.base-url}") String baseUrl,
            @Value("${gemini.native.embedding-model}") String embeddingModel) {

        this.chatClient = chatClientBuilder.build();
        this.aiResilienceService = aiResilienceService;
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.embeddingModel = embeddingModel;
    }

    public void processAndStoreFile(Long userId, MultipartFile file) throws Exception {
        processAndStoreFile(userId, file.getBytes(), file.getOriginalFilename());
    }

    public void processAndStoreFile(Long userId, byte[] fileBytes, String originalFilename) throws Exception {
        Resource resource = new ByteArrayResource(fileBytes) {
            @Override
            public String getFilename() { return originalFilename; }
        };

        TikaDocumentReader documentReader = new TikaDocumentReader(resource);
        List<Document> documents = documentReader.get();

        TokenTextSplitter splitter = new TokenTextSplitter();
        List<Document> splitDocs = splitter.apply(documents);


        List<DocumentChunk> newChunks = new ArrayList<>();
        for (Document doc : splitDocs) {
            String text = doc.getText();
            if (text != null && !text.trim().isEmpty()) {
                float[] vector = generateGeminiEmbedding(text);
                if (vector != null) {
                    newChunks.add(new DocumentChunk(text, vector));
                }
            }
        }

        if (!newChunks.isEmpty()) {
            CopyOnWriteArrayList<DocumentChunk> userStore =
                    userDocumentStores.computeIfAbsent(userId, id -> new CopyOnWriteArrayList<>());
            synchronized (userStore) {
                userStore.addAll(newChunks);
                while (userStore.size() > MAX_CHUNKS_PER_USER) {
                    userStore.remove(0);
                }
            }
        }
    }

    public void deleteUserDocuments(Long userId) {
        userDocumentStores.remove(userId);
    }

    private float[] generateGeminiEmbedding(String text) {
        return aiResilienceService.executeAiCall(() -> {
            try {
                String url = baseUrl + "/" + embeddingModel + ":embedContent";

                Map<String, Object> contentMap = new HashMap<>();
                contentMap.put("parts", List.of(Map.of("text", text)));

                Map<String, Object> requestBody = new HashMap<>();
                requestBody.put("model", embeddingModel);
                requestBody.put("content", contentMap);

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(Duration.ofSeconds(15))
                        .header("Content-Type", "application/json")
                        .header("x-goog-api-key", apiKey)
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(requestBody)))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                int status = response.statusCode();

                if (status == 200) {
                    JsonNode rootNode = objectMapper.readTree(response.body());
                    JsonNode valuesNode = rootNode.path("embedding").path("values");

                    float[] vector = new float[valuesNode.size()];
                    for (int i = 0; i < valuesNode.size(); i++) {
                        vector[i] = (float) valuesNode.get(i).asDouble();
                    }
                    return vector;
                } else if (status == 429 || status >= 500) {
                    throw new TransientAiException("Gemini transient error (" + status + "): " + response.body());
                } else {
                    throw new RuntimeException("Gemini Embedding Error (" + status + "): " + response.body());
                }
            } catch (IOException e) {
                throw new TransientAiException("Gemini network error: " + e.getMessage(), e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new TransientAiException("Gemini request interrupted", e);
            } catch (RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException("Gemini embedding serialization error: " + e.getMessage(), e);
            }
        });
    }

    private double cosineSimilarity(float[] vectorA, float[] vectorB) {
        double dotProduct = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        if (vectorA.length != vectorB.length) return 0.0;

        for (int i = 0; i < vectorA.length; i++) {
            dotProduct += vectorA[i] * vectorB[i];
            normA += Math.pow(vectorA[i], 2);
            normB += Math.pow(vectorB[i], 2);
        }
        return (normA == 0 || normB == 0) ? 0 : dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    public String searchContext(Long userId, String query) {
        List<DocumentChunk> userStore = userDocumentStores.get(userId);
        if (userStore == null || userStore.isEmpty()) {
            return "";
        }

        try {
            float[] queryVector = generateGeminiEmbedding(query);

            return userStore.stream()
                    .sorted((a, b) -> Double.compare(cosineSimilarity(queryVector, b.embedding()), cosineSimilarity(queryVector, a.embedding())))
                    .limit(3)
                    .map(DocumentChunk::text)
                    .collect(Collectors.joining("\n\n---\n\n"));
        } catch (Exception e) {
            log.error("Failed to generate query embedding for user {}", userId, e);
            return "";
        }
    }

    public Flux<String> askQuestionStream(Long userId, String question) {
        String context = searchContext(userId, question);

        String systemPrompt = "You are an intelligent document analyst. Answer the user's question using ONLY the provided CONTEXT. If the answer is not in the context, say 'I cannot find the answer in the uploaded documents.'\n\nCONTEXT:\n" + context;

        Flux<String> stream = chatClient.prompt()
                .system(systemPrompt)
                .user(question)
                .stream()
                .chatResponse()
                .map(response -> {
                    if (response.getResult() != null && response.getResult().getOutput() != null && response.getResult().getOutput().getText() != null) {
                        return response.getResult().getOutput().getText();
                    }
                    return "";
                });

        return aiResilienceService.wrapStream(stream,
                "The AI document assistant is temporarily unavailable. Please try again shortly.");
    }
}