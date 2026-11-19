package com.crosskey.propertymanager.modules.property.dto;



import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MallResponse {
    private UUID id;
    private String name;
    private String address;
    private Double longitude;
    private Double latitude;
    private int totalFloors;
    private int totalRooms;
    private int occupiedRooms;
    private int vacantRooms;
    private LocalDateTime createdAt;
    private List<FloorResponse> floors;
}