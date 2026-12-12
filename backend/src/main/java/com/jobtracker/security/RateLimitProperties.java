package com.jobtracker.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        boolean trustForwardedHeaders,
        List<String> trustedProxies,
        EndpointLimit login,
        EndpointLimit register,
        EndpointLimit refresh
) {
    public RateLimitProperties {
        if (trustedProxies == null || trustedProxies.isEmpty()) {
            trustedProxies = List.of(
                    "127.0.0.1/32",
                    "::1/128",
                    "10.0.0.0/8",
                    "172.16.0.0/12",
                    "192.168.0.0/16"
            );
        }
        if (login == null) {
            login = new EndpointLimit(10, 60);
        }
        if (register == null) {
            register = new EndpointLimit(5, 60);
        }
        if (refresh == null) {
            refresh = new EndpointLimit(30, 60);
        }
    }

    public record EndpointLimit(
            int maxRequests,
            long windowSeconds
    ) {
        public EndpointLimit {
            if (maxRequests <= 0) {
                maxRequests = 1;
            }
            if (windowSeconds <= 0) {
                windowSeconds = 60;
            }
        }
    }
}
