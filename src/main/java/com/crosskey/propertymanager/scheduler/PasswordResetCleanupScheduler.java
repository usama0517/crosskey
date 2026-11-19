package com.crosskey.propertymanager.scheduler;


import com.crosskey.propertymanager.repository.PasswordResetTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Component
@RequiredArgsConstructor
public class PasswordResetCleanupScheduler {

    private final PasswordResetTokenRepository tokenRepository;

    /**
     * Runs daily at 03:00 (server timezone).
     * Deletes password reset tokens expired more than 7 days ago.
     */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanupExpiredTokens() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(7);
        int deleted = tokenRepository.deleteExpiredBefore(cutoff);
        if (deleted > 0) {
            log.info("🧹 Deleted {} expired password reset tokens (older than {})", deleted, cutoff);
        } else {
            log.debug("🧹 No expired password reset tokens to delete");
        }
    }
}