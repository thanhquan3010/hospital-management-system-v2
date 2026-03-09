package com.hms.encounter.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "handoffs")
public class HandoffEntity {
    @Id
    @Column(name = "handoff_id", nullable = false)
    private UUID handoffId;

    @Column(name = "encounter_id", nullable = false)
    private UUID encounterId;

    @Column(name = "target_role", nullable = false)
    private String targetRole;

    @Column(name = "target_user_id")
    private String targetUserId;

    @Column(name = "target_department_id")
    private String targetDepartmentId;

    @Column(name = "urgency", nullable = false)
    private String urgency;

    @Column(name = "clinical_summary", nullable = false, columnDefinition = "text")
    private String clinicalSummary;

    @Column(name = "open_order_ids", columnDefinition = "text")
    private String openOrderIds;

    @Column(name = "pending_task_ids", columnDefinition = "text")
    private String pendingTaskIds;

    @Column(name = "blockers", columnDefinition = "text")
    private String blockers;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "timeout_at", nullable = false)
    private Instant timeoutAt;

    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "accepted_by")
    private String acceptedBy;

    @Column(name = "accept_comment", columnDefinition = "text")
    private String acceptComment;

    @Column(name = "status", nullable = false)
    private String status;

    protected HandoffEntity() {
    }

    public HandoffEntity(
            UUID handoffId,
            UUID encounterId,
            String targetRole,
            String targetUserId,
            String targetDepartmentId,
            String urgency,
            String clinicalSummary,
            String openOrderIds,
            String pendingTaskIds,
            String blockers,
            Instant requestedAt,
            Instant timeoutAt,
            Instant acceptedAt,
            String acceptedBy,
            String acceptComment,
            String status
    ) {
        this.handoffId = handoffId;
        this.encounterId = encounterId;
        this.targetRole = targetRole;
        this.targetUserId = targetUserId;
        this.targetDepartmentId = targetDepartmentId;
        this.urgency = urgency;
        this.clinicalSummary = clinicalSummary;
        this.openOrderIds = openOrderIds;
        this.pendingTaskIds = pendingTaskIds;
        this.blockers = blockers;
        this.requestedAt = requestedAt;
        this.timeoutAt = timeoutAt;
        this.acceptedAt = acceptedAt;
        this.acceptedBy = acceptedBy;
        this.acceptComment = acceptComment;
        this.status = status;
    }

    public UUID getHandoffId() {
        return handoffId;
    }

    public UUID getEncounterId() {
        return encounterId;
    }

    public String getTargetRole() {
        return targetRole;
    }

    public String getTargetUserId() {
        return targetUserId;
    }

    public String getTargetDepartmentId() {
        return targetDepartmentId;
    }

    public String getUrgency() {
        return urgency;
    }

    public String getClinicalSummary() {
        return clinicalSummary;
    }

    public String getOpenOrderIds() {
        return openOrderIds;
    }

    public String getPendingTaskIds() {
        return pendingTaskIds;
    }

    public String getBlockers() {
        return blockers;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public Instant getTimeoutAt() {
        return timeoutAt;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public String getAcceptedBy() {
        return acceptedBy;
    }

    public String getAcceptComment() {
        return acceptComment;
    }

    public String getStatus() {
        return status;
    }

    public void accept(Instant acceptedAt, String acceptedBy, String comment) {
        this.acceptedAt = acceptedAt;
        this.acceptedBy = acceptedBy;
        this.acceptComment = comment;
        this.status = HandoffStatus.ACCEPTED.name();
    }
}
