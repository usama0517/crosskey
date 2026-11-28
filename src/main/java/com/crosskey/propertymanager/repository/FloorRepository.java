package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.property.entity.Floor;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface FloorRepository extends JpaRepository<Floor, UUID> {
    List<Floor> findByMallIdOrderByOrderIndex(UUID mallId);
    long countByMallId(UUID mallId);
    List<Floor> findByMallId(UUID mallId);
    boolean existsByMallIdAndNameIgnoreCase(UUID mallId, String name);
}