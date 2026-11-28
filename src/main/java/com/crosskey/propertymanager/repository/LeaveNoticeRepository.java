package com.crosskey.propertymanager.repository;

import com.crosskey.propertymanager.modules.staff.entity.LeaveNotice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface LeaveNoticeRepository extends JpaRepository<LeaveNotice, UUID> {

    List<LeaveNotice> findByTenantId(UUID tenantId);
    List<LeaveNotice> findByLeaseId(UUID leaseId);
    List<LeaveNotice> findByStatus(LeaveNotice.LeaveStatus status);

    /** Both fields exist on LeaveNotice — derived query works. */
    boolean existsByLeaseIdAndStatus(UUID leaseId, LeaveNotice.LeaveStatus status);

    /** All leave notices for a mall (via lease → room → floor chain). */
    @Query("SELECT ln FROM LeaveNotice ln WHERE ln.leaseId IN " +
            "(SELECT l.id FROM Lease l WHERE l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId))) " +
            "ORDER BY ln.createdAt DESC")
    List<LeaveNotice> findByMallId(@Param("mallId") UUID mallId);

    /** Leave notices for a mall filtered by status. */
    @Query("SELECT ln FROM LeaveNotice ln WHERE ln.status = :status AND ln.leaseId IN " +
            "(SELECT l.id FROM Lease l WHERE l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId))) " +
            "ORDER BY ln.createdAt DESC")
    List<LeaveNotice> findByMallIdAndStatus(@Param("mallId") UUID mallId,
                                            @Param("status") LeaveNotice.LeaveStatus status);
}