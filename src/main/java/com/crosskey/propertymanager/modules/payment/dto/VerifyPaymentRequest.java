package com.crosskey.propertymanager.modules.payment.dto;

import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class VerifyPaymentRequest {
    /** Optional — if null, defaults to amountDue. */
    @Positive
    private BigDecimal amountPaid;
}