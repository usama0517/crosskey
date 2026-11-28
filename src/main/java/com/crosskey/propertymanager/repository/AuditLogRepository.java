package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.staff.entity.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    List<AuditLog> findByActorIdOrderByTimestampDesc(UUID actorId);
    List<AuditLog> findByTargetTypeAndTargetId(String targetType, UUID targetId);
    List<AuditLog> findByTimestampBetween(LocalDateTime start, LocalDateTime end);
    List<AuditLog> findAllByOrderByTimestampDesc();
    List<AuditLog> findByActorIdInOrderByTimestampDesc(List<UUID> actorIds);

}