package com.crosskey.propertymanager.modules.payment.controller;

import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.payment.dto.*;
import com.crosskey.propertymanager.modules.payment.entity.Payment;
import com.crosskey.propertymanager.modules.payment.service.PaymentService;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import com.crosskey.propertymanager.shared.util.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;
    private final com.crosskey.propertymanager.repository.UserRepository userRepository;

    private User currentUser(Authentication auth) {
        UUID userId = (UUID) auth.getPrincipal();
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    // ─── FR-013 — Tenant uploads receipt ───
    @PostMapping("/payments/{paymentId}/upload-receipt")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<PaymentResponse>> uploadReceipt(
            Authentication auth,
            @PathVariable UUID paymentId,
            @RequestParam("receipt") MultipartFile file,
            @RequestParam(required = false) String reference) {
        User me = currentUser(auth);
        PaymentResponse result = paymentService.uploadReceipt(paymentId, me.getId(), file, reference);
        return ResponseEntity.ok(ApiResponse.success("Receipt uploaded, awaiting verification", result));
    }

    // ─── FR-014 — Staff verifies ───
    @PutMapping("/payments/{paymentId}/verify")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<PaymentResponse>> verifyPayment(
            Authentication auth,
            @PathVariable UUID paymentId,
            @RequestBody(required = false) VerifyPaymentRequest request) {
        User me = currentUser(auth);
        java.math.BigDecimal amount = request != null ? request.getAmountPaid() : null;
        PaymentResponse result = paymentService.verifyPayment(paymentId, me.getId(), amount);
        return ResponseEntity.ok(ApiResponse.success("Payment verified", result));
    }

    // ─── FR-014 — Staff rejects ───
    @PutMapping("/payments/{paymentId}/reject")
    @PreAuthorize("hasAnyRole('OWNER', 'MANAGER', 'RECEPTIONIST')")
    public ResponseEntity<ApiResponse<PaymentResponse>> rejectPayment(
            Authentication auth,
            @PathVariable UUID paymentId,
            @Valid @RequestBody RejectPaymentRequest request) {
        User me = currentUser(auth);
        PaymentResponse result = paymentService.rejectPayment(paymentId, me.getId(), request.getReason());
        return ResponseEntity.ok(ApiResponse.success("Payment rejected", result));
    }

    // ─── FR-015 — Tenant history ───
    @GetMapping("/tenants/me/payments")
    @PreAuthorize("hasRole('TENANT')")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> getTenantPayments(
            Authentication auth,
            @RequestParam(required = false) String status) {
        User me = currentUser(auth);
        List<PaymentResponse> payments = (status == null)
                ? paymentService.getTenantPayments(me.getId())
                : paymentService.getTenantPaymentsByStatus(
                me.getId(), Payment.PaymentStatus.valueOf(status.toUpperCase()));
        return ResponseEntity.ok(ApiResponse.success("Payments retrieved", payments));
    }

    // ─── FR-015 — Staff: mall history ───
    @GetMapping("/malls/{mallId}/payments")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> getMallPayments(
            @PathVariable UUID mallId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        Payment.PaymentStatus statusEnum = status == null ? null
                : Payment.PaymentStatus.valueOf(status.toUpperCase());
        List<PaymentResponse> payments = paymentService.getMallPayments(mallId, statusEnum, startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success("Payments retrieved", payments));
    }

    // ─── FR-014 — Pending verifications ───
    @GetMapping("/malls/{mallId}/payments/pending")
    @PreAuthorize("@mallSecurity.isMallStaff(#mallId, authentication)")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> getPendingPayments(@PathVariable UUID mallId) {
        List<PaymentResponse> pending = paymentService.getPendingVerifications(mallId);
        return ResponseEntity.ok(ApiResponse.success("Pending payments retrieved", pending));
    }

    // ─── Billing trigger (manual, for dev/testing) ───
    @Profile("!prod")
    @PostMapping("/admin/billing/run")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER')")
    public ResponseEntity<ApiResponse<Integer>> triggerBilling(Authentication auth) {
        UUID callerId = (UUID) auth.getPrincipal();
        User caller = userRepository.findById(callerId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        int created;
        if (caller.getRole() == com.crosskey.propertymanager.modules.auth.entity.Role.SUPER_ADMIN) {
            created = paymentService.generateMonthlyBills(java.time.LocalDate.now());
        } else {
            created = paymentService.generateMonthlyBillsForOwner(callerId, java.time.LocalDate.now());
        }
        return ResponseEntity.ok(ApiResponse.success("Billing run complete", created));
    }

    // ─── Overdue trigger (manual, for dev/testing) ───
    @Profile("!prod")
    @PostMapping("/admin/overdue/run")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'OWNER')")
    public ResponseEntity<ApiResponse<Integer>> triggerOverdue() {
        int count = paymentService.markOverdue(java.time.LocalDate.now());
        return ResponseEntity.ok(ApiResponse.success("Overdue run complete", count));
    }
    @GetMapping("/owner/payments")
    @PreAuthorize("hasRole('OWNER')")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> getAllOwnerPayments(
            Authentication auth,
            @RequestParam(required = false) UUID mallId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) UUID tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        UUID ownerId = (UUID) auth.getPrincipal();
        List<PaymentResponse> payments = paymentService.getOwnerPayments(
                ownerId, mallId, status, tenantId, page, size);
        return ResponseEntity.ok(ApiResponse.success("Owner payments", payments));
    }
}