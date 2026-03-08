package com.hms.safety;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import com.hms.safety.api.SafetyApiModels.CreateOverrideRequest;
import com.hms.safety.api.SafetyApiModels.OverrideDecisionRequest;
import com.hms.safety.application.OverrideRequestService;
import com.hms.safety.domain.OverrideRequestEntity;
import com.hms.safety.domain.OverrideRequestStatus;
import com.hms.safety.infrastructure.OverrideRequestRepository;
import com.hms.shared.api.ActorContext;
import com.hms.shared.api.StaffRole;
import com.hms.shared.application.DomainEventPublisher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OverrideRequestServiceTest {
    @Mock
    private OverrideRequestRepository repository;
    @Mock
    private DomainEventPublisher domainEventPublisher;

    private OverrideRequestService service;
    private Clock clock;

    @BeforeEach
    void setUp() {
        clock = Clock.fixed(Instant.parse("2026-03-09T00:00:00Z"), ZoneOffset.UTC);
        service = new OverrideRequestService(repository, domainEventPublisher, clock);
    }

    @Test
    void createOverrideRequestPersistsPendingRequest() {
        when(repository.save(any(OverrideRequestEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.create(
                new CreateOverrideRequest(
                        UUID.randomUUID().toString(),
                        "OVERRIDE",
                        java.util.List.of("DOCTOR"),
                        "Safety blocker exists",
                        new ActorContext("usr-1", StaffRole.DOCTOR, "dep-er")
                ),
                "corr-1"
        );

        assertThat(response.status()).isEqualTo(OverrideRequestStatus.PENDING.name());
        verify(domainEventPublisher).publish(any());
    }

    @Test
    void approveOverrideRequestTransitionsState() {
        UUID requestId = UUID.randomUUID();
        OverrideRequestEntity entity = new OverrideRequestEntity(
                requestId,
                UUID.randomUUID().toString(),
                "OVERRIDE",
                "DOCTOR",
                "Need override",
                OverrideRequestStatus.PENDING.name(),
                "usr-1",
                Instant.now(clock)
        );
        when(repository.findById(requestId)).thenReturn(Optional.of(entity));
        when(repository.save(any(OverrideRequestEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.approve(
                requestId,
                new OverrideDecisionRequest("Approved", new ActorContext("usr-2", StaffRole.SUPERVISOR, "dep-er")),
                "corr-2"
        );

        assertThat(response.status()).isEqualTo(OverrideRequestStatus.APPROVED.name());
        assertThat(response.decidedBy()).isEqualTo("usr-2");
    }
}
