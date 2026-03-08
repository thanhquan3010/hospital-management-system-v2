package com.hms.patientidentity.application;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.hms.patientidentity.api.PatientApiModels.PatientResponse;
import com.hms.patientidentity.api.PatientApiModels.PatientSearchResult;
import com.hms.patientidentity.api.PatientApiModels.RegisterPatientRequest;
import com.hms.patientidentity.domain.PatientEntity;
import com.hms.patientidentity.infrastructure.PatientRepository;
import com.hms.shared.api.ApiException;
import com.hms.shared.api.OperationalMode;
import com.hms.shared.application.DomainEventPublisher;
import com.hms.shared.domain.event.DomainEvent;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PatientService {
    private final PatientRepository patientRepository;
    private final JdbcTemplate jdbcTemplate;
    private final DomainEventPublisher domainEventPublisher;
    private final Clock clock;

    public PatientService(
            PatientRepository patientRepository,
            JdbcTemplate jdbcTemplate,
            DomainEventPublisher domainEventPublisher,
            Clock clock
    ) {
        this.patientRepository = patientRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.domainEventPublisher = domainEventPublisher;
        this.clock = clock;
    }

    @Transactional
    public PatientResponse registerPatient(RegisterPatientRequest request, String correlationId) {
        patientRepository.findByHospitalNumber(request.hospitalNumber())
                .ifPresent(existing -> {
                    throw new ApiException(HttpStatus.CONFLICT, "PATIENT_ALREADY_EXISTS", "Hospital number already exists.");
                });

        PatientEntity patient = new PatientEntity(
                UUID.randomUUID(),
                request.hospitalNumber(),
                request.primaryIdentifier(),
                request.fullName().trim(),
                normalizeName(request.fullName()),
                request.dateOfBirth(),
                request.gender().name(),
                clock.instant(),
                clock.instant()
        );
        patientRepository.save(patient);

        DomainEvent event = new DomainEvent(
                UUID.randomUUID().toString(),
                "PatientRegistered",
                "patientidentity",
                patient.getId().toString(),
                null,
                patient.getId().toString(),
                correlationId,
                request.actorContext().actorId(),
                request.actorContext().role(),
                OperationalMode.NORMAL,
                clock.instant(),
                Map.of(
                        "patientId", patient.getId().toString(),
                        "hospitalNumber", patient.getHospitalNumber(),
                        "primaryIdentifier", patient.getPrimaryIdentifier(),
                        "fullName", patient.getFullName(),
                        "dateOfBirth", patient.getDateOfBirth().toString(),
                        "gender", patient.getGender()
                )
        );
        domainEventPublisher.publish(event);
        return toResponse(patient);
    }

    @Transactional(readOnly = true)
    public List<PatientSearchResult> searchPatients(String query) {
        String normalizedQuery = normalizeName(query);
        return jdbcTemplate.query(
                """
                select patient_id, hospital_number, primary_identifier, full_name, date_of_birth, gender, created_at
                from patient_search_index
                where normalized_name like ?
                   or hospital_number like ?
                order by created_at desc
                limit 25
                """,
                (rs, rowNum) -> new PatientSearchResult(
                        rs.getObject("patient_id").toString(),
                        rs.getString("hospital_number"),
                        rs.getString("full_name"),
                        rs.getDate("date_of_birth").toLocalDate(),
                        Enum.valueOf(com.hms.patientidentity.domain.Gender.class, rs.getString("gender")),
                        rs.getString("primary_identifier"),
                        rs.getTimestamp("created_at").toInstant()
                ),
                "%" + normalizedQuery + "%",
                "%" + query.trim() + "%"
        );
    }

    private PatientResponse toResponse(PatientEntity patient) {
        return new PatientResponse(
                patient.getId().toString(),
                patient.getHospitalNumber(),
                patient.getFullName(),
                patient.getDateOfBirth(),
                Enum.valueOf(com.hms.patientidentity.domain.Gender.class, patient.getGender()),
                patient.getPrimaryIdentifier(),
                patient.getCreatedAt()
        );
    }

    static String normalizeName(String input) {
        return input.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
