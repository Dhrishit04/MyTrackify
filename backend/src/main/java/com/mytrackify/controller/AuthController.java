package com.mytrackify.controller;

import com.mytrackify.dto.request.ForgotPasswordRequest;
import com.mytrackify.dto.request.LoginRequest;
import com.mytrackify.dto.request.RegisterRequest;
import com.mytrackify.dto.request.ResetPasswordRequest;
import com.mytrackify.dto.request.VerifyEmailRequest;
import com.mytrackify.dto.response.ApiResponse;
import com.mytrackify.dto.response.AuthResponse;
import com.mytrackify.security.RateLimiter;
import com.mytrackify.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final RateLimiter rateLimiter;

    public AuthController(AuthService authService, RateLimiter rateLimiter) {
        this.authService = authService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request,
                                                              HttpServletRequest http) {
        rateLimiter.check(http.getRemoteAddr(), "REGISTER_IP");
        AuthResponse response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response, "Registration successful"));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request,
                                                           HttpServletRequest http) {
        // Brute-force guards: per email (guessing one password) and per address (spraying many accounts)
        rateLimiter.check(http.getRemoteAddr(), "LOGIN_IP");
        rateLimiter.check(request.getEmail().toLowerCase(), "LOGIN");
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(ApiResponse.success(response, "Login successful"));
    }

    /** Same answer whether or not the account exists, so it can't be used to find out who's registered. */
    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request,
                                                            HttpServletRequest http) {
        rateLimiter.check(http.getRemoteAddr(), "PASSWORD_RESET_IP");
        rateLimiter.check(request.email().toLowerCase(), "PASSWORD_RESET");
        authService.requestPasswordReset(request.email());
        return ResponseEntity.ok(ApiResponse.success(null,
                "If that email has an account, a reset link is on its way."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(@Valid @RequestBody ResetPasswordRequest request,
                                                           HttpServletRequest http) {
        rateLimiter.check(http.getRemoteAddr(), "PASSWORD_RESET_IP");
        authService.resetPassword(request.token(), request.password());
        return ResponseEntity.ok(ApiResponse.success(null, "Password changed. Sign in with the new one."));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request,
                                                         HttpServletRequest http) {
        rateLimiter.check(http.getRemoteAddr(), "VERIFY_EMAIL_IP");
        authService.verifyEmail(request.token());
        return ResponseEntity.ok(ApiResponse.success(null, "Email confirmed. You can share experiences now."));
    }
}
