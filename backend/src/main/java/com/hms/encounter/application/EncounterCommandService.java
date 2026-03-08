package com.hms.encounter.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.hms.encounter.api.EncounterApiModels.ActivateOrdersRequest;
import com.hms.encounter.api.EncounterApiModels.OpenEncounterRequest;
import com.hms.encounter.api.EncounterApiModels.TransitionRequest;
import com.hms.encounter.domain.EncounterEntity;
import com.hms.encounter.domain.EncounterState;
import com.hms.encounter.domain.TransitionType;
import com.hms.encounter.infrastructure.EncounterRepository;
import com.hms.patientidentity.infrastructure.PatientRepository;
import com.hms.shared.api.ApiException;
import com.hms.shared.api.CommandOutcome;
import com.hms.shared.api.CommandResult;
import com.hms.shared.api.EventReference;
import com.hms.shared.api.OperationalMode;
import com.hms.shared.application.DomainEventPublisher;
import com.hms.shared.domain.event.DomainEvent;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EncounterCommandService {
    private final EncounterRepository encounterRepository;
    private final PatientRepository patientRepository;
    private final DomainEventPublisher domainEventPublisher;
    private final Clock clock;

    public EncounterCommandService(
            EncounterRepository encounterRepository,
            PatientRepository patientRepository,
            DomainEventPublisher domainEventPublisher,
            Clock clock
    ) {
        this.encounterRepository = encounterRepository;
        this.patientRepository = patientRepository;
        this.domainEventPublisher = domainEventPublisher;
        this.clock = clock;
    }

    @Transactional
    public CommandResult openEncounter(OpenEncounterRequest request, String correlationId) {
        UUID patientId = parseUuid(request.patientId(), "patientId");
        patientRepository.findById(patientId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PATIENT_NOT_FOUND", "Patient not found."));

        EncounterEntity encounter = new EncounterEntity(
                UUID.randomUUID(),
                patientId,
                request.archetype().name(),
                EncounterState.REGISTERED.name(),
                request.reason(),
                request.actorContext().departmentId(),
                request.actorContext().actorId(),
                request.actorContext().role().name(),
                TransitionType.OPEN_ENCOUNTER.name(),
                1,
                request.openedAt(),
                clock.instant()
        );
        encounterRepository.save(encounter);

        DomainEvent event = event(
                "EncounterOpened",
                encounter,
                request.actorContext().actorId(),
                request.actorContext().role(),
                correlationId,
                Map.of(
                        "reason", request.reason(),
                        "encounterVersion", encounter.getBusinessVersion(),
                        "state", encounter.getState(),
                        "archetype", encounter.getArchetype()
                )
        );
        domainEventPublisher.publish(event);
        return successResult(encounter, TransitionType.OPEN_ENCOUNTER, null, EncounterState.REGISTERED.name(), event);
    }

    @Transactional
    public CommandResult checkIn(UUID encounterId, TransitionRequest request, String correlationId) {
        return transition(encounterId, request, correlationId, EncounterState.REGISTERED, EncounterState.CHECKED_IN,
                TransitionType.CHECK_IN, "EncounterCheckedIn");
    }

    @Transactional
    public CommandResult startAssessment(UUID encounterId, TransitionRequest request, String correlationId) {
        return transition(encounterId, request, correlationId, EncounterState.CHECKED_IN, EncounterState.UNDER_ASSESSMENT,
                TransitionType.START_ASSESSMENT, "EncounterAssessmentStarted");
    }

    @Transactional
    public CommandResult startConsultation(UUID encounterId, TransitionRequest request, String correlationId) {
        return transition(encounterId, request, correlationId, EncounterState.UNDER_ASSESSMENT, EncounterState.UNDER_CONSULTATION,
                TransitionType.START_CONSULTATION, "EncounterConsultationStarted");
    }

    @Transactional
    public CommandResult activateOrders(UUID encounterId, ActivateOrdersRequest request, String correlationId) {
        EncounterEntity encounter = requireEncounter(encounterId);
        requireVersion(encounter, request.expectedVersion());
        requireState(encounter, EncounterState.UNDER_CONSULTATION);

        String fromState = encounter.getState();
        encounter.transitionTo(
                EncounterState.ORDERS_ACTIVE,
                TransitionType.ACTIVATE_ORDERS,
                request.actorContext().actorId(),
                request.actorContext().role().name(),
                clock.instant()
        );
        encounterRepository.save(encounter);

        DomainEvent event = event(
                "EncounterOrdersActivated",
                encounter,
                request.actorContext().actorId(),
                request.actorContext().role(),
                correlationId,
                Map.of(
                        "activationReason", request.activationReason(),
                        "initialOrderScope", request.initialOrderScope(),
                        "encounterVersion", encounter.getBusinessVersion()
                )
        );
        domainEventPublisher.publish(event);
        return successResult(encounter, TransitionType.ACTIVATE_ORDERS, fromState, EncounterState.ORDERS_ACTIVE.name(), event);
    }

    @Transactional
    public CommandResult startTreatment(UUID encounterId, TransitionRequest request, String correlationId) {
        return transition(encounterId, request, correlationId, EncounterState.ORDERS_ACTIVE, EncounterState.TREATMENT_IN_PROGRESS,
                TransitionType.START_TREATMENT, "EncounterTreatmentStarted");
    }

    private CommandResult transition(
            UUID encounterId,
            TransitionRequest request,
            String correlationId,
            EncounterState expectedState,
            EncounterState nextState,
            TransitionType transitionType,
            String eventType
    ) {
        EncounterEntity encounter = requireEncounter(encounterId);
        requireVersion(encounter, request.expectedVersion());
        requireState(encounter, expectedState);

        String fromState = encounter.getState();
        encounter.transitionTo(nextState, transitionType, request.actorContext().actorId(), request.actorContext().role().name(), clock.instant());
        encounterRepository.save(encounter);

        DomainEvent event = event(
                eventType,
                encounter,
                request.actorContext().actorId(),
                request.actorContext().role(),
                correlationId,
                Map.of(
                        "reason", request.reason(),
                        "fromState", fromState,
                        "toState", nextState.name(),
                        "encounterVersion", encounter.getBusinessVersion()
                )
        );
        domainEventPublisher.publish(event);
        return successResult(encounter, transitionType, fromState, nextState.name(), event);
    }

    private EncounterEntity requireEncounter(UUID encounterId) {
        return encounterRepository.findById(encounterId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ENCOUNTER_NOT_FOUND", "Encounter not found."));
    }

    private void requireState(EncounterEntity encounter, EncounterState expectedState) {
        if (!expectedState.name().equals(encounter.getState())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "FORBIDDEN_TRANSITION",
                    "Encounter state " + encounter.getState() + " does not allow this transition."
            );
        }
    }

    private void requireVersion(EncounterEntity encounter, Long expectedVersion) {
        if (encounter.getBusinessVersion() != expectedVersion) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "STALE_ENCOUNTER_VERSION",
                    "Encounter version " + encounter.getBusinessVersion() + " does not match expected version " + expectedVersion + ".",
                    encounter.getBusinessVersion()
            );
        }
    }

    private UUID parseUuid(String value, String fieldName) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "VALIDATION_FAILED", fieldName + " must be a valid UUID.");
        }
    }

    private DomainEvent event(
            String eventType,
            EncounterEntity encounter,
            String actorId,
            com.hms.shared.api.StaffRole role,
            String correlationId,
            Map<String, Object> payload
    ) {
        return new DomainEvent(
                UUID.randomUUID().toString(),
                eventType,
                "encounter",
                encounter.getId().toString(),
                encounter.getId().toString(),
                encounter.getPatientId().toString(),
                correlationId,
                actorId,
                role,
                OperationalMode.NORMAL,
                clock.instant(),
                payload
        );
    }

    private CommandResult successResult(
            EncounterEntity encounter,
            TransitionType transitionType,
            String fromState,
            String toState,
            DomainEvent event
    ) {
        return new CommandResult(
                UUID.randomUUID().toString(),
                encounter.getId().toString(),
                transitionType.name(),
                fromState,
                toState,
                CommandOutcome.APPLIED,
                List.of(),
                List.of(),
                List.of(),
                List.of(new EventReference(event.eventId(), event.eventType(), event.sourceModule())),
                false,
                event.eventId(),
                encounter.getBusinessVersion()
        );
    }
}
