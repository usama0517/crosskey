package com.crosskey.propertymanager.modules.superadmin.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class PlatformStatsResponse {
    private long totalOwners;
    private long activeOwners;
    private long suspendedOwners;
    private long totalMalls;
    private long totalRooms;
    private long totalTenants;
    private long totalStaff;
    private long activeLeases;
    private BigDecimal totalVerifiedRevenue;
    private BigDecimal totalPendingRevenue;
    private long totalPaymentsVerified;
    private long totalPaymentsPending;
}