package com.crosskey.propertymanager.modules.payment.service;

import com.crosskey.propertymanager.modules.auth.entity.User;
import com.crosskey.propertymanager.modules.notification.entity.Notification;
import com.crosskey.propertymanager.modules.notification.service.NotificationService;
import com.crosskey.propertymanager.modules.payment.dto.PaymentResponse;
import com.crosskey.propertymanager.modules.payment.entity.Payment;
import com.crosskey.propertymanager.modules.payment.entity.Payment.PaymentStatus;
import com.crosskey.propertymanager.modules.property.entity.Floor;
import com.crosskey.propertymanager.modules.property.entity.Room;
import com.crosskey.propertymanager.modules.staff.entity.AuditLog;
import com.crosskey.propertymanager.modules.tenant.entity.Lease;
import com.crosskey.propertymanager.repository.*;
import com.crosskey.propertymanager.shared.exception.BadRequestException;
import com.crosskey.propertymanager.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import com.crosskey.propertymanager.modules.property.entity.Mall;
@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final LeaseRepository leaseRepository;
    private final RoomRepository roomRepository;
    private final FloorRepository floorRepository;
    private final MallRepository mallRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final FileStorageService fileStorageService;
    private final MallAssignmentRepository mallAssignmentRepository;
    private final AuditLogRepository auditLogRepository;

    // ────────────────────────────────────────────────────────
    // FR-013 — Tenant uploads receipt
    // ────────────────────────────────────────────────────────
    @Transactional
    public PaymentResponse uploadReceipt(UUID paymentId, UUID tenantId,
                                         MultipartFile file, String reference) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        // Ownership check — tenant can only upload for their own lease
        Lease lease = leaseRepository.findById(payment.getLeaseId())
                .orElseThrow(() -> new ResourceNotFoundException("Lease not found"));
        if (!lease.getTenantId().equals(tenantId)) {
            throw new BadRequestException("You can only upload receipts for your own payments");
        }

        if (payment.getStatus() == PaymentStatus.VERIFIED) {
            throw new BadRequestException("Payment is already verified");
        }

        String receiptUrl = fileStorageService.storeReceipt(file, paymentId);

        payment.setReceiptImageUrl(receiptUrl);
        payment.setTenantReference(reference);
        payment.setTenantUploadedAt(LocalDateTime.now());
        payment.setStatus(PaymentStatus.PENDING);   // awaiting staff verification
        payment.setRejectionReason(null);           // clear any previous rejection
        payment = paymentRepository.save(payment);

        log.info("Receipt uploaded for payment {} by tenant {}", paymentId, tenantId);
        return toResponse(payment);
    }

    // ────────────────────────────────────────────────────────
    // FR-014 — Staff verifies
    // ────────────────────────────────────────────────────────
    @Transactional
    public PaymentResponse verifyPayment(UUID paymentId, UUID staffId, BigDecimal amountPaid) {
        assertStaffBelongsToMall(staffId, paymentId);
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        if (payment.getStatus() == PaymentStatus.VERIFIED) {
            throw new BadRequestException("Payment is already verified");
        }
        if (payment.getVerifiedBy() != null) {
            throw new BadRequestException("Payment has a verifying staff member already");
        }
        if (payment.getReceiptImageUrl() == null) {
            throw new BadRequestException("Tenant has not uploaded a receipt yet");
        }

        payment.setStatus(PaymentStatus.VERIFIED);
        payment.setAmountPaid(amountPaid != null ? amountPaid : payment.getAmountDue());
        payment.setVerifiedBy(staffId);
        payment.setVerifiedAt(LocalDateTime.now());
        payment = paymentRepository.save(payment);

        audit(staffId, "PAYMENT_VERIFIED", payment.getId(), "PENDING", "VERIFIED");

        // Notify tenant
        Lease lease = leaseRepository.findById(payment.getLeaseId()).orElse(null);
        if (lease != null) {
            notificationService.createNotification(
                    lease.getTenantId(),
                    Notification.NotificationType.PAYMENT_VERIFIED,
                    "Your payment of " + payment.getAmountPaid() + " for "
                            + roomLabel(lease.getRoomId()) + " has been verified."
            );
        }

        log.info("Payment verified: {} by staff {}", paymentId, staffId);
        return toResponse(payment);
    }

    // ────────────────────────────────────────────────────────
    // FR-014 — Staff rejects
    // ────────────────────────────────────────────────────────
    @Transactional
    public PaymentResponse rejectPayment(UUID paymentId, UUID staffId, String reason) {
        assertStaffBelongsToMall(staffId, paymentId);
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        if (payment.getStatus() == PaymentStatus.VERIFIED) {
            throw new BadRequestException("Cannot reject a verified payment");
        }

        payment.setStatus(PaymentStatus.REJECTED);
        payment.setRejectionReason(reason);
        payment.setVerifiedBy(staffId);
        payment.setVerifiedAt(LocalDateTime.now());
        payment = paymentRepository.save(payment);

        audit(staffId, "PAYMENT_REJECTED", payment.getId(), "PENDING", "REJECTED");

        Lease lease = leaseRepository.findById(payment.getLeaseId()).orElse(null);
        if (lease != null) {
            notificationService.createNotification(
                    lease.getTenantId(),
                    Notification.NotificationType.PAYMENT_REJECTED,
                    "Your payment for " + roomLabel(lease.getRoomId())
                            + " was rejected. Reason: " + reason
            );
        }

        log.info("Payment rejected: {} by staff {} - {}", paymentId, staffId, reason);
        return toResponse(payment);
    }

    // ────────────────────────────────────────────────────────
    // FR-015 — History
    // ────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public List<PaymentResponse> getTenantPayments(UUID tenantId) {
        return paymentRepository.findByTenantId(tenantId)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getTenantPaymentsByStatus(UUID tenantId, PaymentStatus status) {
        return paymentRepository.findByTenantIdAndStatus(tenantId, status)
                .stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getMallPayments(UUID mallId, PaymentStatus status,
                                                 LocalDate startDate, LocalDate endDate) {
        List<Payment> payments = (status != null)
                ? paymentRepository.findByMallIdAndStatus(mallId, status)
                : paymentRepository.findByMallId(mallId);

        return payments.stream()
                .filter(p -> startDate == null || !p.getDueDate().isBefore(startDate))
                .filter(p -> endDate == null || !p.getDueDate().isAfter(endDate))
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getPendingVerifications(UUID mallId) {
        return paymentRepository.findPendingVerificationsForMall(mallId)
                .stream().map(this::toResponse).toList();
    }

    // ────────────────────────────────────────────────────────
    // FR-012 — Auto-billing (called by scheduler)
    // ────────────────────────────────────────────────────────
    @Transactional
    public int generateMonthlyBills(LocalDate today) {
        List<Lease> activeLeases = leaseRepository.findByIsActiveTrue();
        int created = 0;

        for (Lease lease : activeLeases) {
            if (lease.getStartDate().isAfter(today)) continue;

            // Compute current billing period's due date
            LocalDate dueDate = computeDueDate(today, lease.getRentDueDay());

            // Idempotency — skip if a payment already exists for this lease + due date
            if (paymentRepository.existsByLeaseIdAndDueDate(lease.getId(), dueDate)) {
                continue;
            }

            Payment payment = Payment.builder()
                    .leaseId(lease.getId())
                    .dueDate(dueDate)
                    .amountDue(BigDecimal.valueOf(lease.getMonthlyRent()))
                    .status(PaymentStatus.PENDING)
                    .build();
            paymentRepository.save(payment);
            created++;

            // Notify tenant of upcoming bill
            notificationService.createNotification(
                    lease.getTenantId(),
                    Notification.NotificationType.RENT_DUE_REMINDER,
                    "New rent bill: " + lease.getMonthlyRent() + " for "
                            + roomLabel(lease.getRoomId()) + " due on " + dueDate
            );
        }

        log.info("Billing run complete: {} new payments created for period starting {}", created, today);
        return created;
    }

    // ────────────────────────────────────────────────────────
    // FR-016 — Mark overdue
    // ────────────────────────────────────────────────────────
    @Transactional
    public int markOverdue(LocalDate today) {
        List<Payment> candidates = paymentRepository.findOverdueCandidates(today);
        int count = 0;
        for (Payment p : candidates) {
            p.setStatus(PaymentStatus.OVERDUE);
            paymentRepository.save(p);
            count++;

            Lease lease = leaseRepository.findById(p.getLeaseId()).orElse(null);
            if (lease != null) {
                notificationService.createNotification(
                        lease.getTenantId(),
                        Notification.NotificationType.OVERDUE_ALERT,
                        "Your rent payment for " + roomLabel(lease.getRoomId())
                                + " was due on " + p.getDueDate() + " and is now overdue."
                );
            }
        }
        if (count > 0) log.info("Marked {} payments as OVERDUE", count);
        return count;
    }

    // ────────────────────────────────────────────────────────
    // Helpers
    // ────────────────────────────────────────────────────────
    private LocalDate computeDueDate(LocalDate today, int dueDay) {
        LocalDate thisMonth = today.withDayOfMonth(Math.min(dueDay, today.lengthOfMonth()));
        if (!thisMonth.isBefore(today)) return thisMonth;
        LocalDate next = today.plusMonths(1);
        return next.withDayOfMonth(Math.min(dueDay, next.lengthOfMonth()));
    }

    private String roomLabel(UUID roomId) {
        if (roomId == null) return "your room";
        return roomRepository.findById(roomId)
                .map(Room::getRoomNumber)
                .map(rn -> "Room " + rn)
                .orElse("your room");
    }

    private void audit(UUID actorId, String action, UUID targetId,
                       String oldValue, String newValue) {
        auditLogRepository.save(AuditLog.builder()
                .actorId(actorId)
                .action(action)
                .targetType("PAYMENT")
                .targetId(targetId)
                .oldValue(oldValue)
                .newValue(newValue)
                .build());
    }

    private PaymentResponse toResponse(Payment p) {
        Lease lease = leaseRepository.findById(p.getLeaseId()).orElse(null);
        User tenant = lease != null ? userRepository.findById(lease.getTenantId()).orElse(null) : null;
        Room room = lease != null ? roomRepository.findById(lease.getRoomId()).orElse(null) : null;
        Floor floor = room != null ? floorRepository.findById(room.getFloorId()).orElse(null) : null;
        UUID mallId = floor != null ? floor.getMallId() : null;
        String mallName = mallId != null
                ? mallRepository.findById(mallId).map(m -> m.getName()).orElse(null) : null;

        return PaymentResponse.builder()
                .id(p.getId())
                .leaseId(p.getLeaseId())
                .tenantId(tenant != null ? tenant.getId() : null)
                .tenantName(tenant != null ? tenant.getFullName() : null)
                .tenantPhone(tenant != null ? tenant.getPhone() : null)
                .roomId(room != null ? room.getId() : null)
                .roomNumber(room != null ? room.getRoomNumber() : null)
                .mallId(mallId)
                .mallName(mallName)
                .dueDate(p.getDueDate())
                .amountDue(p.getAmountDue())
                .amountPaid(p.getAmountPaid())
                .status(p.getStatus())
                .receiptImageUrl(p.getReceiptImageUrl())
                .tenantReference(p.getTenantReference())
                .rejectionReason(p.getRejectionReason())
                .tenantUploadedAt(p.getTenantUploadedAt())
                .verifiedBy(p.getVerifiedBy())
                .verifiedAt(p.getVerifiedAt())
                .createdAt(p.getCreatedAt())
                .build();
    }
    private void assertStaffBelongsToMall(UUID staffId, UUID paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        Lease lease = leaseRepository.findById(payment.getLeaseId())
                .orElseThrow(() -> new ResourceNotFoundException("Lease not found"));
        Room room = roomRepository.findById(lease.getRoomId())
                .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
        Floor floor = floorRepository.findById(room.getFloorId())
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found"));
        UUID mallId = floor.getMallId();

        User staff = userRepository.findById(staffId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean allowed;
        if (staff.getRole() == com.crosskey.propertymanager.modules.auth.entity.Role.OWNER) {
            allowed = mallRepository.existsByIdAndOwnerId(mallId, staffId);
        } else {
            allowed = mallAssignmentRepository.existsByUserIdAndMallId(staffId, mallId);
        }

        if (!allowed) {
            throw new BadRequestException("You do not have access to this payment's mall");
        }
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getOwnerPayments(
            UUID ownerId, UUID mallId, String status, UUID tenantId, int page, int size) {

        List<Mall> ownedMalls = mallRepository.findByOwnerId(ownerId);
        if (ownedMalls.isEmpty()) return List.of();

        List<UUID> mallIds = ownedMalls.stream().map(Mall::getId).toList();
        if (mallId != null) {
            if (!mallIds.contains(mallId)) {
                throw new BadRequestException("You do not own this mall");
            }
            mallIds = List.of(mallId);
        }

        List<Payment> allPayments = new java.util.ArrayList<>();
        for (UUID mid : mallIds) {
            allPayments.addAll(paymentRepository.findByMallId(mid));
        }

        java.util.stream.Stream<Payment> stream = allPayments.stream();
        if (status != null && !status.isBlank()) {
            PaymentStatus st = PaymentStatus.valueOf(status.toUpperCase());
            stream = stream.filter(p -> p.getStatus() == st);
        }

        if (tenantId != null) {
            stream = stream.filter(p -> {
                Lease lease = leaseRepository.findById(p.getLeaseId()).orElse(null);
                return lease != null && lease.getTenantId().equals(tenantId);
            });
        }

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);

        return stream
                .skip((long) safePage * safeSize)
                .limit(safeSize)
                .map(this::toResponse)
                .toList();
    }
    @Transactional
    public int generateMonthlyBillsForOwner(UUID ownerId, LocalDate today) {
        List<Mall> ownerMalls = mallRepository.findByOwnerId(ownerId);
        List<UUID> mallIds = ownerMalls.stream().map(Mall::getId).toList();

        List<Lease> ownerLeases = new java.util.ArrayList<>();
        for (UUID mallId : mallIds) {
            ownerLeases.addAll(leaseRepository.findActiveByMallId(mallId));
        }

        int created = 0;
        for (Lease lease : ownerLeases) {
            if (lease.getStartDate().isAfter(today)) continue;

            LocalDate dueDate = computeDueDate(today, lease.getRentDueDay());
            if (paymentRepository.existsByLeaseIdAndDueDate(lease.getId(), dueDate)) continue;

            Payment payment = Payment.builder()
                    .leaseId(lease.getId())
                    .dueDate(dueDate)
                    .amountDue(BigDecimal.valueOf(lease.getMonthlyRent()))
                    .status(PaymentStatus.PENDING)
                    .build();
            paymentRepository.save(payment);
            created++;

            notificationService.createNotification(
                    lease.getTenantId(),
                    Notification.NotificationType.RENT_DUE_REMINDER,
                    "New rent bill: " + lease.getMonthlyRent() + " for "
                            + roomLabel(lease.getRoomId()) + " due on " + dueDate
            );
        }
        log.info("Owner billing run complete: {} new payments for owner {}", created, ownerId);
        return created;
    }

}