package com.crosskey.propertymanager.modules.staff.service;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.auth.service.EmailService;
import com.crosskey.propertymanager.modules.property.entity.Mall;
import com.crosskey.propertymanager.modules.staff.dto.StaffResponse;
import com.crosskey.propertymanager.modules.staff.entity.MallAssignment;
import com.crosskey.propertymanager.repository.AuditLogRepository;
import com.crosskey.propertymanager.repository.MallAssignmentRepository;
import com.crosskey.propertymanager.repository.MallRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.shared.security.JwtTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private MallRepository mallRepository;
    @Mock private MallAssignmentRepository mallAssignmentRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EmailService emailService;
    @Mock private JwtTokenProvider tokenProvider;

    @InjectMocks private StaffService staffService;

    @Test
    void managerSeesOnlyReceptionistsInManagedMalls() {
        UUID ownerId = UUID.randomUUID();
        UUID managerId = UUID.randomUUID();
        UUID managedMallId = UUID.randomUUID();
        UUID otherMallId = UUID.randomUUID();

        User manager = User.builder()
                .id(managerId).ownerId(ownerId).role(Role.MANAGER).build();
        User inMall = User.builder()
                .id(UUID.randomUUID()).ownerId(ownerId).role(Role.RECEPTIONIST)
                .fullName("In mall").build();
        User otherMall = User.builder()
                .id(UUID.randomUUID()).ownerId(ownerId).role(Role.RECEPTIONIST)
                .fullName("Other mall").build();
        User otherManager = User.builder()
                .id(UUID.randomUUID()).ownerId(ownerId).role(Role.MANAGER).build();
        Mall mall = Mall.builder().id(managedMallId).name("Bole Mall").build();

        when(userRepository.findById(managerId)).thenReturn(Optional.of(manager));
        when(mallAssignmentRepository.findByUserId(managerId))
                .thenReturn(List.of(MallAssignment.builder().userId(managerId).mallId(managedMallId).build()));
        when(userRepository.findByOwnerId(ownerId))
                .thenReturn(List.of(inMall, otherMall, otherManager));
        when(mallAssignmentRepository.findByUserId(inMall.getId()))
                .thenReturn(List.of(MallAssignment.builder().userId(inMall.getId()).mallId(managedMallId).build()));
        when(mallAssignmentRepository.findByUserId(otherMall.getId()))
                .thenReturn(List.of(MallAssignment.builder().userId(otherMall.getId()).mallId(otherMallId).build()));
        when(mallRepository.findById(managedMallId)).thenReturn(Optional.of(mall));

        List<StaffResponse> result = staffService.listReceptionistsForManager(managerId);

        assertEquals(1, result.size());
        assertEquals(inMall.getId(), result.get(0).getId());
        assertEquals("In mall", result.get(0).getFullName());
    }
}
