package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.notification.entity.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {
    List<Announcement> findByMallIdOrderByCreatedAtDesc(UUID mallId);
    List<Announcement> findByMallId(UUID mallId);
    @Query("SELECT a FROM Announcement a WHERE a.mallId IN " +
            "(SELECT m.id FROM Mall m WHERE m.ownerId = :ownerId) " +
            "ORDER BY a.createdAt DESC")
    List<Announcement> findByOwnerId(@Param("ownerId") UUID ownerId);
}