package com.dheeraj.omnibusAIbackend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public class UserDTO {

    public record UpdateProfileRequest(
            @Size(max = 100, message = "Name cannot exceed 100 characters")
            String name,
            String profilePicture
    ) {}

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required")
            String currentPassword,

            @NotBlank(message = "New password is required")
            @Size(min = 8, max = 100, message = "New password must be at least 8 characters")
            String newPassword
    ) {}

    public record Verify2FARequest(
            @Email(message = "Invalid email format")
            String email,

            @NotNull(message = "OTP code is required")
            Integer code
    ) {}

    public record UserProfileResponse(
            Long id,
            String name,
            String email,
            String profilePicture,
            boolean isTwoFactorEnabled,
            LocalDateTime createdAt
    ) {}
}