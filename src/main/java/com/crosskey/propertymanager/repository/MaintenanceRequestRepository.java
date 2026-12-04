package com.crosskey.propertymanager.repository;

import com.crosskey.propertymanager.modules.maintenance.entity.MaintenanceRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface MaintenanceRequestRepository extends JpaRepository<MaintenanceRequest, UUID> {

    List<MaintenanceRequest> findByTenantIdOrderByCreatedAtDesc(UUID tenantId);

    List<MaintenanceRequest> findByMallIdOrderByCreatedAtDesc(UUID mallId);

    List<MaintenanceRequest> findByMallIdAndStatusOrderByCreatedAtDesc(
            UUID mallId, MaintenanceRequest.MaintenanceStatus status);

    List<MaintenanceRequest> findByMallIdInOrderByCreatedAtDesc(Collection<UUID> mallIds);

    List<MaintenanceRequest> findByMallIdInAndStatusOrderByCreatedAtDesc(
            Collection<UUID> mallIds, MaintenanceRequest.MaintenanceStatus status);
}
