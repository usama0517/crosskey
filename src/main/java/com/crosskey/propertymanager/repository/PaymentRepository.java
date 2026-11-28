package com.crosskey.propertymanager.repository;

import com.crosskey.propertymanager.modules.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    List<Payment> findByLeaseId(UUID leaseId);
    Optional<Payment> findByLeaseIdAndDueDate(UUID leaseId, LocalDate dueDate);
    List<Payment> findByStatus(Payment.PaymentStatus status);
    List<Payment> findByLeaseIdAndStatus(UUID leaseId, Payment.PaymentStatus status);

    /** Idempotency check for billing: is there already a payment for this lease + period? */
    boolean existsByLeaseIdAndDueDate(UUID leaseId, LocalDate dueDate);

    /** Tenant's own payments, newest first. */
    @Query("SELECT p FROM Payment p WHERE p.leaseId IN " +
            "(SELECT l.id FROM Lease l WHERE l.tenantId = :tenantId) " +
            "ORDER BY p.dueDate DESC")
    List<Payment> findByTenantId(@Param("tenantId") UUID tenantId);

    /** Tenant's payments filtered by status. */
    @Query("SELECT p FROM Payment p WHERE p.leaseId IN " +
            "(SELECT l.id FROM Lease l WHERE l.tenantId = :tenantId) " +
            "AND p.status = :status ORDER BY p.dueDate DESC")
    List<Payment> findByTenantIdAndStatus(@Param("tenantId") UUID tenantId,
                                          @Param("status") Payment.PaymentStatus status);

    /** Mall payments — all. */
    @Query("SELECT p FROM Payment p WHERE p.leaseId IN " +
            "(SELECT l.id FROM Lease l WHERE l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId))) " +
            "ORDER BY p.dueDate DESC")
    List<Payment> findByMallId(@Param("mallId") UUID mallId);

    /** Mall payments — by status. */
    @Query("SELECT p FROM Payment p WHERE p.leaseId IN " +
            "(SELECT l.id FROM Lease l WHERE l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId))) " +
            "AND p.status = :status ORDER BY p.dueDate DESC")
    List<Payment> findByMallIdAndStatus(@Param("mallId") UUID mallId,
                                        @Param("status") Payment.PaymentStatus status);

    /** Mall pending verifications (receipt uploaded, awaiting staff). */
    @Query("SELECT p FROM Payment p WHERE p.leaseId IN " +
            "(SELECT l.id FROM Lease l WHERE l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId))) " +
            "AND p.status = 'PENDING' AND p.receiptImageUrl IS NOT NULL " +
            "ORDER BY p.tenantUploadedAt ASC")
    List<Payment> findPendingVerificationsForMall(@Param("mallId") UUID mallId);

    /** Overdue candidates: PENDING, no receipt uploaded, past due date. */
    @Query("SELECT p FROM Payment p WHERE p.status = 'PENDING' " +
            "AND p.dueDate < :today")
    List<Payment> findOverdueCandidates(@Param("today") LocalDate today);

    /** All PENDING for a lease (used to prevent duplicate billing). */
    @Query("SELECT p FROM Payment p WHERE p.leaseId = :leaseId AND p.status IN ('PENDING','OVERDUE')")
    List<Payment> findUnpaidByLease(@Param("leaseId") UUID leaseId);
    boolean existsByLeaseIdIn(java.util.List<UUID> leaseIds);


    @Query("SELECT COALESCE(SUM(p.amountPaid), 0) FROM Payment p WHERE p.status = 'VERIFIED'")
    BigDecimal sumVerifiedRevenue();

    @Query("SELECT COALESCE(SUM(p.amountDue), 0) FROM Payment p WHERE p.status IN ('PENDING','OVERDUE')")
    BigDecimal sumPendingRevenue();

    long countByStatus(Payment.PaymentStatus status);
}