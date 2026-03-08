package com.hms.encounter.application;

import java.util.Set;
import java.util.UUID;

import com.hms.encounter.infrastructure.EncounterRepository;
import com.hms.patientidentity.infrastructure.PatientRepository;
import com.hms.shared.domain.event.StoredDomainEventNotification;
import com.hms.shared.infrastructure.ui.UiEventStreamService;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EncounterProjectionUpdater {
    private static final Set<String> TRACKED_EVENTS = Set.of(
            "EncounterOpened",
            "EncounterCheckedIn",
            "EncounterAssessmentStarted",
            "EncounterConsultationStarted",
            "EncounterOrdersActivated",
            "EncounterTreatmentStarted"
    );

    private final EncounterRepository encounterRepository;
    private final PatientRepository patientRepository;
    private final JdbcTemplate jdbcTemplate;
    private final UiEventStreamService uiEventStreamService;

    public EncounterProjectionUpdater(
            EncounterRepository encounterRepository,
            PatientRepository patientRepository,
            JdbcTemplate jdbcTemplate,
            UiEventStreamService uiEventStreamService
    ) {
        this.encounterRepository = encounterRepository;
        this.patientRepository = patientRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.uiEventStreamService = uiEventStreamService;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDomainEvent(StoredDomainEventNotification notification) {
        if (!TRACKED_EVENTS.contains(notification.domainEvent().eventType())) {
            return;
        }

        UUID encounterId = UUID.fromString(notification.domainEvent().encounterId());
        encounterRepository.findById(encounterId).ifPresent(encounter ->
                patientRepository.findById(encounter.getPatientId()).ifPresent(patient -> {
                    upsertWorklist(encounter, patient);
                    upsertDetailSnapshot(encounter, patient);
                    uiEventStreamService.publish("encounter.updated", notification.domainEvent().payload());
                })
        );
    }

    private void upsertWorklist(com.hms.encounter.domain.EncounterEntity encounter, com.hms.patientidentity.domain.PatientEntity patient) {
        int updated = jdbcTemplate.update(
                """
                update encounter_worklist
                set patient_id = ?, patient_name = ?, hospital_number = ?, state = ?, archetype = ?,
                    department_id = ?, responsible_user_id = ?, responsible_role = ?, updated_at = ?
                where encounter_id = ?
                """,
                encounter.getPatientId(),
                patient.getFullName(),
                patient.getHospitalNumber(),
                encounter.getState(),
                encounter.getArchetype(),
                encounter.getDepartmentId(),
                encounter.getResponsibleUserId(),
                encounter.getResponsibleRole(),
                encounter.getUpdatedAt(),
                encounter.getId()
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    """
                    insert into encounter_worklist (
                        encounter_id, patient_id, patient_name, hospital_number, state, archetype,
                        department_id, responsible_user_id, responsible_role, updated_at
                    ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    encounter.getId(),
                    encounter.getPatientId(),
                    patient.getFullName(),
                    patient.getHospitalNumber(),
                    encounter.getState(),
                    encounter.getArchetype(),
                    encounter.getDepartmentId(),
                    encounter.getResponsibleUserId(),
                    encounter.getResponsibleRole(),
                    encounter.getUpdatedAt()
            );
        }
    }

    private void upsertDetailSnapshot(com.hms.encounter.domain.EncounterEntity encounter, com.hms.patientidentity.domain.PatientEntity patient) {
        int updated = jdbcTemplate.update(
                """
                update encounter_detail_snapshot
                set patient_id = ?, patient_name = ?, hospital_number = ?, state = ?, archetype = ?,
                    department_id = ?, responsible_user_id = ?, responsible_role = ?, reason = ?, last_transition = ?,
                    encounter_version = ?, opened_at = ?, updated_at = ?
                where encounter_id = ?
                """,
                encounter.getPatientId(),
                patient.getFullName(),
                patient.getHospitalNumber(),
                encounter.getState(),
                encounter.getArchetype(),
                encounter.getDepartmentId(),
                encounter.getResponsibleUserId(),
                encounter.getResponsibleRole(),
                encounter.getReason(),
                encounter.getLastTransition(),
                encounter.getBusinessVersion(),
                encounter.getOpenedAt(),
                encounter.getUpdatedAt(),
                encounter.getId()
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    """
                    insert into encounter_detail_snapshot (
                        encounter_id, patient_id, patient_name, hospital_number, state, archetype,
                        department_id, responsible_user_id, responsible_role, reason, last_transition,
                        encounter_version, opened_at, updated_at
                    ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    encounter.getId(),
                    encounter.getPatientId(),
                    patient.getFullName(),
                    patient.getHospitalNumber(),
                    encounter.getState(),
                    encounter.getArchetype(),
                    encounter.getDepartmentId(),
                    encounter.getResponsibleUserId(),
                    encounter.getResponsibleRole(),
                    encounter.getReason(),
                    encounter.getLastTransition(),
                    encounter.getBusinessVersion(),
                    encounter.getOpenedAt(),
                    encounter.getUpdatedAt()
            );
        }
    }
}
