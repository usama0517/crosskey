package com.crosskey.propertymanager.modules.tenant.dto;

import lombok.Builder;
import lombok.Data;
import java.util.List;

@Data @Builder
public class SearchTenantResponse {
    private List<TenantSummary> tenants;
    private int count;
}