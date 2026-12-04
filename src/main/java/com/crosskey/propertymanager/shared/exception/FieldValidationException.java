package com.crosskey.propertymanager.shared.exception;

import lombok.Getter;

import java.util.Map;

/**
 * Thrown when a request is valid JSON but fails a business rule that is tied to
 * a specific field. The global handler renders {@code { errors: { field: message } } }
 * so the frontend can highlight the offending input instead of showing a banner.
 */
@Getter
public class FieldValidationException extends RuntimeException {

    private final Map<String, String> errors;

    public FieldValidationException(Map<String, String> errors) {
        super("Validation failed");
        this.errors = errors;
    }

    public FieldValidationException(String field, String message) {
        this(Map.of(field, message));
    }
}
