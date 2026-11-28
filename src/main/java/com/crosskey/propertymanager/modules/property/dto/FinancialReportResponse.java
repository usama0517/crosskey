package com.crosskey.propertymanager.modules.property.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinancialReportResponse {
    private String mallName;
    private long totalRooms;
    private long occupiedRooms;
    private long vacantRooms;
    private long maintenanceRooms;
    private double occupancyRate;
}