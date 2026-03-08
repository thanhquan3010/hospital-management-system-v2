package com.hms.patientidentity.application;

import java.util.UUID;

import com.hms.patientidentity.infrastructure.PatientRepository;
import com.hms.shared.domain.event.StoredDomainEventNotification;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class PatientProjectionUpdater {
    private final PatientRepository patientRepository;
    private final JdbcTemplate jdbcTemplate;

    public PatientProjectionUpdater(PatientRepository patientRepository, JdbcTemplate jdbcTemplate) {
        this.patientRepository = patientRepository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onDomainEvent(StoredDomainEventNotification notification) {
        if (!"PatientRegistered".equals(notification.domainEvent().eventType())) {
            return;
        }

        patientRepository.findById(UUID.fromString(notification.domainEvent().patientId()))
                .ifPresent(patient -> {
                    int updated = jdbcTemplate.update(
                            """
                            update patient_search_index
                            set hospital_number = ?, primary_identifier = ?, full_name = ?, normalized_name = ?, date_of_birth = ?, gender = ?, created_at = ?
                            where patient_id = ?
                            """,
                            patient.getHospitalNumber(),
                            patient.getPrimaryIdentifier(),
                            patient.getFullName(),
                            patient.getNormalizedName(),
                            patient.getDateOfBirth(),
                            patient.getGender(),
                            patient.getCreatedAt(),
                            patient.getId()
                    );
                    if (updated == 0) {
                        jdbcTemplate.update(
                                """
                                insert into patient_search_index (
                                    patient_id, hospital_number, primary_identifier, full_name, normalized_name, date_of_birth, gender, created_at
                                ) values (?, ?, ?, ?, ?, ?, ?, ?)
                                """,
                                patient.getId(),
                                patient.getHospitalNumber(),
                                patient.getPrimaryIdentifier(),
                                patient.getFullName(),
                                patient.getNormalizedName(),
                                patient.getDateOfBirth(),
                                patient.getGender(),
                                patient.getCreatedAt()
                        );
                    }
                });
    }
}
