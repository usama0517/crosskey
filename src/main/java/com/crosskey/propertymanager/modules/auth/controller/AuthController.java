package com.crosskey.propertymanager.modules.auth.controller;



import com.crosskey.propertymanager.modules.auth.dto.*;
import com.crosskey.propertymanager.modules.auth.oauth.GoogleOAuthService;
import com.crosskey.propertymanager.modules.auth.oauth.GoogleUserInfo;
import com.crosskey.propertymanager.modules.auth.service.AuthService;
import com.crosskey.propertymanager.modules.auth.service.PasswordResetService;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.crosskey.propertymanager.modules.auth.dto.OAuthGoogleRequest;
import com.crosskey.propertymanager.modules.auth.dto.OAuthGoogleResponse;
import com.crosskey.propertymanager.modules.auth.dto.CompleteGoogleRegistrationRequest;
import com.crosskey.propertymanager.modules.auth.oauth.GoogleOAuthService;
import com.crosskey.propertymanager.modules.auth.oauth.GoogleUserInfo;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.modules.auth.dto.SetStaffPasswordRequest;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;
    private final GoogleOAuthService googleOAuthService;

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse authResponse = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Registration successful. Please verify your account.", authResponse));
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse authResponse = authService.login(request);
        return ResponseEntity.ok(ApiResponse.success("Login successful", authResponse));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<ApiResponse<Void>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        authService.verifyEmail(request.getEmail(), request.getCode());
        return ResponseEntity.ok(ApiResponse.success("Email verified successfully. You can now login."));
    }
    @PostMapping("/verify-phone")
    public ResponseEntity<ApiResponse<Void>> verifyPhone(@Valid @RequestBody VerifyPhoneRequest request) {
        authService.verifyPhone(request.getPhone(), request.getCode());
        return ResponseEntity.ok(ApiResponse.success("Phone verified successfully. You can now login."));
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<ApiResponse<AuthResponse>> refreshToken(@Valid @RequestBody TokenRefreshRequest request) {
        AuthResponse authResponse = authService.refreshToken(request.getRefreshToken());
        return ResponseEntity.ok(ApiResponse.success("Token refreshed", authResponse));
    }

    @PostMapping("/demo-login")
    public ResponseEntity<ApiResponse<AuthResponse>> demoLogin() {
        AuthResponse authResponse = authService.demoLogin();
        return ResponseEntity.ok(ApiResponse.success("Logged into demo account", authResponse));
    }
    @PostMapping("/forgot-password")
    public ResponseEntity<ApiResponse<Void>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {
        passwordResetService.requestReset(request);
        // Always 200 — prevents email enumeration
        return ResponseEntity.ok(ApiResponse.success(
                "If an account exists for that email, a reset link has been sent."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {
        passwordResetService.resetPassword(request);
        return ResponseEntity.ok(ApiResponse.success(
                "Password reset successful. You can now log in."));
    }
    @PostMapping("/oauth/google")
    public ResponseEntity<ApiResponse<OAuthGoogleResponse>> loginWithGoogle(
            @Valid @RequestBody OAuthGoogleRequest request) {

        // 1. CSRF state check (if provided)
        if (request.getState() != null && request.getState().isBlank()) {
            throw new BadRequestException("Invalid OAuth state");
        }

        // 2. Exchange code at Google
        GoogleUserInfo info = googleOAuthService.exchangeCodeForUser(
                request.getCode(), request.getRedirectUri());

        // 3. Either login (existing) or issue registration_token (new)
        OAuthGoogleResponse response = authService.loginWithGoogle(info, info.getPictureUrl());
        return ResponseEntity.ok(ApiResponse.success(
                "LOGIN".equals(response.getStatus())
                        ? "Logged in with Google"
                        : "Pick a role to finish registration",
                response));
    }

    @PostMapping("/oauth/google/complete")
    public ResponseEntity<ApiResponse<AuthResponse>> completeGoogleRegistration(
            @Valid @RequestBody CompleteGoogleRegistrationRequest request) {
        AuthResponse response = authService.completeGoogleRegistration(
                request.getRegistrationToken(),
                request.getRole(),
                request.getPhone(),
                null);                        // fullName — pulled from registration_token claims if needed
        return ResponseEntity.ok(ApiResponse.success("Registration complete", response));
    }
    @PostMapping("/staff/set-password")
    public ResponseEntity<ApiResponse<AuthResponse>> setStaffPassword(
            @Valid @RequestBody SetStaffPasswordRequest request) {
        AuthResponse authResponse = authService.setStaffPassword(
                request.getToken(), request.getNewPassword());
        return ResponseEntity.ok(ApiResponse.success(
                "Password set successfully. You are now logged in.", authResponse));
    }
    @PostMapping("/resend-verification")
    public ResponseEntity<ApiResponse<Void>> resendVerification(
            @RequestBody ResendVerificationRequest request) {
        authService.resendVerification(request.getEmail(), request.getPhone());
        return ResponseEntity.ok(ApiResponse.success("Verification code resent"));
    }
}