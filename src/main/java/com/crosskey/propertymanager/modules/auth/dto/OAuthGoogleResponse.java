package com.crosskey.propertymanager.modules.auth.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class OAuthGoogleResponse {

    /** LOGIN — user exists, tokens are populated. */
    /** REGISTRATION_REQUIRED — user is new, frontend must prompt for role. */
    private String status;

    // Populated when status = LOGIN
    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private Long expiresIn;
    private UserDto user;

    // Populated when status = REGISTRATION_REQUIRED
    private String registrationToken;
    private String email;
    private String fullName;
    private List<String> availableRoles;

    @Data
    @Builder
    public static class UserDto {
        private String id;
        private String email;
        private String phone;
        private String fullName;
        private String role;
    }
}