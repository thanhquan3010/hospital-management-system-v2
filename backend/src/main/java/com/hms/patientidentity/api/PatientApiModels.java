package com.hms.patientidentity.api;

import java.time.Instant;
import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import com.hms.patientidentity.domain.Gender;
import com.hms.shared.api.ActorContext;

public final class PatientApiModels {
    private PatientApiModels() {
    }

    public record RegisterPatientRequest(
            @NotBlank String fullName,
            @NotBlank String hospitalNumber,
            @NotBlank String primaryIdentifier,
            @NotNull LocalDate dateOfBirth,
            @NotNull Gender gender,
            @NotNull ActorContext actorContext
    ) {
    }

    public record PatientResponse(
            String id,
            String hospitalNumber,
            String fullName,
            LocalDate dateOfBirth,
            Gender gender,
            String primaryIdentifier,
            Instant createdAt
    ) {
    }

    public record PatientSearchResult(
            String id,
            String hospitalNumber,
            String fullName,
            LocalDate dateOfBirth,
            Gender gender,
            String primaryIdentifier,
            Instant createdAt
    ) {
    }
}
