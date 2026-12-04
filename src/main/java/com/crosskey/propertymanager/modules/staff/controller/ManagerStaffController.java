package com.crosskey.propertymanager.modules.staff.controller;

import com.crosskey.propertymanager.modules.staff.dto.StaffResponse;
import com.crosskey.propertymanager.modules.staff.service.StaffService;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Manager-scoped staff directory. Managers only see receptionists assigned to
 * the malls they manage; owners keep the full team under /api/owner/staff.
 */
@RestController
@RequestMapping("/api/manager/staff")
@RequiredArgsConstructor
public class ManagerStaffController {

    private final StaffService staffService;

    @GetMapping
    @PreAuthorize("hasRole('MANAGER')")
    public ResponseEntity<ApiResponse<List<StaffResponse>>> list(Authentication auth) {
        UUID managerId = (UUID) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.success(
                "Staff list",
                staffService.listReceptionistsForManager(managerId)
        ));
    }
}
