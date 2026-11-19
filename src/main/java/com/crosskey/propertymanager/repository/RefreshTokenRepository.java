package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.auth.entity.RefreshToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    Optional<RefreshToken> findByToken(String token);
    @Modifying
    @Transactional
    @Query("UPDATE RefreshToken t SET t.isRevoked = true WHERE t.userId = :userId")
    int revokeAllForUser(@Param("userId") UUID userId);
}