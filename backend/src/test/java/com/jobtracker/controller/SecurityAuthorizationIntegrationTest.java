package com.jobtracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtracker.dto.auth.LoginRequest;
import com.jobtracker.dto.auth.RegisterRequest;
import com.jobtracker.entity.RefreshToken;
import com.jobtracker.entity.User;
import com.jobtracker.repository.RefreshTokenRepository;
import com.jobtracker.repository.UserRepository;
import com.jobtracker.util.TokenHashUtil;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAuthorizationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void setUp() {
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void shouldRejectMalformedAndExpiredJwtAcrossAllProtectedEndpoints() throws Exception {
        String malformedToken = "not.a.valid.jwt";

        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        String expiredToken = Jwts.builder()
                .subject("nobody@example.com")
                .issuedAt(Date.from(Instant.now().minus(2, ChronoUnit.HOURS)))
                .expiration(Date.from(Instant.now().minus(1, ChronoUnit.HOURS)))
                .signWith(key)
                .compact();

        for (String path : new String[]{
                "/api/v1/auth/me",
                "/api/v1/applications",
                "/api/v1/interviews",
                "/api/v1/dashboard",
                "/api/v1/analytics",
                "/api/v1/goals",
                "/api/v1/follow-ups"
        }) {
            mockMvc.perform(get(path).header("Authorization", "Bearer " + malformedToken))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));

            mockMvc.perform(get(path).header("Authorization", "Bearer " + expiredToken))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.status").value(401));
        }
    }

    @Test
    void shouldBlockDisabledUserLoginAccessAndRefresh() throws Exception {
        RegisterRequest register = new RegisterRequest("Disabled User", "disabled@example.com", "StrongPass123!");
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String accessToken = regJson.get("accessToken").asText();
        Cookie refreshCookie = regResult.getResponse().getCookie("jt_refresh");
        Cookie xsrfCookie = regResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(refreshCookie).isNotNull();
        assertThat(xsrfCookie).isNotNull();
        String refreshToken = refreshCookie.getValue();

        User user = userRepository.findByEmailIgnoreCase("disabled@example.com").orElseThrow();
        user.setEnabled(false);
        userRepository.save(user);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("disabled@example.com", "StrongPass123!"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/applications")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        MvcResult disabledRefresh = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value("User account is disabled"))
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();

        assertThat(disabledRefresh.getResponse().getCookie("jt_refresh")).isNotNull();
        assertThat(disabledRefresh.getResponse().getCookie("jt_refresh").getMaxAge()).isZero();

        assertThat(refreshTokenRepository.findByToken(TokenHashUtil.sha256Hex(refreshToken)))
                .isPresent()
                .get()
                .satisfies(token -> assertThat(token.isRevoked()).isTrue());
    }

    @Test
    void shouldRejectExpiredRefreshTokenAndSupportAuthenticatedLogoutWithoutBody() throws Exception {
        RegisterRequest register = new RegisterRequest("Token User", "token@example.com", "StrongPass123!");
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode json = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String accessToken = json.get("accessToken").asText();
        Cookie refreshCookie = regResult.getResponse().getCookie("jt_refresh");
        Cookie xsrfCookie = regResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(refreshCookie).isNotNull();
        assertThat(xsrfCookie).isNotNull();

        // Logout with Bearer access token and no cookies revokes all active refresh tokens and invalidates access token
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/applications")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isUnauthorized());

        // Store an expired refresh token directly and verify refresh rejects it and marks it revoked
        User user = userRepository.findByEmailIgnoreCase("token@example.com").orElseThrow();
        String expiredRawToken = TokenHashUtil.generateOpaqueToken();
        RefreshToken expired = new RefreshToken();
        expired.setUser(user);
        expired.setToken(TokenHashUtil.sha256Hex(expiredRawToken));
        expired.setExpiresAt(Instant.now().minus(5, ChronoUnit.MINUTES));
        expired.setRevoked(false);
        RefreshToken savedExpired = refreshTokenRepository.save(expired);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(new Cookie("jt_refresh", expiredRawToken), xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isUnauthorized());

        RefreshToken reloaded = refreshTokenRepository.findById(savedExpired.getId()).orElseThrow();
        assertThat(reloaded.isRevoked()).isTrue();
    }
}
