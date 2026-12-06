package com.jobtracker.security;

import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.Role;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceUnitTest {

    @Test
    void shouldSupportPlainTextFallbackSecretWithHyphens() {
        JwtProperties props = new JwtProperties(
                "dev-only-insecure-secret-key-change-in-production-at-least-256-bits-long",
                900_000L,
                604_800_000L
        );
        JwtService jwtService = new JwtService(props);

        User user = new User();
        user.setId(1L);
        user.setEmail("dev@example.com");
        user.setPasswordHash("hash");
        user.setRole(Role.USER);
        user.setEnabled(true);

        CustomUserDetails details = new CustomUserDetails(user);
        String token = jwtService.generateAccessToken(details);

        assertThat(jwtService.extractUsername(token)).isEqualTo("dev@example.com");
        assertThat(jwtService.isTokenValid(token, details)).isTrue();
    }
}
