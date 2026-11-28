package com.crosskey.propertymanager.modules.staff.controller;

import com.crosskey.propertymanager.modules.staff.dto.*;
import com.crosskey.propertymanager.modules.staff.entity.LeaveNotice;
import com.crosskey.propertymanager.modules.staff.service.LeaveNoticeService;
import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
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
public class LeaveNoticeController {

    private final LeaveNoticeService leaveNoticeService;

    // ─── Tenant: submit leave notice ───
    @PostMapping("/leases/{leaseId}/leave-notice")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<LeaveNoticeResponse>> submit(
            Authentication auth,
            @PathVariable UUID leaseId,
            @Valid @RequestBody SubmitLeaveNoticeRequest request) {
        UUID tenantId = (UUID) auth.getPrincipal();
        LeaveNoticeResponse response = leaveNoticeService.submitLeaveNotice(leaseId, tenantId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Leave notice submitted", response));
    }

    // ─── Tenant: own notices ───
    @GetMapping("/tenants/me/leave-notices")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<List<LeaveNoticeResponse>>> getMyNotices(Authentication auth) {
        UUID tenantId = (UUID) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.success("Your leave notices",
                leaveNoticeService.getTenantNotices(tenantId)));
    }

    // ─── Staff: list mall notices ───
    @GetMapping("/malls/{mallId}/leave-notices")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<List<LeaveNoticeResponse>>> getMallNotices(
            @PathVariable UUID mallId,
            @RequestParam(required = false) LeaveNotice.LeaveStatus status) {
        return ResponseEntity.ok(ApiResponse.success("Leave notices",
                leaveNoticeService.getMallNotices(mallId, status)));
    }

    // ─── Staff: acknowledge ───
    @PutMapping("/malls/{mallId}/leave-notices/{noticeId}/acknowledge")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<LeaveNoticeResponse>> acknowledge(
            Authentication auth,
            @PathVariable UUID mallId,
            @PathVariable UUID noticeId,
            @RequestBody(required = false) AcknowledgeLeaveNoticeRequest request) {
        UUID staffId = (UUID) auth.getPrincipal();
        LeaveNoticeResponse response = leaveNoticeService.acknowledge(noticeId, staffId, request);
        return ResponseEntity.ok(ApiResponse.success("Leave notice acknowledged", response));
    }
    @GetMapping("/owner/leave-notices")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<LeaveNoticeResponse>>> getAllOwnerLeaveNotices(
            Authentication auth,
            @RequestParam(required = false) UUID mallId,
            @RequestParam(required = false) LeaveNotice.LeaveStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        UUID ownerId = (UUID) auth.getPrincipal();
        List<LeaveNoticeResponse> notices = leaveNoticeService.getOwnerLeaveNotices(
                ownerId, mallId, status, page, size);
        return ResponseEntity.ok(ApiResponse.success("Owner leave notices", notices));
    }
}