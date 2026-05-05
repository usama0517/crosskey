package com.crosskey.propertymanager.repository;


import com.crosskey.propertymanager.modules.tenant.entity.MallAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MallAssignmentRepository extends JpaRepository<MallAssignment, UUID> {
    List<MallAssignment> findByUserId(UUID userId);
    List<MallAssignment> findByMallId(UUID mallId);
    Optional<MallAssignment> findByUserIdAndMallId(UUID userId, UUID mallId);
    boolean existsByUserIdAndMallId(UUID userId, UUID mallId);
    void deleteByUserIdAndMallId(UUID userId, UUID mallId);
}