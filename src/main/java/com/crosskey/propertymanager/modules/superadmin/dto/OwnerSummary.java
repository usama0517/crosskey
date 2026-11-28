package com.crosskey.propertymanager.modules.superadmin.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class OwnerSummary {
    private UUID id;
    private String email;
    private String phone;
    private String fullName;
    private boolean isActive;
    private boolean isVerified;
    private long mallCount;
    private long staffCount;
    private LocalDateTime createdAt;
}