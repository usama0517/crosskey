package com.crosskey.propertymanager.modules.maintenance.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class MaintenanceRequestResponse {
    private UUID id;
    private UUID mallId;
    private String mallName;
    private UUID roomId;
    private String roomNumber;
    private UUID leaseId;
    private UUID tenantId;
    private String tenantName;
    private String tenantPhone;
    private String title;
    private String description;
    private String status;
    private UUID acknowledgedBy;
    private String acknowledgedByName;
    private LocalDateTime acknowledgedAt;
    private String acknowledgmentNotes;
    private UUID closedBy;
    private String closedByName;
    private LocalDateTime closedAt;
    private String closingNotes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
