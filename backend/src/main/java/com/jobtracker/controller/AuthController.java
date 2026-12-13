package com.jobtracker.controller;

import com.jobtracker.dto.auth.AuthResponse;
import com.jobtracker.dto.auth.AuthSessionResult;
import com.jobtracker.dto.auth.LoginRequest;
import com.jobtracker.dto.auth.RegisterRequest;
import com.jobtracker.dto.auth.UserResponse;
import com.jobtracker.exception.UnauthorizedException;
import com.jobtracker.security.CustomUserDetails;
import com.jobtracker.security.RefreshTokenCookieHelper;
import com.jobtracker.service.AuthService;
import com.jobtracker.util.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenCookieHelper cookieHelper;

    public AuthController(AuthService authService, RefreshTokenCookieHelper cookieHelper) {
        this.authService = authService;
        this.cookieHelper = cookieHelper;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletResponse httpResponse
    ) {
        AuthSessionResult session = authService.register(request);
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(session.refreshToken()).toString());
        return ResponseEntity.status(HttpStatus.CREATED).body(session.response());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletResponse httpResponse
    ) {
        AuthSessionResult session = authService.login(request);
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(session.refreshToken()).toString());
        return ResponseEntity.ok(session.response());
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String refreshToken = cookieHelper.extractRefreshToken(httpRequest).orElse(null);
        try {
            AuthSessionResult session = authService.refresh(refreshToken);
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookieHelper.buildRefreshCookie(session.refreshToken()).toString());
            return ResponseEntity.ok(session.response());
        } catch (UnauthorizedException | DisabledException ex) {
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookieHelper.buildClearCookie().toString());
            throw ex;
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse,
            @AuthenticationPrincipal CustomUserDetails principal
    ) {
        String refreshToken = cookieHelper.extractRefreshToken(httpRequest).orElse(null);
        Long userId = principal != null ? principal.getId() : null;
        authService.logout(refreshToken, userId);
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookieHelper.buildClearCookie().toString());
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf() {
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> me() {
        return ResponseEntity.ok(authService.getCurrentUser(SecurityUtils.getCurrentUserId()));
    }
}
