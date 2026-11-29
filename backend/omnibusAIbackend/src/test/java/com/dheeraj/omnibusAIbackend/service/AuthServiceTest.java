package com.dheeraj.omnibusAIbackend.service;

import com.dheeraj.omnibusAIbackend.dto.AuthDTO.AuthenticationRequest;
import com.dheeraj.omnibusAIbackend.dto.AuthDTO.AuthenticationResponse;
import com.dheeraj.omnibusAIbackend.dto.AuthDTO.RegisterRequest;
import com.dheeraj.omnibusAIbackend.dto.UserDTO.Verify2FARequest;
import com.dheeraj.omnibusAIbackend.entity.User;
import com.dheeraj.omnibusAIbackend.repository.UserRepository;
import com.dheeraj.omnibusAIbackend.security.JwtService;
import com.warrenstrange.googleauth.GoogleAuthenticator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository repository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @Mock
    private AuthenticationManager authenticationManager;

    @InjectMocks
    private AuthService authService;

    @Test
    void register_shouldEncodePasswordSaveUserAndReturnJwt() {
        RegisterRequest request = new RegisterRequest("Dheeraj", "dheeraj@omnibusai.com", "plainPass123");
        when(passwordEncoder.encode("plainPass123")).thenReturn("hashedPass");
        when(jwtService.generateToken(any(User.class))).thenReturn("mock-jwt-token");

        AuthenticationResponse response = authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(repository).save(userCaptor.capture());

        User savedUser = userCaptor.getValue();
        assertThat(savedUser.getName()).isEqualTo("Dheeraj");
        assertThat(savedUser.getEmail()).isEqualTo("dheeraj@omnibusai.com");
        assertThat(savedUser.getPassword()).isEqualTo("hashedPass");
        assertThat(savedUser.getRole()).isEqualTo(User.Role.USER);
        assertThat(savedUser.isTwoFactorEnabled()).isFalse();

        assertThat(response.token()).isEqualTo("mock-jwt-token");
        assertThat(response.email()).isEqualTo("dheeraj@omnibusai.com");
        assertThat(response.requires2FA()).isFalse();
    }

    @Test
    void authenticate_without2FA_shouldReturnJwtToken() {
        User user = User.builder()
                .id(1L)
                .name("Dheeraj")
                .email("dheeraj@omnibusai.com")
                .password("hashedPass")
                .role(User.Role.USER)
                .isTwoFactorEnabled(false)
                .build();

        when(repository.findByEmail("dheeraj@omnibusai.com")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("mock-jwt-token");

        AuthenticationResponse response = authService.authenticate(
                new AuthenticationRequest("dheeraj@omnibusai.com", "plainPass123")
        );

        verify(authenticationManager).authenticate(
                new UsernamePasswordAuthenticationToken("dheeraj@omnibusai.com", "plainPass123")
        );
        assertThat(response.token()).isEqualTo("mock-jwt-token");
        assertThat(response.requires2FA()).isFalse();
        assertThat(response.isTwoFactorEnabled()).isFalse();
    }

    @Test
    void authenticate_with2FAEnabled_shouldReturnNullTokenAndRequire2FA() {
        User user = User.builder()
                .id(1L)
                .name("Dheeraj")
                .email("dheeraj@omnibusai.com")
                .password("hashedPass")
                .role(User.Role.USER)
                .isTwoFactorEnabled(true)
                .build();

        when(repository.findByEmail("dheeraj@omnibusai.com")).thenReturn(Optional.of(user));

        AuthenticationResponse response = authService.authenticate(
                new AuthenticationRequest("dheeraj@omnibusai.com", "plainPass123")
        );

        assertThat(response.token()).isNull();
        assertThat(response.requires2FA()).isTrue();
        assertThat(response.isTwoFactorEnabled()).isTrue();
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void authenticate_withInvalidCredentials_shouldPropagateBadCredentialsException() {
        doThrow(new BadCredentialsException("Bad credentials"))
                .when(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));

        assertThrows(BadCredentialsException.class, () ->
                authService.authenticate(new AuthenticationRequest("dheeraj@omnibusai.com", "wrongPass"))
        );

        verifyNoInteractions(repository, jwtService);
    }

    @Test
    void verify2FALogin_withValidTotpCode_shouldReturnJwtToken() {
        GoogleAuthenticator gAuth = new GoogleAuthenticator();
        String secret = gAuth.createCredentials().getKey();
        int validCode = gAuth.getTotpPassword(secret);

        User user = User.builder()
                .id(1L)
                .name("Dheeraj")
                .email("dheeraj@omnibusai.com")
                .role(User.Role.USER)
                .twoFactorSecret(secret)
                .isTwoFactorEnabled(true)
                .build();

        when(repository.findByEmail("dheeraj@omnibusai.com")).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("verified-jwt-token");

        AuthenticationResponse response = authService.verify2FALogin(
                new Verify2FARequest("dheeraj@omnibusai.com", validCode)
        );

        assertThat(response.token()).isEqualTo("verified-jwt-token");
        assertThat(response.requires2FA()).isFalse();
        assertThat(response.isTwoFactorEnabled()).isTrue();
    }

    @Test
    void verify2FALogin_withInvalidTotpCode_shouldThrowUnauthorized() {
        GoogleAuthenticator gAuth = new GoogleAuthenticator();
        String secret = gAuth.createCredentials().getKey();
        int invalidCode = (gAuth.getTotpPassword(secret) + 12345) % 1_000_000;

        User user = User.builder()
                .email("dheeraj@omnibusai.com")
                .twoFactorSecret(secret)
                .isTwoFactorEnabled(true)
                .build();

        when(repository.findByEmail("dheeraj@omnibusai.com")).thenReturn(Optional.of(user));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                authService.verify2FALogin(new Verify2FARequest("dheeraj@omnibusai.com", invalidCode))
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void verify2FALogin_whenUserNotFound_shouldThrowNotFound() {
        when(repository.findByEmail("missing@omnibusai.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                authService.verify2FALogin(new Verify2FARequest("missing@omnibusai.com", 123456))
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void verify2FALogin_when2FAIsNotEnabled_shouldThrowBadRequest() {
        User user = User.builder()
                .email("dheeraj@omnibusai.com")
                .isTwoFactorEnabled(false)
                .build();

        when(repository.findByEmail("dheeraj@omnibusai.com")).thenReturn(Optional.of(user));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                authService.verify2FALogin(new Verify2FARequest("dheeraj@omnibusai.com", 123456))
        );

        assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}