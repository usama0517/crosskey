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
public class FloorResponse {
    private UUID id;
    private String name;
    private int orderIndex;
    private int totalRooms;
    private int occupiedRooms;
    private LocalDateTime createdAt;
    private List<RoomResponse> rooms;
}