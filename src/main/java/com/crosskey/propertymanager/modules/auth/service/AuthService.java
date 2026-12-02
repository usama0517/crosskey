package com.crosskey.propertymanager.modules.auth.service;

import com.crosskey.propertymanager.modules.auth.dto.*;
import com.crosskey.propertymanager.modules.auth.entity.RefreshToken;
import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.repository.RefreshTokenRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import com.crosskey.propertymanager.shared.ratelimit.RateLimitExceededException;
import com.crosskey.propertymanager.shared.ratelimit.RateLimitService;
import com.crosskey.propertymanager.shared.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import com.crosskey.propertymanager.modules.auth.oauth.GoogleUserInfo;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Random;

@Service
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final EmailService emailService;
    private final Random random;
    private final RateLimitService rateLimitService;

    @Value("${app.verification.code-expiration-minutes}")
    private int codeExpirationMinutes;
    @Value("${app.jwt.secret}")
    private String jwtSecret;
    @Value("${app.verification.demo-user-email}")
    private String demoUserEmail;

    @Value("${app.verification.demo-user-password}")
    private String demoUserPassword;

    private static final long GOOGLE_REGISTRATION_TOKEN_TTL_MS = 10 * 60 * 1000L;

    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider tokenProvider,
                       EmailService emailService,
                       Random random,
                       RateLimitService rateLimitService) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.emailService = emailService;
        this.random = random;
        this.rateLimitService=rateLimitService;
    }

    // ─────────────────────────────────────────────
    // REGISTER — returns a message, NOT tokens
    // ─────────────────────────────────────────────
    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // ─── 1. Determine role ──────────────────────────────
        Role role;
        if (request.getRole() != null && request.getRole().equalsIgnoreCase("TENANT")) {
            role = Role.TENANT;
        } else {
            role = Role.OWNER;
        }

        // ─── 2. Validate email/phone based on role ──────────
        if (role == Role.OWNER) {
            if (request.getEmail() == null || request.getEmail().isBlank()) {
                throw new BadRequestException("Email is required for owner registration");
            }
        } else {
            // TENANT: at least one of email or phone must be present
            boolean hasEmail = request.getEmail() != null && !request.getEmail().isBlank();
            boolean hasPhone = request.getPhone() != null && !request.getPhone().isBlank();
            if (!hasEmail && !hasPhone) {
                throw new BadRequestException("Tenant must provide email or phone number");
            }
        }

        // ─── 3. Duplicate checks ─────────────────────────────
        if (request.getEmail() != null && !request.getEmail().isBlank()
                && userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new BadRequestException("Email already registered");
        }
        if (request.getPhone() != null && !request.getPhone().isBlank()
                && userRepository.findByPhone(request.getPhone()).isPresent()) {
            throw new BadRequestException("Phone already registered");
        }

        // ─── 4. Create user ──────────────────────────────────
        User user = User.builder()
                .email(request.getEmail())
                .phone(request.getPhone())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName())
                .role(role)
                .isVerified(false)
                .authProvider("LOCAL")
                .build();

        // ─── 5. Generate a verification code ─────────────────
        String code = String.format("%06d", random.nextInt(1_000_000));
        user.setVerificationCode(code);
        user.setVerificationCodeExpiry(LocalDateTime.now().plusMinutes(codeExpirationMinutes));

        user = userRepository.save(user);

        // ─── 6. Send verification via available channels ─────
        if (role == Role.OWNER) {
            // Owner: email only
            emailService.sendVerificationCodeEmail(user.getEmail(), code, codeExpirationMinutes);
        } else if (role == Role.TENANT) {
            // Tenant: send to BOTH email and phone (whichever they provided)
            if (user.getEmail() != null && !user.getEmail().isBlank()) {
                emailService.sendVerificationCodeEmail(user.getEmail(), code, codeExpirationMinutes);
            }
            if (user.getPhone() != null && !user.getPhone().isBlank()) {
                log.info("📱 Phone verification code for {}: {}", user.getPhone(), code);
                // TODO: swap for real SmsService when integrated
            }
        }

        // ─── 7. Return response ──────────────────────────────
        String verificationMessage;
        if (role == Role.OWNER) {
            verificationMessage = "Registration successful. Check your email for the verification code.";
        } else {
            boolean hasEmail = user.getEmail() != null && !user.getEmail().isBlank();
            boolean hasPhone = user.getPhone() != null && !user.getPhone().isBlank();
            if (hasEmail && hasPhone) {
                verificationMessage = "Registration successful. Check your email OR phone for the verification code.";
            } else if (hasEmail) {
                verificationMessage = "Registration successful. Check your email for the verification code.";
            } else {
                verificationMessage = "Registration successful. Check your phone for the verification code.";
            }
        }

        return AuthResponse.builder()
                .user(AuthResponse.UserDto.builder()
                        .id(user.getId().toString())
                        .email(user.getEmail())
                        .phone(user.getPhone())
                        .fullName(user.getFullName())
                        .role(user.getRole().name())
                        .build())
                .build();
    }
    // ─────────────────────────────────────────────
    // LOGIN
    // ─────────────────────────────────────────────
    public AuthResponse login(LoginRequest request) {
        String key = "login:" + request.getUsername().toLowerCase();
        if (!rateLimitService.isAllowed(key, 5, 900)) {  // 5 attempts / 15 min
            long retry = rateLimitService.retryAfterSeconds(key);
            throw new RateLimitExceededException(
                    "Too many login attempts. Try again in " + (retry / 60 + 1) + " minutes.",
                    retry);
        }
        User user = findUserByUsername(request.getUsername());

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid credentials");
        }
        if (!user.isVerified()) {
            throw new BadRequestException("Account not verified. Please verify your email/phone.");
        }
        if (!user.isActive()) {
            throw new BadRequestException("Account is suspended. Contact support.");
        }

        return generateAuthResponse(user);
    }

    // ─────────────────────────────────────────────
    // VERIFY EMAIL (code-based)
    // ─────────────────────────────────────────────
    @Transactional
    public AuthResponse verifyEmail(String email, String code) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("User not found"));

        if (user.isVerified()) {
            throw new BadRequestException("Account already verified");
        }
        if (user.getVerificationCode() == null || !user.getVerificationCode().equals(code)) {
            throw new BadRequestException("Invalid verification code");
        }
        if (user.getVerificationCodeExpiry() == null
                || user.getVerificationCodeExpiry().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Verification code expired. Please request a new one.");
        }

        user.setVerified(true);
        user.setVerificationCode(null);
        user.setVerificationCodeExpiry(null);
        userRepository.save(user);
        log.info("✅ Email verified for {}", email);

        return generateAuthResponse(user);   // now safe to issue tokens
    }

    // ─────────────────────────────────────────────
    // VERIFY PHONE (code-based)
    // ─────────────────────────────────────────────
    @Transactional
    public AuthResponse verifyPhone(String phone, String code) {
        User user = userRepository.findByPhone(phone)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.isVerified()) {
            throw new BadRequestException("Account already verified");
        }
        if (user.getVerificationCode() == null || !user.getVerificationCode().equals(code)) {
            throw new BadRequestException("Invalid verification code");
        }
        if (user.getVerificationCodeExpiry() == null
                || user.getVerificationCodeExpiry().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Verification code expired. Please request a new one.");
        }

        user.setVerified(true);
        user.setVerificationCode(null);
        user.setVerificationCodeExpiry(null);
        userRepository.save(user);
        log.info("✅ Phone verified for {}", phone);

        return generateAuthResponse(user);
    }

    // ─────────────────────────────────────────────
    // RESEND CODE
    // ─────────────────────────────────────────────
    @Transactional
    public void resendVerification(String emailOrPhone) {
        User user = findUserByUsername(emailOrPhone);
        if (user.isVerified()) {
            throw new BadRequestException("Account already verified");
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        user.setVerificationCode(code);
        user.setVerificationCodeExpiry(LocalDateTime.now().plusMinutes(codeExpirationMinutes));
        userRepository.save(user);

        if (user.getRole() == Role.OWNER && user.getEmail() != null) {
            emailService.sendVerificationCodeEmail(user.getEmail(), code, codeExpirationMinutes);
        } else if (user.getPhone() != null) {
            log.info("📱 Resent phone code for {}: {}", user.getPhone(), code);
        }
    }

    // ─────────────────────────────────────────────
    // REFRESH
    // ─────────────────────────────────────────────
    @Transactional
    public AuthResponse refreshToken(String refreshToken) {
        RefreshToken stored = refreshTokenRepository.findByToken(refreshToken)
                .orElseThrow(() -> new BadRequestException("Invalid refresh token"));

        if (stored.isRevoked()) {
            throw new BadRequestException("Refresh token has been revoked");
        }
        if (stored.getExpiryDate().isBefore(Instant.now())) {
            throw new BadRequestException("Refresh token expired");
        }

        stored.setRevoked(true);
        refreshTokenRepository.save(stored);

        User user = userRepository.findById(stored.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return generateAuthResponse(user);
    }

    // ─────────────────────────────────────────────
    // DEMO
    // ─────────────────────────────────────────────
    @Transactional
    public AuthResponse demoLogin() {
        User demo = userRepository.findByEmail(demoUserEmail)
                .orElseGet(this::createDemoUser);
        return generateAuthResponse(demo);
    }

    private User createDemoUser() {
        return userRepository.save(User.builder()
                .email(demoUserEmail)
                .passwordHash(passwordEncoder.encode(demoUserPassword))
                .fullName("Demo Owner")
                .role(Role.OWNER)
                .isVerified(true)
                .build());
    }

    // ─────────────────────────────────────────────
    // HELPERS
    // ─────────────────────────────────────────────
    private User findUserByUsername(String username) {
        if (username.contains("@")) {
            return userRepository.findByEmail(username)
                    .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        }
        return userRepository.findByPhone(username)
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
    }

    private AuthResponse generateAuthResponse(User user) {
        String accessToken = tokenProvider.generateAccessToken(
                user.getId(),
                user.getEmail() != null ? user.getEmail() : user.getPhone(),
                user.getRole().name());

        String refreshToken = tokenProvider.generateRefreshToken(user.getId());

        refreshTokenRepository.save(RefreshToken.builder()
                .token(refreshToken)
                .userId(user.getId())
                .expiryDate(Instant.now().plus(7, ChronoUnit.DAYS))
                .isRevoked(false)               // ← check your entity field name!
                .build());

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(900000L)
                .user(AuthResponse.UserDto.builder()
                        .id(user.getId().toString())
                        .email(user.getEmail())
                        .phone(user.getPhone())
                        .fullName(user.getFullName())
                        .role(user.getRole().name())
                        .build())
                .build();
    }
    @Transactional
    public OAuthGoogleResponse loginWithGoogle(
            GoogleUserInfo info, String profilePictureUrl) {

        // A. Does this email already exist?
        var existing = userRepository.findByEmail(info.getEmail());
        if (existing.isPresent()) {
            User user = existing.get();
            if (!user.isActive()) {
                throw new BadRequestException("Account is suspended. Contact support.");
            }
            // Update googleId if this is the first Google login for this local account
            if (user.getGoogleId() == null) {
                user.setGoogleId(info.getSub());
                user.setAuthProvider("GOOGLE");
                if (user.getProfilePictureUrl() == null && profilePictureUrl != null) {
                    user.setProfilePictureUrl(profilePictureUrl);
                }
                userRepository.save(user);
            }
            AuthResponse auth = generateAuthResponse(user);
            return OAuthGoogleResponse.builder()
                    .status("LOGIN")
                    .accessToken(auth.getAccessToken())
                    .refreshToken(auth.getRefreshToken())
                    .tokenType(auth.getTokenType())
                    .expiresIn(auth.getExpiresIn())
                    .user(OAuthGoogleResponse.UserDto.builder()
                            .id(user.getId().toString())
                            .email(user.getEmail())
                            .phone(user.getPhone())
                            .fullName(user.getFullName())
                            .role(user.getRole().name())
                            .build())
                    .build();
        }

        // B. New user — issue a short-lived registration token

        String registrationToken = tokenProvider.generateRegistrationToken(info.getEmail());

        return OAuthGoogleResponse.builder()
                .status("REGISTRATION_REQUIRED")
                .registrationToken(registrationToken)
                .email(info.getEmail())
                .fullName(info.getName())
                .availableRoles(java.util.List.of("OWNER", "TENANT"))
                .build();
    }

    /**
     * POST /api/auth/oauth/google/complete — user picked a role; create the account.
     */
    @Transactional
    public AuthResponse completeGoogleRegistration(
            String registrationToken, String roleStr, String phone, String fullName) {

        // 1. Decode registration token
        String email;
        try {
            var claims = tokenProvider.parseClaims(registrationToken);
            email = claims.get("email", String.class);
            String pending = claims.get("role", String.class);
            if (!"PENDING_GOOGLE_REGISTRATION".equals(pending)) {
                throw new BadRequestException("Invalid registration token");
            }
        } catch (Exception e) {
            throw new BadRequestException("Registration token is invalid or expired");
        }

        if (email == null || email.isBlank()) {
            throw new BadRequestException("Registration token missing email");
        }

        if (userRepository.findByEmail(email).isPresent()) {
            throw new BadRequestException("Account already exists. Please log in.");
        }

        Role role;
        try {
            role = Role.valueOf(roleStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Role must be OWNER or TENANT");
        }
        if (role != Role.OWNER && role != Role.TENANT) {
            throw new BadRequestException("Role must be OWNER or TENANT");
        }
        if (role == Role.TENANT && (phone == null || phone.isBlank())) {
            throw new BadRequestException("Phone number is required for tenants");
        }

        User user = User.builder()
                .email(email)
                .phone(phone)
                .fullName(fullName)
                .role(role)
                .passwordHash(null)            // no local password
                .authProvider("GOOGLE")
                .isVerified(true)              // Google already verified the email
                .build();

        user = userRepository.save(user);
        log.info("✅ Google user created: email={}, role={}", email, role);

        return generateAuthResponse(user);
    }
    @Transactional
    public AuthResponse setStaffPassword(String token, String newPassword) {
        String email;
        try {
            var claims = tokenProvider.parseClaims(token);
            email = claims.get("email", String.class);
            String pending = claims.get("role", String.class);
            if (!"PENDING_STAFF_INVITATION".equals(pending)) {
                throw new BadRequestException("Invalid invitation token");
            }
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new BadRequestException("Invitation token is invalid or expired");
        }

        if (email == null || email.isBlank()) {
            throw new BadRequestException("Invitation token missing email");
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Invitation no longer valid"));

        if (user.getPasswordHash() != null) {
            throw new BadRequestException("Password already set. Please log in.");
        }
        if (!user.isActive()) {
            throw new BadRequestException("Account is inactive. Contact your Owner.");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setVerified(true);
        user.setVerificationCode(null);
        user.setVerificationCodeExpiry(null);
        userRepository.save(user);

        log.info("✅ Staff password set for {}", email);
        return generateAuthResponse(user);
    }

    @Transactional
    public void resendVerification(String email, String phone) {
        // ─── 1. Validate: at least one identifier ───────
        boolean hasEmail = email != null && !email.isBlank();
        boolean hasPhone = phone != null && !phone.isBlank();
        if (!hasEmail && !hasPhone) {
            throw new BadRequestException("Provide email or phone to resend verification");
        }

        // ─── 2. Find user ──────────────────────────────
        User user;
        if (hasEmail) {
            user = userRepository.findByEmail(email.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
            // Verify the provided phone (if any) matches
            if (hasPhone && user.getPhone() != null && !user.getPhone().equals(phone.trim())) {
                throw new BadRequestException("Email and phone do not match the same account");
            }
        } else {
            user = userRepository.findByPhone(phone.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        }

        // ─── 3. Already verified? ──────────────────────
        if (user.isVerified()) {
            throw new BadRequestException("Account is already verified. Please log in.");
        }

        // ─── 4. Rate limit — 3 per 10 minutes per user ──
        String rateLimitKey = "resend-verification:" + user.getId();
        if (!rateLimitService.isAllowed(rateLimitKey, 3, 600)) {   // 3 attempts / 10 min
            long retryAfter = rateLimitService.retryAfterSeconds(rateLimitKey);
            throw new RateLimitExceededException(
                    "Too many verification code requests. Try again in "
                            + (retryAfter / 60 + 1) + " minutes.",
                    retryAfter);
        }

        // ─── 5. Generate new code (invalidates old one) ─
        String code = String.format("%06d", random.nextInt(1_000_000));
        user.setVerificationCode(code);
        user.setVerificationCodeExpiry(LocalDateTime.now().plusMinutes(codeExpirationMinutes));
        userRepository.save(user);

        // ─── 6. Send via all available channels ─────────
        boolean sent = false;
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            emailService.sendVerificationCodeEmail(user.getEmail(), code, codeExpirationMinutes);
            sent = true;
        }
        if (user.getPhone() != null && !user.getPhone().isBlank()) {
            log.info("📱 Resent phone verification code for {}: {}", user.getPhone(), code);
            // TODO: replace with real SMS service (Africa's Talking, etc.)
            sent = true;
        }

        if (!sent) {
            throw new BadRequestException("User has no valid email or phone for verification");
        }

        log.info("Verification code resent to user {}", user.getId());
    }
}