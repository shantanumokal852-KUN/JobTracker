package com.jobtracker.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class RefreshTokenCookieHelperUnitTest {

    @Test
    void shouldBuildHttpOnlyRefreshAndClearCookiesWithConfiguredAttributes() {
        AuthCookieProperties prodCookieProps = new AuthCookieProperties("jt_refresh", "/api/v1/auth", "Strict", true);
        JwtProperties jwtProps = new JwtProperties(
                "dGVzdC1zZWNyZXQta2V5LWZvci1qdW5pdC10ZXN0cy1tdXN0LWJlLTI1Ni1iaXRzLWxvbmc=",
                900_000L,
                604_800_000L
        );
        RefreshTokenCookieHelper helper = new RefreshTokenCookieHelper(prodCookieProps, jwtProps);

        ResponseCookie refreshCookie = helper.buildRefreshCookie("raw-refresh-token");
        assertThat(refreshCookie.getName()).isEqualTo("jt_refresh");
        assertThat(refreshCookie.getValue()).isEqualTo("raw-refresh-token");
        assertThat(refreshCookie.isHttpOnly()).isTrue();
        assertThat(refreshCookie.isSecure()).isTrue();
        assertThat(refreshCookie.getPath()).isEqualTo("/api/v1/auth");
        assertThat(refreshCookie.getSameSite()).isEqualTo("Strict");
        assertThat(refreshCookie.getMaxAge().getSeconds()).isEqualTo(604_800L);

        ResponseCookie clearCookie = helper.buildClearCookie();
        assertThat(clearCookie.getName()).isEqualTo("jt_refresh");
        assertThat(clearCookie.getValue()).isEmpty();
        assertThat(clearCookie.isHttpOnly()).isTrue();
        assertThat(clearCookie.isSecure()).isTrue();
        assertThat(clearCookie.getPath()).isEqualTo("/api/v1/auth");
        assertThat(clearCookie.getMaxAge().isZero()).isTrue();
    }

    @Test
    void shouldExtractTrimmedRefreshTokenFromCookiesAndIgnoreMissingOrBlank() {
        AuthCookieProperties cookieProps = new AuthCookieProperties("jt_refresh", "/api/v1/auth", "Strict", false);
        JwtProperties jwtProps = new JwtProperties(
                "dGVzdC1zZWNyZXQta2V5LWZvci1qdW5pdC10ZXN0cy1tdXN0LWJlLTI1Ni1iaXRzLWxvbmc=",
                900_000L,
                604_800_000L
        );
        RefreshTokenCookieHelper helper = new RefreshTokenCookieHelper(cookieProps, jwtProps);

        MockHttpServletRequest noCookies = new MockHttpServletRequest();
        assertThat(helper.extractRefreshToken(noCookies)).isEmpty();

        MockHttpServletRequest blankCookie = new MockHttpServletRequest();
        blankCookie.setCookies(new jakarta.servlet.http.Cookie("jt_refresh", "   "));
        assertThat(helper.extractRefreshToken(blankCookie)).isEmpty();

        MockHttpServletRequest validCookie = new MockHttpServletRequest();
        validCookie.setCookies(
                new jakarta.servlet.http.Cookie("other", "abc"),
                new jakarta.servlet.http.Cookie("jt_refresh", "  my-refresh-token  ")
        );
        assertThat(helper.extractRefreshToken(validCookie)).contains("my-refresh-token");
    }
}
