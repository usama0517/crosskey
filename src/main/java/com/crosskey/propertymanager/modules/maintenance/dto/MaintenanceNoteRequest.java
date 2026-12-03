package com.crosskey.propertymanager.modules.maintenance.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class MaintenanceNoteRequest {

    @Size(max = 500, message = "Notes must be under 500 characters")
    private String notes;
}
