package com.crosskey.propertymanager.modules.staff.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.List;
import java.util.UUID;

@Data
public class InviteStaffRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    private String fullName;

    @NotBlank(message = "Role is required")
    @Pattern(regexp = "MANAGER|RECEPTIONIST",
            message = "Role must be MANAGER or RECEPTIONIST")
    private String role;

    @NotEmpty(message = "At least one mall must be assigned")
    private List<UUID> mallIds;
}