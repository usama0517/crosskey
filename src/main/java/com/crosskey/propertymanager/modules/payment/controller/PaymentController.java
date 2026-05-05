package com.crosskey.propertymanager.modules.payment.controller;



import com.crosskey.propertymanager.modules.payment.service.PaymentService;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    // Tenant uploads receipt
    @PostMapping("/payments/{paymentId}/upload-receipt")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<String>> uploadReceipt(
            @PathVariable String paymentId,
            @RequestParam("receipt") MultipartFile file,
            @RequestParam(required = false) String reference) {
        return ResponseEntity.ok(ApiResponse.success("Receipt upload endpoint ready for payment: " + paymentId));
    }

    // Staff verifies payment
    @PutMapping("/payments/{paymentId}/verify")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<String>> verifyPayment(@PathVariable String paymentId) {
        return ResponseEntity.ok(ApiResponse.success("Payment verification endpoint ready - ID: " + paymentId));
    }

    // Staff rejects payment
    @PutMapping("/payments/{paymentId}/reject")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<String>> rejectPayment(
            @PathVariable String paymentId,
            @RequestBody Map<String, String> request) {
        return ResponseEntity.ok(ApiResponse.success("Payment rejection endpoint ready - ID: " + paymentId));
    }

    // Payment history for tenant (own)
    @GetMapping("/tenants/me/payments")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<String>> getTenantPayments() {
        return ResponseEntity.ok(ApiResponse.success("Tenant payment history endpoint ready"));
    }

    // Payment history for admin (per mall)
    @GetMapping("/malls/{mallId}/payments")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<String>> getMallPayments(
            @PathVariable String mallId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate) {
        return ResponseEntity.ok(ApiResponse.success("Mall payment history endpoint ready for mall: " + mallId));
    }

    // Pending verifications for staff
    @GetMapping("/malls/{mallId}/payments/pending")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<String>> getPendingPayments(@PathVariable String mallId) {
        return ResponseEntity.ok(ApiResponse.success("Pending payments endpoint ready for mall: " + mallId));
    }
}
