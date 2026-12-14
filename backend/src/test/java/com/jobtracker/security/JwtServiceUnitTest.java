package com.jobtracker.security;

import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.Role;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

    @Test
    void shouldRejectTokenWhenUserTokenVersionDoesNotMatch() {
        JwtProperties props = new JwtProperties(
                "dGVzdC1zZWNyZXQta2V5LWZvci1qdW5pdC10ZXN0cy1tdXN0LWJlLTI1Ni1iaXRzLWxvbmc=",
                900_000L,
                604_800_000L
        );
        JwtService jwtService = new JwtService(props);

        User user = new User();
        user.setId(2L);
        user.setEmail("versioned@example.com");
        user.setPasswordHash("hash");
        user.setRole(Role.USER);
        user.setEnabled(true);
        user.setTokenVersion(0L);

        String oldToken = jwtService.generateAccessToken(new CustomUserDetails(user));
        assertThat(jwtService.isTokenValid(oldToken, new CustomUserDetails(user))).isTrue();

        user.setTokenVersion(1L);
        CustomUserDetails updatedDetails = new CustomUserDetails(user);
        assertThat(jwtService.isTokenValid(oldToken, updatedDetails)).isFalse();

        String newToken = jwtService.generateAccessToken(updatedDetails);
        assertThat(jwtService.isTokenValid(newToken, updatedDetails)).isTrue();
    }

    @Test
    void shouldRejectDefaultOrPlaceholderSecretsWhenProdProfileIsActive() {
        MockEnvironment prodEnv = new MockEnvironment().withProperty("spring.profiles.active", "prod");
        prodEnv.setActiveProfiles("prod");

        JwtProperties devFallbackProps = new JwtProperties(
                "dev-only-insecure-secret-key-change-in-production-at-least-256-bits-long",
                900_000L,
                604_800_000L
        );
        assertThatThrownBy(() -> new JwtService(devFallbackProps, prodEnv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must not be used in production");

        JwtProperties examplePlaceholderProps = new JwtProperties(
                "replace_with_base64_encoded_256_bit_secret_key",
                900_000L,
                604_800_000L
        );
        assertThatThrownBy(() -> new JwtService(examplePlaceholderProps, prodEnv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must not be used in production");

        JwtProperties strongProdProps = new JwtProperties(
                "dGVzdC1zZWNyZXQta2V5LWZvci1qdW5pdC10ZXN0cy1tdXN0LWJlLTI1Ni1iaXRzLWxvbmc=",
                900_000L,
                604_800_000L
        );
        assertThat(new JwtService(strongProdProps, prodEnv)).isNotNull();
    }
}
