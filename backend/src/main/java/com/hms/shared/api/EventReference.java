package com.hms.shared.api;

public record EventReference(
        String eventId,
        String eventType,
        String sourceModule
) {
}

