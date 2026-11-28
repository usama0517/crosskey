package com.crosskey.propertymanager.repository;

import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeaseRepository extends JpaRepository<Lease, UUID> {

    List<Lease> findByTenantId(UUID tenantId);
    List<Lease> findByRoomId(UUID roomId);
    Optional<Lease> findByRoomIdAndIsActiveTrue(UUID roomId);
    List<Lease> findByIsActiveTrue();
    List<Lease> findByTenantIdAndIsActiveTrue(UUID tenantId);
    List<Lease> findByTenantIdAndIsActiveTrueOrderByStartDateDesc(UUID tenantId);

    /** All leases (active + inactive) for a mall via room → floor → mall chain. */
    @Query("SELECT l FROM Lease l WHERE l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId)) " +
            "ORDER BY l.startDate DESC")
    List<Lease> findByMallId(@Param("mallId") UUID mallId);

    /** Active leases in a mall. */
    @Query("SELECT l FROM Lease l WHERE l.isActive = true AND l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId)) " +
            "ORDER BY l.startDate DESC")
    List<Lease> findActiveByMallId(@Param("mallId") UUID mallId);

    /** Existence check for a room's active lease. */
    boolean existsByRoomIdAndIsActiveTrue(UUID roomId);

    /** Count active leases per mall (for financial dashboard). */
    @Query("SELECT COUNT(l) FROM Lease l WHERE l.isActive = true AND l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId))")
    long countActiveByMallId(@Param("mallId") UUID mallId);

    long countByIsActiveTrue();
}