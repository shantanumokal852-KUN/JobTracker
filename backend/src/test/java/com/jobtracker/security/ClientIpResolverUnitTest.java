package com.jobtracker.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverUnitTest {

    @Test
    void shouldIgnoreForwardedHeadersWhenDisabled() {
        ClientIpResolver resolver = new ClientIpResolver(new RateLimitProperties(
                true, false, List.of("172.16.0.0/12", "127.0.0.1/32"), null, null, null
        ));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.5");
        request.addHeader("X-Forwarded-For", "198.51.100.99");
        request.addHeader("X-Real-IP", "198.51.100.88");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.5");
    }

    @Test
    void shouldIgnoreForwardedHeadersFromUntrustedRemoteAddressEvenWhenEnabled() {
        ClientIpResolver resolver = new ClientIpResolver(new RateLimitProperties(
                true, true, List.of("172.16.0.0/12", "127.0.0.1/32"), null, null, null
        ));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.5");
        request.addHeader("X-Forwarded-For", "198.51.100.99");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.5");
    }

    @Test
    void shouldUseRightmostNonTrustedIpFromTrustedProxyDefeatingSpoofedLeftmostEntry() {
        ClientIpResolver resolver = new ClientIpResolver(new RateLimitProperties(
                true, true, List.of("172.16.0.0/12", "127.0.0.1/32"), null, null, null
        ));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("172.18.0.5"); // Nginx inside Docker bridge network
        request.addHeader("X-Forwarded-For", "9.9.9.9, 198.51.100.42, 172.18.0.2");

        assertThat(resolver.resolve(request)).isEqualTo("198.51.100.42");
    }

    @Test
    void shouldFallbackToXRealIpOrRemoteAddrWhenXForwardedForIsMissingOrInvalid() {
        ClientIpResolver resolver = new ClientIpResolver(new RateLimitProperties(
                true, true, List.of("172.16.0.0/12"), null, null, null
        ));

        MockHttpServletRequest withRealIp = new MockHttpServletRequest();
        withRealIp.setRemoteAddr("172.18.0.5");
        withRealIp.addHeader("X-Forwarded-For", "not-an-ip");
        withRealIp.addHeader("X-Real-IP", "198.51.100.77");
        assertThat(resolver.resolve(withRealIp)).isEqualTo("198.51.100.77");

        MockHttpServletRequest withInvalidRealIp = new MockHttpServletRequest();
        withInvalidRealIp.setRemoteAddr("172.18.0.5");
        withInvalidRealIp.addHeader("X-Real-IP", "spoofed-hostname");
        assertThat(resolver.resolve(withInvalidRealIp)).isEqualTo("172.18.0.5");
    }
}
