package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.dto.AuthDTO.*;
//import com.dheeraj.omnibusAIbackend.dto.AuthDTO.AuthenticationRequest;
//import com.dheeraj.omnibusAIbackend.dto.AuthDTO.AuthenticationResponse;
//import com.dheeraj.omnibusAIbackend.dto.AuthDTO.RegisterRequest;
import com.dheeraj.omnibusAIbackend.dto.UserDTO.Verify2FARequest;
import com.dheeraj.omnibusAIbackend.service.AuthService;
import com.dheeraj.omnibusAIbackend.service.GoogleAuthService;
import com.dheeraj.omnibusAIbackend.service.PasswordResetService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final GoogleAuthService googleAuthService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/register")
    public ResponseEntity<AuthenticationResponse> register(@RequestBody RegisterRequest request) {
        return ResponseEntity.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthenticationResponse> authenticate(@RequestBody AuthenticationRequest request) {
        return ResponseEntity.ok(authService.authenticate(request));
    }

    @PostMapping("/verify-2fa")
    public ResponseEntity<AuthenticationResponse> verify2FA(@RequestBody Verify2FARequest request) {
        return ResponseEntity.ok(authService.verify2FALogin(request));
    }

    @PostMapping("/google")
    public ResponseEntity<AuthenticationResponse> google(@RequestBody GoogleLoginRequest request) {
        return ResponseEntity.ok(googleAuthService.loginWithGoogle(request.credential()));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request.email());
        return ResponseEntity.ok(Map.of("message", "If an account exists for that email, a reset link has been sent."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.ok(Map.of("message", "Password reset successfully"));
    }
}