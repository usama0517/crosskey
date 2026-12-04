package com.crosskey.propertymanager.modules.notification.service;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.notification.dto.AnnouncementResponse;
import com.crosskey.propertymanager.modules.notification.dto.CreateAnnouncementRequest;
import com.crosskey.propertymanager.modules.notification.entity.Announcement;
import com.crosskey.propertymanager.modules.property.entity.Mall;
import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import com.crosskey.propertymanager.repository.AnnouncementRepository;
import com.crosskey.propertymanager.repository.AuditLogRepository;
import com.crosskey.propertymanager.repository.LeaseRepository;
import com.crosskey.propertymanager.repository.MallRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.shared.exception.FieldValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnnouncementServiceTest {

    @Mock private AnnouncementRepository announcementRepository;
    @Mock private MallRepository mallRepository;
    @Mock private UserRepository userRepository;
    @Mock private LeaseRepository leaseRepository;
    @Mock private NotificationService notificationService;
    @Mock private AuditLogRepository auditLogRepository;

    @InjectMocks private AnnouncementService announcementService;

    @Test
    void tenantSeesGeneralAndOnlyTheirOwnPersonalMessages() {
        UUID mallId = UUID.randomUUID();
        UUID viewerId = UUID.randomUUID();
        UUID otherTenantId = UUID.randomUUID();
        UUID senderId = UUID.randomUUID();

        User viewer = User.builder().id(viewerId).role(Role.TENANT).fullName("Hanna").build();
        User sender = User.builder().id(senderId).role(Role.MANAGER).fullName("Manager").build();
        Mall mall = Mall.builder().id(mallId).name("Bole Mall").build();

        Announcement general = Announcement.builder()
                .id(UUID.randomUUID()).mallId(mallId).senderId(senderId)
                .category(Announcement.Category.GENERAL)
                .title("Water").body("Water off").build();
        Announcement mine = Announcement.builder()
                .id(UUID.randomUUID()).mallId(mallId).senderId(senderId)
                .category(Announcement.Category.PERSONAL).recipientId(viewerId)
                .title("For Hanna").body("Private").build();
        Announcement otherMessage = Announcement.builder()
                .id(UUID.randomUUID()).mallId(mallId).senderId(senderId)
                .category(Announcement.Category.PERSONAL).recipientId(otherTenantId)
                .title("For Abel").body("Private").build();

        when(userRepository.findById(viewerId)).thenReturn(Optional.of(viewer));
        when(userRepository.findById(senderId)).thenReturn(Optional.of(sender));
        when(leaseRepository.findActiveByMallId(mallId))
                .thenReturn(List.of(Lease.builder().tenantId(viewerId).isActive(true).build()));
        when(announcementRepository.findByMallIdOrderByCreatedAtDesc(mallId))
                .thenReturn(List.of(otherMessage, mine, general));
        when(mallRepository.findById(mallId)).thenReturn(Optional.of(mall));

        List<AnnouncementResponse> visible =
                announcementService.listForMall(mallId, viewerId);

        assertEquals(2, visible.size());
        assertTrue(visible.stream().anyMatch(item -> item.getId().equals(general.getId())));
        assertTrue(visible.stream().anyMatch(item -> item.getId().equals(mine.getId())));
        assertTrue(visible.stream().noneMatch(item -> item.getId().equals(otherMessage.getId())));
    }

    @Test
    void personalMessageToTenantWithoutActiveLeaseReturnsRecipientFieldError() {
        UUID mallId = UUID.randomUUID();
        UUID senderId = UUID.randomUUID();
        UUID recipientId = UUID.randomUUID();

        User recipient = User.builder()
                .id(recipientId).role(Role.TENANT).fullName("Hanna").build();
        CreateAnnouncementRequest request = new CreateAnnouncementRequest();
        request.setTitle("Rent");
        request.setBody("Please pay this month");
        request.setCategory(Announcement.Category.PERSONAL);
        request.setRecipientId(recipientId);

        when(userRepository.findById(recipientId)).thenReturn(Optional.of(recipient));
        when(leaseRepository.findActiveByMallId(mallId)).thenReturn(List.of());

        FieldValidationException error = assertThrows(FieldValidationException.class,
                () -> announcementService.create(mallId, senderId, request));

        assertEquals("That tenant has no active lease in this mall",
                error.getErrors().get("recipientId"));
    }
}
