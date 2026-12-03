package com.crosskey.propertymanager.modules.notification.service;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.notification.dto.AnnouncementResponse;
import com.crosskey.propertymanager.modules.notification.dto.CreateAnnouncementRequest;
import com.crosskey.propertymanager.modules.notification.entity.Announcement;
import com.crosskey.propertymanager.modules.notification.entity.Notification;
import com.crosskey.propertymanager.modules.staff.entity.AuditLog;
import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import com.crosskey.propertymanager.repository.*;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.FieldValidationException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;
    private final MallRepository mallRepository;
    private final UserRepository userRepository;
    private final LeaseRepository leaseRepository;
    private final NotificationService notificationService;
    private final AuditLogRepository auditLogRepository;

    @Transactional
    public AnnouncementResponse create(UUID mallId, UUID senderId,
                                       CreateAnnouncementRequest request) {
        Announcement.Category category = request.getCategory() == null
                ? Announcement.Category.GENERAL
                : request.getCategory();

        User recipient = null;
        if (category == Announcement.Category.PERSONAL) {
            if (request.getRecipientId() == null) {
                throw new FieldValidationException("recipientId",
                        "Choose the tenant for this personal message");
            }
            UUID recipientId = request.getRecipientId();
            recipient = userRepository.findById(recipientId)
                    .orElseThrow(() -> new FieldValidationException("recipientId",
                            "Tenant not found"));
            if (recipient.getRole() != Role.TENANT) {
                throw new FieldValidationException("recipientId",
                        "Personal messages can only target a tenant");
            }
            boolean hasLeaseInMall = leaseRepository.findActiveByMallId(mallId)
                    .stream()
                    .anyMatch(lease -> lease.getTenantId().equals(recipientId));
            if (!hasLeaseInMall) {
                throw new FieldValidationException("recipientId",
                        "That tenant has no active lease in this mall");
            }
        }

        Announcement announcement = Announcement.builder()
                .mallId(mallId)
                .senderId(senderId)
                .category(category)
                .recipientId(category == Announcement.Category.PERSONAL
                        ? recipient.getId() : null)
                .title(request.getTitle())
                .body(request.getBody())
                .build();
        announcement = announcementRepository.save(announcement);

        if (category == Announcement.Category.PERSONAL) {
            notificationService.createNotification(
                    recipient.getId(),
                    Notification.NotificationType.PERSONAL_MESSAGE,
                    senderName(senderId) + ": " + announcement.getTitle()
                            + " — " + announcement.getBody()
            );
            audit(senderId, "PERSONAL_MESSAGE_SENT", announcement.getId(),
                    "to " + recipientName(recipient) + ": " + announcement.getTitle());
            log.info("Personal message {} sent to {} in mall {}",
                    announcement.getId(), recipient.getId(), mallId);
        } else {
            List<Lease> activeLeases = leaseRepository.findActiveByMallId(mallId);
            for (Lease lease : activeLeases) {
                notificationService.createNotification(
                        lease.getTenantId(),
                        Notification.NotificationType.ANNOUNCEMENT,
                        announcement.getTitle() + ": " + announcement.getBody()
                );
            }
            audit(senderId, "ANNOUNCEMENT_CREATED", announcement.getId(),
                    announcement.getTitle());
            log.info("Announcement {} created for mall {} — notified {} tenants",
                    announcement.getId(), mallId, activeLeases.size());
        }

        return toResponse(announcement);
    }

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> listForMall(UUID mallId, UUID viewerId) {
        User viewer = userRepository.findById(viewerId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<Announcement> announcements =
                announcementRepository.findByMallIdOrderByCreatedAtDesc(mallId);

        if (viewer.getRole() != Role.TENANT) {
            return announcements.stream().map(this::toResponse).toList();
        }

        boolean hasLeaseInMall = leaseRepository.findActiveByMallId(mallId)
                .stream()
                .anyMatch(lease -> lease.getTenantId().equals(viewerId));
        if (!hasLeaseInMall) {
            throw new BadRequestException("You do not have an active lease in this mall");
        }

        return announcements.stream()
                .filter(announcement ->
                        announcement.getCategory() != Announcement.Category.PERSONAL
                                || viewerId.equals(announcement.getRecipientId()))
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void delete(UUID announcementId, UUID mallId) {
        Announcement a = announcementRepository.findById(announcementId)
                .orElseThrow(() -> new ResourceNotFoundException("Announcement not found"));
        if (!a.getMallId().equals(mallId)) {
            throw new ResourceNotFoundException("Announcement does not belong to this mall");
        }
        announcementRepository.delete(a);
        log.info("Announcement deleted: {}", announcementId);
    }

    private void audit(UUID actorId, String action, UUID targetId, String newValue) {
        auditLogRepository.save(AuditLog.builder()
                .actorId(actorId)
                .action(action)
                .targetType("ANNOUNCEMENT")
                .targetId(targetId)
                .newValue(newValue)
                .build());
    }

    private String senderName(UUID senderId) {
        return userRepository.findById(senderId)
                .map(u -> u.getFullName() != null ? u.getFullName() : u.getEmail())
                .orElse("Management");
    }

    private String recipientName(User recipient) {
        return recipient.getFullName() != null ? recipient.getFullName() : recipient.getEmail();
    }

    private AnnouncementResponse toResponse(Announcement a) {
        User sender = userRepository.findById(a.getSenderId()).orElse(null);
        User recipient = a.getRecipientId() != null
                ? userRepository.findById(a.getRecipientId()).orElse(null)
                : null;
        String mallName = mallRepository.findById(a.getMallId())
                .map(m -> m.getName()).orElse(null);

        return AnnouncementResponse.builder()
                .id(a.getId())
                .mallId(a.getMallId())
                .mallName(mallName)
                .senderId(a.getSenderId())
                .senderName(sender != null
                        ? (sender.getFullName() != null ? sender.getFullName() : sender.getEmail())
                        : null)
                .category((a.getCategory() != null ? a.getCategory()
                        : Announcement.Category.GENERAL).name())
                .recipientId(a.getRecipientId())
                .recipientName(recipient != null ? recipientName(recipient) : null)
                .title(a.getTitle())
                .body(a.getBody())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
