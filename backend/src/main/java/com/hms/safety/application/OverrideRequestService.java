package com.hms.safety.application;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.hms.safety.api.SafetyApiModels.CreateOverrideRequest;
import com.hms.safety.api.SafetyApiModels.OverrideDecisionRequest;
import com.hms.safety.api.SafetyApiModels.OverrideRequestResponse;
import com.hms.safety.domain.OverrideRequestEntity;
import com.hms.safety.domain.OverrideRequestStatus;
import com.hms.safety.infrastructure.OverrideRequestRepository;
import com.hms.shared.api.ApiException;
import com.hms.shared.api.OperationalMode;
import com.hms.shared.application.DomainEventPublisher;
import com.hms.shared.domain.event.DomainEvent;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OverrideRequestService {
    private final OverrideRequestRepository repository;
    private final DomainEventPublisher domainEventPublisher;
    private final Clock clock;

    public OverrideRequestService(
            OverrideRequestRepository repository,
            DomainEventPublisher domainEventPublisher,
            Clock clock
    ) {
        this.repository = repository;
        this.domainEventPublisher = domainEventPublisher;
        this.clock = clock;
    }

    @Transactional
    public OverrideRequestResponse create(CreateOverrideRequest request, String correlationId) {
        OverrideRequestEntity entity = new OverrideRequestEntity(
                UUID.randomUUID(),
                request.encounterId(),
                request.approvalType(),
                String.join(",", request.requiredRoles()),
                request.reason(),
                OverrideRequestStatus.PENDING.name(),
                request.actorContext().actorId(),
                clock.instant()
        );
        repository.save(entity);
        domainEventPublisher.publish(new DomainEvent(
                UUID.randomUUID().toString(),
                "OverrideRequested",
                "safety",
                entity.getId().toString(),
                request.encounterId(),
                null,
                correlationId,
                request.actorContext().actorId(),
                request.actorContext().role(),
                OperationalMode.NORMAL,
                clock.instant(),
                Map.of(
                        "overrideRequestId", entity.getId().toString(),
                        "approvalType", entity.getApprovalType(),
                        "requiredRoles", request.requiredRoles(),
                        "reason", entity.getReason()
                )
        ));
        return toResponse(entity);
    }

    @Transactional
    public OverrideRequestResponse approve(UUID requestId, OverrideDecisionRequest request, String correlationId) {
        OverrideRequestEntity entity = requirePendingRequest(requestId);
        entity.approve(request.actorContext().actorId(), request.comment(), clock.instant());
        repository.save(entity);
        publishDecisionEvent("OverrideGranted", entity, request, correlationId);
        return toResponse(entity);
    }

    @Transactional
    public OverrideRequestResponse deny(UUID requestId, OverrideDecisionRequest request, String correlationId) {
        OverrideRequestEntity entity = requirePendingRequest(requestId);
        entity.deny(request.actorContext().actorId(), request.comment(), clock.instant());
        repository.save(entity);
        publishDecisionEvent("OverrideDenied", entity, request, correlationId);
        return toResponse(entity);
    }

    private OverrideRequestEntity requirePendingRequest(UUID requestId) {
        OverrideRequestEntity entity = repository.findById(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "OVERRIDE_REQUEST_NOT_FOUND", "Override request not found."));
        if (!OverrideRequestStatus.PENDING.name().equals(entity.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "OVERRIDE_REQUEST_ALREADY_RESOLVED", "Override request has already been resolved.");
        }
        return entity;
    }

    private void publishDecisionEvent(
            String eventType,
            OverrideRequestEntity entity,
            OverrideDecisionRequest request,
            String correlationId
    ) {
        domainEventPublisher.publish(new DomainEvent(
                UUID.randomUUID().toString(),
                eventType,
                "safety",
                entity.getId().toString(),
                entity.getEncounterId(),
                null,
                correlationId,
                request.actorContext().actorId(),
                request.actorContext().role(),
                OperationalMode.NORMAL,
                clock.instant(),
                Map.of(
                        "overrideRequestId", entity.getId().toString(),
                        "comment", request.comment(),
                        "status", entity.getStatus()
                )
        ));
    }

    private OverrideRequestResponse toResponse(OverrideRequestEntity entity) {
        return new OverrideRequestResponse(
                entity.getId().toString(),
                entity.getEncounterId(),
                entity.getApprovalType(),
                List.of(entity.getRequiredRoles().split(",")),
                entity.getReason(),
                entity.getStatus(),
                entity.getRequestedBy(),
                entity.getRequestedAt(),
                entity.getDecidedBy(),
                entity.getDecidedAt(),
                entity.getDecisionComment()
        );
    }
}

