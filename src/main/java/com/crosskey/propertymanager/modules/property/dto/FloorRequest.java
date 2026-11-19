package com.crosskey.propertymanager.modules.property.dto;



import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class FloorRequest {
    @NotBlank(message = "Floor name is required")
    private String name;

    private int orderIndex;
    private Double pricePerSqm;
}