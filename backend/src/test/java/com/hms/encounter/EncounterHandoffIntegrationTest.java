package com.hms.encounter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import com.hms.encounter.domain.EncounterArchetype;
import com.hms.encounter.domain.EncounterEntity;
import com.hms.encounter.domain.EncounterState;
import com.hms.encounter.domain.TransitionType;
import com.hms.encounter.infrastructure.EncounterRepository;
import com.hms.patientidentity.domain.PatientEntity;
import com.hms.patientidentity.infrastructure.PatientRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EncounterHandoffIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PatientRepository patientRepository;
    @Autowired
    private EncounterRepository encounterRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID encounterId;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("delete from idempotency_records");
        jdbcTemplate.update("delete from tasks");
        jdbcTemplate.update("delete from handoffs");
        jdbcTemplate.update("delete from outbox_events");
        jdbcTemplate.update("delete from audit_event_ledger");
        jdbcTemplate.update("delete from encounter_detail_snapshot");
        jdbcTemplate.update("delete from encounter_worklist");
        encounterRepository.deleteAll();
        patientRepository.deleteAll();

        UUID patientId = UUID.randomUUID();
        patientRepository.save(new PatientEntity(
                patientId,
                "HN-200",
                "PID-200",
                "Tran Van B",
                "tran van b",
                java.time.LocalDate.of(1988, 5, 5),
                "MALE",
                Instant.parse("2026-03-09T00:00:00Z"),
                Instant.parse("2026-03-09T00:00:00Z")
        ));

        encounterId = UUID.randomUUID();
        encounterRepository.save(new EncounterEntity(
                encounterId,
                patientId,
                EncounterArchetype.EMERGENCY_VISIT.name(),
                EncounterState.TREATMENT_IN_PROGRESS.name(),
                "ER intake",
                "dep-er",
                "usr-doc-1",
                "DOCTOR",
                TransitionType.START_TREATMENT.name(),
                6,
                Instant.parse("2026-03-09T00:00:00Z"),
                Instant.parse("2026-03-09T00:10:00Z"),
                null,
                null,
                null,
                null
        ));
    }

    @Test
    void handoffRequestAndAcceptAreIdempotentAndProjectionBacked() throws Exception {
        String requestBody = """
                {
                  "expectedVersion": 6,
                  "targetRole": "NURSE",
                  "targetUserId": "usr-nurse-2",
                  "urgency": "HIGH",
                  "reason": "shift transfer",
                  "clinicalSummary": "Patient stabilized and ready for ward follow-up.",
                  "openOrderIds": ["ord-1"],
                  "pendingTaskIds": ["tsk-1"],
                  "blockers": ["awaiting bed assignment"],
                  "requestedAt": "2030-03-09T00:15:00Z",
                  "actorContext": {
                    "actorId": "usr-doc-1",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs", encounterId)
                        .contentType("application/json")
                        .content(requestBody)
                        .header("X-Correlation-Id", "corr-handoff-1")
                        .header("Idempotency-Key", "idem-handoff-1")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-Id", "corr-handoff-1"))
                .andExpect(jsonPath("$.transitionType").value("REQUEST_HANDOFF"))
                .andExpect(jsonPath("$.toState").value("HANDOFF_PENDING"))
                .andExpect(jsonPath("$.encounterVersion").value(7));

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs", encounterId)
                        .contentType("application/json")
                        .content(requestBody)
                        .header("X-Correlation-Id", "corr-handoff-1")
                        .header("Idempotency-Key", "idem-handoff-1")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("REQUEST_HANDOFF"))
                .andExpect(jsonPath("$.encounterVersion").value(7));

        Integer handoffEvents = jdbcTemplate.queryForObject(
                """
                select count(*)
                from audit_event_ledger
                where encounter_id = ?
                  and event_type = 'HandoffPending'
                """,
                Integer.class,
                encounterId.toString()
        );
        assertThat(handoffEvents).isEqualTo(1);

        UUID handoffId = jdbcTemplate.queryForObject(
                "select handoff_id from handoffs where encounter_id = ?",
                UUID.class,
                encounterId
        );
        Integer handoffTasks = jdbcTemplate.queryForObject(
                """
                select count(*)
                from tasks
                where encounter_id = ?
                  and type = 'HANDOFF_ACCEPTANCE'
                  and status = 'OPEN'
                """,
                Integer.class,
                encounterId
        );
        assertThat(handoffTasks).isEqualTo(1);

        mockMvc.perform(get("/api/v1/encounters/worklist")
                        .param("departmentId", "dep-er")
                        .param("actorId", "usr-doc-1")
                        .param("role", "DOCTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].state").value("HANDOFF_PENDING"))
                .andExpect(jsonPath("$.items[0].handoffTargetUserId").value("usr-nurse-2"));

        mockMvc.perform(get("/api/v1/encounters/worklist")
                        .param("departmentId", "dep-ward")
                        .param("actorId", "usr-nurse-2")
                        .param("role", "NURSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].state").value("HANDOFF_PENDING"));

        mockMvc.perform(get("/api/v1/encounters/{encounterId}", encounterId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("HANDOFF_PENDING"))
                .andExpect(jsonPath("$.departmentId").value("dep-er"))
                .andExpect(jsonPath("$.handoff.handoffId").value(handoffId.toString()))
                .andExpect(jsonPath("$.handoff.targetRole").value("NURSE"))
                .andExpect(jsonPath("$.handoff.targetUserId").value("usr-nurse-2"))
                .andExpect(jsonPath("$.handoff.status").value("PENDING"))
                .andExpect(jsonPath("$.handoff.openOrderIds[0]").value("ord-1"))
                .andExpect(jsonPath("$.handoff.pendingTaskIds[0]").value("tsk-1"))
                .andExpect(jsonPath("$.handoff.blockers[0]").value("awaiting bed assignment"))
                .andExpect(jsonPath("$.handoff.requestedAt").value("2026-03-09T01:00:00Z"))
                .andExpect(jsonPath("$.handoff.timeoutAt").value("2026-03-09T01:05:00Z"))
                .andExpect(jsonPath("$.tasks[0].type").value("HANDOFF_ACCEPTANCE"));

        String acceptBody = """
                {
                  "expectedVersion": 7,
                  "acceptedAt": "2031-03-09T00:20:00Z",
                  "comment": "Accepted for ward follow-up",
                  "actorContext": {
                    "actorId": "usr-nurse-2",
                    "role": "NURSE",
                    "departmentId": "dep-ward"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs/{handoffId}/accept", encounterId, handoffId)
                        .contentType("application/json")
                        .content(acceptBody)
                        .header("X-Correlation-Id", "corr-handoff-2")
                        .header("Idempotency-Key", "idem-handoff-2")
                        .header("If-Match", "\"7\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("ACCEPT_HANDOFF"))
                .andExpect(jsonPath("$.toState").value("TREATMENT_IN_PROGRESS"))
                .andExpect(jsonPath("$.encounterVersion").value(8));

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs/{handoffId}/accept", encounterId, handoffId)
                        .contentType("application/json")
                        .content(acceptBody)
                        .header("X-Correlation-Id", "corr-handoff-2")
                        .header("Idempotency-Key", "idem-handoff-2")
                        .header("If-Match", "\"7\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("ACCEPT_HANDOFF"))
                .andExpect(jsonPath("$.encounterVersion").value(8));

        Integer acceptedEvents = jdbcTemplate.queryForObject(
                """
                select count(*)
                from audit_event_ledger
                where encounter_id = ?
                  and event_type = 'HandoffAccepted'
                """,
                Integer.class,
                encounterId.toString()
        );
        assertThat(acceptedEvents).isEqualTo(1);

        Integer openHandoffTasks = jdbcTemplate.queryForObject(
                """
                select count(*)
                from tasks
                where encounter_id = ?
                  and type = 'HANDOFF_ACCEPTANCE'
                  and status = 'OPEN'
                """,
                Integer.class,
                encounterId
        );
        assertThat(openHandoffTasks).isEqualTo(0);

        mockMvc.perform(get("/api/v1/encounters/{encounterId}", encounterId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("TREATMENT_IN_PROGRESS"))
                .andExpect(jsonPath("$.departmentId").value("dep-ward"))
                .andExpect(jsonPath("$.responsibleUserId").value("usr-nurse-2"))
                .andExpect(jsonPath("$.handoff.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.handoff.openOrderIds[0]").value("ord-1"))
                .andExpect(jsonPath("$.handoff.pendingTaskIds[0]").value("tsk-1"))
                .andExpect(jsonPath("$.handoff.blockers[0]").value("awaiting bed assignment"))
                .andExpect(jsonPath("$.handoff.acceptComment").value("Accepted for ward follow-up"))
                .andExpect(jsonPath("$.handoff.acceptedAt").value("2026-03-09T01:00:00Z"))
                .andExpect(jsonPath("$.tasks").isEmpty());
    }

    @Test
    void queueOwnedHandoffWorklistRemainsVisibleToSenderAndScopedToTargetDepartment() throws Exception {
        String requestBody = """
                {
                  "expectedVersion": 6,
                  "targetRole": "NURSE",
                  "targetDepartmentId": "dep-ward",
                  "urgency": "HIGH",
                  "reason": "shift transfer",
                  "clinicalSummary": "Patient stabilized and ready for ward follow-up.",
                  "openOrderIds": ["ord-1"],
                  "pendingTaskIds": ["tsk-1"],
                  "blockers": ["awaiting bed assignment"],
                  "requestedAt": "2030-03-09T00:15:00Z",
                  "actorContext": {
                    "actorId": "usr-doc-1",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs", encounterId)
                        .contentType("application/json")
                        .content(requestBody)
                        .header("X-Correlation-Id", "corr-handoff-queue-1")
                        .header("Idempotency-Key", "idem-handoff-queue-1")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("REQUEST_HANDOFF"))
                .andExpect(jsonPath("$.toState").value("HANDOFF_PENDING"))
                .andExpect(jsonPath("$.encounterVersion").value(7));

        mockMvc.perform(get("/api/v1/encounters/worklist")
                        .param("departmentId", "dep-er")
                        .param("actorId", "usr-doc-1")
                        .param("role", "DOCTOR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].state").value("HANDOFF_PENDING"))
                .andExpect(jsonPath("$.items[0].handoffTargetRole").value("NURSE"))
                .andExpect(jsonPath("$.items[0].handoffTargetDepartmentId").value("dep-ward"));

        mockMvc.perform(get("/api/v1/encounters/worklist")
                        .param("departmentId", "dep-icu")
                        .param("actorId", "usr-nurse-9")
                        .param("role", "NURSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());

        mockMvc.perform(get("/api/v1/encounters/worklist")
                        .param("departmentId", "dep-ward")
                        .param("actorId", "usr-nurse-9")
                        .param("role", "NURSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].state").value("HANDOFF_PENDING"))
                .andExpect(jsonPath("$.items[0].handoffTargetRole").value("NURSE"))
                .andExpect(jsonPath("$.items[0].handoffTargetDepartmentId").value("dep-ward"));

        mockMvc.perform(get("/api/v1/encounters/{encounterId}", encounterId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.handoff.targetRole").value("NURSE"))
                .andExpect(jsonPath("$.handoff.targetDepartmentId").value("dep-ward"));
    }

    @Test
    void queueOwnedHandoffWithoutTargetDepartmentFallsBackToRoleVisibility() throws Exception {
        String requestBody = """
                {
                  "expectedVersion": 6,
                  "targetRole": "NURSE",
                  "urgency": "HIGH",
                  "reason": "shift transfer",
                  "clinicalSummary": "Patient stabilized and ready for ward follow-up.",
                  "openOrderIds": ["ord-1"],
                  "pendingTaskIds": ["tsk-1"],
                  "blockers": ["awaiting bed assignment"],
                  "requestedAt": "2030-03-09T00:15:00Z",
                  "actorContext": {
                    "actorId": "usr-doc-1",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs", encounterId)
                        .contentType("application/json")
                        .content(requestBody)
                        .header("X-Correlation-Id", "corr-handoff-queue-2")
                        .header("Idempotency-Key", "idem-handoff-queue-2")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("REQUEST_HANDOFF"))
                .andExpect(jsonPath("$.toState").value("HANDOFF_PENDING"))
                .andExpect(jsonPath("$.encounterVersion").value(7));

        mockMvc.perform(get("/api/v1/encounters/worklist")
                        .param("departmentId", "dep-icu")
                        .param("actorId", "usr-nurse-9")
                        .param("role", "NURSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].state").value("HANDOFF_PENDING"))
                .andExpect(jsonPath("$.items[0].handoffTargetRole").value("NURSE"))
                .andExpect(jsonPath("$.items[0].handoffTargetDepartmentId").isEmpty());
    }

    @Test
    void requestHandoffRejectsUserTargetWithUnexpectedDepartmentHint() throws Exception {
        String requestBody = """
                {
                  "expectedVersion": 6,
                  "targetRole": "NURSE",
                  "targetUserId": "usr-nurse-2",
                  "targetDepartmentId": "dep-ward",
                  "urgency": "HIGH",
                  "reason": "shift transfer",
                  "clinicalSummary": "Patient stabilized and ready for ward follow-up.",
                  "openOrderIds": ["ord-1"],
                  "pendingTaskIds": ["tsk-1"],
                  "blockers": ["awaiting bed assignment"],
                  "requestedAt": "2030-03-09T00:15:00Z",
                  "actorContext": {
                    "actorId": "usr-doc-1",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs", encounterId)
                        .contentType("application/json")
                        .content(requestBody)
                        .header("X-Correlation-Id", "corr-handoff-user-validation")
                        .header("Idempotency-Key", "idem-handoff-user-validation")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("targetDepartmentId")))
                .andExpect(jsonPath("$.fieldErrors[0].message")
                        .value("targetDepartmentId must be omitted when targetUserId is provided."));

        Integer handoffCount = jdbcTemplate.queryForObject(
                "select count(*) from handoffs where encounter_id = ?",
                Integer.class,
                encounterId
        );
        assertThat(handoffCount).isEqualTo(0);
    }

    @Test
    void requestHandoffRejectsBlankOptionalValuesAndListEntries() throws Exception {
        String requestBody = """
                {
                  "expectedVersion": 6,
                  "targetRole": "NURSE",
                  "targetDepartmentId": "   ",
                  "urgency": "HIGH",
                  "reason": "shift transfer",
                  "clinicalSummary": "Patient stabilized and ready for ward follow-up.",
                  "openOrderIds": ["ord-1", "   "],
                  "pendingTaskIds": [""],
                  "blockers": ["awaiting bed assignment", "  "],
                  "requestedAt": "2030-03-09T00:15:00Z",
                  "actorContext": {
                    "actorId": "usr-doc-1",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs", encounterId)
                        .contentType("application/json")
                        .content(requestBody)
                        .header("X-Correlation-Id", "corr-handoff-blank-validation")
                        .header("Idempotency-Key", "idem-handoff-blank-validation")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[*].field", containsInAnyOrder(
                        "targetDepartmentId",
                        "openOrderIds[1]",
                        "pendingTaskIds[0]",
                        "blockers[1]"
                )));

        Integer handoffCount = jdbcTemplate.queryForObject(
                "select count(*) from handoffs where encounter_id = ?",
                Integer.class,
                encounterId
        );
        assertThat(handoffCount).isEqualTo(0);
    }

    @Test
    void userTargetedHandoffVisibilityRemainsUnchangedAcrossDepartments() throws Exception {
        String requestBody = """
                {
                  "expectedVersion": 6,
                  "targetRole": "NURSE",
                  "targetUserId": "usr-nurse-2",
                  "urgency": "HIGH",
                  "reason": "shift transfer",
                  "clinicalSummary": "Patient stabilized and ready for ward follow-up.",
                  "openOrderIds": ["ord-1"],
                  "pendingTaskIds": ["tsk-1"],
                  "blockers": ["awaiting bed assignment"],
                  "requestedAt": "2030-03-09T00:15:00Z",
                  "actorContext": {
                    "actorId": "usr-doc-1",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs", encounterId)
                        .contentType("application/json")
                        .content(requestBody)
                        .header("X-Correlation-Id", "corr-handoff-user-1")
                        .header("Idempotency-Key", "idem-handoff-user-1")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("REQUEST_HANDOFF"))
                .andExpect(jsonPath("$.toState").value("HANDOFF_PENDING"))
                .andExpect(jsonPath("$.encounterVersion").value(7));

        mockMvc.perform(get("/api/v1/encounters/worklist")
                        .param("departmentId", "dep-icu")
                        .param("actorId", "usr-nurse-2")
                        .param("role", "NURSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].state").value("HANDOFF_PENDING"))
                .andExpect(jsonPath("$.items[0].handoffTargetUserId").value("usr-nurse-2"));

        mockMvc.perform(get("/api/v1/encounters/worklist")
                        .param("departmentId", "dep-ward")
                        .param("actorId", "usr-nurse-9")
                        .param("role", "NURSE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty());

        mockMvc.perform(get("/api/v1/encounters/{encounterId}", encounterId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.handoff.targetUserId").value("usr-nurse-2"))
                .andExpect(jsonPath("$.handoff.targetDepartmentId").isEmpty());

        String persistedTargetDepartmentId = jdbcTemplate.queryForObject(
                "select target_department_id from handoffs where encounter_id = ?",
                String.class,
                encounterId
        );
        assertThat(persistedTargetDepartmentId).isNull();
    }

    @Test
    void acceptHandoffSucceedsExactlyAtTimeoutBoundary() throws Exception {
        Instant requestedAt = Instant.parse("2026-03-09T00:55:00Z");
        Instant timeoutAt = Instant.parse("2026-03-09T01:00:00Z");
        UUID handoffId = preparePendingHandoff(requestedAt, timeoutAt, "usr-nurse-2", null);
        insertOpenHandoffAcceptanceTask(handoffId);

        String acceptBody = """
                {
                  "expectedVersion": 7,
                  "acceptedAt": "2031-03-09T00:20:00Z",
                  "comment": "Accepted at timeout boundary",
                  "actorContext": {
                    "actorId": "usr-nurse-2",
                    "role": "NURSE",
                    "departmentId": "dep-ward"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs/{handoffId}/accept", encounterId, handoffId)
                        .contentType("application/json")
                        .content(acceptBody)
                        .header("X-Correlation-Id", "corr-handoff-boundary")
                        .header("Idempotency-Key", "idem-handoff-boundary")
                        .header("If-Match", "\"7\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("ACCEPT_HANDOFF"))
                .andExpect(jsonPath("$.toState").value("TREATMENT_IN_PROGRESS"))
                .andExpect(jsonPath("$.encounterVersion").value(8));

        Integer acceptedEvents = jdbcTemplate.queryForObject(
                """
                select count(*)
                from audit_event_ledger
                where encounter_id = ?
                  and event_type = 'HandoffAccepted'
                """,
                Integer.class,
                encounterId.toString()
        );
        assertThat(acceptedEvents).isEqualTo(1);

        Integer openHandoffTasks = jdbcTemplate.queryForObject(
                """
                select count(*)
                from tasks
                where encounter_id = ?
                  and type = 'HANDOFF_ACCEPTANCE'
                  and status = 'OPEN'
                """,
                Integer.class,
                encounterId
        );
        assertThat(openHandoffTasks).isEqualTo(0);

        mockMvc.perform(get("/api/v1/encounters/{encounterId}", encounterId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("TREATMENT_IN_PROGRESS"))
                .andExpect(jsonPath("$.handoff.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.handoff.acceptedAt").value("2026-03-09T01:00:00Z"));
    }

    @Test
    void acceptHandoffRejectsExpiredPendingHandoff() throws Exception {
        Instant requestedAt = Instant.parse("2026-03-09T00:54:00Z");
        Instant timeoutAt = Instant.parse("2026-03-09T00:59:00Z");
        UUID handoffId = preparePendingHandoff(requestedAt, timeoutAt, "usr-nurse-2", null);
        insertOpenHandoffAcceptanceTask(handoffId);

        String acceptBody = """
                {
                  "expectedVersion": 7,
                  "acceptedAt": "2031-03-09T00:20:00Z",
                  "comment": "Late acceptance",
                  "actorContext": {
                    "actorId": "usr-nurse-2",
                    "role": "NURSE",
                    "departmentId": "dep-ward"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs/{handoffId}/accept", encounterId, handoffId)
                        .contentType("application/json")
                        .content(acceptBody)
                        .header("X-Correlation-Id", "corr-handoff-expired")
                        .header("Idempotency-Key", "idem-handoff-expired")
                        .header("If-Match", "\"7\""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("HANDOFF_EXPIRED"));

        Integer acceptedEvents = jdbcTemplate.queryForObject(
                """
                select count(*)
                from audit_event_ledger
                where encounter_id = ?
                  and event_type = 'HandoffAccepted'
                """,
                Integer.class,
                encounterId.toString()
        );
        assertThat(acceptedEvents).isEqualTo(0);

        Integer openHandoffTasks = jdbcTemplate.queryForObject(
                """
                select count(*)
                from tasks
                where encounter_id = ?
                  and type = 'HANDOFF_ACCEPTANCE'
                  and status = 'OPEN'
                """,
                Integer.class,
                encounterId
        );
        assertThat(openHandoffTasks).isEqualTo(1);

        EncounterEntity encounter = encounterRepository.findById(encounterId).orElseThrow();
        assertThat(encounter.getState()).isEqualTo("HANDOFF_PENDING");
        String handoffStatus = jdbcTemplate.queryForObject(
                "select status from handoffs where handoff_id = ?",
                String.class,
                handoffId
        );
        Instant acceptedAt = jdbcTemplate.queryForObject(
                "select accepted_at from handoffs where handoff_id = ?",
                Instant.class,
                handoffId
        );
        assertThat(handoffStatus).isEqualTo("PENDING");
        assertThat(acceptedAt).isNull();
    }

    @Test
    void acceptHandoffRejectsNonPendingHandoffStatus() throws Exception {
        UUID handoffId = prepareAcceptedHandoff(
                Instant.parse("2026-03-09T00:55:00Z"),
                Instant.parse("2026-03-09T01:00:00Z"),
                Instant.parse("2026-03-09T00:58:00Z"),
                "usr-nurse-2",
                null
        );

        String acceptBody = """
                {
                  "expectedVersion": 7,
                  "acceptedAt": "2031-03-09T00:20:00Z",
                  "comment": "Second acceptance attempt",
                  "actorContext": {
                    "actorId": "usr-nurse-2",
                    "role": "NURSE",
                    "departmentId": "dep-ward"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs/{handoffId}/accept", encounterId, handoffId)
                        .contentType("application/json")
                        .content(acceptBody)
                        .header("X-Correlation-Id", "corr-handoff-not-pending")
                        .header("Idempotency-Key", "idem-handoff-not-pending")
                        .header("If-Match", "\"7\""))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("HANDOFF_NOT_PENDING"));
    }

    @Test
    void acceptHandoffRejectsBlankComment() throws Exception {
        UUID handoffId = preparePendingHandoff(
                Instant.parse("2026-03-09T00:55:00Z"),
                Instant.parse("2026-03-09T01:00:00Z"),
                "usr-nurse-2",
                null
        );
        insertOpenHandoffAcceptanceTask(handoffId);

        String acceptBody = """
                {
                  "expectedVersion": 7,
                  "acceptedAt": "2031-03-09T00:20:00Z",
                  "comment": "   ",
                  "actorContext": {
                    "actorId": "usr-nurse-2",
                    "role": "NURSE",
                    "departmentId": "dep-ward"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/handoffs/{handoffId}/accept", encounterId, handoffId)
                        .contentType("application/json")
                        .content(acceptBody)
                        .header("X-Correlation-Id", "corr-handoff-comment-validation")
                        .header("Idempotency-Key", "idem-handoff-comment-validation")
                        .header("If-Match", "\"7\""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors[*].field", hasItem("comment")));

        String handoffStatus = jdbcTemplate.queryForObject(
                "select status from handoffs where handoff_id = ?",
                String.class,
                handoffId
        );
        assertThat(handoffStatus).isEqualTo("PENDING");
    }

    @Test
    void handoffAcceptanceTasksDoNotBlockDischargeReadiness() throws Exception {
        insertOpenHandoffAcceptanceTask(UUID.randomUUID());

        String dischargeBody = """
                {
                  "expectedVersion": 6,
                  "dischargeNoteCompleted": true,
                  "followUpInstructionsPresent": true,
                  "prescriptionReviewed": true,
                  "labResultsReviewed": true,
                  "patientIdentityVerified": true,
                  "reason": "all discharge criteria met",
                  "actorContext": {
                    "actorId": "usr-doc-1",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/discharge-ready", encounterId)
                        .contentType("application/json")
                        .content(dischargeBody)
                        .header("X-Correlation-Id", "corr-discharge-handoff-task")
                        .header("Idempotency-Key", "idem-discharge-handoff-task")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("MARK_READY_FOR_DISCHARGE"))
                .andExpect(jsonPath("$.outcome").value("APPLIED"))
                .andExpect(jsonPath("$.toState").value("READY_FOR_DISCHARGE"))
                .andExpect(jsonPath("$.encounterVersion").value(7));

        Integer openHandoffTasks = jdbcTemplate.queryForObject(
                """
                select count(*)
                from tasks
                where encounter_id = ?
                  and type = 'HANDOFF_ACCEPTANCE'
                  and status = 'OPEN'
                """,
                Integer.class,
                encounterId
        );
        assertThat(openHandoffTasks).isEqualTo(1);

        Integer dischargeBlockerTasks = jdbcTemplate.queryForObject(
                """
                select count(*)
                from tasks
                where encounter_id = ?
                  and type = 'DISCHARGE_BLOCKER_RESOLUTION'
                  and status = 'OPEN'
                """,
                Integer.class,
                encounterId
        );
        assertThat(dischargeBlockerTasks).isEqualTo(0);

        mockMvc.perform(get("/api/v1/encounters/{encounterId}", encounterId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("READY_FOR_DISCHARGE"))
                .andExpect(jsonPath("$.tasks[0].type").value("HANDOFF_ACCEPTANCE"));
    }

    @Test
    void dischargeReadyAndCloseCoverBlockedThenSuccessfulTailFlow() throws Exception {
        UUID blockerTaskId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                insert into tasks (
                    id, encounter_id, handoff_id, type, status, priority, assignee_role, assignee_user_id,
                    title, description, gate_ids, blocking_codes, dedupe_key, created_at, updated_at
                ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                blockerTaskId,
                encounterId,
                null,
                "DISCHARGE_BLOCKER_RESOLUTION",
                "OPEN",
                "HIGH",
                "DOCTOR",
                "usr-doc-1",
                "Resolve discharge blockers",
                "Existing blocking task",
                "GATE-NO-BLOCKING-TASKS",
                "OPEN_BLOCKING_TASKS",
                "manual-blocker",
                Instant.parse("2026-03-09T00:12:00Z"),
                Instant.parse("2026-03-09T00:12:00Z")
        );

        String dischargeBody = """
                {
                  "expectedVersion": 6,
                  "dischargeNoteCompleted": true,
                  "followUpInstructionsPresent": true,
                  "prescriptionReviewed": true,
                  "labResultsReviewed": true,
                  "patientIdentityVerified": true,
                  "reason": "all discharge criteria met",
                  "actorContext": {
                    "actorId": "usr-doc-1",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/discharge-ready", encounterId)
                        .contentType("application/json")
                        .content(dischargeBody)
                        .header("X-Correlation-Id", "corr-discharge-1")
                        .header("Idempotency-Key", "idem-discharge-1")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("MARK_READY_FOR_DISCHARGE"))
                .andExpect(jsonPath("$.outcome").value("BLOCKED"))
                .andExpect(jsonPath("$.gateIds[0]").value("GATE-NO-BLOCKING-TASKS"))
                .andExpect(jsonPath("$.encounterVersion").value(6));

        Integer blockedEvents = jdbcTemplate.queryForObject(
                """
                select count(*)
                from audit_event_ledger
                where encounter_id = ?
                  and event_type = 'DischargeBlocked'
                """,
                Integer.class,
                encounterId.toString()
        );
        assertThat(blockedEvents).isEqualTo(1);

        Integer dischargeTasks = jdbcTemplate.queryForObject(
                """
                select count(*)
                from tasks
                where encounter_id = ?
                  and type = 'DISCHARGE_BLOCKER_RESOLUTION'
                  and status = 'OPEN'
                """,
                Integer.class,
                encounterId
        );
        assertThat(dischargeTasks).isEqualTo(2);

        jdbcTemplate.update("delete from tasks where encounter_id = ?", encounterId);

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/discharge-ready", encounterId)
                        .contentType("application/json")
                        .content(dischargeBody)
                        .header("X-Correlation-Id", "corr-discharge-2")
                        .header("Idempotency-Key", "idem-discharge-2")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("MARK_READY_FOR_DISCHARGE"))
                .andExpect(jsonPath("$.outcome").value("APPLIED"))
                .andExpect(jsonPath("$.toState").value("READY_FOR_DISCHARGE"))
                .andExpect(jsonPath("$.encounterVersion").value(7));

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/discharge-ready", encounterId)
                        .contentType("application/json")
                        .content(dischargeBody)
                        .header("X-Correlation-Id", "corr-discharge-2")
                        .header("Idempotency-Key", "idem-discharge-2")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encounterVersion").value(7));

        mockMvc.perform(get("/api/v1/encounters/{encounterId}", encounterId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("READY_FOR_DISCHARGE"))
                .andExpect(jsonPath("$.discharge.readyAt").exists())
                .andExpect(jsonPath("$.tasks").isEmpty());

        String closeBody = """
                {
                  "expectedVersion": 7,
                  "closureSummary": "Discharged home after stable review.",
                  "finalDisposition": "HOME",
                  "actorContext": {
                    "actorId": "usr-doc-1",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/close", encounterId)
                        .contentType("application/json")
                        .content(closeBody)
                        .header("X-Correlation-Id", "corr-close-1")
                        .header("Idempotency-Key", "idem-close-1")
                        .header("If-Match", "\"7\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transitionType").value("CLOSE_ENCOUNTER"))
                .andExpect(jsonPath("$.toState").value("CLOSED"))
                .andExpect(jsonPath("$.encounterVersion").value(8));

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/close", encounterId)
                        .contentType("application/json")
                        .content(closeBody)
                        .header("X-Correlation-Id", "corr-close-1")
                        .header("Idempotency-Key", "idem-close-1")
                        .header("If-Match", "\"7\""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.encounterVersion").value(8));

        mockMvc.perform(get("/api/v1/encounters/{encounterId}", encounterId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CLOSED"))
                .andExpect(jsonPath("$.discharge.finalDisposition").value("HOME"))
                .andExpect(jsonPath("$.discharge.closureSummary").value("Discharged home after stable review."));
    }

    @Test
    void foreignDoctorCannotMarkEncounterReadyForDischarge() throws Exception {
        String dischargeBody = """
                {
                  "expectedVersion": 6,
                  "dischargeNoteCompleted": true,
                  "followUpInstructionsPresent": true,
                  "prescriptionReviewed": true,
                  "labResultsReviewed": true,
                  "patientIdentityVerified": true,
                  "reason": "all discharge criteria met",
                  "actorContext": {
                    "actorId": "usr-doc-9",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/discharge-ready", encounterId)
                        .contentType("application/json")
                        .content(dischargeBody)
                        .header("X-Correlation-Id", "corr-discharge-foreign")
                        .header("Idempotency-Key", "idem-discharge-foreign")
                        .header("If-Match", "\"6\""))
                .andExpect(status().isForbidden());
    }

    @Test
    void foreignDoctorCannotCloseReadyForDischargeEncounter() throws Exception {
        EncounterEntity encounter = encounterRepository.findById(encounterId).orElseThrow();
        encounter.markReadyForDischarge(true, true, true, true, true, Instant.parse("2026-03-09T00:20:00Z"));
        encounterRepository.save(encounter);

        String closeBody = """
                {
                  "expectedVersion": 7,
                  "closureSummary": "Discharged home after stable review.",
                  "finalDisposition": "HOME",
                  "actorContext": {
                    "actorId": "usr-doc-9",
                    "role": "DOCTOR",
                    "departmentId": "dep-er"
                  }
                }
                """;

        mockMvc.perform(post("/api/v1/encounters/{encounterId}/close", encounterId)
                        .contentType("application/json")
                        .content(closeBody)
                        .header("X-Correlation-Id", "corr-close-foreign")
                        .header("Idempotency-Key", "idem-close-foreign")
                        .header("If-Match", "\"7\""))
                .andExpect(status().isForbidden());
    }

    private UUID preparePendingHandoff(Instant requestedAt, Instant timeoutAt, String targetUserId, String targetDepartmentId) {
        EncounterEntity encounter = encounterRepository.findById(encounterId).orElseThrow();
        encounter.requestHandoff("Patient stabilized and ready for ward follow-up.", targetDepartmentId, "NURSE", requestedAt);
        encounterRepository.save(encounter);

        UUID handoffId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                insert into handoffs (
                    handoff_id, encounter_id, target_role, target_user_id, target_department_id, urgency, clinical_summary,
                    open_order_ids, pending_task_ids, blockers, requested_at, timeout_at,
                    accepted_at, accepted_by, accept_comment, status
                ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                handoffId,
                encounterId,
                "NURSE",
                targetUserId,
                targetDepartmentId,
                "HIGH",
                "Patient stabilized and ready for ward follow-up.",
                null,
                null,
                null,
                requestedAt,
                timeoutAt,
                null,
                null,
                null,
                "PENDING"
        );
        return handoffId;
    }

    private UUID prepareAcceptedHandoff(
            Instant requestedAt,
            Instant timeoutAt,
            Instant acceptedAt,
            String targetUserId,
            String targetDepartmentId
    ) {
        EncounterEntity encounter = encounterRepository.findById(encounterId).orElseThrow();
        encounter.requestHandoff("Patient stabilized and ready for ward follow-up.", targetDepartmentId, "NURSE", requestedAt);
        encounterRepository.save(encounter);

        UUID handoffId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                insert into handoffs (
                    handoff_id, encounter_id, target_role, target_user_id, target_department_id, urgency, clinical_summary,
                    open_order_ids, pending_task_ids, blockers, requested_at, timeout_at,
                    accepted_at, accepted_by, accept_comment, status
                ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                handoffId,
                encounterId,
                "NURSE",
                targetUserId,
                targetDepartmentId,
                "HIGH",
                "Patient stabilized and ready for ward follow-up.",
                null,
                null,
                null,
                requestedAt,
                timeoutAt,
                acceptedAt,
                targetUserId,
                "Accepted before test setup",
                "ACCEPTED"
        );
        return handoffId;
    }

    private void insertOpenHandoffAcceptanceTask(UUID handoffId) {
        jdbcTemplate.update(
                """
                insert into tasks (
                    id, encounter_id, handoff_id, type, status, priority, assignee_role, assignee_user_id,
                    title, description, gate_ids, blocking_codes, dedupe_key, created_at, updated_at
                ) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                UUID.randomUUID(),
                encounterId,
                handoffId,
                "HANDOFF_ACCEPTANCE",
                "OPEN",
                "HIGH",
                "NURSE",
                "usr-nurse-2",
                "Accept clinical handoff",
                "Patient stabilized and ready for ward follow-up.",
                null,
                null,
                "manual-handoff-task|" + handoffId,
                Instant.parse("2026-03-09T00:56:00Z"),
                Instant.parse("2026-03-09T00:56:00Z")
        );
    }

    @TestConfiguration
    static class FixedClockConfiguration {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-03-09T01:00:00Z"), ZoneOffset.UTC);
        }
    }
}
