package com.jobtracker.repository;

import com.jobtracker.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByToken(String token);

    @Modifying
    @Query("UPDATE RefreshToken r SET r.revoked = true WHERE r.user.id = :userId AND r.revoked = false")
    int revokeAllActiveTokensByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("""
            DELETE FROM RefreshToken r
            WHERE r.expiresAt < :expiredBefore
               OR (r.revoked = true AND r.createdAt < :revokedBefore)
            """)
    int deleteExpiredOrStaleRevokedTokens(
            @Param("expiredBefore") Instant expiredBefore,
            @Param("revokedBefore") Instant revokedBefore
    );
}
