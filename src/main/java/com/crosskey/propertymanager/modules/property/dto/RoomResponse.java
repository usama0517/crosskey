package com.crosskey.propertymanager.modules.property.dto;



import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomResponse {
    private UUID id;
    private String roomNumber;
    private Double areaSqm;
    private Double pricePerSqm;
    private Double basePrice;
    private String status;
    private String tenantName;
    private LocalDateTime createdAt;
}