package com.crosskey.propertymanager.modules.auth.oauth;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class GoogleUserInfo {
    private String sub;              // Google's unique user ID
    private String email;
    private boolean emailVerified;
    private String name;
    private String pictureUrl;
}