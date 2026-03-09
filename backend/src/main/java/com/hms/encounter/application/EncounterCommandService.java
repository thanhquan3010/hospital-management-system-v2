package com.hms.encounter.application;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.hms.encounter.api.EncounterApiModels.AcceptHandoffRequest;
import com.hms.encounter.api.EncounterApiModels.ActivateOrdersRequest;
import com.hms.encounter.api.EncounterApiModels.CloseEncounterRequest;
import com.hms.encounter.api.EncounterApiModels.MarkReadyForDischargeRequest;
import com.hms.encounter.api.EncounterApiModels.OpenEncounterRequest;
import com.hms.encounter.api.EncounterApiModels.RequestHandoffRequest;
import com.hms.encounter.api.EncounterApiModels.TransitionRequest;
import com.hms.encounter.domain.EncounterEntity;
import com.hms.encounter.domain.EncounterState;
import com.hms.encounter.domain.HandoffEntity;
import com.hms.encounter.domain.HandoffStatus;
import com.hms.encounter.domain.HandoffUrgency;
import com.hms.encounter.domain.TransitionType;
import com.hms.encounter.infrastructure.EncounterRepository;
import com.hms.encounter.infrastructure.HandoffRepository;
import com.hms.patientidentity.infrastructure.PatientRepository;
import com.hms.shared.api.ActorContext;
import com.hms.shared.api.ApiException;
import com.hms.shared.api.BlockingReason;
import com.hms.shared.api.CommandOutcome;
import com.hms.shared.api.CommandResult;
import com.hms.shared.api.EventReference;
import com.hms.shared.api.OperationalMode;
import com.hms.shared.api.StaffRole;
import com.hms.shared.application.DomainEventPublisher;
import com.hms.shared.domain.event.DomainEvent;
import com.hms.tasks.domain.TaskEntity;
import com.hms.tasks.domain.TaskType;
import com.hms.tasks.domain.TaskStatus;
import com.hms.tasks.infrastructure.TaskRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EncounterCommandService {
    private final EncounterRepository encounterRepository;
    private final HandoffRepository handoffRepository;
    private final TaskRepository taskRepository;
    private final PatientRepository patientRepository;
    private final DomainEventPublisher domainEventPublisher;
    private final Clock clock;

    public EncounterCommandService(
            EncounterRepository encounterRepository,
            HandoffRepository handoffRepository,
            TaskRepository taskRepository,
            PatientRepository patientRepository,
            DomainEventPublisher domainEventPublisher,
            Clock clock
    ) {
        this.encounterRepository = encounterRepository;
        this.handoffRepository = handoffRepository;
        this.taskRepository = taskRepository;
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
                clock.instant(),
                null,
                null,
                null,
                null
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
        return successResult(encounter, TransitionType.OPEN_ENCOUNTER, null, EncounterState.REGISTERED.name(), List.of(event));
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
        return successResult(encounter, TransitionType.ACTIVATE_ORDERS, fromState, EncounterState.ORDERS_ACTIVE.name(), List.of(event));
    }

    @Transactional
    public CommandResult startTreatment(UUID encounterId, TransitionRequest request, String correlationId) {
        return transition(encounterId, request, correlationId, EncounterState.ORDERS_ACTIVE, EncounterState.TREATMENT_IN_PROGRESS,
                TransitionType.START_TREATMENT, "EncounterTreatmentStarted");
    }

    @Transactional
    public CommandResult requestHandoff(UUID encounterId, RequestHandoffRequest request, String correlationId) {
        EncounterEntity encounter = requireEncounter(encounterId);
        requireVersion(encounter, request.expectedVersion());
        requireState(encounter, EncounterState.TREATMENT_IN_PROGRESS);
        requireCurrentResponsibleActor(encounter, request.actorContext());
        requireClinicalActor(request.actorContext());
        requireSupportedHandoffRole(request.targetRole());

        handoffRepository.findByEncounterIdAndStatus(encounterId, HandoffStatus.PENDING.name()).ifPresent(existing -> {
            throw new ApiException(HttpStatus.CONFLICT, "PENDING_HANDOFF_EXISTS", "Only one pending handoff is allowed.");
        });

        String fromState = encounter.getState();
        Instant requestedAt = clock.instant();
        Instant timeoutAt = calculateTimeout(encounter.getArchetype(), requestedAt);
        UUID handoffId = UUID.randomUUID();
        String targetUserId = normalizeOptional(request.targetUserId());
        String targetDepartmentId = targetUserId == null ? normalizeOptional(request.targetDepartmentId()) : null;

        HandoffEntity handoff = new HandoffEntity(
                handoffId,
                encounterId,
                request.targetRole().name(),
                targetUserId,
                targetDepartmentId,
                request.urgency().name(),
                request.clinicalSummary(),
                serializeList(request.openOrderIds()),
                serializeList(request.pendingTaskIds()),
                serializeList(request.blockers()),
                requestedAt,
                timeoutAt,
                null,
                null,
                null,
                HandoffStatus.PENDING.name()
        );
        encounter.requestHandoff(request.clinicalSummary(), targetDepartmentId, request.targetRole().name(), requestedAt);

        handoffRepository.save(handoff);
        encounterRepository.save(encounter);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("handoffId", handoffId.toString());
        payload.put("encounterVersion", encounter.getBusinessVersion());
        payload.put("fromState", fromState);
        payload.put("toState", EncounterState.HANDOFF_PENDING.name());
        payload.put("targetRole", request.targetRole().name());
        payload.put("urgency", request.urgency().name());
        payload.put("requestedAt", requestedAt.toString());
        payload.put("timeoutAt", timeoutAt.toString());
        payload.put("clinicalSummary", request.clinicalSummary());
        payload.put("reason", request.reason());
        if (targetUserId != null) {
            payload.put("targetUserId", targetUserId);
        }
        if (targetDepartmentId != null) {
            payload.put("targetDepartmentId", targetDepartmentId);
        }
        if (request.openOrderIds() != null && !request.openOrderIds().isEmpty()) {
            payload.put("openOrderIds", request.openOrderIds());
        }
        if (request.pendingTaskIds() != null && !request.pendingTaskIds().isEmpty()) {
            payload.put("pendingTaskIds", request.pendingTaskIds());
        }
        if (request.blockers() != null && !request.blockers().isEmpty()) {
            payload.put("blockers", request.blockers());
        }

        DomainEvent event = event(
                "HandoffPending",
                encounter,
                request.actorContext().actorId(),
                request.actorContext().role(),
                correlationId,
                payload
        );
        domainEventPublisher.publish(event);
        return successResult(encounter, TransitionType.REQUEST_HANDOFF, fromState, EncounterState.HANDOFF_PENDING.name(), List.of(event));
    }

    @Transactional
    public CommandResult acceptHandoff(UUID encounterId, UUID handoffId, AcceptHandoffRequest request, String correlationId) {
        EncounterEntity encounter = requireEncounter(encounterId);
        requireVersion(encounter, request.expectedVersion());
        requireState(encounter, EncounterState.HANDOFF_PENDING);
        requireClinicalActor(request.actorContext());

        HandoffEntity handoff = handoffRepository.findByHandoffIdAndEncounterId(handoffId, encounterId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "HANDOFF_NOT_FOUND", "Handoff not found."));

        if (!HandoffStatus.PENDING.name().equals(handoff.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "HANDOFF_NOT_PENDING", "Only pending handoffs can be accepted.");
        }
        Instant acceptedAt = clock.instant();
        if (handoff.getTimeoutAt() != null && acceptedAt.isAfter(handoff.getTimeoutAt())) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "HANDOFF_EXPIRED",
                    "Pending handoff expired and can no longer be accepted."
            );
        }
        requireMatchingReceivingActor(handoff, request.actorContext());

        String fromState = encounter.getState();
        encounter.acceptHandoff(
                request.actorContext().departmentId(),
                request.actorContext().actorId(),
                request.actorContext().role().name(),
                acceptedAt
        );
        handoff.accept(acceptedAt, request.actorContext().actorId(), normalizeOptional(request.comment()));

        encounterRepository.save(encounter);
        handoffRepository.save(handoff);

        DomainEvent acceptedEvent = event(
                "HandoffAccepted",
                encounter,
                request.actorContext().actorId(),
                request.actorContext().role(),
                correlationId,
                payload(
                        "handoffId", handoffId.toString(),
                        "encounterVersion", encounter.getBusinessVersion(),
                        "fromState", fromState,
                        "toState", EncounterState.TREATMENT_IN_PROGRESS.name(),
                        "acceptedAt", acceptedAt.toString(),
                        "receivingRole", request.actorContext().role().name(),
                        "receivingUserId", request.actorContext().actorId(),
                        "comment", normalizeOptional(request.comment())
                )
        );
        DomainEvent resumedEvent = event(
                "EncounterTreatmentResumed",
                encounter,
                request.actorContext().actorId(),
                request.actorContext().role(),
                correlationId,
                payload(
                        "handoffId", handoffId.toString(),
                        "encounterVersion", encounter.getBusinessVersion(),
                        "fromState", fromState,
                        "toState", EncounterState.TREATMENT_IN_PROGRESS.name(),
                        "resumedAt", acceptedAt.toString(),
                        "receivingRole", request.actorContext().role().name(),
                        "receivingUserId", request.actorContext().actorId()
                )
        );
        domainEventPublisher.publish(acceptedEvent);
        domainEventPublisher.publish(resumedEvent);
        return successResult(
                encounter,
                TransitionType.ACCEPT_HANDOFF,
                fromState,
                EncounterState.TREATMENT_IN_PROGRESS.name(),
                List.of(acceptedEvent, resumedEvent)
        );
    }

    @Transactional
    public CommandResult markReadyForDischarge(UUID encounterId, MarkReadyForDischargeRequest request, String correlationId) {
        EncounterEntity encounter = requireEncounter(encounterId);
        requireVersion(encounter, request.expectedVersion());
        requireState(encounter, EncounterState.TREATMENT_IN_PROGRESS);
        requireDoctor(request.actorContext());
        requireCurrentResponsibleActor(encounter, request.actorContext());
        requireCompleteDischargeChecklist(request);

        List<String> gateIds = new ArrayList<>();
        List<BlockingReason> blockingReasons = new ArrayList<>();

        handoffRepository.findByEncounterIdAndStatus(encounterId, HandoffStatus.PENDING.name()).ifPresent(handoff -> {
            gateIds.add("GATE-HANDOFF-CLEAR");
            blockingReasons.add(new BlockingReason(
                    "PENDING_HANDOFF_EXISTS",
                    "A pending handoff must be accepted or withdrawn before discharge.",
                    "encounter",
                    "HIGH"
            ));
        });

        List<TaskEntity> openDischargeBlockerTasks = taskRepository.findByEncounterIdAndTypeAndStatusOrderByCreatedAtDesc(
                encounterId,
                TaskType.DISCHARGE_BLOCKER_RESOLUTION.name(),
                TaskStatus.OPEN.name()
        );
        if (!openDischargeBlockerTasks.isEmpty()) {
            gateIds.add("GATE-NO-BLOCKING-TASKS");
            blockingReasons.add(new BlockingReason(
                    "OPEN_BLOCKING_TASKS",
                    "Open blocking tasks must be completed before discharge.",
                    "tasks",
                    "HIGH"
            ));
        }

        String fromState = encounter.getState();
        if (!blockingReasons.isEmpty()) {
            List<String> blockingTaskIds = openDischargeBlockerTasks.stream().map(task -> task.getId().toString()).toList();
            List<String> blockingCodes = blockingReasons.stream().map(BlockingReason::code).toList();
            DomainEvent blockedEvent = event(
                    "DischargeBlocked",
                    encounter,
                    request.actorContext().actorId(),
                    request.actorContext().role(),
                    correlationId,
                    payload(
                            "encounterVersion", encounter.getBusinessVersion(),
                            "attemptedFromState", fromState,
                            "attemptedToState", EncounterState.READY_FOR_DISCHARGE.name(),
                            "gateIds", gateIds,
                            "blockingCodes", blockingCodes,
                            "blockingTaskIds", blockingTaskIds,
                            "details", request.reason()
                    )
            );
            domainEventPublisher.publish(blockedEvent);
            return blockedResult(
                    encounter,
                    TransitionType.MARK_READY_FOR_DISCHARGE,
                    fromState,
                    EncounterState.READY_FOR_DISCHARGE.name(),
                    gateIds,
                    blockingReasons,
                    List.of(blockedEvent)
            );
        }

        Instant readyAt = clock.instant();
        encounter.markReadyForDischarge(
                request.dischargeNoteCompleted(),
                request.followUpInstructionsPresent(),
                request.prescriptionReviewed(),
                request.labResultsReviewed(),
                request.patientIdentityVerified(),
                readyAt
        );
        encounterRepository.save(encounter);

        DomainEvent event = event(
                "EncounterReadyForDischarge",
                encounter,
                request.actorContext().actorId(),
                request.actorContext().role(),
                correlationId,
                payload(
                        "encounterVersion", encounter.getBusinessVersion(),
                        "fromState", fromState,
                        "toState", EncounterState.READY_FOR_DISCHARGE.name(),
                        "readyAt", readyAt.toString(),
                        "summary", request.reason()
                )
        );
        domainEventPublisher.publish(event);
        return successResult(
                encounter,
                TransitionType.MARK_READY_FOR_DISCHARGE,
                fromState,
                EncounterState.READY_FOR_DISCHARGE.name(),
                List.of(event)
        );
    }

    @Transactional
    public CommandResult closeEncounter(UUID encounterId, CloseEncounterRequest request, String correlationId) {
        EncounterEntity encounter = requireEncounter(encounterId);
        requireVersion(encounter, request.expectedVersion());
        requireState(encounter, EncounterState.READY_FOR_DISCHARGE);
        requireDoctor(request.actorContext());
        requireCurrentResponsibleActor(encounter, request.actorContext());

        String fromState = encounter.getState();
        Instant closedAt = clock.instant();
        encounter.closeEncounter(request.closureSummary(), request.finalDisposition(), closedAt);
        encounterRepository.save(encounter);

        DomainEvent event = event(
                "EncounterClosed",
                encounter,
                request.actorContext().actorId(),
                request.actorContext().role(),
                correlationId,
                payload(
                        "encounterVersion", encounter.getBusinessVersion(),
                        "fromState", fromState,
                        "toState", EncounterState.CLOSED.name(),
                        "closedAt", closedAt.toString(),
                        "finalDisposition", request.finalDisposition(),
                        "closureSummary", request.closureSummary()
                )
        );
        domainEventPublisher.publish(event);
        return successResult(encounter, TransitionType.CLOSE_ENCOUNTER, fromState, EncounterState.CLOSED.name(), List.of(event));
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
        return successResult(encounter, transitionType, fromState, nextState.name(), List.of(event));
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

    private void requireSupportedHandoffRole(StaffRole targetRole) {
        if (targetRole != StaffRole.NURSE && targetRole != StaffRole.DOCTOR) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "INVALID_HANDOFF_TARGET_ROLE",
                    "Only NURSE or DOCTOR can receive a clinical handoff."
            );
        }
    }

    private void requireClinicalActor(ActorContext actorContext) {
        if (actorContext.role() != StaffRole.NURSE && actorContext.role() != StaffRole.DOCTOR) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN_TRANSITION",
                    "Actor role " + actorContext.role() + " cannot perform this clinical transition."
            );
        }
    }

    private void requireDoctor(ActorContext actorContext) {
        if (actorContext.role() != StaffRole.DOCTOR) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN_TRANSITION",
                    "Actor role " + actorContext.role() + " cannot perform this transition."
            );
        }
    }

    private void requireCurrentResponsibleActor(EncounterEntity encounter, ActorContext actorContext) {
        if (encounter.getResponsibleRole() != null && !encounter.getResponsibleRole().equals(actorContext.role().name())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN_TRANSITION",
                    "Actor role " + actorContext.role() + " does not match the current responsible role."
            );
        }
        if (encounter.getResponsibleUserId() != null && !encounter.getResponsibleUserId().equals(actorContext.actorId())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN_TRANSITION",
                    "Actor " + actorContext.actorId() + " is not the current responsible clinician."
            );
        }
    }

    private void requireMatchingReceivingActor(HandoffEntity handoff, ActorContext actorContext) {
        if (!handoff.getTargetRole().equals(actorContext.role().name())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN_TRANSITION",
                    "Actor role " + actorContext.role() + " does not match the receiving handoff role."
            );
        }
        if (handoff.getTargetUserId() != null) {
            if (!handoff.getTargetUserId().equals(actorContext.actorId())) {
                throw new ApiException(
                        HttpStatus.FORBIDDEN,
                        "FORBIDDEN_TRANSITION",
                        "Actor " + actorContext.actorId() + " is not the designated receiving clinician."
                );
            }
            return;
        }
        if (handoff.getTargetDepartmentId() != null && !handoff.getTargetDepartmentId().equals(actorContext.departmentId())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "FORBIDDEN_TRANSITION",
                    "Actor department " + actorContext.departmentId() + " does not match the receiving handoff department."
            );
        }
    }

    private void requireCompleteDischargeChecklist(MarkReadyForDischargeRequest request) {
        if (!request.dischargeNoteCompleted()
                || !request.followUpInstructionsPresent()
                || !request.prescriptionReviewed()
                || !request.labResultsReviewed()
                || !request.patientIdentityVerified()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "DISCHARGE_CHECKLIST_INCOMPLETE",
                    "All discharge checklist items must be completed before requesting discharge readiness."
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

    private Instant calculateTimeout(String archetype, Instant requestedAt) {
        return switch (archetype) {
            case "EMERGENCY_VISIT" -> requestedAt.plusSeconds(5 * 60);
            case "OUTPATIENT_CONSULTATION" -> requestedAt.plusSeconds(10 * 60);
            default -> requestedAt.plusSeconds(15 * 60);
        };
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String serializeList(List<String> values) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        return String.join("||", values);
    }

    private Map<String, Object> payload(Object... values) {
        Map<String, Object> payload = new LinkedHashMap<>();
        for (int index = 0; index < values.length; index += 2) {
            Object value = values[index + 1];
            if (value != null) {
                payload.put((String) values[index], value);
            }
        }
        return payload;
    }

    private DomainEvent event(
            String eventType,
            EncounterEntity encounter,
            String actorId,
            StaffRole role,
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
            List<DomainEvent> events
    ) {
        return result(
                encounter,
                transitionType,
                fromState,
                toState,
                CommandOutcome.APPLIED,
                List.of(),
                List.of(),
                events
        );
    }

    private CommandResult blockedResult(
            EncounterEntity encounter,
            TransitionType transitionType,
            String fromState,
            String toState,
            List<String> gateIds,
            List<BlockingReason> blockingReasons,
            List<DomainEvent> events
    ) {
        return result(
                encounter,
                transitionType,
                fromState,
                toState,
                CommandOutcome.BLOCKED,
                gateIds,
                blockingReasons,
                events
        );
    }

    private CommandResult result(
            EncounterEntity encounter,
            TransitionType transitionType,
            String fromState,
            String toState,
            CommandOutcome outcome,
            List<String> gateIds,
            List<BlockingReason> blockingReasons,
            List<DomainEvent> events
    ) {
        List<EventReference> emittedEvents = events.stream()
                .map(event -> new EventReference(event.eventId(), event.eventType(), event.sourceModule()))
                .toList();
        String auditReference = events.isEmpty() ? UUID.randomUUID().toString() : events.getLast().eventId();

        return new CommandResult(
                UUID.randomUUID().toString(),
                encounter.getId().toString(),
                transitionType.name(),
                fromState,
                toState,
                outcome,
                gateIds,
                blockingReasons,
                List.of(),
                emittedEvents,
                false,
                auditReference,
                encounter.getBusinessVersion()
        );
    }
}
