package com.crosskey.propertymanager.modules.tenant.dto;

import lombok.Builder;
import lombok.Data;
import java.util.UUID;

@Data @Builder
public class TenantSummary {
    private UUID id;
    private String fullName;
    private String phone;
    private String email;
}