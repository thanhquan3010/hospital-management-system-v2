package com.hms.patientidentity.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "patients")
public class PatientEntity {
    @Id
    private UUID id;

    @Column(name = "hospital_number", nullable = false, unique = true)
    private String hospitalNumber;

    @Column(name = "primary_identifier", nullable = false)
    private String primaryIdentifier;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    @Column(name = "normalized_name", nullable = false)
    private String normalizedName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Column(name = "gender", nullable = false)
    private String gender;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PatientEntity() {
    }

    public PatientEntity(
            UUID id,
            String hospitalNumber,
            String primaryIdentifier,
            String fullName,
            String normalizedName,
            LocalDate dateOfBirth,
            String gender,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.hospitalNumber = hospitalNumber;
        this.primaryIdentifier = primaryIdentifier;
        this.fullName = fullName;
        this.normalizedName = normalizedName;
        this.dateOfBirth = dateOfBirth;
        this.gender = gender;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getHospitalNumber() {
        return hospitalNumber;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPrimaryIdentifier() {
        return primaryIdentifier;
    }

    public String getNormalizedName() {
        return normalizedName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getGender() {
        return gender;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
