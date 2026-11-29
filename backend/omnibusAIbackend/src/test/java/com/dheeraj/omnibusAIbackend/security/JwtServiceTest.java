package com.dheeraj.omnibusAIbackend.security;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    // Valid Base64-encoded 256-bit+ key for HS256 unit testing
    private static final String TEST_SECRET =
            "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private static final long ONE_HOUR_MS = 3_600_000L;

    private JwtService jwtService;
    private UserDetails testUser;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", TEST_SECRET);
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", ONE_HOUR_MS);

        testUser = new User("dheeraj@omnibusai.com", "encodedPass", Collections.emptyList());
    }

    @Test
    void generateToken_shouldProduceValidTokenWithMatchingUsername() {
        String token = jwtService.generateToken(testUser);

        assertThat(token).isNotBlank();
        assertThat(jwtService.extractUsername(token)).isEqualTo("dheeraj@omnibusai.com");
        assertThat(jwtService.isTokenValid(token, testUser)).isTrue();
    }

    @Test
    void generateToken_withExtraClaims_shouldPreserveCustomClaims() {
        String token = jwtService.generateToken(Map.of("role", "ADMIN", "tier", "PRO"), testUser);

        String role = jwtService.extractClaim(token, claims -> claims.get("role", String.class));
        String tier = jwtService.extractClaim(token, claims -> claims.get("tier", String.class));

        assertThat(role).isEqualTo("ADMIN");
        assertThat(tier).isEqualTo("PRO");
    }

    @Test
    void isTokenValid_shouldReturnFalseWhenUsernameDoesNotMatch() {
        String token = jwtService.generateToken(testUser);
        UserDetails otherUser = new User("other@omnibusai.com", "pass", Collections.emptyList());

        assertThat(jwtService.isTokenValid(token, otherUser)).isFalse();
    }

    @Test
    void isTokenValid_shouldThrowExpiredJwtExceptionWhenTokenIsExpired() {
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", -1000L);
        String expiredToken = jwtService.generateToken(testUser);

        assertThrows(ExpiredJwtException.class, () -> jwtService.isTokenValid(expiredToken, testUser));
    }

    @Test
    void extractUsername_shouldThrowSignatureExceptionWhenSignedWithDifferentKey() {
        String token = jwtService.generateToken(testUser);

        JwtService otherJwtService = new JwtService();
        ReflectionTestUtils.setField(
                otherJwtService,
                "secretKey",
                "73357638792F423F4528482B4D6251655468576D5A7134743777217A25432A46"
        );
        ReflectionTestUtils.setField(otherJwtService, "jwtExpiration", ONE_HOUR_MS);

        assertThrows(SignatureException.class, () -> otherJwtService.extractUsername(token));
    }

    @Test
    void extractUsername_shouldThrowMalformedJwtExceptionForInvalidTokenString() {
        assertThrows(MalformedJwtException.class, () -> jwtService.extractUsername("not.a.valid.jwt"));
    }
}