package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.notification.entity.Announcement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {
    List<Announcement> findByMallIdOrderByCreatedAtDesc(UUID mallId);
    List<Announcement> findByMallId(UUID mallId);
}