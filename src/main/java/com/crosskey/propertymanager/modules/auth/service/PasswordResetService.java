package com.crosskey.propertymanager.modules.auth.service;

import com.crosskey.propertymanager.modules.auth.dto.ForgotPasswordRequest;
import com.crosskey.propertymanager.modules.auth.dto.ResetPasswordRequest;
import com.crosskey.propertymanager.modules.auth.entity.PasswordResetToken;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.repository.PasswordResetTokenRepository;
import com.crosskey.propertymanager.repository.RefreshTokenRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import com.crosskey.propertymanager.shared.ratelimit.RateLimitExceededException;   // ← NEW
import com.crosskey.propertymanager.shared.ratelimit.RateLimitService;             // ← NEW
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final RateLimitService rateLimitService;          // ← NEW FIELD

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    private static final int TOKEN_BYTES = 32;
    private static final int EXPIRY_MINUTES = 60;

    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public void requestReset(ForgotPasswordRequest request) {
        // ─── RATE LIMIT ──────────────────────────────────────────────
        String key = "forgot:" + request.getEmail().toLowerCase();
        if (!rateLimitService.isAllowed(key, 3, 3600)) {              // 3 per hour
            long retry = rateLimitService.retryAfterSeconds(key);
            throw new RateLimitExceededException(
                    "Too many password reset requests. Try again later.",
                    retry);
        }
        // ─────────────────────────────────────────────────────────────

        Optional<User> userOpt = userRepository.findByEmail(request.getEmail());

        if (userOpt.isEmpty()) {
            log.info("Password reset requested for unknown email: {}", request.getEmail());
            return;
        }

        User user = userOpt.get();
        if (!user.isVerified()) {
            log.info("Password reset requested for unverified user: {}", user.getEmail());
            return;
        }

        tokenRepository.invalidateAllForUser(user.getId(), LocalDateTime.now());

        String rawToken = generateRawToken();
        String tokenHash = sha256Hex(rawToken);

        PasswordResetToken token = PasswordResetToken.builder()
                .userId(user.getId())
                .tokenHash(tokenHash)
                .expiresAt(LocalDateTime.now().plusMinutes(EXPIRY_MINUTES))
                .build();
        tokenRepository.save(token);

        String resetLink = frontendUrl + "/reset-password?token=" + rawToken;
        emailService.sendPasswordResetEmail(user.getEmail(), resetLink);

        log.info("Password reset email queued for {}", user.getEmail());
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Passwords do not match");
        }

        String tokenHash = sha256Hex(request.getToken());
        PasswordResetToken token = tokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invalid or expired reset token"));

        if (token.getUsedAt() != null) {
            throw new BadRequestException("This reset link has already been used");
        }
        if (token.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("This reset link has expired. Request a new one.");
        }

        User user = userRepository.findById(token.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        token.setUsedAt(LocalDateTime.now());
        tokenRepository.save(token);

        refreshTokenRepository.revokeAllForUser(user.getId());

        log.info("Password reset completed for {}", user.getEmail());
    }

    private String generateRawToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}