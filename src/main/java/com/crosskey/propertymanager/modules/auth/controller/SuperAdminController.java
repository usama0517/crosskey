package com.crosskey.propertymanager.modules.auth.controller;



import com.crosskey.propertymanager.shared.util.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth/super-admin")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminController {

    // Placeholder - will be implemented when needed
    @GetMapping("/owners")
    public ResponseEntity<ApiResponse<String>> listOwners() {
        return ResponseEntity.ok(ApiResponse.success("Owners list endpoint ready", null));
    }
}