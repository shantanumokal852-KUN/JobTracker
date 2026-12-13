package com.jobtracker.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtracker.dto.auth.LoginRequest;
import com.jobtracker.dto.auth.RegisterRequest;
import com.jobtracker.entity.User;
import com.jobtracker.entity.enums.Role;
import com.jobtracker.repository.RefreshTokenRepository;
import com.jobtracker.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setUp() {
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void shouldRegisterUserHashPasswordAndAllowMeEndpoint() throws Exception {
        RegisterRequest register = new RegisterRequest("Alice Johnson", "Alice@Example.com", "StrongPass123!");

        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.user.email").value("alice@example.com"))
                .andExpect(jsonPath("$.user.fullName").value("Alice Johnson"))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn();

        Cookie refreshCookie = result.getResponse().getCookie("jt_refresh");
        assertThat(refreshCookie).isNotNull();
        assertThat(refreshCookie.isHttpOnly()).isTrue();
        assertThat(refreshCookie.getPath()).isEqualTo("/api/v1/auth");
        assertThat(refreshCookie.getValue()).isNotBlank();
        assertThat(result.getResponse().getHeaders(HttpHeaders.SET_COOKIE))
                .anySatisfy(header -> assertThat(header)
                        .contains("jt_refresh=")
                        .contains("HttpOnly")
                        .contains("SameSite=Strict"));

        Cookie xsrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();
        assertThat(xsrfCookie.isHttpOnly()).isFalse();
        assertThat(xsrfCookie.getPath()).isEqualTo("/");

        User saved = userRepository.findByEmailIgnoreCase("alice@example.com").orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo("StrongPass123!");
        assertThat(passwordEncoder.matches("StrongPass123!", saved.getPasswordHash())).isTrue();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        String accessToken = json.get("accessToken").asText();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@example.com"))
                .andExpect(jsonPath("$.fullName").value("Alice Johnson"));
    }

    @Test
    void shouldRejectDuplicateEmailRegistrationAndValidationErrors() throws Exception {
        RegisterRequest first = new RegisterRequest("Bob Smith", "bob@example.com", "StrongPass123!");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(first)))
                .andExpect(status().isCreated());

        RegisterRequest duplicate = new RegisterRequest("Bob Two", "BOB@example.com", "AnotherPass123!");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(duplicate)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        RegisterRequest invalid = new RegisterRequest("", "not-an-email", "123");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.fullName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void shouldLoginAndRejectInvalidCredentials() throws Exception {
        RegisterRequest register = new RegisterRequest("Carol Lee", "carol@example.com", "StrongPass123!");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated());

        LoginRequest validLogin = new LoginRequest("carol@example.com", "StrongPass123!");
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validLogin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();

        assertThat(loginResult.getResponse().getCookie("jt_refresh")).isNotNull();
        assertThat(loginResult.getResponse().getCookie("jt_refresh").isHttpOnly()).isTrue();

        LoginRequest badPassword = new LoginRequest("carol@example.com", "WrongPassword!");
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badPassword)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void shouldRejectUnauthenticatedProtectedRoute() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/v1/auth/me"));
    }

    @Test
    void shouldRotateRefreshTokenDetectReuseAndSupportLogout() throws Exception {
        RegisterRequest register = new RegisterRequest("Dave Kim", "dave@example.com", "StrongPass123!");
        MvcResult regResult = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated())
                .andReturn();

        Cookie refreshCookie1 = regResult.getResponse().getCookie("jt_refresh");
        Cookie xsrfCookie = regResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(refreshCookie1).isNotNull();
        assertThat(xsrfCookie).isNotNull();

        // Missing CSRF token on cookie-backed refresh must be rejected with 403
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie1))
                .andExpect(status().isForbidden());

        MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie1, xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();

        Cookie refreshCookie2 = refreshResult.getResponse().getCookie("jt_refresh");
        assertThat(refreshCookie2).isNotNull();
        assertThat(refreshCookie2.getValue()).isNotEqualTo(refreshCookie1.getValue());

        // Reusing rotated token #1 triggers revocation of all active tokens and clears cookie
        MvcResult reuseResult = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie1, xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertThat(reuseResult.getResponse().getCookie("jt_refresh")).isNotNull();
        assertThat(reuseResult.getResponse().getCookie("jt_refresh").getMaxAge()).isZero();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie2, xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isUnauthorized());

        // Login again and verify cookie-backed logout requires CSRF and revokes/clears cookie
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("dave@example.com", "StrongPass123!"))))
                .andExpect(status().isOk())
                .andReturn();

        String accessToken3 = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("accessToken").asText();
        Cookie refreshCookie3 = loginResult.getResponse().getCookie("jt_refresh");
        Cookie xsrfCookie3 = loginResult.getResponse().getCookie("XSRF-TOKEN");
        assertThat(refreshCookie3).isNotNull();
        assertThat(xsrfCookie3).isNotNull();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken3))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(refreshCookie3))
                .andExpect(status().isForbidden());

        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(refreshCookie3, xsrfCookie3)
                        .header("X-XSRF-TOKEN", xsrfCookie3.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully"))
                .andReturn();

        assertThat(logoutResult.getResponse().getCookie("jt_refresh")).isNotNull();
        assertThat(logoutResult.getResponse().getCookie("jt_refresh").getMaxAge()).isZero();

        // Previously issued access token is invalidated immediately after logout
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken3))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/applications")
                        .header("Authorization", "Bearer " + accessToken3))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie3, xsrfCookie3)
                        .header("X-XSRF-TOKEN", xsrfCookie3.getValue()))
                .andExpect(status().isUnauthorized());

        // Subsequent login issues a new access token with updated tokenVersion that works normally
        MvcResult reloginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("dave@example.com", "StrongPass123!"))))
                .andExpect(status().isOk())
                .andReturn();

        String accessToken4 = objectMapper.readTree(reloginResult.getResponse().getContentAsString())
                .get("accessToken").asText();
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken4))
                .andExpect(status().isOk());
    }

    @Test
    void shouldHandleConcurrentDuplicateRegistrationAndRevokeMultiSessionReuse() throws Exception {
        String racePayload = objectMapper.writeValueAsString(
                new RegisterRequest("Race User", "race-auth@example.com", "StrongPass123!")
        );
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> task = () -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(racePayload))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            };
            Future<Integer> f1 = executor.submit(task);
            Future<Integer> f2 = executor.submit(task);
            ready.await();
            start.countDown();
            List<Integer> statuses = List.of(f1.get(), f2.get());
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        } finally {
            executor.shutdownNow();
        }

        // Create two independent active sessions (Session A & Session B)
        LoginRequest loginReq = new LoginRequest("race-auth@example.com", "StrongPass123!");
        MvcResult sessionA = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();
        MvcResult sessionB = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();

        Cookie refreshA1 = sessionA.getResponse().getCookie("jt_refresh");
        Cookie xsrfA = sessionA.getResponse().getCookie("XSRF-TOKEN");
        Cookie refreshB1 = sessionB.getResponse().getCookie("jt_refresh");
        Cookie xsrfB = sessionB.getResponse().getCookie("XSRF-TOKEN");

        // Rotate Session A once -> yields refreshA2
        MvcResult rotatedA = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshA1, xsrfA)
                        .header("X-XSRF-TOKEN", xsrfA.getValue()))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshA2 = rotatedA.getResponse().getCookie("jt_refresh");

        // Reusing old refreshA1 triggers reuse detection and revokes ALL sessions (including refreshA2 and refreshB1)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshA1, xsrfA)
                        .header("X-XSRF-TOKEN", xsrfA.getValue()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshA2, xsrfA)
                        .header("X-XSRF-TOKEN", xsrfA.getValue()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshB1, xsrfB)
                        .header("X-XSRF-TOKEN", xsrfB.getValue()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldEnforceRegistrationPasswordPolicyWhilePreservingLoginForExistingUsers() throws Exception {
        // Reject too-short password (under 10 characters)
        RegisterRequest tooShort = new RegisterRequest("Eve Adams", "eve@example.com", "Pass123!");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tooShort)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.password").value("Password must be at least 10 characters long"));

        // Reject excessively long password exceeding BCrypt's 72-byte limit
        RegisterRequest tooLong = new RegisterRequest("Eve Adams", "eve@example.com", "a1" + "b".repeat(71));
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tooLong)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors.password").value("Password must not exceed 72 bytes"));

        // Reject weak single-category passwords (only letters / only digits)
        RegisterRequest lettersOnly = new RegisterRequest("Eve Adams", "eve@example.com", "onlyletters");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lettersOnly)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password")
                        .value("Password must include at least one letter and one number or special character"));

        // Accept balanced password without forcing uppercase or special characters, and never store plaintext
        RegisterRequest balanced = new RegisterRequest("Eve Adams", "eve@example.com", "jobtracker2026");
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(balanced)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist());

        User saved = userRepository.findByEmailIgnoreCase("eve@example.com").orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo("jobtracker2026");
        assertThat(saved.getPasswordHash()).startsWith("$2");
        assertThat(passwordEncoder.matches("jobtracker2026", saved.getPasswordHash())).isTrue();

        // Existing user created under previous policy (8 chars, no digits) can still log in seamlessly
        User legacyUser = new User();
        legacyUser.setFullName("Legacy User");
        legacyUser.setEmail("legacy@example.com");
        legacyUser.setPasswordHash(passwordEncoder.encode("aaaaaaaa"));
        legacyUser.setRole(Role.USER);
        legacyUser.setEnabled(true);
        userRepository.save(legacyUser);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("legacy@example.com", "aaaaaaaa"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist());
    }
}
