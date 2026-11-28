package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.Role;
import java.util.List;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);
    Optional<User> findByPhone(String phone);
    Optional<User> findByVerificationCode(String code);
    // Add inside interface, before closing brace:
    List<User> findByPhoneContainingIgnoreCaseOrFullNameContainingIgnoreCase(String phone, String fullName);
    List<User> findByOwnerId(UUID ownerId);
    Page<User> findByRole(Role role, Pageable pageable);
    long countByRole(Role role);
    long countByRoleAndIsActive(Role role, boolean isActive);
    // add these methods:
    List<User> findByRole(Role role);
    List<User> findByRoleAndIsActive(Role role, boolean isActive);
    List<User> findByPhoneContainingIgnoreCase(String phone);
    List<User> findByFullNameContainingIgnoreCase(String name);

}