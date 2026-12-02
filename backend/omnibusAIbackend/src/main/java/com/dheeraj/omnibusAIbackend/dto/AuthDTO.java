package com.dheeraj.omnibusAIbackend.dto;

public class AuthDTO {
    public record RegisterRequest(String name, String email, String password) {}
    public record AuthenticationRequest(String email, String password) {}
    public record AuthenticationResponse(String token, String email, String name,String profilePicture,boolean isTwoFactorEnabled, boolean requires2FA) {}
    public record ForgotPasswordRequest(String email) {}
    public record ResetPasswordRequest(String token, String newPassword) {}
    public record GoogleLoginRequest(String credential) {}
}