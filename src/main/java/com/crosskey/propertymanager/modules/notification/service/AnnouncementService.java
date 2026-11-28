package com.crosskey.propertymanager.modules.notification.service;

import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.notification.dto.AnnouncementResponse;
import com.crosskey.propertymanager.modules.notification.dto.CreateAnnouncementRequest;
import com.crosskey.propertymanager.modules.notification.entity.Announcement;
import com.crosskey.propertymanager.modules.notification.entity.Notification;
import com.crosskey.propertymanager.modules.property.entity.Floor;
import com.crosskey.propertymanager.modules.property.entity.Room;
import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import com.crosskey.propertymanager.repository.*;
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
    private final RoomRepository roomRepository;
    private final FloorRepository floorRepository;
    private final NotificationService notificationService;

    @Transactional
    public AnnouncementResponse create(UUID mallId, UUID senderId,
                                       CreateAnnouncementRequest request) {
        Announcement announcement = Announcement.builder()
                .mallId(mallId)
                .senderId(senderId)
                .title(request.getTitle())
                .body(request.getBody())
                .build();
        announcement = announcementRepository.save(announcement);

        List<Lease> activeLeases = leaseRepository.findByIsActiveTrue();
        int notified = 0;
        for (Lease lease : activeLeases) {
            if (isLeaseInMall(lease, mallId)) {
                notificationService.createNotification(
                        lease.getTenantId(),
                        Notification.NotificationType.ANNOUNCEMENT,
                        request.getTitle() + ": " + request.getBody()
                );
                notified++;
            }
        }

        log.info("Announcement {} created for mall {} — notified {} tenants",
                announcement.getId(), mallId, notified);
        return toResponse(announcement);
    }

    @Transactional(readOnly = true)
    public List<AnnouncementResponse> listForMall(UUID mallId) {
        return announcementRepository.findByMallIdOrderByCreatedAtDesc(mallId)
                .stream().map(this::toResponse).toList();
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

    private boolean isLeaseInMall(Lease lease, UUID mallId) {
        Room room = roomRepository.findById(lease.getRoomId()).orElse(null);
        if (room == null) return false;
        Floor floor = floorRepository.findById(room.getFloorId()).orElse(null);
        return floor != null && floor.getMallId().equals(mallId);
    }

    private AnnouncementResponse toResponse(Announcement a) {
        User sender = userRepository.findById(a.getSenderId()).orElse(null);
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
                .title(a.getTitle())
                .body(a.getBody())
                .createdAt(a.getCreatedAt())
                .build();
    }
}