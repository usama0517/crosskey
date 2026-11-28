package com.crosskey.propertymanager.modules.superadmin.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
public class OwnerDetailResponse {
    private UUID id;
    private String email;
    private String phone;
    private String fullName;
    private String authProvider;
    private boolean isActive;
    private boolean isVerified;
    private LocalDateTime createdAt;
    private List<MallSummary> malls;
    private List<StaffSummary> staff;

    @Data
    @Builder
    public static class MallSummary {
        private UUID id;
        private String name;
        private String address;
        private long roomCount;
        private long occupiedRooms;
    }

    @Data
    @Builder
    public static class StaffSummary {
        private UUID id;
        private String email;
        private String fullName;
        private String role;
        private boolean isActive;
    }
}