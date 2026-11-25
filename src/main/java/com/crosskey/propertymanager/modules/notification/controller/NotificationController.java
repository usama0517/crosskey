package com.crosskey.propertymanager.modules.notification.controller;

import com.crosskey.propertymanager.modules.notification.entity.Notification;
import com.crosskey.propertymanager.modules.notification.service.NotificationService;
import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;
    private final UserRepository userRepository;

    private UUID currentUserId(Authentication auth) {
        return (UUID) auth.getPrincipal();
    }

    @GetMapping("/notifications")
    public ResponseEntity<ApiResponse<List<Notification>>> list(Authentication auth) {
        UUID userId = currentUserId(auth);
        return ResponseEntity.ok(ApiResponse.success("Notifications retrieved",
                notificationService.getUserNotifications(userId)));
    }

    @GetMapping("/notifications/unread")
    public ResponseEntity<ApiResponse<List<Notification>>> unread(Authentication auth) {
        UUID userId = currentUserId(auth);
        return ResponseEntity.ok(ApiResponse.success("Unread notifications retrieved",
                notificationService.getUnreadNotifications(userId)));
    }

    @GetMapping("/notifications/unread-count")
    public ResponseEntity<ApiResponse<Map<String, Long>>> countUnread(Authentication auth) {
        UUID userId = currentUserId(auth);
        return ResponseEntity.ok(ApiResponse.success("Count retrieved",
                Map.of("count", notificationService.countUnread(userId))));
    }

    @PutMapping("/notifications/{notificationId}/read")
    public ResponseEntity<ApiResponse<Void>> markAsRead(Authentication auth,
                                                        @PathVariable UUID notificationId) {
        UUID userId = currentUserId(auth);
        boolean ok = notificationService.markOneAsRead(notificationId, userId);
        if (!ok) {
            throw new ResourceNotFoundException("Notification not found");
        }
        return ResponseEntity.ok(ApiResponse.success("Notification marked as read"));
    }

    @PutMapping("/notifications/read-all")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> markAllAsRead(Authentication auth) {
        UUID userId = currentUserId(auth);
        int count = notificationService.markAllAsRead(userId);
        return ResponseEntity.ok(ApiResponse.success("All notifications marked as read",
                Map.of("updated", count)));
    }

    @DeleteMapping("/notifications/read")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> deleteRead(Authentication auth) {
        UUID userId = currentUserId(auth);
        int count = notificationService.deleteRead(userId);
        return ResponseEntity.ok(ApiResponse.success("Read notifications cleared",
                Map.of("deleted", count)));
    }
}