package com.crosskey.propertymanager.modules.property.dto;


import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class RoomRequest {
    @NotBlank(message = "Room number is required")
    private String roomNumber;

    @NotNull(message = "Area is required")
    @Positive(message = "Area must be positive")
    private Double areaSqm;



    private Double basePrice; // Optional - if provided, overrides calculation
}