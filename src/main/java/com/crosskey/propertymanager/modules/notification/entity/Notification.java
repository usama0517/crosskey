package com.crosskey.propertymanager.modules.notification.entity;



import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "notifications")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @EqualsAndHashCode.Include
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private NotificationType type;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(name = "is_read", nullable = false)
    @Builder.Default
    private boolean isRead = false;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public enum NotificationType {
        RENT_DUE_REMINDER,
        PAYMENT_VERIFIED,
        PAYMENT_REJECTED,
        OVERDUE_ALERT,
        LEAVE_NOTICE_SUBMITTED,
        LEAVE_NOTICE_ACKNOWLEDGED,
        MAINTENANCE_REQUEST_SUBMITTED,
        MAINTENANCE_REQUEST_ACKNOWLEDGED,
        MAINTENANCE_REQUEST_CLOSED,
        PERSONAL_MESSAGE,
        ANNOUNCEMENT,
        WELCOME
    }
}