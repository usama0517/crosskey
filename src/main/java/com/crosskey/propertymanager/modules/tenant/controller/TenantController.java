package com.crosskey.propertymanager.modules.tenant.controller;



import com.crosskey.propertymanager.modules.tenant.service.TenantService;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TenantController {

    private final TenantService tenantService;

    // Tenant search
    @GetMapping("/malls/{mallId}/tenants/search")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<String>> searchTenants(
            @PathVariable String mallId,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String name) {
        return ResponseEntity.ok(ApiResponse.success("Tenant search endpoint ready for mall: " + mallId));
    }

    // Link tenant to room
    @PostMapping("/malls/{mallId}/tenants/link")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<String>> linkTenant(
            @PathVariable String mallId,
            @RequestBody Map<String, Object> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tenant linking endpoint ready for mall: " + mallId));
    }

    // List tenants for a mall
    @GetMapping("/malls/{mallId}/tenants")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<String>> listTenants(@PathVariable String mallId) {
        return ResponseEntity.ok(ApiResponse.success("List tenants endpoint ready for mall: " + mallId));
    }

    // Lease management
    @GetMapping("/leases")
    public ResponseEntity<ApiResponse<String>> getUserLeases() {
        return ResponseEntity.ok(ApiResponse.success("User leases endpoint ready"));
    }

    @GetMapping("/leases/{leaseId}")
    public ResponseEntity<ApiResponse<String>> getLease(@PathVariable String leaseId) {
        return ResponseEntity.ok(ApiResponse.success("Get lease endpoint ready - ID: " + leaseId));
    }

    @PutMapping("/leases/{leaseId}")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public ResponseEntity<ApiResponse<String>> updateLease(
            @PathVariable String leaseId,
            @RequestBody Map<String, Object> request) {
        return ResponseEntity.ok(ApiResponse.success("Lease update endpoint ready - ID: " + leaseId));
    }

    @PostMapping("/leases/{leaseId}/terminate")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public ResponseEntity<ApiResponse<String>> terminateLease(@PathVariable String leaseId) {
        return ResponseEntity.ok(ApiResponse.success("Lease termination endpoint ready - ID: " + leaseId));
    }
}