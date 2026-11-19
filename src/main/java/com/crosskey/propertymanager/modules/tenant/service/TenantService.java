package com.crosskey.propertymanager.modules.tenant.service;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.property.entity.Room.RoomStatus;
import com.crosskey.propertymanager.modules.property.entity.Floor;
import com.crosskey.propertymanager.modules.property.entity.Room;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class TenantService {

    private final UserRepository userRepository;
    private final LeaseRepository leaseRepository;
    private final RoomRepository roomRepository;
    private final FloorRepository floorRepository;
    private final MallRepository mallRepository;

    // ────────────────────────────────────────────────────────────
    // FR-009 — Search tenant by phone or name
    // ────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public SearchTenantResponse searchTenants(String phone, String name) {
        if ((phone == null || phone.isBlank()) && (name == null || name.isBlank())) {
            throw new BadRequestException("Provide either phone or name to search");
        }

        String phoneQ = phone == null ? "" : phone.trim();
        String nameQ = name == null ? "" : name.trim();

        List<User> matches = userRepository
                .findByPhoneContainingIgnoreCaseOrFullNameContainingIgnoreCase(phoneQ, nameQ)
                .stream()
                .filter(u -> u.getRole() == Role.TENANT)
                .limit(20)
                .toList();

        List<TenantSummary> summaries = matches.stream()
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
    public LeaseResponse linkTenantToRoom(UUID mallId, LinkTenantRequest request) {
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
    public LeaseResponse terminateLease(UUID leaseId) {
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
}