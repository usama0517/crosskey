package com.crosskey.propertymanager.modules.auth.dto;



import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class VerifyPhoneRequest {
    @NotBlank
    private String phone;

    @NotBlank
    private String code;
}