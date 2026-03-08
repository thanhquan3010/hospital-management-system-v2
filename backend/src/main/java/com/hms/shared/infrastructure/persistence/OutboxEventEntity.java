package com.hms.shared.infrastructure.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "outbox_events")
public class OutboxEventEntity {
    @Id
    @Column(name = "event_id", nullable = false)
    private String eventId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "source_module", nullable = false)
    private String sourceModule;

    @Column(name = "aggregate_id", nullable = false)
    private String aggregateId;

    @Column(name = "encounter_id")
    private String encounterId;

    @Column(name = "patient_id")
    private String patientId;

    @Column(name = "correlation_id", nullable = false)
    private String correlationId;

    @Column(name = "actor_id", nullable = false)
    private String actorId;

    @Column(name = "actor_role", nullable = false)
    private String actorRole;

    @Column(name = "operational_mode", nullable = false)
    private String operationalMode;

    @Column(name = "payload", nullable = false, columnDefinition = "text")
    private String payload;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected OutboxEventEntity() {
    }

    public OutboxEventEntity(
            String eventId,
            String eventType,
            String sourceModule,
            String aggregateId,
            String encounterId,
            String patientId,
            String correlationId,
            String actorId,
            String actorRole,
            String operationalMode,
            String payload,
            Instant createdAt
    ) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.sourceModule = sourceModule;
        this.aggregateId = aggregateId;
        this.encounterId = encounterId;
        this.patientId = patientId;
        this.correlationId = correlationId;
        this.actorId = actorId;
        this.actorRole = actorRole;
        this.operationalMode = operationalMode;
        this.payload = payload;
        this.createdAt = createdAt;
    }

    public String getEventId() {
        return eventId;
    }
}

