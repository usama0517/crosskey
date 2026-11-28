package com.crosskey.propertymanager.modules.superadmin.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ToggleOwnerStatusRequest {

    @NotNull(message = "active flag is required")
    private Boolean active;
}