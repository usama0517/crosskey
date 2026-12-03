package com.crosskey.propertymanager.modules.notification.controller;

import com.crosskey.propertymanager.modules.notification.dto.AnnouncementResponse;
import com.crosskey.propertymanager.modules.notification.dto.CreateAnnouncementRequest;
import com.crosskey.propertymanager.modules.notification.service.AnnouncementService;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService announcementService;

    // ─── Staff: create + broadcast ───
    @PostMapping("/malls/{mallId}/announcements")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<AnnouncementResponse>> create(
            Authentication auth,
            @PathVariable UUID mallId,
            @Valid @RequestBody CreateAnnouncementRequest request) {
        UUID senderId = (UUID) auth.getPrincipal();
        AnnouncementResponse response = announcementService.create(mallId, senderId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Announcement broadcast", response));
    }

    // ─── Staff or Tenant: list ───
    @GetMapping("/malls/{mallId}/announcements")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication) or hasRole('TENANT')")
    public ResponseEntity<ApiResponse<List<AnnouncementResponse>>> list(
            Authentication auth,
            @PathVariable UUID mallId) {
        UUID viewerId = (UUID) auth.getPrincipal();
        return ResponseEntity.ok(ApiResponse.success("Announcements",
                announcementService.listForMall(mallId, viewerId)));
    }

    // ─── Staff: delete ───
    @DeleteMapping("/malls/{mallId}/announcements/{announcementId}")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID mallId,
            @PathVariable UUID announcementId) {
        announcementService.delete(announcementId, mallId);
        return ResponseEntity.ok(ApiResponse.success("Announcement deleted"));
    }
}