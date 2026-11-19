package com.crosskey.propertymanager.modules.property.dto;


import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MallRequest {
    @NotBlank(message = "Mall name is required")
    private String name;

    @NotBlank(message = "Address is required")
    private String address;

    private Double longitude;
    private Double latitude;
    private Double defaultPricePerSqm;

    @Min(value = 0, message = "Number of floors cannot be negative")
    private Integer numberOfFloors;  // Optional - auto-creates floors if provided
}