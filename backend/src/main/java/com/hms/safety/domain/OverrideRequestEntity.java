package com.hms.safety.domain;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "override_requests")
public class OverrideRequestEntity {
    @Id
    private UUID id;

    @Column(name = "encounter_id")
    private String encounterId;

    @Column(name = "approval_type", nullable = false)
    private String approvalType;

    @Column(name = "required_roles", nullable = false)
    private String requiredRoles;

    @Column(name = "reason", nullable = false)
    private String reason;

    @Column(name = "status", nullable = false)
    private String status;

    @Column(name = "requested_by", nullable = false)
    private String requestedBy;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "decided_by")
    private String decidedBy;

    @Column(name = "decided_at")
    private Instant decidedAt;

    @Column(name = "decision_comment")
    private String decisionComment;

    protected OverrideRequestEntity() {
    }

    public OverrideRequestEntity(
            UUID id,
            String encounterId,
            String approvalType,
            String requiredRoles,
            String reason,
            String status,
            String requestedBy,
            Instant requestedAt
    ) {
        this.id = id;
        this.encounterId = encounterId;
        this.approvalType = approvalType;
        this.requiredRoles = requiredRoles;
        this.reason = reason;
        this.status = status;
        this.requestedBy = requestedBy;
        this.requestedAt = requestedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getEncounterId() {
        return encounterId;
    }

    public String getApprovalType() {
        return approvalType;
    }

    public String getRequiredRoles() {
        return requiredRoles;
    }

    public String getReason() {
        return reason;
    }

    public String getStatus() {
        return status;
    }

    public String getRequestedBy() {
        return requestedBy;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }

    public String getDecisionComment() {
        return decisionComment;
    }

    public void approve(String actorId, String comment, Instant decidedAt) {
        this.status = OverrideRequestStatus.APPROVED.name();
        this.decidedBy = actorId;
        this.decidedAt = decidedAt;
        this.decisionComment = comment;
    }

    public void deny(String actorId, String comment, Instant decidedAt) {
        this.status = OverrideRequestStatus.DENIED.name();
        this.decidedBy = actorId;
        this.decidedAt = decidedAt;
        this.decisionComment = comment;
    }
}

