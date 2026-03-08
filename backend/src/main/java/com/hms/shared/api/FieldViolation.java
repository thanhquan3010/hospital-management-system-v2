package com.hms.shared.api;

public record FieldViolation(
        String field,
        String message
) {
}

