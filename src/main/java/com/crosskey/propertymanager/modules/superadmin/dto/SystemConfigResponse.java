package com.crosskey.propertymanager.modules.superadmin.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class SystemConfigResponse {
    private String billingTimezone;
    private int reminderDaysBeforeDue;
    private boolean emailEnabled;
    private String mailFromAddress;
    private boolean smsEnabled;
    private int maxReceiptSizeBytes;
    private String allowedMimeTypes;
    private int loginRateLimitAttempts;
    private int loginRateLimitWindowSeconds;
    private int accessTokenExpiryMs;
    private int refreshTokenExpiryMs;
}