package com.hms.shared.domain.event;

import java.time.Instant;
import java.util.Map;

import com.hms.shared.api.OperationalMode;
import com.hms.shared.api.StaffRole;

public record DomainEvent(
        String eventId,
        String eventType,
        String sourceModule,
        String aggregateId,
        String encounterId,
        String patientId,
        String correlationId,
        String actorId,
        StaffRole role,
        OperationalMode operationalMode,
        Instant timestamp,
        Map<String, Object> payload
) {
}

