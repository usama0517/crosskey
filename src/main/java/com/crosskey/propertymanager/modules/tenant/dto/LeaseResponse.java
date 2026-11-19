package com.crosskey.propertymanager.modules.tenant.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data @Builder
public class LeaseResponse {
    private UUID id;
    private UUID tenantId;
    private String tenantName;
    private String tenantPhone;
    private UUID roomId;
    private String roomNumber;
    private String floorName;
    private UUID mallId;
    private String mallName;
    private LocalDate startDate;
    private LocalDate endDate;
    private Double monthlyRent;
    private int rentDueDay;
    private boolean isActive;
    private LocalDateTime createdAt;
}