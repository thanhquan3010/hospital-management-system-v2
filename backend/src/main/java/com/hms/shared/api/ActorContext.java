package com.hms.shared.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ActorContext(
        @NotBlank String actorId,
        @NotNull StaffRole role,
        @NotBlank String departmentId
) {
}

