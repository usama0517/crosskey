package com.crosskey.propertymanager.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class CompleteGoogleRegistrationRequest {

    @NotBlank
    private String registrationToken;

    @NotBlank
    @Pattern(regexp = "OWNER|TENANT", message = "Role must be OWNER or TENANT")
    private String role;

    /** Only required if role = TENANT (phone is mandatory for tenants). */
    private String phone;
}