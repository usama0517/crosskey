package com.crosskey.propertymanager.modules.tenant.controller;

import com.crosskey.propertymanager.modules.tenant.dto.*;
import com.crosskey.propertymanager.modules.tenant.service.TenantService;
import com.crosskey.propertymanager.shared.security.JwtTokenProvider;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TenantController {

    private final TenantService tenantService;
    private final JwtTokenProvider tokenProvider;

    private UUID currentUserId(Authentication auth) {
        return (UUID) auth.getPrincipal();
    }

    // ─────────────── FR-009 — Search tenants ───────────────
    @GetMapping("/malls/{mallId}/tenants/search")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<SearchTenantResponse>> searchTenants(
            @PathVariable UUID mallId,
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String name) {
        SearchTenantResponse result = tenantService.searchTenants(phone, name);
        return ResponseEntity.ok(ApiResponse.success("Tenants found", result));
    }

    // ─────────────── FR-010 — Link tenant to room ───────────────
    @PostMapping("/malls/{mallId}/tenants/link")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<LeaseResponse>> linkTenant(
            Authentication auth,
            @PathVariable UUID mallId,
            @Valid @RequestBody LinkTenantRequest request) {
        LeaseResponse lease = tenantService.linkTenantToRoom(
                mallId, currentUserId(auth), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Tenant linked successfully", lease));
    }

    // ─────────────── FR-011 — Leases for a mall ───────────────
    @GetMapping("/malls/{mallId}/leases")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<List<LeaseResponse>>> listLeases(
            @PathVariable UUID mallId,
            @RequestParam(defaultValue = "false") boolean activeOnly) {
        List<LeaseResponse> leases = tenantService.listLeasesForMall(mallId, activeOnly);
        return ResponseEntity.ok(ApiResponse.success("Leases retrieved", leases));
    }

    @GetMapping("/malls/{mallId}/leases/{leaseId}")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<LeaseResponse>> getLease(
            @PathVariable UUID mallId,
            @PathVariable UUID leaseId) {
        LeaseResponse lease = tenantService.getLease(leaseId);
        return ResponseEntity.ok(ApiResponse.success("Lease retrieved", lease));
    }

    @PutMapping("/malls/{mallId}/leases/{leaseId}")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<LeaseResponse>> updateLease(
            @PathVariable UUID mallId,
            @PathVariable UUID leaseId,
            @Valid @RequestBody UpdateLeaseRequest request) {
        LeaseResponse lease = tenantService.updateLease(leaseId, request);
        return ResponseEntity.ok(ApiResponse.success("Lease updated", lease));
    }

    @PostMapping("/malls/{mallId}/leases/{leaseId}/terminate")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<LeaseResponse>> terminateLease(
            Authentication auth,
            @PathVariable UUID mallId,
            @PathVariable UUID leaseId) {
        LeaseResponse lease = tenantService.terminateLease(leaseId, currentUserId(auth));
        return ResponseEntity.ok(ApiResponse.success("Lease terminated", lease));
    }

    // ─────────────── Tenant's own lease ───────────────
    @GetMapping("/tenants/me/lease")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<LeaseResponse>> getMyCurrentLease(Authentication auth) {
        LeaseResponse lease = tenantService.getMyCurrentLease(currentUserId(auth));
        return ResponseEntity.ok(ApiResponse.success("Current lease", lease));
    }

    @GetMapping("/tenants/me/leases")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<List<LeaseResponse>>> getMyLeaseHistory(Authentication auth) {
        List<LeaseResponse> leases = tenantService.getMyLeaseHistory(currentUserId(auth));
        return ResponseEntity.ok(ApiResponse.success("Lease history", leases));
    }

    @GetMapping("/owner/leases")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<LeaseResponse>>> getAllOwnerLeases(
            Authentication auth,
            @RequestParam(required = false) UUID mallId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        UUID ownerId = (UUID) auth.getPrincipal();
        List<LeaseResponse> leases = tenantService.getOwnerLeases(
                ownerId, mallId, status, tenantId, page, size);
        return ResponseEntity.ok(ApiResponse.success("Owner leases", leases));
    }

    @GetMapping("/owner/tenants")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<TenantSummary>>> getAllOwnerTenants(
            Authentication auth,
            @RequestParam(required = false) UUID mallId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        UUID ownerId = (UUID) auth.getPrincipal();
        List<TenantSummary> tenants = tenantService.getOwnerTenants(ownerId, mallId, page, size);
        return ResponseEntity.ok(ApiResponse.success("Owner tenants", tenants));
    }
}