package com.crosskey.propertymanager.modules.notification.controller;



import com.crosskey.propertymanager.modules.notification.service.NotificationService;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    // Get user notifications
    @GetMapping("/notifications")
    public ResponseEntity<ApiResponse<String>> getUserNotifications() {
        return ResponseEntity.ok(ApiResponse.success("Notifications endpoint ready"));
    }

    // Mark notification as read
    @PutMapping("/notifications/{notificationId}/read")
    public ResponseEntity<ApiResponse<String>> markAsRead(@PathVariable String notificationId) {
        return ResponseEntity.ok(ApiResponse.success("Mark notification read endpoint ready - ID: " + notificationId));
    }

    // Mark all as read
    @PutMapping("/notifications/read-all")
    public ResponseEntity<ApiResponse<String>> markAllAsRead() {
        return ResponseEntity.ok(ApiResponse.success("Mark all notifications read endpoint ready"));
    }

    // Create announcement
    @PostMapping("/malls/{mallId}/announcements")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public ResponseEntity<ApiResponse<String>> createAnnouncement(
            @PathVariable String mallId,
            @RequestBody Map<String, String> request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Announcement creation endpoint ready for mall: " + mallId));
    }

    // List announcements for a mall
    @GetMapping("/malls/{mallId}/announcements")
    public ResponseEntity<ApiResponse<String>> getAnnouncements(@PathVariable String mallId) {
        return ResponseEntity.ok(ApiResponse.success("Announcements list endpoint ready for mall: " + mallId));
    }

    // Delete announcement
    @DeleteMapping("/malls/{mallId}/announcements/{announcementId}")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER')")
    public ResponseEntity<ApiResponse<String>> deleteAnnouncement(
            @PathVariable String mallId,
            @PathVariable String announcementId) {
        return ResponseEntity.ok(ApiResponse.success("Announcement deletion endpoint ready - ID: " + announcementId));
    }
}