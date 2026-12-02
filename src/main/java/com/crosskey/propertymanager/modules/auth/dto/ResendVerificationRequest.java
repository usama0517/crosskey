package com.crosskey.propertymanager.modules.auth.dto;

import lombok.Data;

/**
 * Either email or phone must be provided (not both required).
 * Backend determines which channel(s) the user has.
 */
@Data
public class ResendVerificationRequest {

    private String email;
    private String phone;
}