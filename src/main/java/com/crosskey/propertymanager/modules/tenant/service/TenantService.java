package com.crosskey.propertymanager.modules.tenant.service;



import com.crosskey.propertymanager.repository.LeaseRepository;
import com.crosskey.propertymanager.repository.MallAssignmentRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.repository.RoomRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class TenantService {

    private final UserRepository userRepository;
    private final LeaseRepository leaseRepository;
    private final MallAssignmentRepository mallAssignmentRepository;
    private final RoomRepository roomRepository;

    // Tenant search logic - implement in next phase
    // Tenant linking logic - implement in next phase
    // Lease CRUD operations - implement in next phase
    // Validation: room must be AVAILABLE before linking - implement in next phase
}