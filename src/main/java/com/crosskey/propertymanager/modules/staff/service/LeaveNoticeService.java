package com.crosskey.propertymanager.modules.staff.service;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.notification.entity.Notification;
import com.crosskey.propertymanager.modules.notification.service.NotificationService;
import com.crosskey.propertymanager.modules.property.entity.Floor;
import com.crosskey.propertymanager.modules.property.entity.Room;
import com.crosskey.propertymanager.modules.staff.dto.AcknowledgeLeaveNoticeRequest;
import com.crosskey.propertymanager.modules.staff.dto.LeaveNoticeResponse;
import com.crosskey.propertymanager.modules.staff.dto.SubmitLeaveNoticeRequest;
import com.crosskey.propertymanager.modules.staff.entity.AuditLog;
import com.crosskey.propertymanager.modules.staff.entity.LeaveNotice;
import com.crosskey.propertymanager.modules.staff.entity.MallAssignment;
import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import com.crosskey.propertymanager.repository.*;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.crosskey.propertymanager.modules.property.entity.Mall;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LeaveNoticeService {

    private final LeaveNoticeRepository leaveNoticeRepository;
    private final LeaseRepository leaseRepository;
    private final RoomRepository roomRepository;
    private final FloorRepository floorRepository;
    private final MallRepository mallRepository;
    private final UserRepository userRepository;
    private final MallAssignmentRepository mallAssignmentRepository;
    private final NotificationService notificationService;
    private final AuditLogRepository auditLogRepository;

    // ──────────────────────────────────────────────
    // FR-020 — Tenant submits leave notice
    // ─────────────────────────────────────────────────
    @Transactional
    public LeaveNoticeResponse submitLeaveNotice(UUID leaseId, UUID tenantId,
                                                 SubmitLeaveNoticeRequest request) {
        Lease lease = leaseRepository.findById(leaseId)
                .orElseThrow(() -> new ResourceNotFoundException("Lease not found"));

        if (!lease.getTenantId().equals(tenantId)) {
            throw new BadRequestException("You can only submit leave notices for your own lease");
        }
        if (!lease.isActive()) {
            throw new BadRequestException("Lease is already inactive");
        }
        if (request.getIntendedLeaveDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("Leave date cannot be in the past");
        }

        boolean alreadyPending = leaveNoticeRepository
                .existsByLeaseIdAndStatus(leaseId, LeaveNotice.LeaveStatus.PENDING);
        if (alreadyPending) {
            throw new BadRequestException("A pending leave notice already exists for this lease");
        }

        LeaveNotice notice = LeaveNotice.builder()
                .leaseId(leaseId)
                .tenantId(tenantId)
                .noticeDate(LocalDate.now())
                .intendedLeaveDate(request.getIntendedLeaveDate())
                .reason(request.getReason())
                .status(LeaveNotice.LeaveStatus.PENDING)
                .build();
        notice = leaveNoticeRepository.save(notice);

        // Notify all staff of the mall
        notifyStaff(lease.getRoomId(), tenantId,
                "Tenant " + tenantName(tenantId) + " submitted a leave notice for Room "
                        + roomLabel(lease.getRoomId()) + " (leave date: " + request.getIntendedLeaveDate() + ")");

        log.info("Leave notice submitted: {} for lease {}", notice.getId(), leaseId);
        return toResponse(notice);
    }

    // ──────────────────────────────────────────────
    // Tenant's own leave notices
    // ─────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<LeaveNoticeResponse> getTenantNotices(UUID tenantId) {
        return leaveNoticeRepository.findByTenantId(tenantId)
                .stream().map(this::toResponse).toList();
    }

    // ──────────────────────────────────────────────
    // Staff — list notices for a mall
    // ─────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<LeaveNoticeResponse> getMallNotices(UUID mallId, LeaveNotice.LeaveStatus status) {
        List<LeaveNotice> notices = (status != null)
                ? leaveNoticeRepository.findByMallIdAndStatus(mallId, status)
                : leaveNoticeRepository.findByMallId(mallId);
        return notices.stream().map(this::toResponse).toList();
    }

    // ──────────────────────────────────────────────
    // FR-021 — Staff acknowledges leave notice
    // ─────────────────────────────────────────────────
    @Transactional
    public LeaveNoticeResponse acknowledge(UUID noticeId, UUID staffId,
                                           AcknowledgeLeaveNoticeRequest request) {
        LeaveNotice notice = leaveNoticeRepository.findById(noticeId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave notice not found"));

        if (notice.getStatus() != LeaveNotice.LeaveStatus.PENDING) {
            throw new BadRequestException("Leave notice is already " + notice.getStatus());
        }

        notice.setStatus(LeaveNotice.LeaveStatus.ACKNOWLEDGED);
        notice.setAcknowledgedBy(staffId);
        notice.setAcknowledgedAt(LocalDateTime.now());
        notice.setAcknowledgmentNotes(request != null ? request.getNotes() : null);
        notice = leaveNoticeRepository.save(notice);

        // Terminate the lease + free the room
        Lease lease = leaseRepository.findById(notice.getLeaseId())
                .orElseThrow(() -> new ResourceNotFoundException("Lease not found"));
        lease.setActive(false);
        lease.setEndDate(notice.getIntendedLeaveDate());
        leaseRepository.save(lease);

        Room room = roomRepository.findById(lease.getRoomId()).orElse(null);
        if (room != null) {
            room.setStatus(Room.RoomStatus.AVAILABLE);
            roomRepository.save(room);
        }

        auditLogRepository.save(AuditLog.builder()
                .actorId(staffId)
                .action("LEAVE_NOTICE_ACKNOWLEDGED")
                .targetType("LEASE")
                .targetId(notice.getLeaseId())
                .oldValue("PENDING")
                .newValue("ACKNOWLEDGED")
                .build());

        // Notify tenant
        notificationService.createNotification(
                notice.getTenantId(),
                Notification.NotificationType.LEAVE_NOTICE_ACKNOWLEDGED,
                "Your leave notice for Room " + roomLabel(lease.getRoomId())
                        + " was acknowledged. Room will be vacated on "
                        + notice.getIntendedLeaveDate() + "."
        );

        log.info("Leave notice acknowledged: {} by staff {}", noticeId, staffId);
        return toResponse(notice);
    }

    // ──────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────
    private void notifyStaff(UUID roomId, UUID excludeUserId, String message) {
        Room room = roomRepository.findById(roomId).orElse(null);
        if (room == null) return;
        Floor floor = floorRepository.findById(room.getFloorId()).orElse(null);
        if (floor == null) return;
        UUID mallId = floor.getMallId();

        // Owner
        mallRepository.findById(mallId).ifPresent(mall -> {
            if (!mall.getOwnerId().equals(excludeUserId)) {
                notificationService.createNotification(
                        mall.getOwnerId(),
                        Notification.NotificationType.LEAVE_NOTICE_SUBMITTED,
                        message
                );
            }
        });

        // Managers + Receptionists
        for (MallAssignment assignment : mallAssignmentRepository.findByMallId(mallId)) {
            if (!assignment.getUserId().equals(excludeUserId)) {
                notificationService.createNotification(
                        assignment.getUserId(),
                        Notification.NotificationType.LEAVE_NOTICE_SUBMITTED,
                        message
                );
            }
        }
    }

    private String tenantName(UUID tenantId) {
        return userRepository.findById(tenantId)
                .map(u -> u.getFullName() != null ? u.getFullName() : u.getEmail())
                .orElse("A tenant");
    }

    private String roomLabel(UUID roomId) {
        if (roomId == null) return "your room";
        return roomRepository.findById(roomId)
                .map(Room::getRoomNumber)
                .map(rn -> rn)
                .orElse("your room");
    }

    private LeaveNoticeResponse toResponse(LeaveNotice n) {
        Lease lease = leaseRepository.findById(n.getLeaseId()).orElse(null);
        User tenant = userRepository.findById(n.getTenantId()).orElse(null);
        Room room = lease != null ? roomRepository.findById(lease.getRoomId()).orElse(null) : null;
        Floor floor = room != null ? floorRepository.findById(room.getFloorId()).orElse(null) : null;
        UUID mallId = floor != null ? floor.getMallId() : null;
        String mallName = mallId != null
                ? mallRepository.findById(mallId).map(m -> m.getName()).orElse(null) : null;
        String acknowledgedByName = n.getAcknowledgedBy() != null
                ? userRepository.findById(n.getAcknowledgedBy())
                .map(u -> u.getFullName() != null ? u.getFullName() : u.getEmail())
                .orElse(null)
                : null;

        return LeaveNoticeResponse.builder()
                .id(n.getId())
                .leaseId(n.getLeaseId())
                .tenantId(n.getTenantId())
                .tenantName(tenant != null ? tenant.getFullName() : null)
                .tenantPhone(tenant != null ? tenant.getPhone() : null)
                .roomId(room != null ? room.getId() : null)
                .roomNumber(room != null ? room.getRoomNumber() : null)
                .mallId(mallId)
                .mallName(mallName)
                .noticeDate(n.getNoticeDate())
                .intendedLeaveDate(n.getIntendedLeaveDate())
                .reason(n.getReason())
                .status(n.getStatus().name())
                .acknowledgedBy(n.getAcknowledgedBy())
                .acknowledgedByName(acknowledgedByName)
                .acknowledgedAt(n.getAcknowledgedAt())
                .acknowledgmentNotes(n.getAcknowledgmentNotes())
                .createdAt(n.getCreatedAt())
                .build();
    }
    @Transactional(readOnly = true)
    public List<LeaveNoticeResponse> getOwnerLeaveNotices(
            UUID ownerId, UUID mallId, LeaveNotice.LeaveStatus status, int page, int size) {

        List<Mall> ownedMalls = mallRepository.findByOwnerId(ownerId);
        if (ownedMalls.isEmpty()) return List.of();

        List<UUID> mallIds = ownedMalls.stream().map(Mall::getId).toList();
        if (mallId != null) {
            if (!mallIds.contains(mallId)) {
                throw new BadRequestException("You do not own this mall");
            }
            mallIds = List.of(mallId);
        }

        List<LeaveNotice> allNotices = new java.util.ArrayList<>();
        for (UUID mid : mallIds) {
            allNotices.addAll(leaveNoticeRepository.findByMallId(mid));
        }

        java.util.stream.Stream<LeaveNotice> stream = allNotices.stream();
        if (status != null) {
            stream = stream.filter(n -> n.getStatus() == status);
        }

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);

        return stream
                .skip((long) safePage * safeSize)
                .limit(safeSize)
                .map(this::toResponse)
                .toList();
    }
}