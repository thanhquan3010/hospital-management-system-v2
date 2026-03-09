package com.hms.encounter.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "encounters")
public class EncounterEntity {
    @Id
    private UUID id;

    @Column(name = "patient_id", nullable = false)
    private UUID patientId;

    @Column(name = "archetype", nullable = false)
    private String archetype;

    @Column(name = "state", nullable = false)
    private String state;

    @Column(name = "reason", nullable = false)
    private String reason;

    @Column(name = "department_id", nullable = false)
    private String departmentId;

    @Column(name = "responsible_user_id")
    private String responsibleUserId;

    @Column(name = "responsible_role")
    private String responsibleRole;

    @Column(name = "last_transition", nullable = false)
    private String lastTransition;

    @Column(name = "business_version", nullable = false)
    private long businessVersion;

    @Version
    @Column(name = "lock_version", nullable = false)
    private long lockVersion;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "handoff_summary")
    private String handoffSummary;

    @Column(name = "handoff_target_department_id")
    private String handoffTargetDepartmentId;

    @Column(name = "handoff_target_role")
    private String handoffTargetRole;

    @Column(name = "handoff_requested_at")
    private Instant handoffRequestedAt;

    @Column(name = "discharge_note_completed", nullable = false)
    private boolean dischargeNoteCompleted;

    @Column(name = "follow_up_instructions_present", nullable = false)
    private boolean followUpInstructionsPresent;

    @Column(name = "prescription_reviewed", nullable = false)
    private boolean prescriptionReviewed;

    @Column(name = "lab_results_reviewed", nullable = false)
    private boolean labResultsReviewed;

    @Column(name = "patient_identity_verified", nullable = false)
    private boolean patientIdentityVerified;

    @Column(name = "ready_at")
    private Instant readyAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "closure_summary")
    private String closureSummary;

    @Column(name = "final_disposition")
    private String finalDisposition;

    protected EncounterEntity() {
    }

    public EncounterEntity(
            UUID id,
            UUID patientId,
            String archetype,
            String state,
            String reason,
            String departmentId,
            String responsibleUserId,
            String responsibleRole,
            String lastTransition,
            long businessVersion,
            Instant openedAt,
            Instant updatedAt,
            String handoffSummary,
            String handoffTargetDepartmentId,
            String handoffTargetRole,
            Instant handoffRequestedAt
    ) {
        this(
                id,
                patientId,
                archetype,
                state,
                reason,
                departmentId,
                responsibleUserId,
                responsibleRole,
                lastTransition,
                businessVersion,
                openedAt,
                updatedAt,
                handoffSummary,
                handoffTargetDepartmentId,
                handoffTargetRole,
                handoffRequestedAt,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                null
        );
    }

    public EncounterEntity(
            UUID id,
            UUID patientId,
            String archetype,
            String state,
            String reason,
            String departmentId,
            String responsibleUserId,
            String responsibleRole,
            String lastTransition,
            long businessVersion,
            Instant openedAt,
            Instant updatedAt,
            String handoffSummary,
            String handoffTargetDepartmentId,
            String handoffTargetRole,
            Instant handoffRequestedAt,
            boolean dischargeNoteCompleted,
            boolean followUpInstructionsPresent,
            boolean prescriptionReviewed,
            boolean labResultsReviewed,
            boolean patientIdentityVerified,
            Instant readyAt,
            Instant closedAt,
            String closureSummary,
            String finalDisposition
    ) {
        this.id = id;
        this.patientId = patientId;
        this.archetype = archetype;
        this.state = state;
        this.reason = reason;
        this.departmentId = departmentId;
        this.responsibleUserId = responsibleUserId;
        this.responsibleRole = responsibleRole;
        this.lastTransition = lastTransition;
        this.businessVersion = businessVersion;
        this.openedAt = openedAt;
        this.updatedAt = updatedAt;
        this.handoffSummary = handoffSummary;
        this.handoffTargetDepartmentId = handoffTargetDepartmentId;
        this.handoffTargetRole = handoffTargetRole;
        this.handoffRequestedAt = handoffRequestedAt;
        this.dischargeNoteCompleted = dischargeNoteCompleted;
        this.followUpInstructionsPresent = followUpInstructionsPresent;
        this.prescriptionReviewed = prescriptionReviewed;
        this.labResultsReviewed = labResultsReviewed;
        this.patientIdentityVerified = patientIdentityVerified;
        this.readyAt = readyAt;
        this.closedAt = closedAt;
        this.closureSummary = closureSummary;
        this.finalDisposition = finalDisposition;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPatientId() {
        return patientId;
    }

    public String getArchetype() {
        return archetype;
    }

    public String getState() {
        return state;
    }

    public String getDepartmentId() {
        return departmentId;
    }

    public String getReason() {
        return reason;
    }

    public String getResponsibleUserId() {
        return responsibleUserId;
    }

    public String getResponsibleRole() {
        return responsibleRole;
    }

    public String getLastTransition() {
        return lastTransition;
    }

    public long getBusinessVersion() {
        return businessVersion;
    }

    public Instant getOpenedAt() {
        return openedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getHandoffSummary() {
        return handoffSummary;
    }

    public String getHandoffTargetDepartmentId() {
        return handoffTargetDepartmentId;
    }

    public String getHandoffTargetRole() {
        return handoffTargetRole;
    }

    public Instant getHandoffRequestedAt() {
        return handoffRequestedAt;
    }

    public boolean isDischargeNoteCompleted() {
        return dischargeNoteCompleted;
    }

    public boolean isFollowUpInstructionsPresent() {
        return followUpInstructionsPresent;
    }

    public boolean isPrescriptionReviewed() {
        return prescriptionReviewed;
    }

    public boolean isLabResultsReviewed() {
        return labResultsReviewed;
    }

    public boolean isPatientIdentityVerified() {
        return patientIdentityVerified;
    }

    public Instant getReadyAt() {
        return readyAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public String getClosureSummary() {
        return closureSummary;
    }

    public String getFinalDisposition() {
        return finalDisposition;
    }

    public void transitionTo(EncounterState nextState, TransitionType transitionType, String responsibleUserId, String responsibleRole, Instant now) {
        this.state = nextState.name();
        this.lastTransition = transitionType.name();
        this.responsibleUserId = responsibleUserId;
        this.responsibleRole = responsibleRole;
        this.businessVersion += 1;
        this.updatedAt = now;
    }

    public void requestHandoff(String summary, String targetDepartmentId, String targetRole, Instant now) {
        this.state = EncounterState.HANDOFF_PENDING.name();
        this.lastTransition = TransitionType.REQUEST_HANDOFF.name();
        this.businessVersion += 1;
        this.updatedAt = now;
        this.handoffSummary = summary;
        this.handoffTargetDepartmentId = targetDepartmentId;
        this.handoffTargetRole = targetRole;
        this.handoffRequestedAt = now;
    }

    public void acceptHandoff(String departmentId, String responsibleUserId, String responsibleRole, Instant now) {
        this.state = EncounterState.TREATMENT_IN_PROGRESS.name();
        this.departmentId = departmentId;
        this.responsibleUserId = responsibleUserId;
        this.responsibleRole = responsibleRole;
        this.lastTransition = TransitionType.ACCEPT_HANDOFF.name();
        this.businessVersion += 1;
        this.updatedAt = now;
    }

    public void markReadyForDischarge(
            boolean dischargeNoteCompleted,
            boolean followUpInstructionsPresent,
            boolean prescriptionReviewed,
            boolean labResultsReviewed,
            boolean patientIdentityVerified,
            Instant now
    ) {
        this.state = EncounterState.READY_FOR_DISCHARGE.name();
        this.lastTransition = TransitionType.MARK_READY_FOR_DISCHARGE.name();
        this.businessVersion += 1;
        this.updatedAt = now;
        this.dischargeNoteCompleted = dischargeNoteCompleted;
        this.followUpInstructionsPresent = followUpInstructionsPresent;
        this.prescriptionReviewed = prescriptionReviewed;
        this.labResultsReviewed = labResultsReviewed;
        this.patientIdentityVerified = patientIdentityVerified;
        this.readyAt = now;
    }

    public void closeEncounter(String closureSummary, String finalDisposition, Instant now) {
        this.state = EncounterState.CLOSED.name();
        this.lastTransition = TransitionType.CLOSE_ENCOUNTER.name();
        this.businessVersion += 1;
        this.updatedAt = now;
        this.closedAt = now;
        this.closureSummary = closureSummary;
        this.finalDisposition = finalDisposition;
    }
}
