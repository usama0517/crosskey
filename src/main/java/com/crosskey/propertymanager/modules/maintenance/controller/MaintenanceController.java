package com.crosskey.propertymanager.modules.maintenance.controller;

import com.crosskey.propertymanager.modules.maintenance.dto.CreateMaintenanceRequest;
import com.crosskey.propertymanager.modules.maintenance.dto.MaintenanceNoteRequest;
import com.crosskey.propertymanager.modules.maintenance.dto.MaintenanceRequestResponse;
import com.crosskey.propertymanager.modules.maintenance.entity.MaintenanceRequest;
import com.crosskey.propertymanager.modules.maintenance.service.MaintenanceRequestService;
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
public class MaintenanceController {

    private final MaintenanceRequestService maintenanceRequestService;

    private UUID currentUserId(Authentication auth) {
        return (UUID) auth.getPrincipal();
    }

    // Tenant submits for their own active lease
    @PostMapping("/leases/{leaseId}/maintenance-requests")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<MaintenanceRequestResponse>> submit(
            Authentication auth,
            @PathVariable UUID leaseId,
            @Valid @RequestBody CreateMaintenanceRequest request) {
        MaintenanceRequestResponse response = maintenanceRequestService.submit(
                leaseId, currentUserId(auth), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Maintenance request submitted", response));
    }

    // Tenant's own requests
    @GetMapping("/tenants/me/maintenance-requests")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<List<MaintenanceRequestResponse>>> myRequests(
            Authentication auth) {
        return ResponseEntity.ok(ApiResponse.success(
                "Maintenance requests",
                maintenanceRequestService.getTenantRequests(currentUserId(auth))
        ));
    }

    // Staff queue for one mall
    @GetMapping("/malls/{mallId}/maintenance-requests")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<List<MaintenanceRequestResponse>>> mallRequests(
            @PathVariable UUID mallId,
            @RequestParam(required = false) MaintenanceRequest.MaintenanceStatus status) {
        return ResponseEntity.ok(ApiResponse.success(
                "Maintenance requests",
                maintenanceRequestService.getMallRequests(mallId, status)
        ));
    }

    // Owner queue across owned malls
    @GetMapping("/owner/maintenance-requests")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<MaintenanceRequestResponse>>> ownerRequests(
            Authentication auth,
            @RequestParam(required = false) MaintenanceRequest.MaintenanceStatus status) {
        return ResponseEntity.ok(ApiResponse.success(
                "Maintenance requests",
                maintenanceRequestService.getOwnerRequests(currentUserId(auth), status)
        ));
    }

    @PutMapping("/malls/{mallId}/maintenance-requests/{requestId}/acknowledge")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<MaintenanceRequestResponse>> acknowledge(
            Authentication auth,
            @PathVariable UUID mallId,
            @PathVariable UUID requestId,
            @Valid @RequestBody(required = false) MaintenanceNoteRequest request) {
        String notes = request != null ? request.getNotes() : null;
        return ResponseEntity.ok(ApiResponse.success(
                "Maintenance request acknowledged",
                maintenanceRequestService.acknowledge(
                        mallId, requestId, currentUserId(auth), notes)
        ));
    }

    @PutMapping("/malls/{mallId}/maintenance-requests/{requestId}/close")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<MaintenanceRequestResponse>> close(
            Authentication auth,
            @PathVariable UUID mallId,
            @PathVariable UUID requestId,
            @Valid @RequestBody(required = false) MaintenanceNoteRequest request) {
        String notes = request != null ? request.getNotes() : null;
        return ResponseEntity.ok(ApiResponse.success(
                "Maintenance request closed",
                maintenanceRequestService.close(
                        mallId, requestId, currentUserId(auth), notes)
        ));
    }
}
