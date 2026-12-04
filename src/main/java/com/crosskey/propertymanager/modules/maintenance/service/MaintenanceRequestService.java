package com.crosskey.propertymanager.modules.maintenance.service;

import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.maintenance.dto.CreateMaintenanceRequest;
import com.crosskey.propertymanager.modules.maintenance.dto.MaintenanceRequestResponse;
import com.crosskey.propertymanager.modules.maintenance.entity.MaintenanceRequest;
import com.crosskey.propertymanager.modules.notification.entity.Notification;
import com.crosskey.propertymanager.modules.notification.service.NotificationService;
import com.crosskey.propertymanager.modules.property.entity.Floor;
import com.crosskey.propertymanager.modules.property.entity.Mall;
import com.crosskey.propertymanager.modules.property.entity.Room;
import com.crosskey.propertymanager.modules.staff.entity.AuditLog;
import com.crosskey.propertymanager.modules.staff.entity.MallAssignment;
import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import com.crosskey.propertymanager.repository.*;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class MaintenanceRequestService {

    private final MaintenanceRequestRepository maintenanceRequestRepository;
    private final LeaseRepository leaseRepository;
    private final RoomRepository roomRepository;
    private final FloorRepository floorRepository;
    private final MallRepository mallRepository;
    private final UserRepository userRepository;
    private final MallAssignmentRepository mallAssignmentRepository;
    private final NotificationService notificationService;
    private final AuditLogRepository auditLogRepository;

    // ──────────────────────────────────────────────
    // Tenant submits a maintenance request
    // ──────────────────────────────────────────────
    public MaintenanceRequestResponse submit(UUID leaseId, UUID tenantId,
                                             CreateMaintenanceRequest request) {
        Lease lease = leaseRepository.findById(leaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Lease not found"));

        if (!lease.getTenantId().equals(tenantId)) {
            throw new BadRequestException(
                    "You can only submit maintenance requests for your own lease");
        }
        if (!lease.isActive()) {
            throw new BadRequestException("Lease is already inactive");
        }

        Room room = roomRepository.findById(lease.getRoomId())
                .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
        Floor floor = floorRepository.findById(room.getFloorId())
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found"));
        Mall mall = mallRepository.findById(floor.getMallId())
                .orElseThrow(() -> new ResourceNotFoundException("Mall not found"));

        MaintenanceRequest maintenance = MaintenanceRequest.builder()
                .mallId(mall.getId())
                .leaseId(lease.getId())
                .tenantId(tenantId)
                .roomId(room.getId())
                .title(request.getTitle().trim())
                .description(request.getDescription().trim())
                .status(MaintenanceRequest.MaintenanceStatus.OPEN)
                .build();
        maintenance = maintenanceRequestRepository.save(maintenance);

        notifyStaff(room.getId(), tenantId,
                "Tenant " + tenantName(tenantId) + " reported “" + maintenance.getTitle()
                        + "” for Room " + roomLabel(room.getId()) + ".");

        audit(tenantId, "MAINTENANCE_REQUEST_SUBMITTED", maintenance.getId(),
                null, maintenance.getTitle());

        log.info("Maintenance request submitted: {} for lease {}", maintenance.getId(), leaseId);
        return toResponse(maintenance);
    }

    // ──────────────────────────────────────────────
    // Reads
    // ──────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<MaintenanceRequestResponse> getTenantRequests(UUID tenantId) {
        return maintenanceRequestRepository.findByTenantIdOrderByCreatedAtDesc(tenantId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<MaintenanceRequestResponse> getMallRequests(
            UUID mallId, MaintenanceRequest.MaintenanceStatus status) {
        List<MaintenanceRequest> requests = status == null
                ? maintenanceRequestRepository.findByMallIdOrderByCreatedAtDesc(mallId)
                : maintenanceRequestRepository.findByMallIdAndStatusOrderByCreatedAtDesc(
                        mallId, status);
        return requests.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<MaintenanceRequestResponse> getOwnerRequests(
            UUID ownerId, MaintenanceRequest.MaintenanceStatus status) {
        List<UUID> mallIds = mallRepository.findByOwnerId(ownerId)
                .stream().map(Mall::getId).toList();
        if (mallIds.isEmpty()) {
            return List.of();
        }
        List<MaintenanceRequest> requests = status == null
                ? maintenanceRequestRepository.findByMallIdInOrderByCreatedAtDesc(mallIds)
                : maintenanceRequestRepository.findByMallIdInAndStatusOrderByCreatedAtDesc(
                        mallIds, status);
        return requests.stream().map(this::toResponse).toList();
    }

    // ──────────────────────────────────────────────
    // Staff actions
    // ──────────────────────────────────────────────
    public MaintenanceRequestResponse acknowledge(UUID mallId, UUID requestId,
                                                  UUID staffId, String notes) {
        MaintenanceRequest request = findInMall(mallId, requestId);
        if (request.getStatus() != MaintenanceRequest.MaintenanceStatus.OPEN) {
            throw new BadRequestException(
                    "Only open requests can be acknowledged");
        }

        request.setStatus(MaintenanceRequest.MaintenanceStatus.ACKNOWLEDGED);
        request.setAcknowledgedBy(staffId);
        request.setAcknowledgedAt(LocalDateTime.now());
        request.setAcknowledgmentNotes(trimNotes(notes));
        request = maintenanceRequestRepository.save(request);

        notificationService.createNotification(
                request.getTenantId(),
                Notification.NotificationType.MAINTENANCE_REQUEST_ACKNOWLEDGED,
                "Your maintenance request “" + request.getTitle()
                        + "” for Room " + roomLabel(request.getRoomId())
                        + " was acknowledged."
                        + (request.getAcknowledgmentNotes() != null
                        ? " Note: " + request.getAcknowledgmentNotes() : "")
        );

        audit(staffId, "MAINTENANCE_REQUEST_ACKNOWLEDGED", request.getId(),
                "OPEN", "ACKNOWLEDGED");

        log.info("Maintenance request acknowledged: {} by staff {}", requestId, staffId);
        return toResponse(request);
    }

    public MaintenanceRequestResponse close(UUID mallId, UUID requestId,
                                            UUID staffId, String notes) {
        MaintenanceRequest request = findInMall(mallId, requestId);
        if (request.getStatus() == MaintenanceRequest.MaintenanceStatus.CLOSED) {
            throw new BadRequestException("This request is already closed");
        }

        String previous = request.getStatus().name();
        LocalDateTime now = LocalDateTime.now();
        if (request.getStatus() == MaintenanceRequest.MaintenanceStatus.OPEN) {
            // Closing directly also records the review step so the tenant
            // timeline never shows a closed request with no acknowledgement.
            request.setAcknowledgedBy(staffId);
            request.setAcknowledgedAt(now);
        }
        request.setStatus(MaintenanceRequest.MaintenanceStatus.CLOSED);
        request.setClosedBy(staffId);
        request.setClosedAt(now);
        request.setClosingNotes(trimNotes(notes));
        request = maintenanceRequestRepository.save(request);

        notificationService.createNotification(
                request.getTenantId(),
                Notification.NotificationType.MAINTENANCE_REQUEST_CLOSED,
                "Your maintenance request “" + request.getTitle()
                        + "” for Room " + roomLabel(request.getRoomId())
                        + " was closed."
                        + (request.getClosingNotes() != null
                        ? " Note: " + request.getClosingNotes() : "")
        );

        audit(staffId, "MAINTENANCE_REQUEST_CLOSED", request.getId(), previous, "CLOSED");

        log.info("Maintenance request closed: {} by staff {}", requestId, staffId);
        return toResponse(request);
    }

    // ──────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────
    private MaintenanceRequest findInMall(UUID mallId, UUID requestId) {
        MaintenanceRequest request = maintenanceRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance request not found"));
        if (!request.getMallId().equals(mallId)) {
            throw new ResourceNotFoundException("Maintenance request not found");
        }
        return request;
    }

    private String trimNotes(String notes) {
        if (notes == null) return null;
        String trimmed = notes.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void notifyStaff(UUID roomId, UUID excludeUserId, String message) {
        Room room = roomRepository.findById(roomId).orElse(null);
        if (room == null) return;
        Floor floor = floorRepository.findById(room.getFloorId()).orElse(null);
        if (floor == null) return;
        UUID mallId = floor.getMallId();

        mallRepository.findById(mallId).ifPresent(mall -> {
            if (!mall.getOwnerId().equals(excludeUserId)) {
                notificationService.createNotification(
                        mall.getOwnerId(),
                        Notification.NotificationType.MAINTENANCE_REQUEST_SUBMITTED,
                        message
                );
            }
        });

        for (MallAssignment assignment : mallAssignmentRepository.findByMallId(mallId)) {
            if (!assignment.getUserId().equals(excludeUserId)) {
                notificationService.createNotification(
                        assignment.getUserId(),
                        Notification.NotificationType.MAINTENANCE_REQUEST_SUBMITTED,
                        message
                );
            }
        }
    }

    private void audit(UUID actorId, String action, UUID targetId,
                       String oldValue, String newValue) {
        auditLogRepository.save(AuditLog.builder()
                .actorId(actorId)
                .action(action)
                .targetType("MAINTENANCE")
                .targetId(targetId)
                .oldValue(oldValue)
                .newValue(newValue)
                .build());
    }

    private String tenantName(UUID tenantId) {
        return userRepository.findById(tenantId)
                .map(u -> u.getFullName() != null ? u.getFullName() : u.getEmail())
                .orElse("A tenant");
    }

    private String roomLabel(UUID roomId) {
        return roomRepository.findById(roomId)
                .map(Room::getRoomNumber)
                .orElse("your room");
    }

    private MaintenanceRequestResponse toResponse(MaintenanceRequest request) {
        Lease lease = leaseRepository.findById(request.getLeaseId()).orElse(null);
        User tenant = userRepository.findById(request.getTenantId()).orElse(null);
        Room room = roomRepository.findById(request.getRoomId()).orElse(null);
        Floor floor = room != null ? floorRepository.findById(room.getFloorId()).orElse(null) : null;
        Mall mall = request.getMallId() != null
                ? mallRepository.findById(request.getMallId()).orElse(null)
                : (floor != null ? mallRepository.findById(floor.getMallId()).orElse(null) : null);

        String acknowledgedByName = request.getAcknowledgedBy() != null
                ? userName(request.getAcknowledgedBy()) : null;
        String closedByName = request.getClosedBy() != null
                ? userName(request.getClosedBy()) : null;

        return MaintenanceRequestResponse.builder()
                .id(request.getId())
                .mallId(request.getMallId())
                .mallName(mall != null ? mall.getName() : null)
                .roomId(request.getRoomId())
                .roomNumber(room != null ? room.getRoomNumber() : null)
                .leaseId(lease != null ? lease.getId() : request.getLeaseId())
                .tenantId(request.getTenantId())
                .tenantName(tenant != null ? tenant.getFullName() : null)
                .tenantPhone(tenant != null ? tenant.getPhone() : null)
                .title(request.getTitle())
                .description(request.getDescription())
                .status(request.getStatus().name())
                .acknowledgedBy(request.getAcknowledgedBy())
                .acknowledgedByName(acknowledgedByName)
                .acknowledgedAt(request.getAcknowledgedAt())
                .acknowledgmentNotes(request.getAcknowledgmentNotes())
                .closedBy(request.getClosedBy())
                .closedByName(closedByName)
                .closedAt(request.getClosedAt())
                .closingNotes(request.getClosingNotes())
                .createdAt(request.getCreatedAt())
                .updatedAt(request.getUpdatedAt())
                .build();
    }

    private String userName(UUID userId) {
        return userRepository.findById(userId)
                .map(u -> u.getFullName() != null ? u.getFullName() : u.getEmail())
                .orElse(null);
    }
}
