package com.crosskey.propertymanager.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {

    @Email(message = "Invalid email format")
    private String email;   // ← no @NotBlank; conditional validation in service

    @NotBlank
    @Size(min = 8, max = 100, message = "Password must be 8-100 characters")
    private String password;

    private String fullName;
    private String phone;

    @NotBlank(message = "Role is required")
    private String role;   // OWNER or TENANT
}