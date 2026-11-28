package com.crosskey.propertymanager.modules.property.controller;

import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.property.dto.*;
import com.crosskey.propertymanager.modules.property.service.PropertyService;
import com.crosskey.propertymanager.repository.UserRepository;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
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
@RequestMapping("/api/malls")
@RequiredArgsConstructor
public class PropertyController {

    private final PropertyService propertyService;
    private final UserRepository userRepository;

    /** Resolve current user from the SecurityContext (principal = UUID set by JwtAuthenticationFilter). */
    private User currentUser(Authentication authentication) {
        if (authentication == null || authentication.getPrincipal() == null) {
            throw new ResourceNotFoundException("Not authenticated");
        }
        UUID userId = (UUID) authentication.getPrincipal();
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    // ==================== MALLS ====================

    @PostMapping
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<MallResponse>> createMall(
            Authentication authentication,
            @Valid @RequestBody MallRequest request) {
        User user = currentUser(authentication);
        MallResponse response = propertyService.createMall(user.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Mall created successfully", response));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<List<MallResponse>>> getUserMalls(Authentication authentication) {
        User user = currentUser(authentication);
        List<MallResponse> malls = propertyService.getUserMalls(user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Malls retrieved", malls));
    }

    @GetMapping("/{mallId}")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<MallResponse>> getMall(
            Authentication authentication,
            @PathVariable UUID mallId) {
        User user = currentUser(authentication);
        MallResponse response = propertyService.getMall(mallId, user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Mall retrieved", response));
    }

    @PutMapping("/{mallId}")
    @PreAuthorize("@mallSecurity.isOwner(#mallId, authentication)")
    public ResponseEntity<ApiResponse<MallResponse>> updateMall(
            Authentication authentication,
            @PathVariable UUID mallId,
            @Valid @RequestBody MallRequest request) {
        User user = currentUser(authentication);
        MallResponse response = propertyService.updateMall(mallId, request, user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Mall updated", response));
    }

    @DeleteMapping("/{mallId}")
    @PreAuthorize("@mallSecurity.isOwner(#mallId, authentication)")
    public ResponseEntity<ApiResponse<Void>> deleteMall(
            Authentication authentication,
            @PathVariable UUID mallId) {
        User user = currentUser(authentication);
        propertyService.deleteMall(mallId, user.getId());
        return ResponseEntity.ok(ApiResponse.success("Mall deleted"));
    }

    // ==================== FLOORS ====================

    @PostMapping("/{mallId}/floors")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<FloorResponse>> createFloor(
            Authentication authentication,
            @PathVariable UUID mallId,
            @Valid @RequestBody FloorRequest request) {
        User user = currentUser(authentication);
        FloorResponse response = propertyService.createFloor(mallId, request, user.getId(), user.getRole().name());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Floor created", response));
    }

    @GetMapping("/{mallId}/floors")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<List<FloorResponse>>> getFloors(
            Authentication authentication,
            @PathVariable UUID mallId) {
        User user = currentUser(authentication);
        List<FloorResponse> floors = propertyService.getFloors(mallId, user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Floors retrieved", floors));
    }

    @PutMapping("/{mallId}/floors/{floorId}")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<FloorResponse>> updateFloor(
            Authentication authentication,
            @PathVariable UUID mallId,
            @PathVariable UUID floorId,
            @Valid @RequestBody FloorRequest request) {
        User user = currentUser(authentication);
        FloorResponse response = propertyService.updateFloor(mallId, floorId, request, user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Floor updated", response));
    }

    @DeleteMapping("/{mallId}/floors/{floorId}")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<Void>> deleteFloor(
            Authentication authentication,
            @PathVariable UUID mallId,
            @PathVariable UUID floorId) {
        User user = currentUser(authentication);
        propertyService.deleteFloor(mallId, floorId, user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Floor deleted"));
    }

    // ==================== ROOMS ====================

    @PostMapping("/{mallId}/floors/{floorId}/rooms")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<RoomResponse>> createRoom(
            Authentication authentication,
            @PathVariable UUID mallId,
            @PathVariable UUID floorId,
            @Valid @RequestBody RoomRequest request) {
        User user = currentUser(authentication);
        RoomResponse response = propertyService.createRoom(mallId, floorId, request, user.getId(), user.getRole().name());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Room created", response));
    }

    @GetMapping("/{mallId}/rooms")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<List<RoomResponse>>> getRoomsByMall(
            Authentication authentication,
            @PathVariable UUID mallId) {
        User user = currentUser(authentication);
        List<RoomResponse> rooms = propertyService.getRoomsByMall(mallId, user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Rooms retrieved", rooms));
    }

    @GetMapping("/{mallId}/rooms/{roomId}")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<RoomResponse>> getRoom(
            Authentication authentication,
            @PathVariable UUID mallId,
            @PathVariable UUID roomId) {
        User user = currentUser(authentication);
        RoomResponse response = propertyService.getRoom(mallId, roomId, user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Room retrieved", response));
    }

    @PutMapping("/{mallId}/rooms/{roomId}")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<RoomResponse>> updateRoom(
            Authentication authentication,
            @PathVariable UUID mallId,
            @PathVariable UUID roomId,
            @Valid @RequestBody RoomRequest request) {
        User user = currentUser(authentication);
        RoomResponse response = propertyService.updateRoom(mallId, roomId, request, user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Room updated", response));
    }

    @DeleteMapping("/{mallId}/rooms/{roomId}")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<Void>> deleteRoom(
            Authentication authentication,
            @PathVariable UUID mallId,
            @PathVariable UUID roomId) {
        User user = currentUser(authentication);
        propertyService.deleteRoom(mallId, roomId, user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Room deleted"));
    }

    @GetMapping("/{mallId}/reports")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<FinancialReportResponse>> getFinancialReport(
            Authentication authentication,
            @PathVariable UUID mallId) {
        User user = currentUser(authentication);
        FinancialReportResponse report = propertyService.getFinancialReport(mallId, user.getId(), user.getRole().name());
        return ResponseEntity.ok(ApiResponse.success("Report retrieved", report));
    }
    @PostMapping("/{mallId}/floors/bulk")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<List<FloorResponse>>> addFloorsBulk(
            Authentication authentication,
            @PathVariable UUID mallId,
            @Valid @RequestBody AddFloorsBulkRequest request) {
        User user = currentUser(authentication);
        List<FloorResponse> floors = propertyService.addFloorsBulk(
                mallId, request, user.getId(), user.getRole().name());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Floors created", floors));
    }
}