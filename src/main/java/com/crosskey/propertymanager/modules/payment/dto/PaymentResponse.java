package com.crosskey.propertymanager.modules.payment.dto;

import com.crosskey.propertymanager.modules.payment.entity.Payment;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Data
@Builder
public class PaymentResponse {
    private UUID id;
    private UUID leaseId;
    private UUID tenantId;
    private String tenantName;
    private String tenantPhone;
    private UUID roomId;
    private String roomNumber;
    private UUID mallId;
    private String mallName;
    private LocalDate dueDate;
    private BigDecimal amountDue;
    private BigDecimal amountPaid;
    private Payment.PaymentStatus status;
    private String receiptImageUrl;
    private String tenantReference;
    private String rejectionReason;
    private LocalDateTime tenantUploadedAt;
    private UUID verifiedBy;
    private LocalDateTime verifiedAt;
    private LocalDateTime createdAt;
}