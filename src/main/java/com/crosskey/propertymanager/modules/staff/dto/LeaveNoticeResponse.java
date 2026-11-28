package com.crosskey.propertymanager.modules.staff.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class LeaveNoticeResponse {
    private UUID id;
    private UUID leaseId;
    private UUID tenantId;
    private String tenantName;
    private String tenantPhone;
    private UUID roomId;
    private String roomNumber;
    private UUID mallId;
    private String mallName;
    private LocalDate noticeDate;
    private LocalDate intendedLeaveDate;
    private String reason;
    private String status;
    private UUID acknowledgedBy;
    private String acknowledgedByName;
    private LocalDateTime acknowledgedAt;
    private String acknowledgmentNotes;
    private LocalDateTime createdAt;
}