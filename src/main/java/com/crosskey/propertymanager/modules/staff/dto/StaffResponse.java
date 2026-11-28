package com.crosskey.propertymanager.modules.staff.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class StaffResponse {
    private UUID id;
    private String email;
    private String fullName;
    private String role;
    private boolean isVerified;
    private boolean isActive;
    private String authProvider;
    private UUID ownerId;
    private List<MallSummary> assignedMalls;
    private LocalDateTime createdAt;

    @Data
    @Builder
    public static class MallSummary {
        private UUID id;
        private String name;
    }
}