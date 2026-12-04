package com.crosskey.propertymanager.modules.staff.service;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.auth.service.EmailService;
import com.crosskey.propertymanager.modules.property.entity.Mall;
import com.crosskey.propertymanager.modules.staff.dto.InviteStaffRequest;
import com.crosskey.propertymanager.modules.staff.dto.StaffResponse;
import com.crosskey.propertymanager.modules.staff.entity.AuditLog;
import com.crosskey.propertymanager.modules.staff.entity.MallAssignment;
import com.crosskey.propertymanager.repository.*;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import com.crosskey.propertymanager.shared.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class StaffService {

    private final UserRepository userRepository;
    private final MallRepository mallRepository;
    private final MallAssignmentRepository mallAssignmentRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final JwtTokenProvider tokenProvider;

    // ──────────────────────────────────────────────
    // FR-023 — Owner invites staff
    // ──────────────────────────────────────────────
    @Transactional
    public StaffResponse inviteStaff(UUID ownerId, InviteStaffRequest request) {
        Role role = Role.valueOf(request.getRole().toUpperCase());
        if (role != Role.MANAGER && role != Role.RECEPTIONIST) {
            throw new BadRequestException("Role must be MANAGER or RECEPTIONIST");
        }

        // Receptionist → exactly one mall
        if (role == Role.RECEPTIONIST && request.getMallIds().size() != 1) {
            throw new BadRequestException("Receptionist must be assigned to exactly one mall");
        }

        // All malls must belong to this Owner
        List<Mall> malls = new ArrayList<>();
        for (UUID mallId : request.getMallIds()) {
            Mall mall = mallRepository.findById(mallId)
                    .orElseThrow(() -> new ResourceNotFoundException("Mall not found: " + mallId));
            if (!mall.getOwnerId().equals(ownerId)) {
                throw new BadRequestException("You do not own mall: " + mallId);
            }
            malls.add(mall);
        }

        // Email not taken
        if (userRepository.findByEmail(request.getEmail()).isPresent()) {
            throw new BadRequestException("Email is already registered");
        }

        // Create invited user (not verified, no password yet)
        User staff = User.builder()
                .email(request.getEmail())
                .fullName(request.getFullName())
                .role(role)
                .ownerId(ownerId)
                .passwordHash(null)      // set later via invitation link
                .isVerified(false)
                .isActive(true)
                .build();
        staff = userRepository.save(staff);

        // Create mall assignments
        for (Mall mall : malls) {
            mallAssignmentRepository.save(MallAssignment.builder()
                    .userId(staff.getId())
                    .mallId(mall.getId())
                    .build());
        }

        // Audit
        auditLogRepository.save(AuditLog.builder()
                .actorId(ownerId)
                .action("STAFF_INVITED")
                .targetType("USER")
                .targetId(staff.getId())
                .newValue("role=" + role + ", malls=" + request.getMallIds())
                .build());

        // Send invitation email (with a set-password token)
        // NEW
        String invitationToken = tokenProvider.generateStaffInvitationToken(staff.getEmail());
        emailService.sendStaffInvitationEmail(
                staff.getEmail(),
                staff.getFullName() != null ? staff.getFullName() : staff.getEmail(),
                role.name(),
                invitationToken
        );

        log.info("Staff invited: {} by owner {} (role={}, malls={})",
                staff.getEmail(), ownerId, role, request.getMallIds());

        return toResponse(staff);
    }

    // ──────────────────────────────────────────────
    // List staff under current owner
    // ──────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<StaffResponse> listStaff(UUID ownerId) {
        List<User> staff = userRepository.findByOwnerId(ownerId);
        return staff.stream().map(this::toResponse).toList();
    }

    // ──────────────────────────────────────────────
    // Manager directory: receptionists in the manager's malls
    // ──────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<StaffResponse> listReceptionistsForManager(UUID managerId) {
        User manager = userRepository.findById(managerId)
                .orElseThrow(() -> new ResourceNotFoundException("Manager not found"));

        if (manager.getOwnerId() == null) {
            return List.of();
        }

        Set<UUID> managedMallIds = mallAssignmentRepository.findByUserId(managerId)
                .stream()
                .map(MallAssignment::getMallId)
                .collect(Collectors.toSet());

        if (managedMallIds.isEmpty()) {
            return List.of();
        }

        return userRepository.findByOwnerId(manager.getOwnerId())
                .stream()
                .filter(user -> user.getRole() == Role.RECEPTIONIST)
                .filter(user -> mallAssignmentRepository.findByUserId(user.getId())
                        .stream()
                        .anyMatch(assignment -> managedMallIds.contains(assignment.getMallId())))
                .map(this::toResponse)
                .toList();
    }

    // ──────────────────────────────────────────────
    // FR-024 — Remove staff
    // ──────────────────────────────────────────────
    @Transactional
    public void removeStaff(UUID staffId, UUID ownerId) {
        User staff = userRepository.findById(staffId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found"));

        if (staff.getId().equals(ownerId)) {
            throw new BadRequestException("You cannot remove yourself");
        }
        if (staff.getOwnerId() == null || !staff.getOwnerId().equals(ownerId)) {
            throw new BadRequestException("This staff member does not belong to you");
        }

        // Revoke all mall assignments
        List<MallAssignment> assignments = mallAssignmentRepository.findByUserId(staffId);
        for (MallAssignment a : assignments) {
            mallAssignmentRepository.deleteByUserIdAndMallId(staffId, a.getMallId());
        }

        // Deactivate user (soft delete — preserves audit trail)
        staff.setActive(false);
        userRepository.save(staff);

        // Audit
        auditLogRepository.save(AuditLog.builder()
                .actorId(ownerId)
                .action("STAFF_REMOVED")
                .targetType("USER")
                .targetId(staffId)
                .build());

        log.info("Staff removed: {} by owner {}", staffId, ownerId);
    }

    // ──────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────
    private String generateInvitationToken(User user) {
        // Simple: encode user id + timestamp + random. In production use JwtTokenProvider.generateRegistrationToken
        return user.getId().toString();  // TODO: replace with JWT token in Phase 8
    }

    private StaffResponse toResponse(User staff) {
        List<MallAssignment> assignments = mallAssignmentRepository.findByUserId(staff.getId());
        List<StaffResponse.MallSummary> malls = new ArrayList<>();
        for (MallAssignment a : assignments) {
            mallRepository.findById(a.getMallId()).ifPresent(m ->
                    malls.add(StaffResponse.MallSummary.builder()
                            .id(m.getId())
                            .name(m.getName())
                            .build()));
        }

        return StaffResponse.builder()
                .id(staff.getId())
                .email(staff.getEmail())
                .fullName(staff.getFullName())
                .role(staff.getRole().name())
                .isVerified(staff.isVerified())
                .isActive(staff.isActive())
                .authProvider(staff.getAuthProvider())
                .ownerId(staff.getOwnerId())
                .assignedMalls(malls)
                .createdAt(staff.getCreatedAt())
                .build();
    }
}