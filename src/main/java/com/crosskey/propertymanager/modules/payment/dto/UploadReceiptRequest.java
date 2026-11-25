package com.crosskey.propertymanager.modules.payment.dto;

import lombok.Data;

/** Not a RequestBody — form fields come via @RequestParam in the controller. */
@Data
public class UploadReceiptRequest {
    private String reference;
}