package com.hms.audit.api;

import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {
    private final JdbcTemplate jdbcTemplate;

    public AuditController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/events")
    public List<AuditEventRow> searchAuditEvents(
            @RequestParam(required = false) String encounterId,
            @RequestParam(required = false) String eventType,
            @RequestParam(defaultValue = "50") int limit
    ) {
        return jdbcTemplate.query(
                """
                select event_id, event_type, source_module, aggregate_id, encounter_id, patient_id,
                       correlation_id, actor_id, actor_role, created_at
                from audit_event_ledger
                where (? is null or encounter_id = ?)
                  and (? is null or event_type = ?)
                order by created_at desc
                limit ?
                """,
                (rs, rowNum) -> new AuditEventRow(
                        rs.getString("event_id"),
                        rs.getString("event_type"),
                        rs.getString("source_module"),
                        rs.getString("aggregate_id"),
                        rs.getString("encounter_id"),
                        rs.getString("patient_id"),
                        rs.getString("correlation_id"),
                        rs.getString("actor_id"),
                        rs.getString("actor_role"),
                        rs.getTimestamp("created_at").toInstant()
                ),
                encounterId,
                encounterId,
                eventType,
                eventType,
                Math.min(limit, 200)
        );
    }

    public record AuditEventRow(
            String eventId,
            String eventType,
            String sourceModule,
            String aggregateId,
            String encounterId,
            String patientId,
            String correlationId,
            String actorId,
            String actorRole,
            Instant createdAt
    ) {
    }
}

