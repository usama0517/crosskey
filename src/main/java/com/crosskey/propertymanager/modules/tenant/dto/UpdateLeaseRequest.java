package com.crosskey.propertymanager.modules.tenant.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class UpdateLeaseRequest {
    @Positive(message = "Monthly rent must be positive")
    private Double monthlyRent;

    @Min(value = 1, message = "Rent due day must be between 1 and 28")
    @Max(value = 28, message = "Rent due day must be between 1 and 28")
    private Integer rentDueDay;
}