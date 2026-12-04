package com.crosskey.propertymanager.modules.maintenance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateMaintenanceRequest {

    @NotBlank(message = "Title is required")
    @Size(max = 200, message = "Title must be under 200 characters")
    private String title;

    @NotBlank(message = "Describe the issue")
    @Size(max = 2000, message = "Description must be under 2000 characters")
    private String description;
}
