package com.crosskey.propertymanager.modules.staff.controller;



import com.crosskey.propertymanager.modules.staff.service.StaffService;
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
public class StaffController {

    private final StaffService staffService;

    // Invite staff (Owner only)
    @PostMapping("/owner/staff")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<String>> inviteStaff(@RequestBody Map<String, Object> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Staff invitation endpoint ready"));
    }

    // List staff
    @GetMapping("/owner/staff")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<String>> listStaff() {
        return ResponseEntity.ok(ApiResponse.success("Staff list endpoint ready"));
    }

    // Remove staff
    @DeleteMapping("/owner/staff/{staffId}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<String>> removeStaff(@PathVariable String staffId) {
        return ResponseEntity.ok(ApiResponse.success("Staff removal endpoint ready - ID: " + staffId));
    }

    // Submit leave notice (Tenant)
    @PostMapping("/leases/{leaseId}/leave-notice")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<String>> submitLeaveNotice(
            @PathVariable String leaseId,
            @RequestBody Map<String, Object> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Leave notice submission endpoint ready for lease: " + leaseId));
    }

    // List leave notices for mall (Staff)
    @GetMapping("/malls/{mallId}/leave-notices")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<String>> getLeaveNotices(@PathVariable String mallId) {
        return ResponseEntity.ok(ApiResponse.success("Leave notices list endpoint ready for mall: " + mallId));
    }

    // Acknowledge leave notice
    @PutMapping("/leave-notices/{noticeId}/acknowledge")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<String>> acknowledgeLeaveNotice(
            @PathVariable String noticeId,
            @RequestBody Map<String, String> request) {
        return ResponseEntity.ok(ApiResponse.success("Leave notice acknowledgment endpoint ready - ID: " + noticeId));
    }

    // Get audit logs
    @GetMapping("/owner/audit-logs")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<String>> getAuditLogs(
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return ResponseEntity.ok(ApiResponse.success("Audit logs endpoint ready"));
    }
}
