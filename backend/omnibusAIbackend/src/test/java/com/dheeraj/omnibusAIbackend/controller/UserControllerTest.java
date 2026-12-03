package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.dto.UserDTO;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.*;
import com.dheeraj.omnibusAIbackend.service.AnalyticsService;
import com.dheeraj.omnibusAIbackend.service.CloudinaryService;
import com.dheeraj.omnibusAIbackend.service.FileIntelligenceService;
import com.warrenstrange.googleauth.GoogleAuthenticator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AnalyticsService analyticsService;
    @Mock private ConversationRepository conversationRepository;
    @Mock private BookmarkRepository bookmarkRepository;
    @Mock private DocumentRepository documentRepository;
    @Mock private FileRecordRepository fileRecordRepository;
    @Mock private PromptRepository promptRepository;
    @Mock private AnalyticsRepository analyticsRepository;
    @Mock private CloudinaryService cloudinaryService;
    @Mock private ChatFolderRepository chatFolderRepository;
    @Mock private FileIntelligenceService fileIntelligenceService;
    @Mock private ChatMessageRepository chatMessageRepository;

    @InjectMocks
    private UserController userController;

    private User user;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(7L)
                .name("Dheeraj")
                .email("dheeraj@omnibusai.com")
                .password("encodedOldPass")
                .role(User.Role.USER)
                .profilePicture("https://cdn/old.png")
                .isTwoFactorEnabled(false)
                .createdAt(LocalDateTime.of(2026, 7, 1, 10, 0))
                .build();
    }

    @Test
    void getCurrentUser_shouldReturnMappedUserProfileResponse() {
        ResponseEntity<UserDTO.UserProfileResponse> response = userController.getCurrentUser(user);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().id()).isEqualTo(7L);
        assertThat(response.getBody().name()).isEqualTo("Dheeraj");
        assertThat(response.getBody().email()).isEqualTo("dheeraj@omnibusai.com");
        assertThat(response.getBody().profilePicture()).isEqualTo("https://cdn/old.png");
        assertThat(response.getBody().isTwoFactorEnabled()).isFalse();
    }

    @Test
    void updateProfile_withValidName_shouldSaveUserAndLogActivity() {
        UserDTO.UpdateProfileRequest request = new UserDTO.UpdateProfileRequest("Dheeraj Kumar", null);

        ResponseEntity<?> response = userController.updateProfile(user, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(user.getName()).isEqualTo("Dheeraj Kumar");
        verify(userRepository).save(user);
        verify(analyticsService).logActivity(user, "Updated Profile Name", "Settings", "Success", 0);
    }

    @Test
    void updateProfile_withBlankName_shouldNotSaveOrLogActivity() {
        UserDTO.UpdateProfileRequest request = new UserDTO.UpdateProfileRequest("   ", null);

        ResponseEntity<?> response = userController.updateProfile(user, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(user.getName()).isEqualTo("Dheeraj");
        verifyNoInteractions(userRepository, analyticsService);
    }

    @Test
    @SuppressWarnings("unchecked")
    void uploadAvatar_whenUploadSucceeds_shouldUpdateProfilePicture() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "pic.png", "image/png", "img".getBytes());
        when(cloudinaryService.uploadImage(file, "7")).thenReturn("https://cdn/new-avatar.png");

        ResponseEntity<?> response = userController.uploadAvatar(user, file);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(user.getProfilePicture()).isEqualTo("https://cdn/new-avatar.png");

        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body).containsEntry("profilePicture", "https://cdn/new-avatar.png");
        verify(userRepository).save(user);
        verify(analyticsService).logActivity(user, "Updated Avatar", "Settings", "Success", 0);
    }

    @Test
    void uploadAvatar_whenCloudinaryThrows_shouldThrow500() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "pic.png", "image/png", "img".getBytes());
        when(cloudinaryService.uploadImage(file, "7")).thenThrow(new RuntimeException("Upload failed"));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                userController.uploadAvatar(user, file)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        verifyNoInteractions(userRepository);
    }

    @Test
    void changePassword_whenCurrentPasswordMatches_shouldEncodeAndSaveNewPassword() {
        UserDTO.ChangePasswordRequest request = new UserDTO.ChangePasswordRequest("oldPass", "newPass123");
        when(passwordEncoder.matches("oldPass", "encodedOldPass")).thenReturn(true);
        when(passwordEncoder.encode("newPass123")).thenReturn("encodedNewPass");

        ResponseEntity<?> response = userController.changePassword(user, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(user.getPassword()).isEqualTo("encodedNewPass");
        verify(userRepository).save(user);
        verify(analyticsService).logActivity(user, "Changed Password", "Security", "Success", 0);
    }

    @Test
    void changePassword_whenCurrentPasswordDoesNotMatch_shouldThrowBadRequest() {
        UserDTO.ChangePasswordRequest request = new UserDTO.ChangePasswordRequest("wrongPass", "newPass123");
        when(passwordEncoder.matches("wrongPass", "encodedOldPass")).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                userController.changePassword(user, request)
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        verify(userRepository, never()).save(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void generate2FA_shouldSaveSecretAndReturnBase64PngQrCode() {
        ResponseEntity<?> response = userController.generate2FA(user);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Map<String, String> body = (Map<String, String>) response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.get("secret")).isNotBlank();
        assertThat(body.get("qrCodeUrl")).startsWith("data:image/png;base64,");
        assertThat(user.getTwoFactorSecret()).isEqualTo(body.get("secret"));
        verify(userRepository).save(user);
    }

    @Test
    void verify2FA_withValidTotpCode_shouldEnable2FA() {
        GoogleAuthenticator gAuth = new GoogleAuthenticator();
        String secret = gAuth.createCredentials().getKey();
        int validCode = gAuth.getTotpPassword(secret);
        user.setTwoFactorSecret(secret);

        ResponseEntity<?> response = userController.verify2FA(
                user, new UserDTO.Verify2FARequest(user.getEmail(), validCode)
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(user.isTwoFactorEnabled()).isTrue();
        verify(userRepository).save(user);
        verify(analyticsService).logActivity(user, "Enabled 2FA", "Security", "Success", 0);
    }

    @Test
    void verify2FA_withInvalidTotpCode_shouldThrowBadRequest() {
        GoogleAuthenticator gAuth = new GoogleAuthenticator();
        String secret = gAuth.createCredentials().getKey();
        int invalidCode = (gAuth.getTotpPassword(secret) + 12345) % 1_000_000;
        user.setTwoFactorSecret(secret);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                userController.verify2FA(user, new UserDTO.Verify2FARequest(user.getEmail(), invalidCode))
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(user.isTwoFactorEnabled()).isFalse();
        verify(userRepository, never()).save(any());
    }

    @Test
    void disable2FA_shouldClearSecretAndDisableFlag() {
        user.setTwoFactorEnabled(true);
        user.setTwoFactorSecret("SECRET123");

        ResponseEntity<?> response = userController.disable2FA(user);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(user.isTwoFactorEnabled()).isFalse();
        assertThat(user.getTwoFactorSecret()).isNull();
        verify(userRepository).save(user);
        verify(analyticsService).logActivity(user, "Disabled 2FA", "Security", "Success", 0);
    }

    @Test
    void deleteAccount_shouldCascadeDeleteAllUserEntitiesCloudinaryAndUser() {
        ResponseEntity<?> response = userController.deleteAccount(user);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        verify(chatMessageRepository).deleteByUserId(7L);
        verify(conversationRepository).deleteByUserId(7L);
        verify(chatFolderRepository).deleteByUserId(7L);
        verify(bookmarkRepository).deleteByUserId(7L);
        verify(documentRepository).deleteByUserId(7L);
        verify(fileRecordRepository).deleteByUserId(7L);
        verify(promptRepository).deleteByUserId(7L);
        verify(analyticsRepository).deleteByUserId(7L);
        verify(cloudinaryService).deleteUserData("7");
        verify(fileIntelligenceService).deleteUserDocuments(7L);
        verify(userRepository).deleteById(7L);
        verifyNoInteractions(analyticsService);
    }
}