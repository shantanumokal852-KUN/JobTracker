package com.jobtracker.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties controlling the HttpOnly refresh token cookie.
 */
@ConfigurationProperties(prefix = "app.auth.cookie")
public record AuthCookieProperties(
        String name,
        String path,
        String sameSite,
        boolean secure
) {
    public AuthCookieProperties {
        if (name == null || name.isBlank()) {
            name = "jt_refresh";
        }
        if (path == null || path.isBlank()) {
            path = "/api/v1/auth";
        }
        if (sameSite == null || sameSite.isBlank()) {
            sameSite = "Strict";
        }
    }
}
