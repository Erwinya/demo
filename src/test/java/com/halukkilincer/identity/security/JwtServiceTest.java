package com.halukkilincer.identity.security;

import com.halukkilincer.identity.entity.Role;
import com.halukkilincer.identity.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private JwtService jwtService;
    private UserDetails principal;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService("unit-test-secret-for-hs256-signing-key!!", 3_600_000L);
        principal = new UserPrincipal(User.builder()
                .username("haluk")
                .email("haluk@example.com")
                .passwordHash("hash")
                .firstName("Haluk")
                .lastName("Kilincer")
                .role(Role.USER)
                .enabled(true)
                .createdAt(Instant.parse("2026-01-01T00:00:00Z"))
                .updatedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .build());
    }

    @Test
    void rejectsBlankSecretAndNonPositiveExpiration() {
        assertThatThrownBy(() -> new JwtService("  ", 1000L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("secret");
        assertThatThrownBy(() -> new JwtService("ok-secret", 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expiration");
    }

    @Test
    void generateTokenExposesSubjectRoleAndRemainingTtl() {
        String token = jwtService.generateToken(principal);

        assertThat(jwtService.extractUsername(token)).isEqualTo("haluk");
        assertThat(jwtService.extractRole(token)).isEqualTo("ROLE_USER");
        assertThat(jwtService.remainingMillis(token)).isBetween(3_500_000L, 3_600_000L);
        assertThat(jwtService.isTokenValid(token, principal)).isTrue();
    }

    @Test
    void isTokenValidRejectsBlankTamperedAndMismatchedUsers() {
        String token = jwtService.generateToken(principal);
        UserDetails other = new UserPrincipal(User.builder()
                .username("other")
                .email("other@example.com")
                .passwordHash("hash")
                .firstName("O")
                .lastName("T")
                .role(Role.ADMIN)
                .enabled(true)
                .createdAt(Instant.parse("2026-01-01T00:00:00Z"))
                .updatedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .build());

        assertThat(jwtService.isTokenValid(null, principal)).isFalse();
        assertThat(jwtService.isTokenValid("   ", principal)).isFalse();
        assertThat(jwtService.isTokenValid(token, null)).isFalse();
        assertThat(jwtService.isTokenValid(token + "x", principal)).isFalse();
        assertThat(jwtService.isTokenValid(token, other)).isFalse();
        assertThatThrownBy(() -> jwtService.extractUsername(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService shortLived = new JwtService("unit-test-secret-for-hs256-signing-key!!", 1L);
        String token = shortLived.generateToken(principal);
        try {
            Thread.sleep(5L);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        assertThat(shortLived.isTokenValid(token, principal)).isFalse();
        assertThat(shortLived.remainingMillis(token)).isZero();
    }
}
