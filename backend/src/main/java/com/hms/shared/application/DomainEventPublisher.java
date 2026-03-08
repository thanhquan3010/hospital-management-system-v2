package com.hms.shared.application;

import java.time.Clock;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hms.shared.domain.event.DomainEvent;
import com.hms.shared.domain.event.StoredDomainEventNotification;
import com.hms.shared.infrastructure.persistence.AuditEventEntity;
import com.hms.shared.infrastructure.persistence.AuditEventRepository;
import com.hms.shared.infrastructure.persistence.OutboxEventEntity;
import com.hms.shared.infrastructure.persistence.OutboxEventRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DomainEventPublisher {
    private final ObjectMapper objectMapper;
    private final OutboxEventRepository outboxEventRepository;
    private final AuditEventRepository auditEventRepository;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final Clock clock;

    public DomainEventPublisher(
            ObjectMapper objectMapper,
            OutboxEventRepository outboxEventRepository,
            AuditEventRepository auditEventRepository,
            ApplicationEventPublisher applicationEventPublisher,
            Clock clock
    ) {
        this.objectMapper = objectMapper;
        this.outboxEventRepository = outboxEventRepository;
        this.auditEventRepository = auditEventRepository;
        this.applicationEventPublisher = applicationEventPublisher;
        this.clock = clock;
    }

    @Transactional
    public void publish(DomainEvent domainEvent) {
        String payload = serializePayload(domainEvent);
        outboxEventRepository.save(
                new OutboxEventEntity(
                        domainEvent.eventId(),
                        domainEvent.eventType(),
                        domainEvent.sourceModule(),
                        domainEvent.aggregateId(),
                        domainEvent.encounterId(),
                        domainEvent.patientId(),
                        domainEvent.correlationId(),
                        domainEvent.actorId(),
                        domainEvent.role().name(),
                        domainEvent.operationalMode().name(),
                        payload,
                        clock.instant()
                )
        );
        auditEventRepository.save(
                new AuditEventEntity(
                        domainEvent.eventId(),
                        domainEvent.eventType(),
                        domainEvent.sourceModule(),
                        domainEvent.aggregateId(),
                        domainEvent.encounterId(),
                        domainEvent.patientId(),
                        domainEvent.correlationId(),
                        domainEvent.actorId(),
                        domainEvent.role().name(),
                        payload,
                        clock.instant()
                )
        );
        applicationEventPublisher.publishEvent(new StoredDomainEventNotification(domainEvent));
    }

    private String serializePayload(DomainEvent domainEvent) {
        try {
            return objectMapper.writeValueAsString(domainEvent);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to serialize domain event payload", exception);
        }
    }
}

