package com.hms.encounter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import com.hms.encounter.api.EncounterApiModels.OpenEncounterRequest;
import com.hms.encounter.api.EncounterApiModels.TransitionRequest;
import com.hms.encounter.application.EncounterCommandService;
import com.hms.encounter.domain.EncounterArchetype;
import com.hms.encounter.domain.EncounterEntity;
import com.hms.encounter.domain.EncounterState;
import com.hms.encounter.domain.TransitionType;
import com.hms.encounter.infrastructure.EncounterRepository;
import com.hms.patientidentity.domain.PatientEntity;
import com.hms.patientidentity.infrastructure.PatientRepository;
import com.hms.shared.api.ActorContext;
import com.hms.shared.api.ApiException;
import com.hms.shared.api.CommandResult;
import com.hms.shared.api.StaffRole;
import com.hms.shared.application.DomainEventPublisher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EncounterCommandServiceTest {
    @Mock
    private EncounterRepository encounterRepository;
    @Mock
    private PatientRepository patientRepository;
    @Mock
    private DomainEventPublisher domainEventPublisher;

    private EncounterCommandService service;
    private Clock clock;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-03-09T00:00:00Z"), ZoneOffset.UTC);
        service = new EncounterCommandService(encounterRepository, patientRepository, domainEventPublisher, clock);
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
    void checkInRejectsStaleVersion() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                new EncounterEntity(
                        encounterId,
                        UUID.randomUUID(),
                        EncounterArchetype.EMERGENCY_VISIT.name(),
                        EncounterState.REGISTERED.name(),
                        "ER intake",
                        "dep-er",
                        "usr-1",
                        StaffRole.RECEPTIONIST.name(),
                        TransitionType.OPEN_ENCOUNTER.name(),
                        3,
                        Instant.now(clock),
                        Instant.now(clock)
                )
        ));

        assertThatThrownBy(() -> service.checkIn(
                encounterId,
                new TransitionRequest(2L, "arrived", new ActorContext("usr-2", StaffRole.NURSE, "dep-er")),
                "corr-2"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("does not match expected version");
    }

    @Test
    void startAssessmentRejectsWrongCurrentState() {
        UUID encounterId = UUID.randomUUID();
        when(encounterRepository.findById(encounterId)).thenReturn(Optional.of(
                new EncounterEntity(
                        encounterId,
                        UUID.randomUUID(),
                        EncounterArchetype.EMERGENCY_VISIT.name(),
                        EncounterState.UNDER_CONSULTATION.name(),
                        "ER intake",
                        "dep-er",
                        "usr-1",
                        StaffRole.DOCTOR.name(),
                        TransitionType.START_CONSULTATION.name(),
                        4,
                        Instant.now(clock),
                        Instant.now(clock)
                )
        ));

        assertThatThrownBy(() -> service.startAssessment(
                encounterId,
                new TransitionRequest(4L, "assessment", new ActorContext("usr-2", StaffRole.NURSE, "dep-er")),
                "corr-3"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("does not allow this transition");
    }
}
