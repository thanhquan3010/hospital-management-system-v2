package com.hms.encounter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.encounter.api.EncounterApiModels.AcceptHandoffRequest;
import com.hms.encounter.api.EncounterApiModels.CloseEncounterRequest;
import com.hms.encounter.api.EncounterApiModels.MarkReadyForDischargeRequest;
import com.hms.encounter.api.EncounterApiModels.OpenEncounterRequest;
import com.hms.encounter.api.EncounterApiModels.RequestHandoffRequest;
import com.hms.encounter.api.EncounterApiModels.TransitionRequest;
import com.hms.encounter.application.EncounterCommandService;
import com.hms.encounter.domain.EncounterArchetype;
import com.hms.encounter.domain.EncounterEntity;
import com.hms.encounter.domain.EncounterState;
import com.hms.encounter.domain.HandoffEntity;
import com.hms.encounter.domain.HandoffStatus;
import com.hms.encounter.domain.HandoffUrgency;
import com.hms.encounter.domain.TransitionType;
import com.hms.encounter.infrastructure.EncounterRepository;
import com.hms.encounter.infrastructure.HandoffRepository;
import com.hms.patientidentity.domain.PatientEntity;
import com.hms.patientidentity.infrastructure.PatientRepository;
import com.hms.shared.api.ActorContext;
import com.hms.shared.api.ApiException;
import com.hms.shared.api.CommandOutcome;
import com.hms.shared.api.CommandResult;
import com.hms.shared.api.StaffRole;
import com.hms.shared.application.DomainEventPublisher;
import com.hms.shared.domain.event.DomainEvent;
import com.hms.tasks.domain.TaskEntity;
import com.hms.tasks.domain.TaskPriority;
import com.hms.tasks.domain.TaskStatus;
import com.hms.tasks.domain.TaskType;
import com.hms.tasks.infrastructure.TaskRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EncounterCommandServiceTest {
    @Mock
    private EncounterRepository encounterRepository;
    @Mock
    private HandoffRepository handoffRepository;
    @Mock
    private TaskRepository taskRepository;
    @Mock
    private PatientRepository patientRepository;
    @Mock
    private DomainEventPublisher domainEventPublisher;

    private EncounterCommandService service;
    private Clock clock;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-03-09T00:00:00Z"), ZoneOffset.UTC);
        service = new EncounterCommandService(
                encounterRepository,
                handoffRepository,
                taskRepository,
                patientRepository,
                domainEventPublisher,
                clock
        );
    }

    @Test
    void openEncounterCreatesEncounterAtRegisteredState() {
        UUID patientId = UUID.randomUUID();
        when(patientRepository.findById(patientId)).thenReturn(Optional.of(
                new PatientEntity(
                        patientId,
                        "HN-001",
                        "PID-001",
                        "Jane Doe",
                        "jane doe",
                        java.time.LocalDate.of(1990, 1, 1),
                        "FEMALE",
                        Instant.now(clock),
                        Instant.now(clock)
                )
        ));
        when(encounterRepository.save(any(EncounterEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommandResult result = service.openEncounter(
                new OpenEncounterRequest(
                        patientId.toString(),
                        EncounterArchetype.EMERGENCY_VISIT,
                        Instant.now(clock),
                        "ER intake",
                        new ActorContext("usr-1", StaffRole.RECEPTIONIST, "dep-er")
                ),
                "corr-1"
        );

        assertThat(result.toState()).isEqualTo(EncounterState.REGISTERED.name());
        assertThat(result.transitionType()).isEqualTo(TransitionType.OPEN_ENCOUNTER.name());
        assertThat(result.encounterVersion()).isEqualTo(1L);
        verify(domainEventPublisher).publish(any());
    }

    @Test
    void requestHandoffPublishesDocsAlignedPendingEvent() {
        setServiceClock("2026-03-09T00:42:00Z");
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.TREATMENT_IN_PROGRESS, StaffRole.DOCTOR, "usr-doc-1", 6)
        ));
        when(handoffRepository.findByEncounterIdAndStatus(encounterId, HandoffStatus.PENDING.name())).thenReturn(Optional.empty());
        when(encounterRepository.save(any(EncounterEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommandResult result = service.requestHandoff(
                encounterId,
                new RequestHandoffRequest(
                        6L,
                        StaffRole.NURSE,
                        "usr-nurse-2",
                        null,
                        HandoffUrgency.HIGH,
                        "shift transfer",
                        "Patient stabilized after treatment.",
                        List.of("ord-1"),
                        List.of("tsk-1"),
                        List.of(),
                        Instant.parse("2030-03-09T00:15:00Z"),
                        new ActorContext("usr-doc-1", StaffRole.DOCTOR, "dep-er")
                ),
                "corr-2"
        );

        ArgumentCaptor<DomainEvent> eventCaptor = ArgumentCaptor.forClass(DomainEvent.class);
        ArgumentCaptor<HandoffEntity> handoffCaptor = ArgumentCaptor.forClass(HandoffEntity.class);
        ArgumentCaptor<EncounterEntity> encounterCaptor = ArgumentCaptor.forClass(EncounterEntity.class);
        verify(domainEventPublisher).publish(eventCaptor.capture());
        verify(handoffRepository).save(handoffCaptor.capture());
        verify(encounterRepository).save(encounterCaptor.capture());
        DomainEvent event = eventCaptor.getValue();
        HandoffEntity handoff = handoffCaptor.getValue();
        EncounterEntity savedEncounter = encounterCaptor.getValue();

        assertThat(result.transitionType()).isEqualTo(TransitionType.REQUEST_HANDOFF.name());
        assertThat(result.toState()).isEqualTo(EncounterState.HANDOFF_PENDING.name());
        assertThat(result.encounterVersion()).isEqualTo(7L);
        assertThat(event.eventType()).isEqualTo("HandoffPending");
        assertThat(handoff.getRequestedAt()).isEqualTo(Instant.parse("2026-03-09T00:42:00Z"));
        assertThat(handoff.getTimeoutAt()).isEqualTo(Instant.parse("2026-03-09T00:47:00Z"));
        assertThat(savedEncounter.getHandoffRequestedAt()).isEqualTo(Instant.parse("2026-03-09T00:42:00Z"));
        assertThat(handoff.getTargetDepartmentId()).isNull();
        assertThat(event.payload()).containsEntry("targetRole", StaffRole.NURSE.name());
        assertThat(event.payload()).containsEntry("targetUserId", "usr-nurse-2");
        assertThat(event.payload()).containsEntry("clinicalSummary", "Patient stabilized after treatment.");
        assertThat(event.payload()).containsEntry("requestedAt", "2026-03-09T00:42:00Z");
        assertThat(event.payload()).containsEntry("timeoutAt", "2026-03-09T00:47:00Z");
        assertThat(event.payload()).doesNotContainKey("targetDepartmentId");
    }

    @Test
    void requestQueueOwnedHandoffPersistsTargetDepartmentInHandoffAndEvent() {
        setServiceClock("2026-03-09T00:42:00Z");
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.TREATMENT_IN_PROGRESS, StaffRole.DOCTOR, "usr-doc-1", 6)
        ));
        when(handoffRepository.findByEncounterIdAndStatus(encounterId, HandoffStatus.PENDING.name())).thenReturn(Optional.empty());
        when(encounterRepository.save(any(EncounterEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.requestHandoff(
                encounterId,
                new RequestHandoffRequest(
                        6L,
                        StaffRole.NURSE,
                        null,
                        "dep-ward",
                        HandoffUrgency.HIGH,
                        "shift transfer",
                        "Patient stabilized after treatment.",
                        List.of("ord-1"),
                        List.of("tsk-1"),
                        List.of(),
                        Instant.parse("2030-03-09T00:15:00Z"),
                        new ActorContext("usr-doc-1", StaffRole.DOCTOR, "dep-er")
                ),
                "corr-2b"
        );

        ArgumentCaptor<DomainEvent> eventCaptor = ArgumentCaptor.forClass(DomainEvent.class);
        ArgumentCaptor<HandoffEntity> handoffCaptor = ArgumentCaptor.forClass(HandoffEntity.class);
        ArgumentCaptor<EncounterEntity> encounterCaptor = ArgumentCaptor.forClass(EncounterEntity.class);
        verify(domainEventPublisher).publish(eventCaptor.capture());
        verify(handoffRepository).save(handoffCaptor.capture());
        verify(encounterRepository).save(encounterCaptor.capture());

        assertThat(handoffCaptor.getValue().getTargetDepartmentId()).isEqualTo("dep-ward");
        assertThat(encounterCaptor.getValue().getHandoffTargetDepartmentId()).isEqualTo("dep-ward");
        assertThat(eventCaptor.getValue().payload()).containsEntry("targetDepartmentId", "dep-ward");
        assertThat(eventCaptor.getValue().payload()).doesNotContainKey("targetUserId");
    }

    @Test
    void requestHandoffRejectsDuplicatePendingHandoff() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.TREATMENT_IN_PROGRESS, StaffRole.DOCTOR, "usr-doc-1", 6)
        ));
        when(handoffRepository.findByEncounterIdAndStatus(encounterId, HandoffStatus.PENDING.name()))
                .thenReturn(Optional.of(pendingHandoff(encounterId, StaffRole.NURSE, "usr-nurse-2")));

        assertThatThrownBy(() -> service.requestHandoff(
                encounterId,
                new RequestHandoffRequest(
                        6L,
                        StaffRole.NURSE,
                        "usr-nurse-2",
                        null,
                        HandoffUrgency.HIGH,
                        "shift transfer",
                        "Clinical summary",
                        List.of(),
                        List.of(),
                        List.of(),
                        Instant.parse("2026-03-09T00:15:00Z"),
                        new ActorContext("usr-doc-1", StaffRole.DOCTOR, "dep-er")
                ),
                "corr-3"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("pending handoff");
    }

    @Test
    void acceptHandoffAcceptsPendingHandoffExactlyAtTimeout() {
        setServiceClock("2026-03-09T00:20:00Z");
        UUID encounterId = UUID.randomUUID();
        UUID handoffId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.HANDOFF_PENDING, StaffRole.DOCTOR, "usr-doc-1", 7)
        ));
        when(handoffRepository.findByHandoffIdAndEncounterId(handoffId, encounterId))
                .thenReturn(Optional.of(pendingHandoff(encounterId, handoffId, StaffRole.NURSE, "usr-nurse-2", null)));
        when(encounterRepository.save(any(EncounterEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommandResult result = service.acceptHandoff(
                encounterId,
                handoffId,
                new AcceptHandoffRequest(
                        7L,
                        Instant.parse("2030-03-09T00:20:00Z"),
                        "Accepted for ward follow-up",
                        new ActorContext("usr-nurse-2", StaffRole.NURSE, "dep-ward")
                ),
                "corr-4"
        );

        ArgumentCaptor<DomainEvent> eventCaptor = ArgumentCaptor.forClass(DomainEvent.class);
        ArgumentCaptor<HandoffEntity> handoffCaptor = ArgumentCaptor.forClass(HandoffEntity.class);
        verify(domainEventPublisher, times(2)).publish(eventCaptor.capture());
        verify(handoffRepository).save(handoffCaptor.capture());
        HandoffEntity savedHandoff = handoffCaptor.getValue();
        DomainEvent acceptedEvent = eventCaptor.getAllValues().get(0);
        DomainEvent resumedEvent = eventCaptor.getAllValues().get(1);

        assertThat(result.transitionType()).isEqualTo(TransitionType.ACCEPT_HANDOFF.name());
        assertThat(result.toState()).isEqualTo(EncounterState.TREATMENT_IN_PROGRESS.name());
        assertThat(result.encounterVersion()).isEqualTo(8L);
        assertThat(savedHandoff.getAcceptedAt()).isEqualTo(Instant.parse("2026-03-09T00:20:00Z"));
        assertThat(eventCaptor.getAllValues()).extracting(DomainEvent::eventType)
                .containsExactly("HandoffAccepted", "EncounterTreatmentResumed");
        assertThat(acceptedEvent.payload()).containsEntry("acceptedAt", "2026-03-09T00:20:00Z");
        assertThat(resumedEvent.payload()).containsEntry("resumedAt", "2026-03-09T00:20:00Z");
    }

    @Test
    void acceptQueueOwnedHandoffRejectsDepartmentMismatch() {
        UUID encounterId = UUID.randomUUID();
        UUID handoffId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.HANDOFF_PENDING, StaffRole.DOCTOR, "usr-doc-1", 7)
        ));
        when(handoffRepository.findByHandoffIdAndEncounterId(handoffId, encounterId))
                .thenReturn(Optional.of(pendingHandoff(encounterId, handoffId, StaffRole.NURSE, null, "dep-ward")));

        assertThatThrownBy(() -> service.acceptHandoff(
                encounterId,
                handoffId,
                new AcceptHandoffRequest(
                        7L,
                        Instant.parse("2026-03-09T00:20:00Z"),
                        null,
                        new ActorContext("usr-nurse-2", StaffRole.NURSE, "dep-icu")
                ),
                "corr-4b"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("receiving handoff department");
    }

    @Test
    void acceptUserTargetedHandoffIgnoresDepartmentMismatch() {
        UUID encounterId = UUID.randomUUID();
        UUID handoffId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.HANDOFF_PENDING, StaffRole.DOCTOR, "usr-doc-1", 7)
        ));
        when(handoffRepository.findByHandoffIdAndEncounterId(handoffId, encounterId))
                .thenReturn(Optional.of(pendingHandoff(encounterId, handoffId, StaffRole.NURSE, "usr-nurse-2", "dep-ward")));
        when(encounterRepository.save(any(EncounterEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommandResult result = service.acceptHandoff(
                encounterId,
                handoffId,
                new AcceptHandoffRequest(
                        7L,
                        Instant.parse("2026-03-09T00:20:00Z"),
                        null,
                        new ActorContext("usr-nurse-2", StaffRole.NURSE, "dep-icu")
                ),
                "corr-4c"
        );

        assertThat(result.toState()).isEqualTo(EncounterState.TREATMENT_IN_PROGRESS.name());
        verify(handoffRepository).save(any(HandoffEntity.class));
    }

    @Test
    void acceptHandoffRejectsActorMismatch() {
        UUID encounterId = UUID.randomUUID();
        UUID handoffId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.HANDOFF_PENDING, StaffRole.DOCTOR, "usr-doc-1", 7)
        ));
        when(handoffRepository.findByHandoffIdAndEncounterId(handoffId, encounterId))
                .thenReturn(Optional.of(pendingHandoff(encounterId, handoffId, StaffRole.NURSE, "usr-nurse-2", null)));

        assertThatThrownBy(() -> service.acceptHandoff(
                encounterId,
                handoffId,
                new AcceptHandoffRequest(
                        7L,
                        Instant.parse("2026-03-09T00:20:00Z"),
                        null,
                        new ActorContext("usr-nurse-3", StaffRole.NURSE, "dep-ward")
                ),
                "corr-5"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("designated receiving clinician");
    }

    @Test
    void acceptHandoffRejectsExpiredPendingHandoffBeforeAnySideEffects() {
        setServiceClock("2026-03-09T00:20:01Z");
        UUID encounterId = UUID.randomUUID();
        UUID handoffId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.HANDOFF_PENDING, StaffRole.DOCTOR, "usr-doc-1", 7)
        ));
        when(handoffRepository.findByHandoffIdAndEncounterId(handoffId, encounterId))
                .thenReturn(Optional.of(pendingHandoff(encounterId, handoffId, StaffRole.NURSE, "usr-nurse-2", null)));

        assertThatThrownBy(() -> service.acceptHandoff(
                encounterId,
                handoffId,
                new AcceptHandoffRequest(
                        7L,
                        Instant.parse("2030-03-09T00:20:00Z"),
                        "Accepted for ward follow-up",
                        new ActorContext("usr-nurse-2", StaffRole.NURSE, "dep-ward")
                ),
                "corr-5b"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("expired");

        verify(encounterRepository, never()).save(any());
        verify(handoffRepository, never()).save(any());
        verify(domainEventPublisher, never()).publish(any());
    }

    @Test
    void acceptHandoffRejectsWrongHandoffStatus() {
        UUID encounterId = UUID.randomUUID();
        UUID handoffId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.HANDOFF_PENDING, StaffRole.DOCTOR, "usr-doc-1", 7)
        ));
        when(handoffRepository.findByHandoffIdAndEncounterId(handoffId, encounterId))
                .thenReturn(Optional.of(acceptedHandoff(encounterId, handoffId)));

        assertThatThrownBy(() -> service.acceptHandoff(
                encounterId,
                handoffId,
                new AcceptHandoffRequest(
                        7L,
                        Instant.parse("2026-03-09T00:20:00Z"),
                        null,
                        new ActorContext("usr-nurse-2", StaffRole.NURSE, "dep-ward")
                ),
                "corr-6"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("pending handoffs");
    }

    @Test
    void markReadyForDischargeSucceedsWhenChecklistAndGatesPass() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.TREATMENT_IN_PROGRESS, StaffRole.DOCTOR, "usr-doc-2", 8)
        ));
        when(handoffRepository.findByEncounterIdAndStatus(encounterId, HandoffStatus.PENDING.name())).thenReturn(Optional.empty());
        when(taskRepository.findByEncounterIdAndTypeAndStatusOrderByCreatedAtDesc(
                encounterId,
                TaskType.DISCHARGE_BLOCKER_RESOLUTION.name(),
                TaskStatus.OPEN.name()
        )).thenReturn(List.of());
        when(encounterRepository.save(any(EncounterEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommandResult result = service.markReadyForDischarge(
                encounterId,
                new MarkReadyForDischargeRequest(
                        8L,
                        true,
                        true,
                        true,
                        true,
                        true,
                        "all criteria met",
                        new ActorContext("usr-doc-2", StaffRole.DOCTOR, "dep-ward")
                ),
                "corr-7"
        );

        assertThat(result.outcome()).isEqualTo(CommandOutcome.APPLIED);
        assertThat(result.toState()).isEqualTo(EncounterState.READY_FOR_DISCHARGE.name());
        verify(domainEventPublisher).publish(any());
    }

    @Test
    void markReadyForDischargeIgnoresUnrelatedOpenTasks() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.TREATMENT_IN_PROGRESS, StaffRole.DOCTOR, "usr-doc-2", 8)
        ));
        when(handoffRepository.findByEncounterIdAndStatus(encounterId, HandoffStatus.PENDING.name())).thenReturn(Optional.empty());
        when(taskRepository.findByEncounterIdAndTypeAndStatusOrderByCreatedAtDesc(
                encounterId,
                TaskType.DISCHARGE_BLOCKER_RESOLUTION.name(),
                TaskStatus.OPEN.name()
        )).thenReturn(List.of());
        when(encounterRepository.save(any(EncounterEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommandResult result = service.markReadyForDischarge(
                encounterId,
                new MarkReadyForDischargeRequest(
                        8L,
                        true,
                        true,
                        true,
                        true,
                        true,
                        "ready despite unrelated tasks",
                        new ActorContext("usr-doc-2", StaffRole.DOCTOR, "dep-ward")
                ),
                "corr-7a"
        );

        assertThat(result.outcome()).isEqualTo(CommandOutcome.APPLIED);
        verify(taskRepository).findByEncounterIdAndTypeAndStatusOrderByCreatedAtDesc(
                encounterId,
                TaskType.DISCHARGE_BLOCKER_RESOLUTION.name(),
                TaskStatus.OPEN.name()
        );
        verify(taskRepository, never()).findByEncounterIdAndStatusOrderByCreatedAtDesc(encounterId, TaskStatus.OPEN.name());
    }

    @Test
    void markReadyForDischargeRejectsForeignDoctor() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.TREATMENT_IN_PROGRESS, StaffRole.DOCTOR, "usr-doc-2", 8)
        ));

        assertThatThrownBy(() -> service.markReadyForDischarge(
                encounterId,
                new MarkReadyForDischargeRequest(
                        8L,
                        true,
                        true,
                        true,
                        true,
                        true,
                        "ready attempt",
                        new ActorContext("usr-doc-9", StaffRole.DOCTOR, "dep-ward")
                ),
                "corr-7b"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("current responsible clinician");
    }

    @Test
    void markReadyForDischargeBlocksWhenPendingHandoffExists() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.TREATMENT_IN_PROGRESS, StaffRole.DOCTOR, "usr-doc-2", 8)
        ));
        when(handoffRepository.findByEncounterIdAndStatus(encounterId, HandoffStatus.PENDING.name()))
                .thenReturn(Optional.of(pendingHandoff(encounterId, StaffRole.NURSE, null)));
        when(taskRepository.findByEncounterIdAndTypeAndStatusOrderByCreatedAtDesc(
                encounterId,
                TaskType.DISCHARGE_BLOCKER_RESOLUTION.name(),
                TaskStatus.OPEN.name()
        )).thenReturn(List.of());

        CommandResult result = service.markReadyForDischarge(
                encounterId,
                new MarkReadyForDischargeRequest(
                        8L,
                        true,
                        true,
                        true,
                        true,
                        true,
                        "ready attempt",
                        new ActorContext("usr-doc-2", StaffRole.DOCTOR, "dep-ward")
                ),
                "corr-8"
        );

        assertThat(result.outcome()).isEqualTo(CommandOutcome.BLOCKED);
        assertThat(result.gateIds()).contains("GATE-HANDOFF-CLEAR");
        assertThat(result.blockingReasons()).extracting(reason -> reason.code()).contains("PENDING_HANDOFF_EXISTS");
    }

    @Test
    void markReadyForDischargeBlocksWhenOpenDischargeBlockerTasksRemain() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.TREATMENT_IN_PROGRESS, StaffRole.DOCTOR, "usr-doc-2", 8)
        ));
        when(handoffRepository.findByEncounterIdAndStatus(encounterId, HandoffStatus.PENDING.name())).thenReturn(Optional.empty());
        when(taskRepository.findByEncounterIdAndTypeAndStatusOrderByCreatedAtDesc(
                encounterId,
                TaskType.DISCHARGE_BLOCKER_RESOLUTION.name(),
                TaskStatus.OPEN.name()
        )).thenReturn(List.of(openDischargeBlockerTask(encounterId)));

        CommandResult result = service.markReadyForDischarge(
                encounterId,
                new MarkReadyForDischargeRequest(
                        8L,
                        true,
                        true,
                        true,
                        true,
                        true,
                        "ready attempt",
                        new ActorContext("usr-doc-2", StaffRole.DOCTOR, "dep-ward")
                ),
                "corr-9"
        );

        assertThat(result.outcome()).isEqualTo(CommandOutcome.BLOCKED);
        assertThat(result.gateIds()).contains("GATE-NO-BLOCKING-TASKS");
        assertThat(result.blockingReasons()).extracting(reason -> reason.code()).contains("OPEN_BLOCKING_TASKS");
    }

    @Test
    void markReadyForDischargeRejectsIncompleteChecklist() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.TREATMENT_IN_PROGRESS, StaffRole.DOCTOR, "usr-doc-2", 8)
        ));

        assertThatThrownBy(() -> service.markReadyForDischarge(
                encounterId,
                new MarkReadyForDischargeRequest(
                        8L,
                        true,
                        true,
                        false,
                        true,
                        true,
                        "ready attempt",
                        new ActorContext("usr-doc-2", StaffRole.DOCTOR, "dep-ward")
                ),
                "corr-10"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("checklist");
    }

    @Test
    void closeEncounterPersistsClosureOutcome() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.READY_FOR_DISCHARGE, StaffRole.DOCTOR, "usr-doc-2", 9)
        ));
        when(encounterRepository.save(any(EncounterEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CommandResult result = service.closeEncounter(
                encounterId,
                new CloseEncounterRequest(
                        9L,
                        "Discharged home after stable review.",
                        "HOME",
                        new ActorContext("usr-doc-2", StaffRole.DOCTOR, "dep-ward")
                ),
                "corr-11"
        );

        assertThat(result.outcome()).isEqualTo(CommandOutcome.APPLIED);
        assertThat(result.toState()).isEqualTo(EncounterState.CLOSED.name());
        assertThat(result.encounterVersion()).isEqualTo(10L);
    }

    @Test
    void closeEncounterRejectsForeignDoctor() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.READY_FOR_DISCHARGE, StaffRole.DOCTOR, "usr-doc-2", 9)
        ));

        assertThatThrownBy(() -> service.closeEncounter(
                encounterId,
                new CloseEncounterRequest(
                        9L,
                        "Discharged home after stable review.",
                        "HOME",
                        new ActorContext("usr-doc-9", StaffRole.DOCTOR, "dep-ward")
                ),
                "corr-11b"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("current responsible clinician");
    }

    @Test
    void closeEncounterRejectsWrongCurrentState() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                encounter(encounterId, EncounterState.TREATMENT_IN_PROGRESS, StaffRole.DOCTOR, "usr-doc-2", 8)
        ));

        assertThatThrownBy(() -> service.closeEncounter(
                encounterId,
                new CloseEncounterRequest(
                        8L,
                        "Discharged home after stable review.",
                        "HOME",
                        new ActorContext("usr-doc-2", StaffRole.DOCTOR, "dep-ward")
                ),
                "corr-12"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("does not allow this transition");
    }

    private EncounterEntity encounter(UUID encounterId, EncounterState state, StaffRole role, String actorId, long version) {
        return new EncounterEntity(
                encounterId,
                UUID.randomUUID(),
                EncounterArchetype.EMERGENCY_VISIT.name(),
                state.name(),
                "ER intake",
                "dep-er",
                actorId,
                role.name(),
                TransitionType.OPEN_ENCOUNTER.name(),
                version,
                Instant.now(clock),
                Instant.now(clock),
                null,
                null,
                null,
                null
        );
    }

    private HandoffEntity pendingHandoff(UUID encounterId, StaffRole targetRole, String targetUserId) {
        return pendingHandoff(encounterId, UUID.randomUUID(), targetRole, targetUserId, null);
    }

    private HandoffEntity pendingHandoff(
            UUID encounterId,
            UUID handoffId,
            StaffRole targetRole,
            String targetUserId,
            String targetDepartmentId
    ) {
        return new HandoffEntity(
                handoffId,
                encounterId,
                targetRole.name(),
                targetUserId,
                targetDepartmentId,
                HandoffUrgency.HIGH.name(),
                "Clinical summary",
                null,
                null,
                null,
                Instant.parse("2026-03-09T00:15:00Z"),
                Instant.parse("2026-03-09T00:20:00Z"),
                null,
                null,
                null,
                HandoffStatus.PENDING.name()
        );
    }

    private HandoffEntity acceptedHandoff(UUID encounterId, UUID handoffId) {
        return new HandoffEntity(
                handoffId,
                encounterId,
                StaffRole.NURSE.name(),
                "usr-nurse-2",
                null,
                HandoffUrgency.HIGH.name(),
                "Clinical summary",
                null,
                null,
                null,
                Instant.parse("2026-03-09T00:15:00Z"),
                Instant.parse("2026-03-09T00:20:00Z"),
                Instant.parse("2026-03-09T00:18:00Z"),
                "usr-nurse-2",
                null,
                HandoffStatus.ACCEPTED.name()
        );
    }

    private TaskEntity openDischargeBlockerTask(UUID encounterId) {
        return new TaskEntity(
                UUID.randomUUID(),
                encounterId,
                null,
                TaskType.DISCHARGE_BLOCKER_RESOLUTION.name(),
                TaskStatus.OPEN.name(),
                TaskPriority.HIGH.name(),
                StaffRole.DOCTOR.name(),
                "usr-doc-2",
                "Resolve discharge blockers",
                "Task still open",
                "GATE-NO-BLOCKING-TASKS",
                "OPEN_BLOCKING_TASKS",
                "discharge-block|" + encounterId,
                Instant.now(clock),
                Instant.now(clock),
                null,
                null
        );
    }

    private void setServiceClock(String now) {
        clock = Clock.fixed(Instant.parse(now), ZoneOffset.UTC);
        service = new EncounterCommandService(
                encounterRepository,
                handoffRepository,
                taskRepository,
                patientRepository,
                domainEventPublisher,
                clock
        );
    }
}
