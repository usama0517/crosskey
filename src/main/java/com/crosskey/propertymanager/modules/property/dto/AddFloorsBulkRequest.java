package com.crosskey.propertymanager.modules.property.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class AddFloorsBulkRequest {

    /** Option A: auto-generate N floors. */
    @Min(value = 1, message = "Must add at least 1 floor")
    @Max(value = 100, message = "Cannot add more than 100 floors at once")
    private Integer numberOfFloors;

    /** Prefix for auto-generated names. Defaults to "Floor". */
    @Size(max = 50)
    private String namingPrefix;

    /** Starting order index. If null, uses (current max order index + 1). */
    private Integer startOrderIndex;

    /** Option B: explicit names. Overrides numberOfFloors if provided. */
    @Size(max = 100, message = "Cannot add more than 100 named floors at once")
    private List<String> floorNames;

    /** Optional: default price per sqm for the new floors. */
    private Double pricePerSqm;
}