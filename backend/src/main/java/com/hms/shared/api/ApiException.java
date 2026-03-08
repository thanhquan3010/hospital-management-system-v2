package com.hms.shared.api;

import java.util.List;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final String errorCode;
    private final List<FieldViolation> fieldViolations;
    private final Long currentVersion;

    public ApiException(HttpStatus status, String errorCode, String message) {
        this(status, errorCode, message, List.of(), null);
    }

    public ApiException(HttpStatus status, String errorCode, String message, Long currentVersion) {
        this(status, errorCode, message, List.of(), currentVersion);
    }

    public ApiException(
            HttpStatus status,
            String errorCode,
            String message,
            List<FieldViolation> fieldViolations,
            Long currentVersion
    ) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
        this.fieldViolations = fieldViolations;
        this.currentVersion = currentVersion;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public List<FieldViolation> getFieldViolations() {
        return fieldViolations;
    }

    public Long getCurrentVersion() {
        return currentVersion;
    }
}

