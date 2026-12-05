package com.jobtracker.dto.auth;

import java.time.Instant;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        String role,
        Instant createdAt
) {
}
