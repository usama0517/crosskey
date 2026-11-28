package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.property.entity.Mall;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MallRepository extends JpaRepository<Mall, UUID> {
    List<Mall> findByOwnerId(UUID ownerId);
    Optional<Mall> findByIdAndOwnerId(UUID id, UUID ownerId);
    long countByOwnerId(UUID ownerId);
    boolean existsByIdAndOwnerId(UUID id, UUID ownerId);


}