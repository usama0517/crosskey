package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LeaseRepository extends JpaRepository<Lease, UUID> {
    List<Lease> findByTenantId(UUID tenantId);
    List<Lease> findByRoomId(UUID roomId);
    Optional<Lease> findByRoomIdAndIsActiveTrue(UUID roomId);
    List<Lease> findByIsActiveTrue();
    List<Lease> findByTenantIdAndIsActiveTrue(UUID tenantId);

    @Query("SELECT l FROM Lease l WHERE l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId))")
    List<Lease> findByMallId(UUID mallId);
}