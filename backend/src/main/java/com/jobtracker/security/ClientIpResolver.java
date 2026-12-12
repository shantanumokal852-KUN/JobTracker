package com.jobtracker.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;

/**
 * Resolves the client IP safely by ignoring forwarded headers unless the immediate
 * connection originates from an explicitly configured trusted proxy.
 */
@Component
public class ClientIpResolver {

    private static final String HEADER_X_FORWARDED_FOR = "X-Forwarded-For";
    private static final String HEADER_X_REAL_IP = "X-Real-IP";

    private final boolean trustForwardedHeaders;
    private final List<CidrRange> trustedProxyRanges;

    public ClientIpResolver(RateLimitProperties properties) {
        this.trustForwardedHeaders = properties.trustForwardedHeaders();
        this.trustedProxyRanges = properties.trustedProxies().stream()
                .map(CidrRange::parse)
                .toList();
    }

    public String resolve(HttpServletRequest request) {
        String remoteAddr = normalize(request.getRemoteAddr());
        if (remoteAddr == null) {
            return "unknown";
        }

        if (!trustForwardedHeaders || !isTrustedProxy(remoteAddr)) {
            return remoteAddr;
        }

        String xForwardedFor = request.getHeader(HEADER_X_FORWARDED_FOR);
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            // Walk right-to-left so spoofed leftmost entries prepended before the proxy are ignored.
            String[] parts = xForwardedFor.split(",");
            for (int i = parts.length - 1; i >= 0; i--) {
                String candidate = normalize(parts[i]);
                if (candidate != null && isValidIpLiteral(candidate) && !isTrustedProxy(candidate)) {
                    return candidate;
                }
            }
        }

        String xRealIp = normalize(request.getHeader(HEADER_X_REAL_IP));
        if (xRealIp != null && isValidIpLiteral(xRealIp) && !isTrustedProxy(xRealIp)) {
            return xRealIp;
        }

        return remoteAddr;
    }

    private boolean isTrustedProxy(String ip) {
        InetAddress address = parseIpLiteral(ip);
        if (address == null) {
            return false;
        }
        for (CidrRange range : trustedProxyRanges) {
            if (range.matches(address)) {
                return true;
            }
        }
        return false;
    }

    private boolean isValidIpLiteral(String candidate) {
        return parseIpLiteral(candidate) != null;
    }

    private InetAddress parseIpLiteral(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        // Only accept raw numeric IPv4/IPv6 literals (avoid DNS lookups on arbitrary header strings).
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean allowed = (c >= '0' && c <= '9')
                    || (c >= 'a' && c <= 'f')
                    || (c >= 'A' && c <= 'F')
                    || c == '.'
                    || c == ':';
            if (!allowed) {
                return null;
            }
        }
        try {
            return InetAddress.getByName(value);
        } catch (UnknownHostException ex) {
            return null;
        }
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record CidrRange(byte[] networkBytes, int prefixLength) {

        static CidrRange parse(String cidr) {
            String trimmed = cidr.trim();
            String[] parts = trimmed.split("/", 2);
            try {
                InetAddress addr = InetAddress.getByName(parts[0].trim());
                byte[] bytes = addr.getAddress();
                int maxBits = bytes.length * 8;
                int prefix = parts.length == 2 ? Integer.parseInt(parts[1].trim()) : maxBits;
                if (prefix < 0 || prefix > maxBits) {
                    throw new IllegalArgumentException("Invalid CIDR prefix length: " + cidr);
                }
                return new CidrRange(bytes, prefix);
            } catch (UnknownHostException | NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid trusted proxy entry: " + cidr, ex);
            }
        }

        boolean matches(InetAddress candidate) {
            byte[] candidateBytes = candidate.getAddress();
            if (candidateBytes.length != networkBytes.length) {
                return false;
            }
            int fullBytes = prefixLength / 8;
            int remainingBits = prefixLength % 8;

            for (int i = 0; i < fullBytes; i++) {
                if (candidateBytes[i] != networkBytes[i]) {
                    return false;
                }
            }
            if (remainingBits > 0) {
                int mask = (0xFF << (8 - remainingBits)) & 0xFF;
                return (candidateBytes[fullBytes] & mask) == (networkBytes[fullBytes] & mask);
            }
            return true;
        }
    }
}
