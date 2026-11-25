package com.crosskey.propertymanager.modules.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RejectPaymentRequest {
    @NotBlank(message = "Rejection reason is required")
    @Size(max = 500)
    private String reason;
}