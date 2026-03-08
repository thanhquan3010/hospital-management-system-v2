package com.hms.shared.api;

import java.util.List;

public record ApiErrorResponse(
        String errorCode,
        String message,
        String correlationId,
        List<FieldViolation> fieldErrors,
        Long currentVersion
) {
}

