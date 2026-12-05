package com.jobtracker.dto.auth;

public record LogoutRequest(
        String refreshToken
) {
}
