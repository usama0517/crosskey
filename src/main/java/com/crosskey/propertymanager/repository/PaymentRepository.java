package com.crosskey.propertymanager.repository;



import com.crosskey.propertymanager.modules.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    List<Payment> findByLeaseId(UUID leaseId);
    Optional<Payment> findByLeaseIdAndDueDate(UUID leaseId, LocalDate dueDate);
    List<Payment> findByStatus(Payment.PaymentStatus status);

    @Query("SELECT p FROM Payment p WHERE p.leaseId IN " +
            "(SELECT l.id FROM Lease l WHERE l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId)))")
    List<Payment> findByMallId(UUID mallId);

    @Query("SELECT p FROM Payment p WHERE p.leaseId IN " +
            "(SELECT l.id FROM Lease l WHERE l.roomId IN " +
            "(SELECT r.id FROM Room r WHERE r.floorId IN " +
            "(SELECT f.id FROM Floor f WHERE f.mallId = :mallId))) " +
            "AND p.status = :status")
    List<Payment> findByMallIdAndStatus(UUID mallId, Payment.PaymentStatus status);

    List<Payment> findByLeaseIdAndStatus(UUID leaseId, Payment.PaymentStatus status);
}