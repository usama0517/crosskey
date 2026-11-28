package com.crosskey.propertymanager.modules.superadmin.controller;

import com.crosskey.propertymanager.modules.superadmin.dto.*;
import com.crosskey.propertymanager.modules.superadmin.service.SuperAdminService;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequiredArgsConstructor
public class SuperAdminModuleController {

    private final SuperAdminService superAdminService;

    // ─── FR-029 — Platform stats ───
    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<PlatformStatsResponse>> getPlatformStats() {
        return ResponseEntity.ok(ApiResponse.success("Platform stats",
                superAdminService.getPlatformStats()));
    }

    // ─── FR-028 — List owners ───
    @GetMapping("/owners")
    public ResponseEntity<ApiResponse<List<OwnerSummary>>> listOwners(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success("Owners",
                superAdminService.listOwners(status, page, size)));
    }

    // ─── FR-028 — Owner detail ───
    @GetMapping("/owners/{ownerId}")
    public ResponseEntity<ApiResponse<OwnerDetailResponse>> getOwner(@PathVariable UUID ownerId) {
        return ResponseEntity.ok(ApiResponse.success("Owner",
                superAdminService.getOwnerDetails(ownerId)));
    }

    // ─── FR-028 — Suspend/activate ───
    @PutMapping("/owners/{ownerId}/status")
    public ResponseEntity<ApiResponse<OwnerSummary>> toggleStatus(
            @PathVariable UUID ownerId,
            @Valid @RequestBody ToggleOwnerStatusRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Status updated",
                superAdminService.toggleOwnerStatus(ownerId, request.getActive())));
    }

    // ─── FR-030 — System config ───
    @GetMapping("/config")
    public ResponseEntity<ApiResponse<SystemConfigResponse>> getConfig() {
        return ResponseEntity.ok(ApiResponse.success("System config",
                superAdminService.getSystemConfig()));
    }
}