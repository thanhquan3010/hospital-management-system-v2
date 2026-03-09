package com.hms.encounter.api;

import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.hms.encounter.domain.EncounterArchetype;
import com.hms.encounter.domain.HandoffUrgency;
import com.hms.shared.api.ActorContext;
import com.hms.shared.api.StaffRole;

public final class EncounterApiModels {
    private EncounterApiModels() {
    }

    public record OpenEncounterRequest(
            @NotBlank String patientId,
            @NotNull EncounterArchetype archetype,
            @NotNull Instant openedAt,
            @NotBlank String reason,
            @Valid @NotNull ActorContext actorContext
    ) {
    }

    public record TransitionRequest(
            @NotNull Long expectedVersion,
            @NotBlank String reason,
            @Valid @NotNull ActorContext actorContext
    ) {
    }

    public record ActivateOrdersRequest(
            @NotNull Long expectedVersion,
            @NotBlank String activationReason,
            @NotNull List<String> initialOrderScope,
            @Valid @NotNull ActorContext actorContext
    ) {
    }

    public record RequestHandoffRequest(
            @NotNull Long expectedVersion,
            @NotNull StaffRole targetRole,
            String targetUserId,
            String targetDepartmentId,
            @NotNull HandoffUrgency urgency,
            @NotBlank String reason,
            @NotBlank String clinicalSummary,
            List<String> openOrderIds,
            List<String> pendingTaskIds,
            List<String> blockers,
            Instant requestedAt,
            @Valid @NotNull ActorContext actorContext
    ) {
    }

    public record AcceptHandoffRequest(
            @NotNull Long expectedVersion,
            Instant acceptedAt,
            String comment,
            @Valid @NotNull ActorContext actorContext
    ) {
    }

    public record MarkReadyForDischargeRequest(
            @NotNull Long expectedVersion,
            boolean dischargeNoteCompleted,
            boolean followUpInstructionsPresent,
            boolean prescriptionReviewed,
            boolean labResultsReviewed,
            boolean patientIdentityVerified,
            @NotBlank String reason,
            @Valid @NotNull ActorContext actorContext
    ) {
    }

    public record CloseEncounterRequest(
            @NotNull Long expectedVersion,
            @NotBlank String closureSummary,
            @NotBlank String finalDisposition,
            @Valid @NotNull ActorContext actorContext
    ) {
    }

    public record EncounterWorklistItem(
            String id,
            String patientId,
            String patientName,
            String patientHospitalNumber,
            String state,
            String archetype,
            String departmentId,
            String responsibleRole,
            String responsibleUserId,
            String handoffTargetRole,
            String handoffTargetUserId,
            String handoffTargetDepartmentId,
            String handoffUrgency,
            String handoffStatus,
            String operationalMode,
            Instant readyAt,
            Instant updatedAt
    ) {
    }

    public record TimelineEvent(
            String id,
            String label,
            String description,
            String eventType,
            Instant at,
            String actorRole
    ) {
    }

    public record EncounterHandoff(
            String handoffId,
            String targetRole,
            String targetUserId,
            String targetDepartmentId,
            String urgency,
            String clinicalSummary,
            List<String> openOrderIds,
            List<String> pendingTaskIds,
            List<String> blockers,
            String status,
            Instant requestedAt,
            Instant timeoutAt,
            Instant acceptedAt,
            String acceptedBy,
            String acceptComment
    ) {
    }

    public record EncounterDischarge(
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
    }

    public record TaskSummary(
            String id,
            String type,
            String status,
            String priority,
            String assigneeRole,
            String assigneeUserId,
            String title,
            String description,
            Instant createdAt
    ) {
    }

    public record EncounterDetailResponse(
            String id,
            String patientId,
            String patientName,
            String patientHospitalNumber,
            String state,
            String archetype,
            String departmentId,
            String responsibleRole,
            String responsibleUserId,
            String operationalMode,
            Instant openedAt,
            Instant updatedAt,
            long version,
            String reason,
            EncounterHandoff handoff,
            EncounterDischarge discharge,
            java.util.List<TaskSummary> tasks,
            java.util.List<TimelineEvent> timeline
    ) {
    }
}
