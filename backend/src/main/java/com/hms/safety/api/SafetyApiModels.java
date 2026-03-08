package com.hms.safety.api;

import java.time.Instant;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import com.hms.shared.api.ActorContext;

public final class SafetyApiModels {
    private SafetyApiModels() {
    }

    public record CreateOverrideRequest(
            String encounterId,
            @NotBlank String approvalType,
            @NotEmpty List<String> requiredRoles,
            @NotBlank String reason,
            @Valid @NotNull ActorContext actorContext
    ) {
    }

    public record OverrideDecisionRequest(
            @NotBlank String comment,
            @Valid @NotNull ActorContext actorContext
    ) {
    }

    public record OverrideRequestResponse(
            String id,
            String encounterId,
            String approvalType,
            List<String> requiredRoles,
            String reason,
            String status,
            String requestedBy,
            Instant requestedAt,
            String decidedBy,
            Instant decidedAt,
            String decisionComment
    ) {
    }
}

