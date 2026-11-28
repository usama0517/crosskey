package com.crosskey.propertymanager.modules.auth.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromAddress;

    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    // ─────────────────────────────────────────────
    // 1. Verification email (plain text)
    // ─────────────────────────────────────────────
    @Async
    public void sendVerificationEmail(String to, String token) {
        String link = baseUrl + "/api/auth/verify-email?token=" + token;
        String subject = "Verify your Crosskey account";
        String body = """
                Hello,

                Welcome to Crosskey Property Manager!

                Please verify your email address by clicking the link below:

                %s

                This link expires in 24 hours.

                If you didn't create this account, you can safely ignore this email.

                — The Crosskey Team
                """.formatted(link);

        sendSimpleEmail(to, subject, body);

        log.info("📧 Verification email sent to {}", to);
        log.info("🔗 Link: {}", link);
    }

    // ─────────────────────────────────────────────
    // 2. Verification email (HTML — nicer)
    // ─────────────────────────────────────────────
    @Async
    public void sendVerificationEmailHtml(String to, String token) {
        String link = baseUrl + "/api/auth/verify-email?token=" + token;
        String subject = "Verify your Crosskey account";

        String html = """
                <!DOCTYPE html>
                <html>
                <body style="font-family:Arial,sans-serif;background:#f4f4f4;padding:20px;">
                  <div style="max-width:600px;margin:auto;background:#fff;padding:30px;border-radius:8px;">
                    <h2 style="color:#1a73e8;">Welcome to Crosskey 👋</h2>
                    <p>Thanks for signing up. Please verify your email address:</p>
                    <p style="text-align:center;margin:30px 0;">
                      <a href="%s"
                         style="background:#1a73e8;color:#fff;padding:12px 24px;
                                text-decoration:none;border-radius:6px;font-weight:bold;">
                        Verify Email
                      </a>
                    </p>
                    <p style="color:#888;font-size:12px;">
                      Or copy this link into your browser:<br>
                      <a href="%s">%s</a>
                    </p>
                    <p style="color:#888;font-size:12px;">
                      This link expires in 24 hours.
                    </p>
                  </div>
                </body>
                </html>
                """.formatted(link, link, link);

        sendHtmlEmail(to, subject, html);

        log.info("📧 HTML verification email sent to {}", to);
        log.info("🔗 Link: {}", link);
    }

    // ─────────────────────────────────────────────
    // 3. Password reset email
    // ─────────────────────────────────────────────

    // ─────────────────────────────────────────────
    // 4. Payment approved notification
    // ─────────────────────────────────────────────
    @Async
    public void sendPaymentApprovedEmail(String to, String roomNumber, String amount) {
        String subject = "Payment approved — Room " + roomNumber;
        String body = """
                Hello,

                Your payment of %s for Room %s has been approved.

                Thank you for staying up to date with your rent.

                — The Crosskey Team
                """.formatted(amount, roomNumber);

        sendSimpleEmail(to, subject, body);

        log.info("📧 Payment approved email sent to {}", to);
    }

    // ─────────────────────────────────────────────
    // 5. Payment rejected notification
    // ─────────────────────────────────────────────
    @Async
    public void sendPaymentRejectedEmail(String to, String roomNumber, String reason) {
        String subject = "Payment needs attention — Room " + roomNumber;
        String body = """
                Hello,

                We were unable to verify your payment for Room %s.

                Reason: %s

                Please re-upload a clear receipt or contact management.

                — The Crosskey Team
                """.formatted(roomNumber, reason);

        sendSimpleEmail(to, subject, body);

        log.info("📧 Payment rejected email sent to {}", to);
    }

    // ─────────────────────────────────────────────
    // 6. Rent due reminder
    // ─────────────────────────────────────────────
    @Async
    public void sendRentDueReminderEmail(String to, String roomNumber, String amount, String dueDate) {
        String subject = "Rent due reminder — Room " + roomNumber;
        String body = """
                Hello,

                This is a friendly reminder that your rent of %s for Room %s
                is due on %s.

                Please make your payment and upload the receipt through your dashboard.

                — The Crosskey Team
                """.formatted(amount, roomNumber, dueDate);

        sendSimpleEmail(to, subject, body);

        log.info("📧 Rent due reminder sent to {}", to);
    }

    // ─────────────────────────────────────────────
    // 7. Generic email with attachment
    // ─────────────────────────────────────────────
    @Async
    public void sendEmailWithAttachment(String to, String subject, String body,
                                        String attachmentName, byte[] attachmentBytes) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body);

            helper.addAttachment(attachmentName, new ByteArrayResource(attachmentBytes));

            mailSender.send(message);
            log.info("📧 Email with attachment '{}' sent to {}", attachmentName, to);

        } catch (MessagingException e) {
            log.error("❌ Failed to send email with attachment to {}: {}", to, e.getMessage(), e);
        }
    }

    // ─────────────────────────────────────────────
    // Internal helpers
    // ─────────────────────────────────────────────
    private void sendSimpleEmail(String to, String subject, String body) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);

        } catch (Exception e) {
            log.error("❌ Failed to send email to {}: {}", to, e.getMessage(), e);
            throw new RuntimeException("Failed to send email", e);
        }
    }

    private void sendHtmlEmail(String to, String subject, String htmlBody) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");

            helper.setFrom(fromAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);   // true = HTML

            mailSender.send(message);

        } catch (MessagingException e) {
            log.error("❌ Failed to send HTML email to {}: {}", to, e.getMessage(), e);
            throw new RuntimeException("Failed to send HTML email", e);
        }
    }
    @Async
    public void sendVerificationCodeEmail(String to, String code, int expiryMinutes) {
        String subject = "Your Crosskey verification code";
        String body = """
            Hello,

            Your verification code is:

                %s

            This code expires in %d minutes.

            If you didn't request this, ignore this email.

            — The Crosskey Team
            """.formatted(code, expiryMinutes);

        sendSimpleEmail(to, subject, body);
        log.info("📧 Verification code email sent to {}", to);
        log.info("🔑 Code: {}", code);
    }


    @Async
    public void sendPasswordResetEmail(String to, String resetLink) {
        String subject = "Reset your Crosskey password";
        String body = """
            Hello,

            We received a request to reset your password.

            Click the link below to set a new password:

            %s

            This link expires in 60 minutes.

            If you didn't request this, you can safely ignore this email.

            — The Crosskey Team
            """.formatted(resetLink);

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);

            log.info("📧 Password reset email sent to {}", to);
            log.info("🔗 Link: {}", resetLink);
        } catch (Exception e) {
            log.error("❌ Failed to send password reset email to {}: {}", to, e.getMessage(), e);
            throw new RuntimeException("Failed to send password reset email", e);
        }
    }
    @Async
    public void sendStaffInvitationEmail(String to, String recipientName,
                                         String role, String invitationToken) {
        // NEW — points to frontend route
        String setPasswordLink = frontendUrl + "/set-password?token=" + invitationToken;
        String subject = "You've been invited to Akeray as " + role;

        String body = """
            Hi %s,

            You have been invited to join Akeray as a %s.

            Click the link below to set your password and activate your account:

            %s

            Alternatively, you can sign in with Google using this email address — your account
            will be linked automatically.

            If you weren't expecting this, you can ignore this email.

            — The Crosskey Team
            """.formatted(recipientName, role, setPasswordLink);

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            log.info("📧 Staff invitation email sent to {} (role: {})", to, role);
            log.info("🔗 Set-password link: {}", setPasswordLink);
        } catch (Exception e) {
            log.error("❌ Failed to send invitation to {}: {}", to, e.getMessage(), e);
            throw new RuntimeException("Failed to send invitation email", e);
        }
    }
}