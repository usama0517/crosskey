package com.crosskey.propertymanager.modules.tenant.service;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.property.entity.Room.RoomStatus;
import com.crosskey.propertymanager.modules.property.entity.Floor;
import com.crosskey.propertymanager.modules.property.entity.Room;
import com.crosskey.propertymanager.modules.staff.entity.AuditLog;
import com.crosskey.propertymanager.modules.tenant.dto.*;
import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import com.crosskey.propertymanager.repository.*;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import com.crosskey.propertymanager.modules.property.entity.Mall;

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantService {

    private final UserRepository userRepository;
    private final LeaseRepository leaseRepository;
    private final RoomRepository roomRepository;
    private final FloorRepository floorRepository;
    private final MallRepository mallRepository;
    private final AuditLogRepository auditLogRepository;

    // ────────────────────────────────────────────────────────────
    // FR-009 — Search tenant by phone or name
    // ────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public SearchTenantResponse searchTenants(String phone, String name) {
        if ((phone == null || phone.isBlank()) && (name == null || name.isBlank())) {
            throw new BadRequestException("Provide either phone or name to search");
        }

        List<User> matches;

        // If only phone → search by phone
        if ((phone != null && !phone.isBlank()) && (name == null || name.isBlank())) {
            matches = userRepository.findByPhoneContainingIgnoreCase(phone.trim());
        }
        // If only name → search by name
        else if ((name != null && !name.isBlank()) && (phone == null || phone.isBlank())) {
            matches = userRepository.findByFullNameContainingIgnoreCase(name.trim());
        }
        // Both → combined search
        else {
            matches = userRepository.findByPhoneContainingIgnoreCaseOrFullNameContainingIgnoreCase(
                    phone.trim(), name.trim());
        }

        // Filter TENANT role only
        List<TenantSummary> summaries = matches.stream()
                .filter(u -> u.getRole() == Role.TENANT)
                .limit(20)
                .map(u -> TenantSummary.builder()
                        .id(u.getId())
                        .fullName(u.getFullName())
                        .phone(u.getPhone())
                        .email(u.getEmail())
                        .build())
                .toList();

        return SearchTenantResponse.builder()
                .tenants(summaries)
                .count(summaries.size())
                .build();
    }

    // ────────────────────────────────────────────────────────────
    // FR-010 — Link tenant to room (create lease)
    // ────────────────────────────────────────────────────────────
    @Transactional
    public LeaseResponse linkTenantToRoom(UUID mallId, UUID actorId, LinkTenantRequest request) {
        // 1. Validate room belongs to this mall
        Room room = roomRepository.findByIdAndMallId(request.getRoomId(), mallId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found in this mall"));

        // 2. Room must be AVAILABLE (NFR-025)
        if (room.getStatus() != RoomStatus.AVAILABLE) {
            throw new BadRequestException(
                    "Room is not available. Current status: " + room.getStatus());
        }

        // 3. Room must not already have an active lease
        if (leaseRepository.existsByRoomIdAndIsActiveTrue(room.getId())) {
            throw new BadRequestException("Room already has an active lease");
        }

        // 4. Tenant must exist and have role TENANT
        User tenant = userRepository.findById(request.getTenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found"));

        if (tenant.getRole() != Role.TENANT) {
            throw new BadRequestException("User is not a tenant");
        }

        // 5. Start date must be today or future
        if (request.getStartDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("Lease start date cannot be in the past");
        }

        // 6. Create the lease
        Lease lease = Lease.builder()
                .tenantId(tenant.getId())
                .roomId(room.getId())
                .startDate(request.getStartDate())
                .monthlyRent(request.getMonthlyRent())
                .rentDueDay(request.getRentDueDay())
                .isActive(true)
                .build();
        lease = leaseRepository.save(lease);

        // 7. Flip room status to OCCUPIED
        room.setStatus(RoomStatus.OCCUPIED);
        roomRepository.save(room);

        String mallName = mallRepository.findById(mallId)
                .map(Mall::getName).orElse("the property");
        String tenantLabel = tenant.getFullName() != null
                ? tenant.getFullName() : tenant.getEmail();
        audit(actorId, "TENANT_LINKED", lease.getId(), null,
                tenantLabel + " → " + mallName + " " + room.getRoomNumber());

        // 8. In-app notification to tenant (email/SMS in Phase 5)
        log.info("📧 [NOTIFY] Lease created for tenant={} room={} rent={}",
                tenant.getId(), room.getRoomNumber(), lease.getMonthlyRent());

        log.info("Lease created: {} for tenant {} in room {}", lease.getId(), tenant.getId(), room.getId());

        return toResponse(lease, tenant, room);
    }

    // ────────────────────────────────────────────────────────────
    // FR-011 — List leases for a mall
    // ────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<LeaseResponse> listLeasesForMall(UUID mallId, boolean activeOnly) {
        if (!mallRepository.existsById(mallId)) {
            throw new ResourceNotFoundException("Mall not found");
        }
        List<Lease> leases = activeOnly
                ? leaseRepository.findActiveByMallId(mallId)
                : leaseRepository.findByMallId(mallId);
        return leases.stream().map(this::toResponse).toList();
    }

    // ────────────────────────────────────────────────────────────
    // FR-011 — Get a single lease
    // ────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public LeaseResponse getLease(UUID leaseId) {
        Lease lease = leaseRepository.findById(leaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Lease not found"));
        return toResponse(lease);
    }

    // ────────────────────────────────────────────────────────────
    // FR-011 — Update rent / due day
    // ────────────────────────────────────────────────────────────
    @Transactional
    public LeaseResponse updateLease(UUID leaseId, UpdateLeaseRequest request) {
        Lease lease = leaseRepository.findById(leaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Lease not found"));

        if (!lease.isActive()) {
            throw new BadRequestException("Cannot modify an inactive lease");
        }

        if (request.getMonthlyRent() != null) lease.setMonthlyRent(request.getMonthlyRent());
        if (request.getRentDueDay() != null) lease.setRentDueDay(request.getRentDueDay());

        lease = leaseRepository.save(lease);
        log.info("Lease updated: {}", leaseId);
        return toResponse(lease);
    }

    // ────────────────────────────────────────────────────────────
    // FR-011 — Terminate lease + free room
    // ────────────────────────────────────────────────────────────
    @Transactional
    public LeaseResponse terminateLease(UUID leaseId, UUID actorId) {
        Lease lease = leaseRepository.findById(leaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Lease not found"));

        if (!lease.isActive()) {
            throw new BadRequestException("Lease is already terminated");
        }

        lease.setActive(false);
        lease.setEndDate(LocalDate.now());
        lease = leaseRepository.save(lease);

        // Free the room — same transaction
        Room room = roomRepository.findById(lease.getRoomId())
                .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
        room.setStatus(RoomStatus.AVAILABLE);
        roomRepository.save(room);

        audit(actorId, "LEASE_TERMINATED", lease.getId(), "ACTIVE", "TERMINATED");

        log.info("📧 [NOTIFY] Lease terminated for tenant={}, room={}",
                lease.getTenantId(), room.getRoomNumber());
        log.info("Lease terminated: {}", leaseId);

        return toResponse(lease);
    }

    // ────────────────────────────────────────────────────────────
    // Tenant's own current + history leases
    // ────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public LeaseResponse getMyCurrentLease(UUID tenantId) {
        return leaseRepository.findByTenantIdAndIsActiveTrue(tenantId)
                .stream().findFirst()
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("No active lease found"));
    }

    @Transactional(readOnly = true)
    public List<LeaseResponse> getMyLeaseHistory(UUID tenantId) {
        return leaseRepository.findByTenantIdAndIsActiveTrueOrderByStartDateDesc(tenantId)
                .stream().map(this::toResponse).toList();
    }

    // ────────────────────────────────────────────────────────────
    // Helpers — build LeaseResponse
    // ────────────────────────────────────────────────────────────
    private LeaseResponse toResponse(Lease lease) {
        User tenant = userRepository.findById(lease.getTenantId()).orElse(null);
        return toResponse(lease, tenant, null);
    }

    private LeaseResponse toResponse(Lease lease, User tenant, Room room) {
        if (room == null) room = roomRepository.findById(lease.getRoomId()).orElse(null);
        Floor floor = room == null ? null : floorRepository.findById(room.getFloorId()).orElse(null);
        UUID mallId = floor == null ? null : floor.getMallId();
        String mallName = mallId == null ? null
                : mallRepository.findById(mallId).map(m -> m.getName()).orElse(null);

        return LeaseResponse.builder()
                .id(lease.getId())
                .tenantId(lease.getTenantId())
                .tenantName(tenant == null ? null : tenant.getFullName())
                .tenantPhone(tenant == null ? null : tenant.getPhone())
                .roomId(lease.getRoomId())
                .roomNumber(room == null ? null : room.getRoomNumber())
                .floorName(floor == null ? null : floor.getName())
                .mallId(mallId)
                .mallName(mallName)
                .startDate(lease.getStartDate())
                .endDate(lease.getEndDate())
                .monthlyRent(lease.getMonthlyRent())
                .rentDueDay(lease.getRentDueDay())
                .isActive(lease.isActive())
                .createdAt(lease.getCreatedAt())
                .build();
    }

    @Transactional(readOnly = true)
    public List<LeaseResponse> getOwnerLeases(
            UUID ownerId, UUID mallId, String status, UUID tenantId, int page, int size) {

        List<Mall> ownedMalls = mallRepository.findByOwnerId(ownerId);
        if (ownedMalls.isEmpty()) return List.of();

        List<UUID> mallIds = ownedMalls.stream().map(Mall::getId).toList();
        if (mallId != null) {
            if (!mallIds.contains(mallId)) {
                throw new BadRequestException("You do not own this mall");
            }
            mallIds = List.of(mallId);
        }

        List<Lease> allLeases = new java.util.ArrayList<>();
        for (UUID mid : mallIds) {
            allLeases.addAll(leaseRepository.findByMallId(mid));
        }

        java.util.stream.Stream<Lease> stream = allLeases.stream();
        if ("ACTIVE".equalsIgnoreCase(status)) {
            stream = stream.filter(Lease::isActive);
        } else if ("INACTIVE".equalsIgnoreCase(status)) {
            stream = stream.filter(l -> !l.isActive());
        }

        if (tenantId != null) {
            stream = stream.filter(l -> l.getTenantId().equals(tenantId));
        }

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);

        return stream
                .skip((long) safePage * safeSize)
                .limit(safeSize)
                .map(this::toResponse)
                .toList();
    }
    @Transactional(readOnly = true)
    public List<TenantSummary> getOwnerTenants(UUID ownerId, UUID mallId, int page, int size) {
        List<Mall> ownedMalls = mallRepository.findByOwnerId(ownerId);
        if (ownedMalls.isEmpty()) return List.of();

        List<UUID> mallIds = ownedMalls.stream().map(Mall::getId).toList();
        if (mallId != null) {
            if (!mallIds.contains(mallId)) {
                throw new BadRequestException("You do not own this mall");
            }
            mallIds = List.of(mallId);
        }

        // Get all active leases → extract unique tenant IDs
        java.util.Set<UUID> tenantIds = new java.util.HashSet<>();
        for (UUID mid : mallIds) {
            for (Lease lease : leaseRepository.findActiveByMallId(mid)) {
                tenantIds.add(lease.getTenantId());
            }
        }

        // Fetch tenant users
        List<TenantSummary> summaries = new java.util.ArrayList<>();
        for (UUID tid : tenantIds) {
            userRepository.findById(tid).ifPresent(u -> summaries.add(
                    TenantSummary.builder()
                            .id(u.getId())
                            .fullName(u.getFullName())
                            .phone(u.getPhone())
                            .email(u.getEmail())
                            .build()
            ));
        }

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);

        return summaries.stream()
                .skip((long) safePage * safeSize)
                .limit(safeSize)
                .toList();
    }

    private void audit(UUID actorId, String action, UUID targetId,
                       String oldValue, String newValue) {
        auditLogRepository.save(AuditLog.builder()
                .actorId(actorId)
                .action(action)
                .targetType("LEASE")
                .targetId(targetId)
                .oldValue(oldValue)
                .newValue(newValue)
                .build());
    }
}