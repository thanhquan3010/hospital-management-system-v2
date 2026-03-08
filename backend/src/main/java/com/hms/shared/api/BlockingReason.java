package com.hms.shared.api;

public record BlockingReason(
        String code,
        String message,
        String ownerModule,
        String severity
) {
}

