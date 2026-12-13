package com.jobtracker.service;

import com.jobtracker.repository.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Periodically purges expired refresh tokens and stale revoked refresh tokens
 * (retained for a grace window to preserve token-reuse detection) while never
 * deleting active tokens.
 *
 * <p>Note for multi-instance deployments: concurrent DELETE statements on the same
 * condition are idempotent; in larger clusters, externalize execution to a single
 * instance or distributed lock (e.g., ShedLock) to avoid redundant sweeps.
 */
@Service
public class RefreshTokenCleanupService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleanupService.class);

    private final RefreshTokenRepository refreshTokenRepository;
    private final Clock clock;
    private final long revokedRetentionHours;

    public RefreshTokenCleanupService(
            RefreshTokenRepository refreshTokenRepository,
            Clock clock,
            @Value("${app.auth.cleanup.revoked-retention-hours:168}") long revokedRetentionHours
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.clock = clock;
        this.revokedRetentionHours = Math.max(1L, revokedRetentionHours);
    }

    @Scheduled(
            fixedDelayString = "${app.auth.cleanup.interval-ms:3600000}",
            initialDelayString = "${app.auth.cleanup.initial-delay-ms:60000}"
    )
    @Transactional
    public int cleanupExpiredAndRevokedTokens() {
        Instant now = Instant.now(clock);
        Instant revokedBefore = now.minus(revokedRetentionHours, ChronoUnit.HOURS);
        int deleted = refreshTokenRepository.deleteExpiredOrStaleRevokedTokens(now, revokedBefore);
        if (deleted > 0) {
            log.info("Cleaned up {} expired or stale revoked refresh token(s)", deleted);
        }
        return deleted;
    }
}
