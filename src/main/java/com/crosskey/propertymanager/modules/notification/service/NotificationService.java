package com.crosskey.propertymanager.modules.notification.service;

import com.crosskey.propertymanager.modules.notification.entity.Notification;
import com.crosskey.propertymanager.repository.NotificationRepository;
import com.crosskey.propertymanager.repository.AnnouncementRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AnnouncementRepository announcementRepository;

    // ────────────────────────────────────────
    // Create
    // ────────────────────────────────────────
    @Transactional
    public Notification createNotification(UUID userId,
                                           Notification.NotificationType type,
                                           String message) {
        if (userId == null || type == null || message == null || message.isBlank()) {
            log.warn("Skipped notification: missing userId/type/message");
            return null;
        }
        Notification n = Notification.builder()
                .userId(userId)
                .type(type)
                .message(message.length() > 1000 ? message.substring(0, 1000) : message)
                .isRead(false)
                .build();
        n = notificationRepository.save(n);
        log.debug("Notification created for user {} ({}): {}", userId, type, n.getId());
        return n;
    }

    // ────────────────────────────────────────
    // Read
    // ────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<Notification> getUserNotifications(UUID userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<Notification> getUnreadNotifications(UUID userId) {
        return notificationRepository.findByUserIdAndIsReadFalseOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public long countUnread(UUID userId) {
        return notificationRepository.countByUserIdAndIsReadFalse(userId);
    }

    // ────────────────────────────────────────
    // Mark as read
    // ────────────────────────────────────────
    @Transactional
    public int markAllAsRead(UUID userId) {
        return notificationRepository.markAllAsRead(userId);
    }

    @Transactional
    public boolean markOneAsRead(UUID notificationId, UUID userId) {
        return notificationRepository.markOneAsRead(notificationId, userId) > 0;
    }

    @Transactional
    public int deleteRead(UUID userId) {
        return notificationRepository.deleteReadForUser(userId);
    }

    // TODO Phase 5: SMS, email, announcements
}