package com.hms.patientidentity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.patientidentity.api.PatientApiModels.RegisterPatientRequest;
import com.hms.patientidentity.application.PatientService;
import com.hms.patientidentity.domain.Gender;
import com.hms.patientidentity.infrastructure.PatientRepository;
import com.hms.shared.api.ActorContext;
import com.hms.shared.api.ApiException;
import com.hms.shared.api.StaffRole;
import com.hms.shared.application.DomainEventPublisher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

@ExtendWith(MockitoExtension.class)
class PatientServiceTest {
    @Mock
    private PatientRepository patientRepository;
    @Mock
    private JdbcTemplate jdbcTemplate;
    @Mock
    private DomainEventPublisher domainEventPublisher;

    private PatientService service;
    private Clock clock;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-03-09T00:00:00Z"), ZoneOffset.UTC);
        service = new PatientService(patientRepository, jdbcTemplate, domainEventPublisher, clock);
    }

    @Test
    void registerPatientPublishesRegistrationEvent() {
        when(patientRepository.findByHospitalNumber("HN-001")).thenReturn(Optional.empty());
        when(patientRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.registerPatient(
                new RegisterPatientRequest(
                        "Jane Doe",
                        "HN-001",
                        "PID-001",
                        LocalDate.of(1990, 1, 1),
                        Gender.FEMALE,
                        new ActorContext("usr-1", StaffRole.RECEPTIONIST, "dep-er")
                ),
                "corr-1"
        );

        assertThat(response.hospitalNumber()).isEqualTo("HN-001");
        verify(domainEventPublisher).publish(any());
    }

    @Test
    void registerPatientRejectsDuplicateHospitalNumber() {
        when(patientRepository.findByHospitalNumber("HN-001")).thenReturn(Optional.of(
                new com.hms.patientidentity.domain.PatientEntity(
                        UUID.randomUUID(),
                        "HN-001",
                        "PID-001",
                        "Existing",
                        "existing",
                        LocalDate.of(1990, 1, 1),
                        Gender.FEMALE.name(),
                        Instant.now(clock),
                        Instant.now(clock)
                )
        ));

        assertThatThrownBy(() -> service.registerPatient(
                new RegisterPatientRequest(
                        "Jane Doe",
                        "HN-001",
                        "PID-001",
                        LocalDate.of(1990, 1, 1),
                        Gender.FEMALE,
                        new ActorContext("usr-1", StaffRole.RECEPTIONIST, "dep-er")
                ),
                "corr-1"
        )).isInstanceOf(ApiException.class)
                .hasMessageContaining("Hospital number already exists");
    }
}
