package com.jobtracker.dto.auth;

/**
 * Internal auth result pairing the JSON response payload with the raw refresh token
 * so the controller can deliver the refresh token exclusively via an HttpOnly cookie.
 */
public record AuthSessionResult(
        AuthResponse response,
        String refreshToken
) {
}
