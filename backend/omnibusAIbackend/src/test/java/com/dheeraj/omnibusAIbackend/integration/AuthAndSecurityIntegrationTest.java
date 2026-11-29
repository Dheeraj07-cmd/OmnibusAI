package com.dheeraj.omnibusAIbackend.integration;

import com.dheeraj.omnibusAIbackend.dto.AuthDTO.AuthenticationRequest;
import com.dheeraj.omnibusAIbackend.dto.AuthDTO.RegisterRequest;
import com.dheeraj.omnibusAIbackend.dto.UserDTO.Verify2FARequest;
import com.dheeraj.omnibusAIbackend.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.warrenstrange.googleauth.GoogleAuthenticator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthAndSecurityIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ChatMessageRepository chatMessageRepository;
    @Autowired private ConversationRepository conversationRepository;
    @Autowired private ChatFolderRepository chatFolderRepository;
    @Autowired private BookmarkRepository bookmarkRepository;
    @Autowired private DocumentRepository documentRepository;
    @Autowired private FileRecordRepository fileRecordRepository;
    @Autowired private PromptRepository promptRepository;
    @Autowired private AnalyticsRepository analyticsRepository;
    @Autowired private UserRepository userRepository;

    @BeforeEach
    void cleanDatabase() {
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

    @Test
    void actuatorHealth_shouldBePubliclyAccessible() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void protectedEndpoint_withoutToken_shouldReturnForbidden() throws Exception {
        mockMvc.perform(get("/api/user/me"))
                .andExpect(status().isForbidden());
    }

    @Test
    void malformedBearerToken_shouldNotCause500OnProtectedOrPublicRoutes() throws Exception {
        // Protected route rejects cleanly with 403 instead of 500
        mockMvc.perform(get("/api/user/me")
                        .header("Authorization", "Bearer malformed.invalid.jwt"))
                .andExpect(status().isForbidden());

        // Public register route still succeeds even if browser sends a stale/bad token
        RegisterRequest request = new RegisterRequest("Dheeraj", "stale@omnibusai.com", "Pass@1234");
        mockMvc.perform(post("/api/auth/register")
                        .header("Authorization", "Bearer malformed.invalid.jwt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void fullAuthFlow_registerLoginAndFetchCurrentUser_shouldSucceed() throws Exception {
        RegisterRequest registerReq = new RegisterRequest("Dheeraj", "dheeraj@omnibusai.com", "StrongPass@1");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.email").value("dheeraj@omnibusai.com"));

        AuthenticationRequest loginReq = new AuthenticationRequest("dheeraj@omnibusai.com", "StrongPass@1");
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requires2FA").value(false))
                .andReturn();

        String jwt = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("token").asText();

        mockMvc.perform(get("/api/user/me")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Dheeraj"))
                .andExpect(jsonPath("$.email").value("dheeraj@omnibusai.com"))
                .andExpect(jsonPath("$.isTwoFactorEnabled").value(false));

        // Regular USER should be blocked from /api/admin/**
        mockMvc.perform(get("/api/admin/users")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void fullTwoFactorAuthFlow_generateEnableLoginAndVerifyTotp_shouldIssueWorkingJwt() throws Exception {
        // 1. Register user
        RegisterRequest registerReq = new RegisterRequest("Secure User", "2fa@omnibusai.com", "SecurePass@1");
        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isOk())
                .andReturn();

        String initialJwt = objectMapper.readTree(registerResult.getResponse().getContentAsString())
                .get("token").asText();

        // 2. Generate 2FA secret + ZXing Base64 QR code
        MvcResult genResult = mockMvc.perform(post("/api/user/2fa/generate")
                        .header("Authorization", "Bearer " + initialJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secret").isNotEmpty())
                .andExpect(jsonPath("$.qrCodeUrl").isNotEmpty())
                .andReturn();

        JsonNode genJson = objectMapper.readTree(genResult.getResponse().getContentAsString());
        String secret = genJson.get("secret").asText();
        assertThat(genJson.get("qrCodeUrl").asText()).startsWith("data:image/png;base64,");

        // 3. Verify & enable 2FA with real TOTP code
        GoogleAuthenticator gAuth = new GoogleAuthenticator();
        int validOtp = gAuth.getTotpPassword(secret);

        mockMvc.perform(post("/api/user/2fa/verify")
                        .header("Authorization", "Bearer " + initialJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new Verify2FARequest("2fa@omnibusai.com", validOtp))))
                .andExpect(status().isOk());

        // 4. Password login should now require 2FA and return no token
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AuthenticationRequest("2fa@omnibusai.com", "SecurePass@1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.requires2FA").value(true));

        // 5. Complete login via /api/auth/verify-2fa and verify the returned JWT works
        int loginOtp = gAuth.getTotpPassword(secret);
        MvcResult verifyResult = mockMvc.perform(post("/api/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new Verify2FARequest("2fa@omnibusai.com", loginOtp))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.requires2FA").value(false))
                .andReturn();

        String verifiedJwt = objectMapper.readTree(verifyResult.getResponse().getContentAsString())
                .get("token").asText();

        mockMvc.perform(get("/api/user/me")
                        .header("Authorization", "Bearer " + verifiedJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isTwoFactorEnabled").value(true));
    }
}