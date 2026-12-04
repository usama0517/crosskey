package com.crosskey.propertymanager.modules.notification.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AnnouncementResponse {
    private UUID id;
    private UUID mallId;
    private String mallName;
    private UUID senderId;
    private String senderName;
    private String category;
    private UUID recipientId;
    private String recipientName;
    private String title;
    private String body;
    private LocalDateTime createdAt;
}