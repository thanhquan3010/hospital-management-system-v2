package com.hms.encounter.application;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.hms.encounter.domain.HandoffEntity;
import com.hms.encounter.domain.HandoffStatus;
import com.hms.encounter.infrastructure.EncounterRepository;
import com.hms.encounter.infrastructure.HandoffRepository;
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
            "EncounterTreatmentStarted",
            "HandoffPending",
            "HandoffAccepted",
            "EncounterTreatmentResumed",
            "DischargeBlocked",
            "EncounterReadyForDischarge",
            "EncounterClosed"
    );

    private final EncounterRepository encounterRepository;
    private final HandoffRepository handoffRepository;
    private final PatientRepository patientRepository;
    private final JdbcTemplate jdbcTemplate;
    private final UiEventStreamService uiEventStreamService;

    public EncounterProjectionUpdater(
            EncounterRepository encounterRepository,
            HandoffRepository handoffRepository,
            PatientRepository patientRepository,
            JdbcTemplate jdbcTemplate,
            UiEventStreamService uiEventStreamService
    ) {
        this.encounterRepository = encounterRepository;
        this.handoffRepository = handoffRepository;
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
                    Optional<HandoffEntity> activeHandoff = handoffRepository.findByEncounterIdAndStatus(encounterId, HandoffStatus.PENDING.name());
                    Optional<HandoffEntity> latestHandoff = handoffRepository.findTopByEncounterIdOrderByRequestedAtDesc(encounterId);
                    upsertWorklist(encounter, patient, activeHandoff);
                    upsertDetailSnapshot(encounter, patient, latestHandoff);
                    uiEventStreamService.publish("encounter.updated", notification.domainEvent().payload());
                })
        );
    }

    private void upsertWorklist(
            com.hms.encounter.domain.EncounterEntity encounter,
            com.hms.patientidentity.domain.PatientEntity patient,
            Optional<HandoffEntity> activeHandoff
    ) {
        HandoffEntity worklistHandoff = activeHandoff.orElse(null);
        int updated = jdbcTemplate.update(
                """
                update encounter_worklist
                set patient_id = ?, patient_name = ?, hospital_number = ?, state = ?, archetype = ?,
                    department_id = ?, responsible_user_id = ?, responsible_role = ?, updated_at = ?,
                    handoff_id = ?, handoff_target_role = ?, handoff_target_user_id = ?, handoff_target_department_id = ?,
                    handoff_urgency = ?, handoff_status = ?, ready_at = ?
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
                worklistHandoff == null ? null : worklistHandoff.getHandoffId(),
                worklistHandoff == null ? null : worklistHandoff.getTargetRole(),
                worklistHandoff == null ? null : worklistHandoff.getTargetUserId(),
                worklistHandoff == null ? null : worklistHandoff.getTargetDepartmentId(),
                worklistHandoff == null ? null : worklistHandoff.getUrgency(),
                worklistHandoff == null ? null : worklistHandoff.getStatus(),
                encounter.getReadyAt(),
                encounter.getId()
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    """
                    insert into encounter_worklist (
                        encounter_id, patient_id, patient_name, hospital_number, state, archetype,
                        department_id, responsible_user_id, responsible_role, updated_at,
                        handoff_id, handoff_target_role, handoff_target_user_id, handoff_target_department_id,
                        handoff_urgency, handoff_status, ready_at
                    ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
                    encounter.getUpdatedAt(),
                    worklistHandoff == null ? null : worklistHandoff.getHandoffId(),
                    worklistHandoff == null ? null : worklistHandoff.getTargetRole(),
                    worklistHandoff == null ? null : worklistHandoff.getTargetUserId(),
                    worklistHandoff == null ? null : worklistHandoff.getTargetDepartmentId(),
                    worklistHandoff == null ? null : worklistHandoff.getUrgency(),
                    worklistHandoff == null ? null : worklistHandoff.getStatus(),
                    encounter.getReadyAt()
            );
        }
    }

    private void upsertDetailSnapshot(
            com.hms.encounter.domain.EncounterEntity encounter,
            com.hms.patientidentity.domain.PatientEntity patient,
            Optional<HandoffEntity> latestHandoff
    ) {
        HandoffEntity handoff = latestHandoff.orElse(null);
        int updated = jdbcTemplate.update(
                """
                update encounter_detail_snapshot
                set patient_id = ?, patient_name = ?, hospital_number = ?, state = ?, archetype = ?,
                    department_id = ?, responsible_user_id = ?, responsible_role = ?, reason = ?, last_transition = ?,
                    encounter_version = ?, opened_at = ?, updated_at = ?, handoff_summary = ?,
                    handoff_target_department_id = ?, handoff_target_role = ?, handoff_requested_at = ?,
                    handoff_id = ?, handoff_target_user_id = ?, handoff_urgency = ?, handoff_status = ?,
                    handoff_clinical_summary = ?, handoff_open_order_ids = ?, handoff_pending_task_ids = ?, handoff_blockers = ?,
                    handoff_timeout_at = ?, handoff_accepted_at = ?, handoff_accepted_by = ?, handoff_accept_comment = ?,
                    discharge_note_completed = ?, follow_up_instructions_present = ?,
                    prescription_reviewed = ?, lab_results_reviewed = ?, patient_identity_verified = ?, ready_at = ?,
                    closed_at = ?, closure_summary = ?, final_disposition = ?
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
                handoff == null ? null : handoff.getClinicalSummary(),
                handoff == null ? null : handoff.getTargetDepartmentId(),
                handoff == null ? null : handoff.getTargetRole(),
                handoff == null ? null : handoff.getRequestedAt(),
                handoff == null ? null : handoff.getHandoffId(),
                handoff == null ? null : handoff.getTargetUserId(),
                handoff == null ? null : handoff.getUrgency(),
                handoff == null ? null : handoff.getStatus(),
                handoff == null ? null : handoff.getClinicalSummary(),
                handoff == null ? null : handoff.getOpenOrderIds(),
                handoff == null ? null : handoff.getPendingTaskIds(),
                handoff == null ? null : handoff.getBlockers(),
                handoff == null ? null : handoff.getTimeoutAt(),
                handoff == null ? null : handoff.getAcceptedAt(),
                handoff == null ? null : handoff.getAcceptedBy(),
                handoff == null ? null : handoff.getAcceptComment(),
                encounter.isDischargeNoteCompleted(),
                encounter.isFollowUpInstructionsPresent(),
                encounter.isPrescriptionReviewed(),
                encounter.isLabResultsReviewed(),
                encounter.isPatientIdentityVerified(),
                encounter.getReadyAt(),
                encounter.getClosedAt(),
                encounter.getClosureSummary(),
                encounter.getFinalDisposition(),
                encounter.getId()
        );
        if (updated == 0) {
            jdbcTemplate.update(
                    """
                    insert into encounter_detail_snapshot (
                        encounter_id, patient_id, patient_name, hospital_number, state, archetype,
                        department_id, responsible_user_id, responsible_role, reason, last_transition,
                        encounter_version, opened_at, updated_at, handoff_summary,
                        handoff_target_department_id, handoff_target_role, handoff_requested_at,
                        handoff_id, handoff_target_user_id, handoff_urgency, handoff_status,
                        handoff_clinical_summary, handoff_open_order_ids, handoff_pending_task_ids, handoff_blockers,
                        handoff_timeout_at, handoff_accepted_at, handoff_accepted_by, handoff_accept_comment,
                        discharge_note_completed, follow_up_instructions_present,
                        prescription_reviewed, lab_results_reviewed, patient_identity_verified, ready_at,
                        closed_at, closure_summary, final_disposition
                    ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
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
                    encounter.getUpdatedAt(),
                    handoff == null ? null : handoff.getClinicalSummary(),
                    handoff == null ? null : handoff.getTargetDepartmentId(),
                    handoff == null ? null : handoff.getTargetRole(),
                    handoff == null ? null : handoff.getRequestedAt(),
                    handoff == null ? null : handoff.getHandoffId(),
                    handoff == null ? null : handoff.getTargetUserId(),
                    handoff == null ? null : handoff.getUrgency(),
                    handoff == null ? null : handoff.getStatus(),
                    handoff == null ? null : handoff.getClinicalSummary(),
                    handoff == null ? null : handoff.getOpenOrderIds(),
                    handoff == null ? null : handoff.getPendingTaskIds(),
                    handoff == null ? null : handoff.getBlockers(),
                    handoff == null ? null : handoff.getTimeoutAt(),
                    handoff == null ? null : handoff.getAcceptedAt(),
                    handoff == null ? null : handoff.getAcceptedBy(),
                    handoff == null ? null : handoff.getAcceptComment(),
                    encounter.isDischargeNoteCompleted(),
                    encounter.isFollowUpInstructionsPresent(),
                    encounter.isPrescriptionReviewed(),
                    encounter.isLabResultsReviewed(),
                    encounter.isPatientIdentityVerified(),
                    encounter.getReadyAt(),
                    encounter.getClosedAt(),
                    encounter.getClosureSummary(),
                    encounter.getFinalDisposition()
            );
        }
    }
}
