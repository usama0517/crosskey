package com.crosskey.propertymanager.modules.staff.controller;

import com.crosskey.propertymanager.modules.staff.dto.AuditLogResponse;
import com.crosskey.propertymanager.modules.staff.service.AuditLogService;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/audit-logs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('OWNER')")
public class AuditLogController {

    private final AuditLogService auditLogService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> list(
            Authentication auth,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate) {
        UUID ownerId = (UUID) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.success("Audit logs",
                auditLogService.getAuditLogsForOwner(ownerId, startDate, endDate)));
    }
}