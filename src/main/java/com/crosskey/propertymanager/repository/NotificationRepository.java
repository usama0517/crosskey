package com.crosskey.propertymanager.repository;

import com.crosskey.propertymanager.modules.notification.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    /** All notifications for a user, newest first. */
    List<Notification> findByUserIdOrderByCreatedAtDesc(UUID userId);

    /** Unread only, newest first. */
    List<Notification> findByUserIdAndIsReadFalseOrderByCreatedAtDesc(UUID userId);

    /** Count unread for a user (for the badge on the UI). */
    long countByUserIdAndIsReadFalse(UUID userId);

    /** Mark every notification of a user as read. */
    @Modifying
    @Transactional
    @Query("UPDATE Notification n SET n.isRead = true WHERE n.userId = :userId AND n.isRead = false")
    int markAllAsRead(@Param("userId") UUID userId);

    /** Mark a single notification as read (scoped to the user, so no cross-user leak). */
    @Modifying
    @Transactional
    @Query("UPDATE Notification n SET n.isRead = true " +
            "WHERE n.id = :id AND n.userId = :userId")
    int markOneAsRead(@Param("id") UUID id, @Param("userId") UUID userId);

    /** Delete all read notifications for a user (cleanup / UI "clear read"). */
    @Modifying
    @Transactional
    @Query("DELETE FROM Notification n WHERE n.userId = :userId AND n.isRead = true")
    int deleteReadForUser(@Param("userId") UUID userId);
}