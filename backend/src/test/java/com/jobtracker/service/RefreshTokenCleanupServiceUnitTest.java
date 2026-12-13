package com.jobtracker.service;

import com.jobtracker.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefreshTokenCleanupServiceUnitTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @Test
    void cleanupShouldDeleteOnlyExpiredAndStaleRevokedTokens() {
        Instant fixedNow = Instant.parse("2026-12-13T12:00:00Z");
        Clock fixedClock = Clock.fixed(fixedNow, ZoneOffset.UTC);
        RefreshTokenCleanupService service = new RefreshTokenCleanupService(refreshTokenRepository, fixedClock, 168L);

        Instant expectedRevokedBefore = fixedNow.minus(168, ChronoUnit.HOURS);
        when(refreshTokenRepository.deleteExpiredOrStaleRevokedTokens(fixedNow, expectedRevokedBefore))
                .thenReturn(4);

        int deleted = service.cleanupExpiredAndRevokedTokens();

        assertThat(deleted).isEqualTo(4);
        verify(refreshTokenRepository).deleteExpiredOrStaleRevokedTokens(fixedNow, expectedRevokedBefore);
    }
}
