package com.crosskey.propertymanager.modules.maintenance.service;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.maintenance.dto.MaintenanceRequestResponse;
import com.crosskey.propertymanager.modules.maintenance.entity.MaintenanceRequest;
import com.crosskey.propertymanager.modules.notification.entity.Notification;
import com.crosskey.propertymanager.modules.notification.service.NotificationService;
import com.crosskey.propertymanager.modules.property.entity.Floor;
import com.crosskey.propertymanager.modules.property.entity.Mall;
import com.crosskey.propertymanager.modules.property.entity.Room;
import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import com.crosskey.propertymanager.repository.AuditLogRepository;
import com.crosskey.propertymanager.repository.FloorRepository;
import com.crosskey.propertymanager.repository.LeaseRepository;
import com.crosskey.propertymanager.repository.MaintenanceRequestRepository;
import com.crosskey.propertymanager.repository.MallAssignmentRepository;
import com.crosskey.propertymanager.repository.MallRepository;
import com.crosskey.propertymanager.repository.RoomRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MaintenanceRequestServiceTest {

    @Mock private MaintenanceRequestRepository maintenanceRequestRepository;
    @Mock private LeaseRepository leaseRepository;
    @Mock private RoomRepository roomRepository;
    @Mock private FloorRepository floorRepository;
    @Mock private MallRepository mallRepository;
    @Mock private UserRepository userRepository;
    @Mock private MallAssignmentRepository mallAssignmentRepository;
    @Mock private NotificationService notificationService;
    @Mock private AuditLogRepository auditLogRepository;

    @InjectMocks private MaintenanceRequestService maintenanceRequestService;

    @Test
    void acknowledgeMovesOpenRequestToAcknowledgedAndNotifiesTenant() {
        UUID mallId = UUID.randomUUID();
        UUID leaseId = UUID.randomUUID();
        UUID tenantId = UUID.randomUUID();
        UUID staffId = UUID.randomUUID();
        UUID roomId = UUID.randomUUID();
        UUID floorId = UUID.randomUUID();
        UUID requestId = UUID.randomUUID();

        MaintenanceRequest request = MaintenanceRequest.builder()
                .id(requestId).mallId(mallId).leaseId(leaseId).tenantId(tenantId)
                .roomId(roomId).title("Leaking tap").description("Dripping")
                .status(MaintenanceRequest.MaintenanceStatus.OPEN)
                .build();
        Lease lease = Lease.builder().id(leaseId).tenantId(tenantId).roomId(roomId).build();
        Room room = Room.builder().id(roomId).roomNumber("G-01").floorId(floorId).build();
        Floor floor = Floor.builder().id(floorId).mallId(mallId).name("Ground").build();
        Mall mall = Mall.builder().id(mallId).name("Bole Mall").build();
        User tenant = User.builder().id(tenantId).role(Role.TENANT).fullName("Hanna").build();
        User staff = User.builder().id(staffId).role(Role.MANAGER).fullName("Manager").build();

        when(maintenanceRequestRepository.findById(requestId)).thenReturn(Optional.of(request));
        when(maintenanceRequestRepository.save(any(MaintenanceRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(leaseRepository.findById(leaseId)).thenReturn(Optional.of(lease));
        when(roomRepository.findById(roomId)).thenReturn(Optional.of(room));
        when(floorRepository.findById(floorId)).thenReturn(Optional.of(floor));
        when(mallRepository.findById(mallId)).thenReturn(Optional.of(mall));
        when(userRepository.findById(tenantId)).thenReturn(Optional.of(tenant));
        when(userRepository.findById(staffId)).thenReturn(Optional.of(staff));

        MaintenanceRequestResponse response =
                maintenanceRequestService.acknowledge(mallId, requestId, staffId, "Booked");

        assertEquals("ACKNOWLEDGED", response.getStatus());
        assertEquals("Booked", response.getAcknowledgmentNotes());
        verify(notificationService).createNotification(
                eq(tenantId),
                eq(Notification.NotificationType.MAINTENANCE_REQUEST_ACKNOWLEDGED),
                anyString()
        );
        verify(auditLogRepository).save(any());
    }
}
