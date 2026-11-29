package com.dheeraj.omnibusAIbackend.service;

import com.cloudinary.Api;
import com.cloudinary.Cloudinary;
import com.cloudinary.Uploader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CloudinaryServiceTest {

    @Mock
    private Cloudinary cloudinary;

    @Mock
    private Uploader uploader;

    @Mock
    private Api api;

    @InjectMocks
    private CloudinaryService cloudinaryService;

    @Test
    void uploadImage_shouldUploadToProfileFolderAndReturnSecureUrl() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "avatar.png", "image/png", "fake-image-bytes".getBytes()
        );
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(byte[].class), any(Map.class)))
                .thenReturn(Map.of("secure_url", "https://res.cloudinary.com/demo/avatar.png"));

        String url = cloudinaryService.uploadImage(file, "42");

        assertThat(url).isEqualTo("https://res.cloudinary.com/demo/avatar.png");

        @SuppressWarnings("unchecked")
                ArgumentCaptor<Map<String, Object>> optionsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(eq(file.getBytes()), optionsCaptor.capture());

        Map<String, Object> options = optionsCaptor.getValue();
        assertThat(options.get("folder")).isEqualTo("omnibus_users/user_42/profile");
        assertThat(options.get("public_id")).isEqualTo("avatar");
        assertThat(options.get("overwrite")).isEqualTo(true);
        assertThat(options.get("resource_type")).isEqualTo("image");
    }

    @Test
    void uploadImage_whenCloudinaryFails_shouldThrowRuntimeException() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "avatar.png", "image/png", "bytes".getBytes());
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(byte[].class), any(Map.class))).thenThrow(new IOException("Network timeout"));

        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                cloudinaryService.uploadImage(file, "42")
        );

        assertThat(ex.getMessage()).contains("Avatar upload failed");
    }

    @Test
    void uploadFile_shouldUploadToDocumentsFolderAndReturnSecureUrl() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "report.pdf", "application/pdf", "pdf-bytes".getBytes()
        );
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(byte[].class), any(Map.class)))
                .thenReturn(Map.of("secure_url", "https://res.cloudinary.com/demo/report.pdf"));

        String url = cloudinaryService.uploadFile(file, "42");

        assertThat(url).isEqualTo("https://res.cloudinary.com/demo/report.pdf");

        @SuppressWarnings("unchecked")
                ArgumentCaptor<Map<String, Object>> optionsCaptor = ArgumentCaptor.forClass(Map.class);
        verify(uploader).upload(eq(file.getBytes()), optionsCaptor.capture());

        Map<String, Object> options = optionsCaptor.getValue();
        assertThat(options.get("folder")).isEqualTo("omnibus_users/user_42/documents");
        assertThat(options.get("resource_type")).isEqualTo("auto");
        assertThat(options.get("use_filename")).isEqualTo(true);
        assertThat(options.get("unique_filename")).isEqualTo(true);
    }

    @Test
    void uploadFile_whenCloudinaryFails_shouldThrowRuntimeException() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "report.pdf", "application/pdf", "bytes".getBytes());
        when(cloudinary.uploader()).thenReturn(uploader);
        when(uploader.upload(any(byte[].class), any(Map.class))).thenThrow(new IOException("Quota exceeded"));

        RuntimeException ex = assertThrows(RuntimeException.class, () ->
                cloudinaryService.uploadFile(file, "42")
        );

        assertThat(ex.getMessage()).contains("Document upload failed");
    }

    @Test
    void deleteUserData_shouldDeleteResourcesAndAllUserFolders() throws Exception {
        when(cloudinary.api()).thenReturn(api);

        cloudinaryService.deleteUserData("42");

        verify(api).deleteResourcesByPrefix(eq("omnibus_users/user_42"), any(Map.class));
        verify(api).deleteFolder(eq("omnibus_users/user_42/profile"), any(Map.class));
        verify(api).deleteFolder(eq("omnibus_users/user_42/documents"), any(Map.class));
        verify(api).deleteFolder(eq("omnibus_users/user_42"), any(Map.class));
    }

    @Test
    void deleteUserData_whenSubFolderMissing_shouldContinueDeletingRemainingFolders() throws Exception {
        when(cloudinary.api()).thenReturn(api);
        when(api.deleteFolder(eq("omnibus_users/user_42/profile"), any(Map.class)))
                .thenThrow(new RuntimeException("Folder not found"));

        assertDoesNotThrow(() -> cloudinaryService.deleteUserData("42"));

        verify(api).deleteFolder(eq("omnibus_users/user_42/documents"), any(Map.class));
        verify(api).deleteFolder(eq("omnibus_users/user_42"), any(Map.class));
    }
}