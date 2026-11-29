package com.dheeraj.omnibusAIbackend.controller;

import com.dheeraj.omnibusAIbackend.dto.AuthDTO.AuthenticationRequest;
import com.dheeraj.omnibusAIbackend.dto.AuthDTO.AuthenticationResponse;
import com.dheeraj.omnibusAIbackend.dto.AuthDTO.RegisterRequest;
import com.dheeraj.omnibusAIbackend.dto.UserDTO.Verify2FARequest;
import com.dheeraj.omnibusAIbackend.service.AuthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;

    @InjectMocks
    private AuthController authController;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(authController).build();
        objectMapper = new ObjectMapper();
    }

    @Test
    void register_shouldReturn200WithAuthResponse() throws Exception {
        RegisterRequest request = new RegisterRequest("Dheeraj", "dheeraj@omnibusai.com", "secret123");
        AuthenticationResponse response = new AuthenticationResponse(
                "jwt-token", "dheeraj@omnibusai.com", "Dheeraj", null, false, false
        );

        when(authService.register(any(RegisterRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-token"))
                .andExpect(jsonPath("$.email").value("dheeraj@omnibusai.com"))
                .andExpect(jsonPath("$.name").value("Dheeraj"))
                .andExpect(jsonPath("$.requires2FA").value(false));

        verify(authService).register(request);
    }

    @Test
    void authenticate_shouldReturn200WithTokenOr2FARequired() throws Exception {
        AuthenticationRequest request = new AuthenticationRequest("dheeraj@omnibusai.com", "secret123");
        AuthenticationResponse response = new AuthenticationResponse(
                null, "dheeraj@omnibusai.com", "Dheeraj", "https://cdn/avatar.png", true, true
        );

        when(authService.authenticate(any(AuthenticationRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.isTwoFactorEnabled").value(true))
                .andExpect(jsonPath("$.requires2FA").value(true));

        verify(authService).authenticate(request);
    }

    @Test
    void verify2FA_shouldReturn200WithJwtToken() throws Exception {
        Verify2FARequest request = new Verify2FARequest("dheeraj@omnibusai.com", 123456);
        AuthenticationResponse response = new AuthenticationResponse(
                "verified-jwt", "dheeraj@omnibusai.com", "Dheeraj", null, true, false
        );

        when(authService.verify2FALogin(any(Verify2FARequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/auth/verify-2fa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("verified-jwt"))
                .andExpect(jsonPath("$.requires2FA").value(false));

        verify(authService).verify2FALogin(request);
    }
}