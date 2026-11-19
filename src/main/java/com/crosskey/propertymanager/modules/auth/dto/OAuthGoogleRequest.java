package com.crosskey.propertymanager.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class OAuthGoogleRequest {

    @NotBlank(message = "Google authorization code is required")
    private String code;

    /** The redirect_uri used in the initial Google auth URL — must match exactly. */
    @NotBlank(message = "redirectUri is required")
    private String redirectUri;

    /** Optional but recommended: CSRF state from the frontend. */
    private String state;
}