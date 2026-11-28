package com.crosskey.propertymanager.modules.staff.service;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.staff.dto.AuditLogResponse;
import com.crosskey.propertymanager.modules.staff.entity.AuditLog;
import com.crosskey.propertymanager.repository.AuditLogRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditLogsForOwner(UUID ownerId, LocalDateTime start, LocalDateTime end) {
        // Collect all users under this owner (including the owner themselves)
        List<UUID> actorIds = new ArrayList<>();
        actorIds.add(ownerId);
        for (User staff : userRepository.findByOwnerId(ownerId)) {
            actorIds.add(staff.getId());
        }

        List<AuditLog> logs = (start != null && end != null)
                ? auditLogRepository.findByTimestampBetween(start, end)
                : auditLogRepository.findAllByOrderByTimestampDesc();

        List<AuditLogResponse> result = new ArrayList<>();
        for (AuditLog log : logs) {
            if (!actorIds.contains(log.getActorId())) continue;
            result.add(toResponse(log));
        }
        return result;
    }

    private AuditLogResponse toResponse(AuditLog l) {
        String actorName = userRepository.findById(l.getActorId())
                .map(u -> u.getFullName() != null ? u.getFullName() : u.getEmail())
                .orElse(null);

        return AuditLogResponse.builder()
                .id(l.getId())
                .actorId(l.getActorId())
                .actorName(actorName)
                .action(l.getAction())
                .targetType(l.getTargetType())
                .targetId(l.getTargetId())
                .oldValue(l.getOldValue())
                .newValue(l.getNewValue())
                .timestamp(l.getTimestamp())
                .build();
    }
}