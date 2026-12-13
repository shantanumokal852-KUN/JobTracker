package com.jobtracker.service;

import com.jobtracker.dto.auth.AuthSessionResult;
import com.jobtracker.dto.auth.RegisterRequest;
import com.jobtracker.entity.RefreshToken;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.Role;
import com.jobtracker.exception.ConflictException;
import com.jobtracker.mapper.UserMapper;
import com.jobtracker.repository.RefreshTokenRepository;
import com.jobtracker.repository.UserRepository;
import com.jobtracker.security.JwtProperties;
import com.jobtracker.security.JwtService;
import com.jobtracker.util.TokenHashUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceUnitTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties(
                "dGVzdC1zZWNyZXQta2V5LWZvci1qdW5pdC10ZXN0cy1tdXN0LWJlLTI1Ni1iaXRzLWxvbmc=",
                900_000L,
                604_800_000L
        );
        JwtService jwtService = new JwtService(props);
        authService = new AuthService(
                userRepository,
                refreshTokenRepository,
                passwordEncoder,
                authenticationManager,
                jwtService,
                props,
                new UserMapper()
        );
    }

    @Test
    void registerShouldNormalizeEmailEncodePasswordAndIssueTokens() {
        RegisterRequest request = new RegisterRequest("  Jane Doe ", " Jane@Example.COM ", "Password123!");
        when(userRepository.existsByEmailIgnoreCase("jane@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Password123!")).thenReturn("encoded-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(42L);
            return u;
        });
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AuthSessionResult result = authService.register(request);

        assertThat(result.response().accessToken()).isNotBlank();
        assertThat(result.refreshToken()).isNotBlank();
        assertThat(result.response().user().id()).isEqualTo(42L);
        assertThat(result.response().user().email()).isEqualTo("jane@example.com");
        assertThat(result.response().user().fullName()).isEqualTo("Jane Doe");
        assertThat(result.response().user().role()).isEqualTo(Role.USER.name());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void registerShouldThrowConflictWhenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest("Jane", "jane@example.com", "Password123!");
        when(userRepository.existsByEmailIgnoreCase("jane@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void refreshShouldRotateTokensForEnabledUser() {
        User user = new User();
        user.setId(7L);
        user.setFullName("Enabled User");
        user.setEmail("enabled@example.com");
        user.setPasswordHash("hash");
        user.setRole(Role.USER);
        user.setEnabled(true);

        String rawToken = "valid-raw-refresh-token";
        RefreshToken stored = new RefreshToken();
        stored.setId(100L);
        stored.setUser(user);
        stored.setToken(TokenHashUtil.sha256Hex(rawToken));
        stored.setExpiresAt(Instant.now().plus(1, ChronoUnit.DAYS));
        stored.setRevoked(false);

        when(refreshTokenRepository.findByToken(TokenHashUtil.sha256Hex(rawToken))).thenReturn(Optional.of(stored));
        when(refreshTokenRepository.save(any(RefreshToken.class))).thenAnswer(inv -> inv.getArgument(0));

        AuthSessionResult result = authService.refresh(rawToken);

        assertThat(stored.isRevoked()).isTrue();
        assertThat(result.response().accessToken()).isNotBlank();
        assertThat(result.refreshToken()).isNotBlank();
        assertThat(result.refreshToken()).isNotEqualTo(rawToken);
        assertThat(result.response().user().email()).isEqualTo("enabled@example.com");
    }

    @Test
    void refreshShouldRejectDisabledUserRevokeActiveTokensAndIssueNothing() {
        User user = new User();
        user.setId(9L);
        user.setFullName("Disabled User");
        user.setEmail("disabled@example.com");
        user.setPasswordHash("hash");
        user.setRole(Role.USER);
        user.setEnabled(false);

        String rawToken = "disabled-user-refresh-token";
        RefreshToken stored = new RefreshToken();
        stored.setId(101L);
        stored.setUser(user);
        stored.setToken(TokenHashUtil.sha256Hex(rawToken));
        stored.setExpiresAt(Instant.now().plus(1, ChronoUnit.DAYS));
        stored.setRevoked(false);

        when(refreshTokenRepository.findByToken(TokenHashUtil.sha256Hex(rawToken))).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> authService.refresh(rawToken))
                .isInstanceOf(DisabledException.class)
                .hasMessageContaining("disabled");

        verify(refreshTokenRepository).revokeAllActiveTokensByUserId(9L);
        verify(refreshTokenRepository, never()).save(any(RefreshToken.class));
    }

    @Test
    void logoutWithCookieShouldRevokeRefreshTokenAndIncrementTokenVersion() {
        User user = new User();
        user.setId(12L);
        user.setEmail("cookie@example.com");
        user.setPasswordHash("hash");
        user.setRole(Role.USER);
        user.setEnabled(true);

        String rawToken = "cookie-refresh-token";
        RefreshToken stored = new RefreshToken();
        stored.setId(201L);
        stored.setUser(user);
        stored.setToken(TokenHashUtil.sha256Hex(rawToken));
        stored.setExpiresAt(Instant.now().plus(1, ChronoUnit.DAYS));
        stored.setRevoked(false);

        when(refreshTokenRepository.findByToken(TokenHashUtil.sha256Hex(rawToken))).thenReturn(Optional.of(stored));

        authService.logout(rawToken, null);

        assertThat(stored.isRevoked()).isTrue();
        verify(refreshTokenRepository).save(stored);
        verify(userRepository).incrementTokenVersionByUserId(12L);
    }

    @Test
    void logoutWithAuthenticatedUserOnlyShouldRevokeActiveTokensAndIncrementTokenVersion() {
        authService.logout(null, 15L);

        verify(refreshTokenRepository).revokeAllActiveTokensByUserId(15L);
        verify(userRepository).incrementTokenVersionByUserId(15L);
    }
}
