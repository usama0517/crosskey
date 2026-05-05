package com.crosskey.propertymanager.modules.staff.service;



import com.crosskey.propertymanager.repository.AuditLogRepository;
import com.crosskey.propertymanager.repository.LeaveNoticeRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class StaffService {

    private final UserRepository userRepository;
    private final LeaveNoticeRepository leaveNoticeRepository;
    private final AuditLogRepository auditLogRepository;

    // Staff invitation logic - implement in next phase
    // Staff removal logic - implement in next phase
    // Leave notice CRUD - implement in next phase
    // Audit logging - implement in next phase
    // Email notification for invitations - implement in next phase
}