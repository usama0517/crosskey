package com.crosskey.propertymanager.shared.security;

import com.crosskey.propertymanager.modules.auth.entity.Role;
import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.repository.MallAssignmentRepository;
import com.crosskey.propertymanager.repository.MallRepository;
import com.crosskey.propertymanager.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component("mallSecurity")
@RequiredArgsConstructor
public class MallSecurity {

    private final MallRepository mallRepository;
    private final MallAssignmentRepository mallAssignmentRepository;
    private final UserRepository userRepository;

    /** True if the current user is the OWNER of the mall. */
    public boolean isOwner(UUID mallId, Authentication authentication) {
        User user = currentUser(authentication);
        if (user == null || user.getRole() != Role.OWNER) return false;
        return mallRepository.existsByIdAndOwnerId(mallId, user.getId());
    }

    /**
     * True if the current user is:
     *   - the OWNER of this mall, OR
     *   - a MANAGER/RECEPTIONIST with a MallAssignment to this mall
     */
    public boolean isMallStaff(UUID mallId, Authentication authentication) {
        User user = currentUser(authentication);
        if (user == null) return false;

        if (user.getRole() == Role.OWNER) {
            return mallRepository.existsByIdAndOwnerId(mallId, user.getId());
        }
        return mallAssignmentRepository.existsByUserIdAndMallId(user.getId(), mallId);
    }

    // ─── helpers ────────────────────────────────────────────
    private User currentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) return null;

        Object principal = authentication.getPrincipal();

        // Your filter sets principal = UUID (userId)
        if (principal instanceof UUID id) {
            return userRepository.findById(id).orElse(null);
        }

        // Defensive: if you ever change the filter to set the User directly
        if (principal instanceof User u) return u;

        // Defensive: if you ever change the filter to set email/phone string
        if (principal instanceof String s) {
            if (s.contains("@")) return userRepository.findByEmail(s).orElse(null);
            return userRepository.findByPhone(s).orElse(null);
        }

        return null;
    }
}