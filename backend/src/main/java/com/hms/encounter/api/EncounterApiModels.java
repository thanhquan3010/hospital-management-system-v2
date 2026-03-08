package com.hms.encounter.api;

import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import com.hms.encounter.domain.EncounterArchetype;
import com.hms.shared.api.ActorContext;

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
            @NotEmpty List<String> initialOrderScope,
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
            String operationalMode,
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
            java.util.List<TimelineEvent> timeline
    ) {
    }
}
