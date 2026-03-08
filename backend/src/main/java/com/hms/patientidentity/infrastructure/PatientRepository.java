package com.hms.patientidentity.infrastructure;

import java.util.Optional;
import java.util.UUID;

import com.hms.patientidentity.domain.PatientEntity;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientRepository extends JpaRepository<PatientEntity, UUID> {
    Optional<PatientEntity> findByHospitalNumber(String hospitalNumber);
}

