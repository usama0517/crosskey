package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.auth.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);
    Optional<User> findByPhone(String phone);
    Optional<User> findByVerificationCode(String code);
    // Add inside interface, before closing brace:
    List<User> findByPhoneContainingIgnoreCaseOrFullNameContainingIgnoreCase(String phone, String fullName);
    List<User> findByRole(com.crosskey.propertymanager.modules.auth.entity.Role role);
}