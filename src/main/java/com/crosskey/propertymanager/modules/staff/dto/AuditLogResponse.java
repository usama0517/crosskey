package com.crosskey.propertymanager.modules.staff.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class AuditLogResponse {
    private UUID id;
    private UUID actorId;
    private String actorName;
    private String action;
    private String targetType;
    private UUID targetId;
    private String oldValue;
    private String newValue;
    private LocalDateTime timestamp;
}