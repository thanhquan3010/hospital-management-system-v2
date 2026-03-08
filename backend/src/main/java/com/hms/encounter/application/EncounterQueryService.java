package com.hms.encounter.application;

import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;

import com.hms.shared.api.CollectionResponse;
import com.hms.encounter.api.EncounterApiModels.EncounterDetailResponse;
import com.hms.encounter.api.EncounterApiModels.EncounterWorklistItem;
import com.hms.encounter.api.EncounterApiModels.TimelineEvent;
import com.hms.shared.api.ApiException;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EncounterQueryService {
    private final JdbcTemplate jdbcTemplate;

    public EncounterQueryService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public CollectionResponse<EncounterWorklistItem> listWorklist(String state, String departmentId) {
        List<EncounterWorklistItem> items = jdbcTemplate.query(
                """
                select encounter_id, patient_id, patient_name, hospital_number, state, archetype,
                       department_id, responsible_user_id, responsible_role, updated_at
                from encounter_worklist
                where (? is null or state = ?)
                  and (? is null or department_id = ?)
                order by updated_at desc
                limit 100
                """,
                (rs, rowNum) -> new EncounterWorklistItem(
                        rs.getObject("encounter_id").toString(),
                        rs.getObject("patient_id").toString(),
                        rs.getString("patient_name"),
                        rs.getString("hospital_number"),
                        rs.getString("state"),
                        rs.getString("archetype"),
                        rs.getString("department_id"),
                        rs.getString("responsible_role"),
                        rs.getString("responsible_user_id"),
                        "NORMAL",
                        toInstant(rs.getTimestamp("updated_at"))
                ),
                state,
                state,
                departmentId,
                departmentId
        );
        return new CollectionResponse<>(items, java.time.Instant.now());
    }

    @Transactional(readOnly = true)
    public EncounterDetailResponse getEncounterDetail(UUID encounterId) {
        EncounterDetailResponse detail = jdbcTemplate.query(
                """
                select encounter_id, patient_id, patient_name, hospital_number, state, archetype,
                       department_id, responsible_user_id, responsible_role, reason,
                       encounter_version, opened_at, updated_at
                from encounter_detail_snapshot
                where encounter_id = ?
                """,
                (rs, rowNum) -> new EncounterDetailResponse(
                        rs.getObject("encounter_id").toString(),
                        rs.getObject("patient_id").toString(),
                        rs.getString("patient_name"),
                        rs.getString("hospital_number"),
                        rs.getString("state"),
                        rs.getString("archetype"),
                        rs.getString("department_id"),
                        rs.getString("responsible_role"),
                        rs.getString("responsible_user_id"),
                        "NORMAL",
                        toInstant(rs.getTimestamp("opened_at")),
                        toInstant(rs.getTimestamp("updated_at")),
                        rs.getLong("encounter_version"),
                        rs.getString("reason"),
                        List.of()
                ),
                encounterId
        ).stream().findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ENCOUNTER_NOT_FOUND", "Encounter not found."));

        List<TimelineEvent> timeline = jdbcTemplate.query(
                """
                select event_id, event_type, actor_role, created_at
                from audit_event_ledger
                where encounter_id = ?
                order by created_at desc
                limit 20
                """,
                (rs, rowNum) -> new TimelineEvent(
                        rs.getString("event_id"),
                        rs.getString("event_type"),
                        "Recorded " + rs.getString("event_type"),
                        rs.getString("event_type"),
                        rs.getTimestamp("created_at").toInstant(),
                        rs.getString("actor_role")
                ),
                encounterId.toString()
        );

        return new EncounterDetailResponse(
                detail.id(),
                detail.patientId(),
                detail.patientName(),
                detail.patientHospitalNumber(),
                detail.state(),
                detail.archetype(),
                detail.departmentId(),
                detail.responsibleRole(),
                detail.responsibleUserId(),
                detail.operationalMode(),
                detail.openedAt(),
                detail.updatedAt(),
                detail.version(),
                detail.reason(),
                timeline
        );
    }

    private java.time.Instant toInstant(Timestamp timestamp) {
        return timestamp.toInstant();
    }
}
