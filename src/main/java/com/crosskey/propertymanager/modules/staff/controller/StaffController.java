package com.crosskey.propertymanager.modules.staff.controller;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.staff.dto.InviteStaffRequest;
import com.crosskey.propertymanager.modules.staff.dto.StaffResponse;
import com.crosskey.propertymanager.modules.staff.service.StaffService;
import com.crosskey.propertymanager.repository.MallAssignmentRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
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
@RequestMapping("/api/owner/staff")
@RequiredArgsConstructor
public class StaffController {

    private final StaffService staffService;
    private final UserRepository userRepository;
    private final MallAssignmentRepository mallAssignmentRepository;

    private User currentUser(Authentication auth) {
        UUID userId = (UUID) auth.getPrincipal();
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    // ─── Invite: OWNER or MANAGER ───
    @PostMapping
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public ResponseEntity<ApiResponse<StaffResponse>> invite(
            Authentication auth,
            @Valid @RequestBody InviteStaffRequest request) {
        User inviter = currentUser(auth);

        // Managers can only invite RECEPTIONISTS
        if (inviter.getRole() == Role.MANAGER) {
            if (!"RECEPTIONIST".equalsIgnoreCase(request.getRole())) {
                throw new BadRequestException("Managers can only invite Receptionists");
            }
            for (UUID mallId : request.getMallIds()) {
                if (!mallAssignmentRepository.existsByUserIdAndMallId(inviter.getId(), mallId)) {
                    throw new BadRequestException("You are not assigned to mall: " + mallId);
                }
            }
        }

        // Determine the Owner ID this staff will belong to
        UUID ownerId = (inviter.getRole() == Role.OWNER)
                ? inviter.getId()
                : inviter.getOwnerId();

        if (ownerId == null) {
            throw new BadRequestException("Manager has no assigned owner");
        }

        StaffResponse response = staffService.inviteStaff(ownerId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Staff invited", response));
    }

    // ─── List: OWNER only ───
    @GetMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<StaffResponse>>> list(Authentication auth) {
        User owner = currentUser(auth);
        return ResponseEntity.ok(ApiResponse.success("Staff list",
                staffService.listStaff(owner.getId())));
    }

    // ─── Remove: OWNER only ───
    @DeleteMapping("/{staffId}")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<Void>> remove(
            Authentication auth,
            @PathVariable UUID staffId) {
        User owner = currentUser(auth);
        staffService.removeStaff(staffId, owner.getId());
        return ResponseEntity.ok(ApiResponse.success("Staff removed"));
    }
}