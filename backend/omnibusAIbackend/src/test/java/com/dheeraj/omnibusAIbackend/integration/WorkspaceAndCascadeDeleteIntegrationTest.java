package com.dheeraj.omnibusAIbackend.integration;

import com.dheeraj.omnibusAIbackend.dto.AuthDTO.RegisterRequest;
import com.dheeraj.omnibusAIbackend.entity.*;
import com.dheeraj.omnibusAIbackend.repository.*;
import com.dheeraj.omnibusAIbackend.service.CloudinaryService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkspaceAndCascadeDeleteIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private ConversationRepository conversationRepository;
    @Autowired private ChatMessageRepository chatMessageRepository;
    @Autowired private ChatFolderRepository chatFolderRepository;
    @Autowired private BookmarkRepository bookmarkRepository;
    @Autowired private DocumentRepository documentRepository;
    @Autowired private FileRecordRepository fileRecordRepository;
    @Autowired private PromptRepository promptRepository;
    @Autowired private AnalyticsRepository analyticsRepository;

    @MockitoBean
    private CloudinaryService cloudinaryService;

    @BeforeEach
    void cleanUserData() {
        chatMessageRepository.deleteAll();
        conversationRepository.deleteAll();
        chatFolderRepository.deleteAll();
        bookmarkRepository.deleteAll();
        documentRepository.deleteAll();
        fileRecordRepository.deleteAll();
        analyticsRepository.deleteAll();
        promptRepository.findAll().stream()
                .filter(p -> !p.isSystemTemplate())
                .forEach(promptRepository::delete);
        userRepository.deleteAll();
    }

    private String registerAndGetToken(String name, String email) throws Exception {
        RegisterRequest req = new RegisterRequest(name, email, "Password@123");
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void systemPromptTemplates_shouldBeSeededOnStartupAndProtectedFromDeletion() throws Exception {
        String jwt = registerAndGetToken("User A", "prompts@omnibusai.com");

        MvcResult result = mockMvc.perform(get("/api/prompts")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode prompts = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(prompts.size()).isEqualTo(4);

        long systemTemplateId = prompts.get(0).get("id").asLong();

        mockMvc.perform(delete("/api/prompts/" + systemTemplateId)
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void workspaceIsolationAndCascadingAccountDelete_shouldProtectOtherUsersAndPurgeAllOwnedData() throws Exception {
        // Register User A and User B
        String tokenA = registerAndGetToken("User A", "usera@omnibusai.com");
        String tokenB = registerAndGetToken("User B", "userb@omnibusai.com");

        User userA = userRepository.findByEmail("usera@omnibusai.com").orElseThrow();
        User userB = userRepository.findByEmail("userb@omnibusai.com").orElseThrow();

        // 1. User A creates a Bookmark
        MvcResult bookmarkRes = mockMvc.perform(post("/api/bookmarks")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Spring Security Docs",
                                "url", "https://docs.spring.io/spring-security",
                                "description", "Reference"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long bookmarkIdA = objectMapper.readTree(bookmarkRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. User A creates a Document
        MvcResult docRes = mockMvc.perform(post("/api/documents")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Architecture Spec",
                                "content", "# OmnibusAI"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long docIdA = objectMapper.readTree(docRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. User A creates a Conversation + ChatMessage
        MvcResult convRes = mockMvc.perform(post("/api/conversations")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("title", "RAG Thread"))))
                .andExpect(status().isOk())
                .andReturn();
        long convIdA = objectMapper.readTree(convRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/conversations/" + convIdA + "/messages")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "role", "user",
                                "content", "Explain vector search",
                                "tokensUsed", 25
                        ))))
                .andExpect(status().isOk());

        // 4. User A creates a custom Prompt
        MvcResult promptRes = mockMvc.perform(post("/api/prompts")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "My Prompt",
                                "content", "Summarize this",
                                "category", "Productivity"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long promptIdA = objectMapper.readTree(promptRes.getResponse().getContentAsString()).get("id").asLong();

        // 5. Seed a ChatFolder and FileRecord directly for User A (to test full cascade)
        chatFolderRepository.save(ChatFolder.builder().user(userA).name("Work").colorHex("#6366f1").build());
        fileRecordRepository.save(FileRecord.builder()
                .user(userA).fileName("spec.pdf").fileUrl("https://cdn/spec.pdf")
                .fileType("application/pdf").fileSize(2048L).build());

        // 6. Seed a Bookmark for User B so we prove User B's data survives User A's deletion
        bookmarkRepository.save(Bookmark.builder()
                .user(userB).title("User B Bookmark").url("https://example.com").build());

        // 7. Verify live Dashboard Stats & Analytics for User A
        mockMvc.perform(get("/api/dashboard/stats")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documents").value(1))
                .andExpect(jsonPath("$.files").value(1))
                .andExpect(jsonPath("$.bookmarks").value(1));

        // Wait briefly for @Async analytics inserts to commit before asserting
        long deadline = System.currentTimeMillis() + 3000;
        while (analyticsRepository.findTop10ByUserIdOrderByCreatedAtDesc(userA.getId()).size() < 4
                && System.currentTimeMillis() < deadline) {
            Thread.sleep(50);
        }

        mockMvc.perform(get("/api/analytics")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCalls").value(4))
                .andExpect(jsonPath("$.tokenData.length()").value(7));

        // 8. Cross-User Isolation: User B must be blocked (403) from User A's resources
        mockMvc.perform(delete("/api/bookmarks/" + bookmarkIdA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/documents")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "id", docIdA, "title", "Tampered", "content", "Nope"
                        ))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/conversations/" + convIdA + "/messages")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/prompts/" + promptIdA)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isForbidden());

        // 9. Missing Document Update returns 404 (not 500)
        mockMvc.perform(post("/api/documents")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "id", 999999, "title", "Ghost", "content", "Missing"
                        ))))
                .andExpect(status().isNotFound());

        // 10. Execute GDPR Cascading Account Deletion for User A
        mockMvc.perform(delete("/api/user/account")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        // Assert every table is scrubbed for User A and Cloudinary cleanup fired
        assertThat(userRepository.findById(userA.getId())).isEmpty();
        assertThat(conversationRepository.findByUserIdOrderByUpdatedAtDesc(userA.getId())).isEmpty();
        assertThat(chatMessageRepository.findByConversationIdOrderByCreatedAtAsc(convIdA)).isEmpty();
        assertThat(chatFolderRepository.findByUserIdOrderByNameAsc(userA.getId())).isEmpty();
        assertThat(bookmarkRepository.findByUserIdOrderByCreatedAtDesc(userA.getId())).isEmpty();
        assertThat(documentRepository.findByUserIdOrderByUpdatedAtDesc(userA.getId())).isEmpty();
        assertThat(fileRecordRepository.findByUserIdOrderByUploadedAtDesc(userA.getId())).isEmpty();
        assertThat(analyticsRepository.findTop10ByUserIdOrderByCreatedAtDesc(userA.getId())).isEmpty();
        verify(cloudinaryService).deleteUserData(String.valueOf(userA.getId()));

        // Assert User B's data and the 4 system prompt templates remain completely untouched
        assertThat(userRepository.findById(userB.getId())).isPresent();
        assertThat(bookmarkRepository.countByUserId(userB.getId())).isEqualTo(1);
        assertThat(promptRepository.findByUserIdOrIsSystemTemplateTrueOrderByCreatedAtDesc(userB.getId())).hasSize(4);
    }
}