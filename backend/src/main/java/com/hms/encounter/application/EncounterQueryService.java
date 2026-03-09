package com.hms.encounter.application;

import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;

import com.hms.encounter.api.EncounterApiModels.EncounterDischarge;
import com.hms.encounter.api.EncounterApiModels.EncounterHandoff;
import com.hms.encounter.api.EncounterApiModels.EncounterDetailResponse;
import com.hms.encounter.api.EncounterApiModels.EncounterWorklistItem;
import com.hms.encounter.api.EncounterApiModels.TaskSummary;
import com.hms.encounter.api.EncounterApiModels.TimelineEvent;
import com.hms.shared.api.ApiException;
import com.hms.shared.api.CollectionResponse;
import com.hms.shared.api.StaffRole;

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
    public CollectionResponse<EncounterWorklistItem> listWorklist(String state, String departmentId, String actorId, StaffRole role) {
        String roleName = role == null ? null : role.name();
        List<EncounterWorklistItem> items = jdbcTemplate.query(
                """
                select encounter_id, patient_id, patient_name, hospital_number, state, archetype,
                       department_id, responsible_user_id, responsible_role, handoff_target_role,
                       handoff_target_user_id, handoff_target_department_id, handoff_urgency, handoff_status, ready_at, updated_at
                from encounter_worklist
                where (? is null or state = ?)
                  and (
                        (state <> 'HANDOFF_PENDING' and (? is null or department_id = ?))
                        or
                        (state = 'HANDOFF_PENDING' and (
                            (? is null or department_id = ?)
                            or (? is not null and handoff_target_user_id = ?)
                            or (? is not null and handoff_target_user_id is null and handoff_target_role = ?
                                and (handoff_target_department_id = ? or handoff_target_department_id is null))
                        ))
                  )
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
                        rs.getString("handoff_target_role"),
                        rs.getString("handoff_target_user_id"),
                        rs.getString("handoff_target_department_id"),
                        rs.getString("handoff_urgency"),
                        rs.getString("handoff_status"),
                        "NORMAL",
                        toInstant(rs.getTimestamp("ready_at")),
                        toInstant(rs.getTimestamp("updated_at"))
                ),
                state,
                state,
                departmentId,
                departmentId,
                departmentId,
                departmentId,
                actorId,
                actorId,
                roleName,
                roleName,
                departmentId
        );
        return new CollectionResponse<>(items, java.time.Instant.now());
    }

    @Transactional(readOnly = true)
    public EncounterDetailResponse getEncounterDetail(UUID encounterId) {
        EncounterDetailResponse detail = jdbcTemplate.query(
                """
                select encounter_id, patient_id, patient_name, hospital_number, state, archetype,
                       department_id, responsible_user_id, responsible_role, reason, encounter_version,
                       opened_at, updated_at, handoff_id, handoff_target_role, handoff_target_user_id,
                       handoff_target_department_id, handoff_urgency, handoff_status, handoff_clinical_summary, handoff_requested_at,
                       handoff_open_order_ids, handoff_pending_task_ids, handoff_blockers,
                       handoff_timeout_at, handoff_accepted_at, handoff_accepted_by, handoff_accept_comment,
                       discharge_note_completed, follow_up_instructions_present, prescription_reviewed,
                       lab_results_reviewed, patient_identity_verified, ready_at, closed_at,
                       closure_summary, final_disposition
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
                        mapHandoff(
                                rs.getObject("handoff_id"),
                                rs.getString("handoff_target_role"),
                                rs.getString("handoff_target_user_id"),
                                rs.getString("handoff_target_department_id"),
                                rs.getString("handoff_urgency"),
                                rs.getString("handoff_clinical_summary"),
                                parseList(rs.getString("handoff_open_order_ids")),
                                parseList(rs.getString("handoff_pending_task_ids")),
                                parseList(rs.getString("handoff_blockers")),
                                rs.getString("handoff_status"),
                                toInstant(rs.getTimestamp("handoff_requested_at")),
                                toInstant(rs.getTimestamp("handoff_timeout_at")),
                                toInstant(rs.getTimestamp("handoff_accepted_at")),
                                rs.getString("handoff_accepted_by"),
                                rs.getString("handoff_accept_comment")
                        ),
                        new EncounterDischarge(
                                rs.getBoolean("discharge_note_completed"),
                                rs.getBoolean("follow_up_instructions_present"),
                                rs.getBoolean("prescription_reviewed"),
                                rs.getBoolean("lab_results_reviewed"),
                                rs.getBoolean("patient_identity_verified"),
                                toInstant(rs.getTimestamp("ready_at")),
                                toInstant(rs.getTimestamp("closed_at")),
                                rs.getString("closure_summary"),
                                rs.getString("final_disposition")
                        ),
                        List.of(),
                        List.of()
                ),
                encounterId
        ).stream().findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ENCOUNTER_NOT_FOUND", "Encounter not found."));

        List<TaskSummary> tasks = jdbcTemplate.query(
                """
                select id, type, status, priority, assignee_role, assignee_user_id, title, description, created_at
                from tasks
                where encounter_id = ?
                  and status = 'OPEN'
                order by created_at desc
                """,
                (rs, rowNum) -> new TaskSummary(
                        rs.getObject("id").toString(),
                        rs.getString("type"),
                        rs.getString("status"),
                        rs.getString("priority"),
                        rs.getString("assignee_role"),
                        rs.getString("assignee_user_id"),
                        rs.getString("title"),
                        rs.getString("description"),
                        toInstant(rs.getTimestamp("created_at"))
                ),
                encounterId
        );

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
                detail.handoff(),
                detail.discharge(),
                tasks,
                timeline
        );
    }

    private java.time.Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }

    private EncounterHandoff mapHandoff(
            Object handoffId,
            String targetRole,
            String targetUserId,
            String targetDepartmentId,
            String urgency,
            String clinicalSummary,
            List<String> openOrderIds,
            List<String> pendingTaskIds,
            List<String> blockers,
            String status,
            java.time.Instant requestedAt,
            java.time.Instant timeoutAt,
            java.time.Instant acceptedAt,
            String acceptedBy,
            String acceptComment
    ) {
        if (handoffId == null || targetRole == null || urgency == null || clinicalSummary == null || status == null || requestedAt == null) {
            return null;
        }

        return new EncounterHandoff(
                handoffId.toString(),
                targetRole,
                targetUserId,
                targetDepartmentId,
                urgency,
                clinicalSummary,
                openOrderIds,
                pendingTaskIds,
                blockers,
                status,
                requestedAt,
                timeoutAt,
                acceptedAt,
                acceptedBy,
                acceptComment
        );
    }

    private List<String> parseList(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(value.split("\\|\\|"))
                .filter(entry -> !entry.isBlank())
                .toList();
    }
}
