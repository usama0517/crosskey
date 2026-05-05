package com.crosskey.propertymanager.modules.auth.service;

import com.crosskey.propertymanager.modules.auth.dto.*;
import com.crosskey.propertymanager.modules.auth.entity.RefreshToken;
import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.repository.RefreshTokenRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import com.crosskey.propertymanager.shared.security.JwtTokenProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Random;
import java.util.UUID;

@Service
@Slf4j
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final Random random;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${app.verification.code-expiration-minutes}")
    private int codeExpirationMinutes;

    @Value("${app.verification.email-link-expiration-hours}")
    private int emailLinkExpirationHours;

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${app.verification.demo-user-email}")
    private String demoUserEmail;

    @Value("${app.verification.demo-user-password}")
    private String demoUserPassword;

    public AuthService(UserRepository userRepository,
                       RefreshTokenRepository refreshTokenRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider tokenProvider,
                       Random random) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenProvider = tokenProvider;
        this.random = random;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        // Validate email uniqueness
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new BadRequestException("Email already registered");
        }

        // Determine role
        Role role;
        if (request.getRole() != null && request.getRole().equalsIgnoreCase("TENANT")) {
            role = Role.TENANT;
        } else {
            role = Role.OWNER;
        }

        // Create user
        User user = User.builder()
                .email(request.getEmail())
                .phone(request.getPhone())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName())
                .role(role)
                .isVerified(false)
                .build();

        user = userRepository.save(user);

        // Generate and send verification
        if (role == Role.OWNER) {
            sendEmailVerification(user);
        } else if (role == Role.TENANT && user.getPhone() != null) {
            sendPhoneVerification(user);
        }

        return generateAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request) {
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

    @Transactional
    public void verifyEmail(String token) {
        User user = userRepository.findByVerificationCode(token)
                .orElseThrow(() -> new BadRequestException("Invalid verification token"));

        if (user.isVerified()) {
            throw new BadRequestException("Account already verified");
        }

        if (user.getVerificationCodeExpiry().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Verification link expired. Please request a new one.");
        }

        user.setVerified(true);
        user.setVerificationCode(null);
        user.setVerificationCodeExpiry(null);
        userRepository.save(user);
    }

    @Transactional
    public void verifyPhone(String phone, String code) {
        User user = userRepository.findByPhone(phone)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (user.isVerified()) {
            throw new BadRequestException("Account already verified");
        }

        if (!code.equals(user.getVerificationCode())) {
            throw new BadRequestException("Invalid verification code");
        }

        if (user.getVerificationCodeExpiry().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Verification code expired. Please request a new one.");
        }

        user.setVerified(true);
        user.setVerificationCode(null);
        user.setVerificationCodeExpiry(null);
        userRepository.save(user);
    }

    @Transactional
    public AuthResponse refreshToken(String refreshToken) {
        RefreshToken storedToken = refreshTokenRepository.findByToken(refreshToken)
                .orElseThrow(() -> new BadRequestException("Invalid refresh token"));

        if (storedToken.isRevoked()) {
            throw new BadRequestException("Refresh token has been revoked");
        }

        if (storedToken.getExpiryDate().isBefore(Instant.now())) {
            throw new BadRequestException("Refresh token expired");
        }

        // Revoke old token
        storedToken.setRevoked(true);
        refreshTokenRepository.save(storedToken);

        User user = userRepository.findById(storedToken.getUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return generateAuthResponse(user);
    }

    @Transactional
    public AuthResponse demoLogin() {
        User demoUser = userRepository.findByEmail(demoUserEmail)
                .orElseGet(this::createDemoUser);
        return generateAuthResponse(demoUser);
    }

    private User createDemoUser() {
        User demo = User.builder()
                .email(demoUserEmail)
                .passwordHash(passwordEncoder.encode(demoUserPassword))
                .fullName("Demo Owner")
                .role(Role.OWNER)
                .isVerified(true)
                .build();
        return userRepository.save(demo);
    }

    private User findUserByUsername(String username) {
        if (username.contains("@")) {
            return userRepository.findByEmail(username)
                    .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        } else {
            return userRepository.findByPhone(username)
                    .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        }
    }

    @Async
    private void sendEmailVerification(User user) {
        String verificationCode = generateVerificationCode();
        user.setVerificationCode(verificationCode);
        user.setVerificationCodeExpiry(LocalDateTime.now().plusHours(emailLinkExpirationHours));
        userRepository.save(user);

        String verificationLink = baseUrl + "/api/auth/verify-email?token=" + verificationCode;

        if (mailSender != null) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setTo(user.getEmail());
                message.setSubject("Verify your Akeray account");
                message.setText("Welcome to Akeray!\n\n" +
                        "Click the link below to verify your account:\n" +
                        verificationLink + "\n\n" +
                        "This link expires in " + emailLinkExpirationHours + " hours.");
                mailSender.send(message);
                log.info("Verification email sent to {}", user.getEmail());
            } catch (Exception e) {
                log.error("Failed to send verification email: {}", e.getMessage());
            }
        } else {
            log.info("Mail not configured. Verification link for {}: {}", user.getEmail(), verificationLink);
        }
    }

    @Async
    private void sendPhoneVerification(User user) {
        String code = String.format("%06d", random.nextInt(1000000));
        user.setVerificationCode(code);
        user.setVerificationCodeExpiry(LocalDateTime.now().plusMinutes(codeExpirationMinutes));
        userRepository.save(user);

        log.info("Phone verification code for {}: {}", user.getPhone(), code);
    }

    private AuthResponse generateAuthResponse(User user) {
        String accessToken = tokenProvider.generateAccessToken(
                user.getId(),
                user.getEmail() != null ? user.getEmail() : user.getPhone(),
                user.getRole().name());

        String refreshToken = tokenProvider.generateRefreshToken(user.getId());

        RefreshToken tokenEntity = RefreshToken.builder()
                .token(refreshToken)
                .userId(user.getId())
                .expiryDate(Instant.now().plus(7, ChronoUnit.DAYS))
                .isRevoked(false)
                .build();
        refreshTokenRepository.save(tokenEntity);

        AuthResponse.UserDto userDto = AuthResponse.UserDto.builder()
                .id(user.getId().toString())
                .email(user.getEmail())
                .phone(user.getPhone())
                .fullName(user.getFullName())
                .role(user.getRole().name())
                .build();

        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(900000L)
                .user(userDto)
                .build();
    }

    private String generateVerificationCode() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 32);
    }
}